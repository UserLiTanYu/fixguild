package com.fixguild.core.support;

import cn.hutool.core.util.StrUtil;
import com.fixguild.common.enums.ErrorCode;
import com.fixguild.common.exception.BusinessException;
import com.fixguild.core.entity.WorkOrderCommandEntity;
import com.fixguild.core.enums.WorkOrderAction;
import com.fixguild.core.enums.WorkOrderCommandStatus;
import com.fixguild.core.mapper.WorkOrderCommandMapper;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 工单写命令两阶段幂等执行器。
 *
 * <p>基于 {@code work_order_command(tenant_id, request_id)} 唯一索引实现请求幂等：
 * <ol>
 *   <li>独立短事务（{@code REQUIRES_NEW}）占位写入 {@code PROCESSING}；若已存在则按状态分流：
 *       {@code SUCCESS} 直接重放首次结果，{@code PROCESSING} 返回 409，{@code FAILED} 原子抢占重试；</li>
 *   <li>业务主事务内原子执行工单写操作并更新幂等记录为 {@code SUCCESS} + 结果快照；</li>
 *   <li>业务失败回滚后，独立短事务将幂等记录标记为 {@code FAILED}，确保失败可观测且允许同 ID 重试。</li>
 * </ol>
 * </p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Slf4j
@Component
public class WorkOrderCommandExecutor {

    /** 失败原因最大保存长度，与 work_order_command.error_msg 列长一致。 */
    private static final int MAX_ERROR_MSG_LENGTH = 500;

    /** 幂等记录 Mapper。 */
    private final WorkOrderCommandMapper workOrderCommandMapper;

    /** Jackson 3 序列化器，与 Spring Boot 4 默认配置一致。 */
    private final ObjectMapper objectMapper;

    /** 独立短事务模板：用于占位与失败状态落盘。 */
    private final TransactionTemplate requiresNewTx;

    /** 业务主事务模板：包住核心写操作与 SUCCESS 快照更新。 */
    private final TransactionTemplate requiredTx;

    /**
     * 构造工单幂等执行器。
     *
     * @param workOrderCommandMapper 幂等记录 Mapper
     * @param objectMapper           Jackson 3 ObjectMapper
     * @param transactionManager     事务管理器
     */
    public WorkOrderCommandExecutor(WorkOrderCommandMapper workOrderCommandMapper,
                                    ObjectMapper objectMapper,
                                    PlatformTransactionManager transactionManager) {
        this.workOrderCommandMapper = workOrderCommandMapper;
        this.objectMapper = objectMapper;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.requiredTx = new TransactionTemplate(transactionManager);
        this.requiredTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
    }

    /**
     * 在幂等保护与事务边界内执行工单写命令。
     *
     * @param tenantId          当前租户编码
     * @param requestId         请求幂等 ID
     * @param action            命令动作
     * @param resultType        返回结果类型，无返回体时传 {@code Void.class}
     * @param businessOperation 业务写逻辑（需返回关联工单主键与响应载荷）
     * @param <T>               响应数据类型
     * @return 命令执行结果（首次结果或成功重放结果）
     */
    public <T> T execute(String tenantId,
                         String requestId,
                         WorkOrderAction action,
                         Class<T> resultType,
                         Supplier<CommandExecutionResult<T>> businessOperation) {
        return execute(tenantId, requestId, action, resultType, null, ignored -> businessOperation.get());
    }

    /**
     * 在幂等保护、事务前准备与主事务边界内执行工单写命令。
     *
     * <p>适用于需要先在独立短事务获取资源（如工单号序列）再进入主事务落库的场景，
     * 避免外层主事务与内层 {@code REQUIRES_NEW} 同时占用两条数据库连接引发高并发连接池饥饿；
     * 若命中 {@code SUCCESS} 重放则不会触发 {@code beforeTransaction}。</p>
     *
     * @param tenantId          当前租户编码
     * @param requestId         请求幂等 ID
     * @param action            命令动作
     * @param resultType        返回结果类型，无返回体时传 {@code Void.class}
     * @param beforeTransaction 主事务前准备逻辑，可为空
     * @param businessOperation 业务主事务写逻辑
     * @param <P>               准备阶段输出类型
     * @param <T>               响应数据类型
     * @return 命令执行结果（首次结果或成功重放结果）
     */
    public <P, T> T execute(String tenantId,
                            String requestId,
                            WorkOrderAction action,
                            Class<T> resultType,
                            Supplier<P> beforeTransaction,
                            Function<P, CommandExecutionResult<T>> businessOperation) {
        ClaimOutcome<T> claim = claimOrReplay(tenantId, requestId, action, resultType);
        if (claim.replayed()) {
            log.info("工单命令命中幂等重放: tenantId={}, requestId={}, action={}",
                    tenantId, requestId, action.name());
            return claim.replayedPayload();
        }

        Long commandId = claim.commandId();
        try {
            P prepared = beforeTransaction == null ? null : beforeTransaction.get();
            return requiredTx.execute(status -> {
                CommandExecutionResult<T> result = businessOperation.apply(prepared);
                Long orderId = result == null ? null : result.orderId();
                T payload = result == null ? null : result.payload();
                String resultJson = serializePayload(payload);
                workOrderCommandMapper.markSuccess(
                        commandId,
                        tenantId,
                        WorkOrderCommandStatus.SUCCESS.getCode(),
                        orderId,
                        resultJson,
                        LocalDateTime.now());
                return payload;
            });
        } catch (RuntimeException ex) {
            markFailedSafely(commandId, tenantId, ex);
            throw ex;
        }
    }

    /**
     * 尝试占位幂等记录；若已存在则按当前状态决定重放、冲突拒绝或失败重试。
     *
     * @param tenantId   租户编码
     * @param requestId  请求幂等 ID
     * @param action     命令动作
     * @param resultType 响应类型
     * @param <T>        响应泛型
     * @return 占位或重放结果
     */
    private <T> ClaimOutcome<T> claimOrReplay(String tenantId,
                                              String requestId,
                                              WorkOrderAction action,
                                              Class<T> resultType) {
        try {
            Long commandId = requiresNewTx.execute(status -> {
                WorkOrderCommandEntity entity = new WorkOrderCommandEntity();
                entity.setTenantId(tenantId);
                entity.setRequestId(requestId);
                entity.setCommandType(action.name());
                entity.setStatus(WorkOrderCommandStatus.PROCESSING.getCode());
                LocalDateTime now = LocalDateTime.now();
                entity.setCreateTime(now);
                entity.setUpdateTime(now);
                workOrderCommandMapper.insert(entity);
                return entity.getId();
            });
            return ClaimOutcome.claimed(commandId);
        } catch (DuplicateKeyException ignored) {
            return requiresNewTx.execute(status -> resolveExisting(tenantId, requestId, action, resultType));
        }
    }

    /**
     * 解析已存在的幂等记录。
     *
     * @param tenantId   租户编码
     * @param requestId  请求幂等 ID
     * @param action     本次命令动作
     * @param resultType 响应类型
     * @param <T>        响应泛型
     * @return 占位重试或重放结果
     */
    private <T> ClaimOutcome<T> resolveExisting(String tenantId,
                                                String requestId,
                                                WorkOrderAction action,
                                                Class<T> resultType) {
        WorkOrderCommandEntity existing = workOrderCommandMapper.selectOneByQuery(QueryWrapper.create()
                .eq(WorkOrderCommandEntity::getTenantId, tenantId)
                .eq(WorkOrderCommandEntity::getRequestId, requestId));
        if (existing == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "请求处理中，请稍后重试");
        }
        if (!action.name().equals(existing.getCommandType())) {
            throw new BusinessException(ErrorCode.CONFLICT, "请求幂等 ID 已被其他操作占用");
        }
        WorkOrderCommandStatus status = WorkOrderCommandStatus.fromCode(existing.getStatus());
        if (status == WorkOrderCommandStatus.SUCCESS) {
            return ClaimOutcome.replayed(deserializePayload(existing.getResultJson(), resultType));
        }
        if (status == WorkOrderCommandStatus.PROCESSING) {
            throw new BusinessException(ErrorCode.CONFLICT, "请求处理中，请稍后重试");
        }
        if (status == WorkOrderCommandStatus.FAILED) {
            int claimed = workOrderCommandMapper.claimRetryIfFailed(
                    existing.getId(),
                    tenantId,
                    WorkOrderCommandStatus.PROCESSING.getCode(),
                    WorkOrderCommandStatus.FAILED.getCode(),
                    LocalDateTime.now());
            if (claimed == 0) {
                throw new BusinessException(ErrorCode.CONFLICT, "请求处理中，请稍后重试");
            }
            return ClaimOutcome.claimed(existing.getId());
        }
        throw new BusinessException(ErrorCode.CONFLICT, "请求状态异常，请稍后重试");
    }

    /**
     * 业务失败后在独立短事务内将幂等记录更新为 FAILED，避免掩盖原始业务异常。
     *
     * @param commandId 幂等记录主键
     * @param tenantId  租户编码
     * @param ex        原始异常
     */
    private void markFailedSafely(Long commandId, String tenantId, RuntimeException ex) {
        String rawMsg = StrUtil.isNotBlank(ex.getMessage()) ? ex.getMessage() : ex.getClass().getSimpleName();
        String truncatedMsg = StrUtil.subPre(rawMsg, MAX_ERROR_MSG_LENGTH);
        try {
            requiresNewTx.executeWithoutResult(status -> workOrderCommandMapper.markFailed(
                    commandId,
                    tenantId,
                    WorkOrderCommandStatus.FAILED.getCode(),
                    truncatedMsg,
                    LocalDateTime.now()));
        } catch (RuntimeException markEx) {
            log.warn("更新工单幂等记录为 FAILED 失败: commandId={}, tenantId={}", commandId, tenantId, markEx);
        }
    }

    /**
     * 序列化命令返回载荷；无返回体时返回 null 以兼容 MySQL JSON 列。
     *
     * @param payload 返回载荷
     * @return JSON 字符串或 null
     */
    private String serializePayload(Object payload) {
        if (payload == null) {
            return null;
        }
        return objectMapper.writeValueAsString(payload);
    }

    /**
     * 反序列化首次成功结果快照。
     *
     * @param resultJson 快照 JSON
     * @param resultType 目标类型
     * @param <T>        目标泛型
     * @return 反序列化后的结果，Void 或空串时返回 null
     */
    private <T> T deserializePayload(String resultJson, Class<T> resultType) {
        if (resultType == Void.class || StrUtil.isBlank(resultJson)) {
            return null;
        }
        return objectMapper.readValue(resultJson, resultType);
    }

    /**
     * 业务操作返回值封装，携带关联工单主键与响应载荷。
     *
     * @param orderId 关联工单主键 ID
     * @param payload 对外响应数据，无返回体时为 null
     * @param <T>     响应类型
     */
    public record CommandExecutionResult<T>(Long orderId, T payload) {

        /**
         * 构造无返回体的命令执行结果。
         *
         * @param orderId 关联工单主键 ID
         * @return 空载荷结果
         */
        public static CommandExecutionResult<Void> empty(Long orderId) {
            return new CommandExecutionResult<>(orderId, null);
        }
    }

    /**
     * 幂等占位阶段结果。
     */
    private record ClaimOutcome<T>(Long commandId, boolean replayed, T replayedPayload) {

        private static <T> ClaimOutcome<T> claimed(Long commandId) {
            return new ClaimOutcome<>(commandId, false, null);
        }

        private static <T> ClaimOutcome<T> replayed(T payload) {
            return new ClaimOutcome<>(null, true, payload);
        }
    }
}
