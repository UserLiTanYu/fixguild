package com.fixguild.core.service.technician.impl;

import cn.hutool.core.util.StrUtil;
import com.fixguild.common.auth.LoginContext;
import com.fixguild.common.auth.LoginUser;
import com.fixguild.common.domain.PageResult;
import com.fixguild.common.enums.ClientCode;
import com.fixguild.common.enums.ErrorCode;
import com.fixguild.common.exception.BusinessException;
import com.fixguild.common.tenant.TenantContext;
import com.fixguild.core.entity.WorkOrderEntity;
import com.fixguild.core.enums.WorkOrderAction;
import com.fixguild.core.enums.WorkOrderDispatchStatus;
import com.fixguild.core.enums.WorkOrderOperatorType;
import com.fixguild.core.enums.WorkOrderPriority;
import com.fixguild.core.enums.WorkOrderStatus;
import com.fixguild.core.mapper.TechnicianMapper;
import com.fixguild.core.mapper.WorkOrderDispatchMapper;
import com.fixguild.core.mapper.WorkOrderMapper;
import com.fixguild.core.param.TechnicianWorkOrderActionParam;
import com.fixguild.core.param.TechnicianWorkOrderCompleteParam;
import com.fixguild.core.param.TechnicianWorkOrderPageParam;
import com.fixguild.core.param.TechnicianWorkOrderRejectParam;
import com.fixguild.core.service.technician.TechnicianWorkOrderService;
import com.fixguild.core.support.WorkOrderCommandExecutor;
import com.fixguild.core.support.WorkOrderCommandExecutor.CommandExecutionResult;
import com.fixguild.core.support.WorkOrderQuerySupport;
import com.fixguild.core.support.WorkOrderRequestIdResolver;
import com.fixguild.core.support.WorkOrderTransitionSupport;
import com.fixguild.core.vo.TechnicianTodayVO;
import com.fixguild.core.vo.WorkOrderDetailVO;
import com.fixguild.core.vo.WorkOrderVO;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 技师端工单服务实现。
 *
 * <p>严格禁止 {@code @IgnoreTenant}；所有查询强制拼接 {@code technician_id = 当前技师}，
 * 所有状态流转命令均校验本人归属、使用带 {@code technician_id} 的乐观锁更新并通过
 * {@link WorkOrderCommandExecutor} 保障请求幂等。</p>
 *
 * @author litanyu
 * @since 2026-12-11
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TechnicianWorkOrderServiceImpl implements TechnicianWorkOrderService {

    /** 技师在办工单状态集合。 */
    private static final List<String> ACTIVE_STATUSES = List.of(
            WorkOrderStatus.ASSIGNED.name(),
            WorkOrderStatus.ACCEPTED.name(),
            WorkOrderStatus.IN_PROGRESS.name());

    /** 计入今日完工统计的状态集合。 */
    private static final List<String> COMPLETED_STATUSES = List.of(
            WorkOrderStatus.COMPLETED.name(),
            WorkOrderStatus.CONFIRMED.name());

    /** 工单表 Mapper。 */
    private final WorkOrderMapper workOrderMapper;

    /** 派工记录表 Mapper。 */
    private final WorkOrderDispatchMapper workOrderDispatchMapper;

    /** 技师表 Mapper。 */
    private final TechnicianMapper technicianMapper;

    /** 工单两阶段幂等执行器。 */
    private final WorkOrderCommandExecutor workOrderCommandExecutor;

    /** 工单查询视图组装支撑。 */
    private final WorkOrderQuerySupport workOrderQuerySupport;

    /** 工单状态流转与写命令公共支撑。 */
    private final WorkOrderTransitionSupport workOrderTransitionSupport;

    /** {@inheritDoc} */
    @Override
    public PageResult<WorkOrderVO> page(TechnicianWorkOrderPageParam param) {
        String tenantId = TenantContext.requireTenantId();
        Long technicianId = requireCurrentTechnicianId(LoginContext.requireLoginUser());

        String status = null;
        if (StrUtil.isNotBlank(param.getStatus())) {
            WorkOrderStatus parsed = WorkOrderStatus.fromName(param.getStatus());
            if (parsed == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "工单状态不合法");
            }
            status = parsed.name();
        }
        if (param.getPriority() != null && WorkOrderPriority.fromCode(param.getPriority()) == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "工单优先级不合法");
        }
        if (param.getCreateTimeStart() != null && param.getCreateTimeEnd() != null
                && param.getCreateTimeEnd().isBefore(param.getCreateTimeStart())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "创建结束时间不能早于开始时间");
        }

        String keyword = StrUtil.trim(param.getKeyword());
        QueryWrapper query = QueryWrapper.create()
                .eq(WorkOrderEntity::getTenantId, tenantId)
                // 技师端强制本人数据范围隔离
                .eq(WorkOrderEntity::getTechnicianId, technicianId)
                .eq(WorkOrderEntity::getStatus, status, status != null)
                .eq(WorkOrderEntity::getPriority, param.getPriority(), param.getPriority() != null)
                .ge(WorkOrderEntity::getCreateTime, param.getCreateTimeStart(), param.getCreateTimeStart() != null)
                .le(WorkOrderEntity::getCreateTime, param.getCreateTimeEnd(), param.getCreateTimeEnd() != null);
        if (StrUtil.isNotBlank(keyword)) {
            query.and((QueryWrapper w) -> {
                w.like(WorkOrderEntity::getOrderNo, keyword)
                        .or(WorkOrderEntity::getTitle).like(keyword)
                        .or(WorkOrderEntity::getCustomerName).like(keyword);
            });
        }
        query.orderBy(WorkOrderEntity::getCreateTime, false)
                .orderBy(WorkOrderEntity::getId, false);

        Page<WorkOrderEntity> page = workOrderMapper.paginate(param.getPageNum(), param.getPageSize(), query);
        List<WorkOrderVO> vos = workOrderQuerySupport.toVOList(tenantId, page.getRecords());
        return PageResult.of(vos, page.getTotalRow(), page.getPageNumber(), page.getPageSize());
    }

    /** {@inheritDoc} */
    @Override
    public WorkOrderDetailVO detail(String orderUid) {
        String tenantId = TenantContext.requireTenantId();
        Long technicianId = requireCurrentTechnicianId(LoginContext.requireLoginUser());

        // 同租户非本人工单与跨租户工单在查询入口统一返回 404，不暴露存在性
        WorkOrderEntity order = workOrderMapper.selectOneByQuery(QueryWrapper.create()
                .eq(WorkOrderEntity::getTenantId, tenantId)
                .eq(WorkOrderEntity::getUid, StrUtil.trim(orderUid))
                .eq(WorkOrderEntity::getTechnicianId, technicianId));
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "工单不存在");
        }
        return workOrderQuerySupport.toDetailVO(order);
    }

    /** {@inheritDoc} */
    @Override
    public TechnicianTodayVO today() {
        String tenantId = TenantContext.requireTenantId();
        Long technicianId = requireCurrentTechnicianId(LoginContext.requireLoginUser());

        List<WorkOrderEntity> activeEntities = workOrderMapper.selectListByQuery(QueryWrapper.create()
                .eq(WorkOrderEntity::getTenantId, tenantId)
                .eq(WorkOrderEntity::getTechnicianId, technicianId)
                .in(WorkOrderEntity::getStatus, ACTIVE_STATUSES)
                .orderBy(WorkOrderEntity::getPriority, false)
                .orderBy(WorkOrderEntity::getExpectTime, true)
                .orderBy(WorkOrderEntity::getId, false));

        int pendingAccept = 0;
        int accepted = 0;
        int inProgress = 0;
        for (WorkOrderEntity entity : activeEntities) {
            if (WorkOrderStatus.ASSIGNED.name().equals(entity.getStatus())) {
                pendingAccept++;
            } else if (WorkOrderStatus.ACCEPTED.name().equals(entity.getStatus())) {
                accepted++;
            } else if (WorkOrderStatus.IN_PROGRESS.name().equals(entity.getStatus())) {
                inProgress++;
            }
        }

        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LocalDateTime tomorrowStart = todayStart.plusDays(1);
        long todayCompleted = workOrderMapper.selectCountByQuery(QueryWrapper.create()
                .eq(WorkOrderEntity::getTenantId, tenantId)
                .eq(WorkOrderEntity::getTechnicianId, technicianId)
                .in(WorkOrderEntity::getStatus, COMPLETED_STATUSES)
                .ge(WorkOrderEntity::getFinishTime, todayStart)
                .lt(WorkOrderEntity::getFinishTime, tomorrowStart));

        TechnicianTodayVO vo = new TechnicianTodayVO();
        vo.setPendingAcceptCount(pendingAccept);
        vo.setAcceptedCount(accepted);
        vo.setInProgressCount(inProgress);
        vo.setTodayCompletedCount((int) todayCompleted);
        vo.setActiveOrders(workOrderQuerySupport.toVOList(tenantId, activeEntities));
        return vo;
    }

    /** {@inheritDoc} */
    @Override
    public void accept(TechnicianWorkOrderActionParam param, String headerRequestId) {
        String tenantId = TenantContext.requireTenantId();
        LoginUser loginUser = LoginContext.requireLoginUser();
        Long technicianId = requireCurrentTechnicianId(loginUser);
        String requestId = WorkOrderRequestIdResolver.resolve(headerRequestId, param.getRequestId());

        workOrderCommandExecutor.execute(
                tenantId,
                requestId,
                WorkOrderAction.ACCEPT,
                Void.class,
                () -> acceptInsideTransaction(tenantId, loginUser, technicianId, param));
    }

    /** {@inheritDoc} */
    @Override
    public void reject(TechnicianWorkOrderRejectParam param, String headerRequestId) {
        String tenantId = TenantContext.requireTenantId();
        LoginUser loginUser = LoginContext.requireLoginUser();
        Long technicianId = requireCurrentTechnicianId(loginUser);
        String requestId = WorkOrderRequestIdResolver.resolve(headerRequestId, param.getRequestId());

        workOrderCommandExecutor.execute(
                tenantId,
                requestId,
                WorkOrderAction.REJECT,
                Void.class,
                () -> rejectInsideTransaction(tenantId, loginUser, technicianId, param));
    }

    /** {@inheritDoc} */
    @Override
    public void start(TechnicianWorkOrderActionParam param, String headerRequestId) {
        String tenantId = TenantContext.requireTenantId();
        LoginUser loginUser = LoginContext.requireLoginUser();
        Long technicianId = requireCurrentTechnicianId(loginUser);
        String requestId = WorkOrderRequestIdResolver.resolve(headerRequestId, param.getRequestId());

        workOrderCommandExecutor.execute(
                tenantId,
                requestId,
                WorkOrderAction.START,
                Void.class,
                () -> startInsideTransaction(tenantId, loginUser, technicianId, param));
    }

    /** {@inheritDoc} */
    @Override
    public void complete(TechnicianWorkOrderCompleteParam param, String headerRequestId) {
        String tenantId = TenantContext.requireTenantId();
        LoginUser loginUser = LoginContext.requireLoginUser();
        Long technicianId = requireCurrentTechnicianId(loginUser);
        String requestId = WorkOrderRequestIdResolver.resolve(headerRequestId, param.getRequestId());

        workOrderTransitionSupport.requireAtLeastOneImageAttachment(param.getAttachments());

        workOrderCommandExecutor.execute(
                tenantId,
                requestId,
                WorkOrderAction.COMPLETE,
                Void.class,
                () -> completeInsideTransaction(tenantId, loginUser, technicianId, param));
    }

    /** 主事务内执行技师接单：ASSIGNED -> ACCEPTED。 */
    private CommandExecutionResult<Void> acceptInsideTransaction(String tenantId,
                                                                 LoginUser loginUser,
                                                                 Long technicianId,
                                                                 TechnicianWorkOrderActionParam param) {
        WorkOrderEntity order = requireOwnedOrder(tenantId, param.getOrderUid(), technicianId);
        WorkOrderStatus fromStatus = workOrderTransitionSupport.requireCurrentStatus(order);
        WorkOrderStatus targetStatus = fromStatus.transition(WorkOrderAction.ACCEPT);

        LocalDateTime now = LocalDateTime.now();
        String operatorCode = workOrderTransitionSupport.resolveOperatorCode(loginUser);

        int updated = workOrderMapper.acceptWithOptimisticLock(
                order.getId(),
                tenantId,
                technicianId,
                order.getVersion(),
                fromStatus.name(),
                targetStatus.name(),
                now,
                operatorCode,
                now);
        workOrderTransitionSupport.assertOptimisticUpdated(updated);

        workOrderDispatchMapper.markAccepted(
                tenantId,
                order.getId(),
                technicianId,
                WorkOrderDispatchStatus.PENDING.getCode(),
                WorkOrderDispatchStatus.ACCEPTED.getCode(),
                now,
                operatorCode,
                now);

        workOrderTransitionSupport.recordLogAndPublishEvent(
                tenantId,
                order,
                WorkOrderAction.ACCEPT,
                fromStatus,
                targetStatus,
                technicianId,
                loginUser,
                WorkOrderOperatorType.TECHNICIAN,
                param.getRemark(),
                now);

        log.info("技师接单成功: tenantId={}, orderNo={}, technicianId={}",
                tenantId, order.getOrderNo(), technicianId);
        return CommandExecutionResult.empty(order.getId());
    }

    /** 主事务内执行技师拒单：ASSIGNED -> PENDING，清空指派并扣减在办工单数。 */
    private CommandExecutionResult<Void> rejectInsideTransaction(String tenantId,
                                                                 LoginUser loginUser,
                                                                 Long technicianId,
                                                                 TechnicianWorkOrderRejectParam param) {
        WorkOrderEntity order = requireOwnedOrder(tenantId, param.getOrderUid(), technicianId);
        WorkOrderStatus fromStatus = workOrderTransitionSupport.requireCurrentStatus(order);
        WorkOrderStatus targetStatus = fromStatus.transition(WorkOrderAction.REJECT);

        LocalDateTime now = LocalDateTime.now();
        String operatorCode = workOrderTransitionSupport.resolveOperatorCode(loginUser);
        String reason = StrUtil.trim(param.getReason());

        int updated = workOrderMapper.rejectWithOptimisticLock(
                order.getId(),
                tenantId,
                technicianId,
                order.getVersion(),
                fromStatus.name(),
                targetStatus.name(),
                operatorCode,
                now);
        workOrderTransitionSupport.assertOptimisticUpdated(updated);

        workOrderDispatchMapper.markRejected(
                tenantId,
                order.getId(),
                technicianId,
                WorkOrderDispatchStatus.PENDING.getCode(),
                WorkOrderDispatchStatus.REJECTED.getCode(),
                reason,
                operatorCode,
                now);
        technicianMapper.decrementOrderCount(technicianId, tenantId, operatorCode, now);

        workOrderTransitionSupport.recordLogAndPublishEvent(
                tenantId,
                order,
                WorkOrderAction.REJECT,
                fromStatus,
                targetStatus,
                technicianId,
                loginUser,
                WorkOrderOperatorType.TECHNICIAN,
                reason,
                now);

        log.info("技师拒单成功: tenantId={}, orderNo={}, technicianId={}",
                tenantId, order.getOrderNo(), technicianId);
        return CommandExecutionResult.empty(order.getId());
    }

    /** 主事务内执行开始处理：ACCEPTED -> IN_PROGRESS。 */
    private CommandExecutionResult<Void> startInsideTransaction(String tenantId,
                                                                LoginUser loginUser,
                                                                Long technicianId,
                                                                TechnicianWorkOrderActionParam param) {
        WorkOrderEntity order = requireOwnedOrder(tenantId, param.getOrderUid(), technicianId);
        WorkOrderStatus fromStatus = workOrderTransitionSupport.requireCurrentStatus(order);
        WorkOrderStatus targetStatus = fromStatus.transition(WorkOrderAction.START);

        LocalDateTime now = LocalDateTime.now();
        String operatorCode = workOrderTransitionSupport.resolveOperatorCode(loginUser);

        int updated = workOrderMapper.startWithOptimisticLock(
                order.getId(),
                tenantId,
                technicianId,
                order.getVersion(),
                fromStatus.name(),
                targetStatus.name(),
                now,
                operatorCode,
                now);
        workOrderTransitionSupport.assertOptimisticUpdated(updated);

        workOrderTransitionSupport.recordLogAndPublishEvent(
                tenantId,
                order,
                WorkOrderAction.START,
                fromStatus,
                targetStatus,
                technicianId,
                loginUser,
                WorkOrderOperatorType.TECHNICIAN,
                param.getRemark(),
                now);

        log.info("技师开始处理工单成功: tenantId={}, orderNo={}, technicianId={}",
                tenantId, order.getOrderNo(), technicianId);
        return CommandExecutionResult.empty(order.getId());
    }

    /** 主事务内执行完工：IN_PROGRESS -> COMPLETED，落盘完工照片并扣减在办工单数。 */
    private CommandExecutionResult<Void> completeInsideTransaction(String tenantId,
                                                                   LoginUser loginUser,
                                                                   Long technicianId,
                                                                   TechnicianWorkOrderCompleteParam param) {
        WorkOrderEntity order = requireOwnedOrder(tenantId, param.getOrderUid(), technicianId);
        WorkOrderStatus fromStatus = workOrderTransitionSupport.requireCurrentStatus(order);
        WorkOrderStatus targetStatus = fromStatus.transition(WorkOrderAction.COMPLETE);

        LocalDateTime now = LocalDateTime.now();
        String operatorCode = workOrderTransitionSupport.resolveOperatorCode(loginUser);
        String finishRemark = StrUtil.trim(param.getFinishRemark());

        int updated = workOrderMapper.completeWithOptimisticLock(
                order.getId(),
                tenantId,
                technicianId,
                order.getVersion(),
                fromStatus.name(),
                targetStatus.name(),
                now,
                finishRemark,
                operatorCode,
                now);
        workOrderTransitionSupport.assertOptimisticUpdated(updated);

        workOrderTransitionSupport.insertAttachments(
                tenantId,
                order.getId(),
                loginUser.userId(),
                WorkOrderOperatorType.TECHNICIAN,
                param.getAttachments(),
                now);
        technicianMapper.decrementOrderCount(technicianId, tenantId, operatorCode, now);

        workOrderTransitionSupport.recordLogAndPublishEvent(
                tenantId,
                order,
                WorkOrderAction.COMPLETE,
                fromStatus,
                targetStatus,
                technicianId,
                loginUser,
                WorkOrderOperatorType.TECHNICIAN,
                finishRemark,
                now);

        log.info("技师提交完工成功: tenantId={}, orderNo={}, technicianId={}",
                tenantId, order.getOrderNo(), technicianId);
        return CommandExecutionResult.empty(order.getId());
    }

    /**
     * 校验当前登录用户为已绑定档案的技师端账号，并返回其内部技师主键 ID。
     *
     * @param loginUser 当前登录用户
     * @return 技师主键 ID
     */
    private Long requireCurrentTechnicianId(LoginUser loginUser) {
        if (!ClientCode.TECHNICIAN.getCode().equals(loginUser.clientCode())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅技师端账号可执行该操作");
        }
        Long technicianId = loginUser.technicianId();
        if (technicianId == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "当前账号未绑定技师档案");
        }
        return technicianId;
    }

    /**
     * 加载当前租户工单并强制校验是否归属当前技师；跨租户/不存在返回 404，同租户非本人返回 403。
     *
     * @param tenantId     租户编码
     * @param orderUid     工单业务 ID
     * @param technicianId 当前技师主键
     * @return 归属本人的工单实体
     */
    private WorkOrderEntity requireOwnedOrder(String tenantId, String orderUid, Long technicianId) {
        WorkOrderEntity order = workOrderTransitionSupport.requireOrderByUid(tenantId, orderUid);
        if (!technicianId.equals(order.getTechnicianId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作他人或未指派的工单");
        }
        return order;
    }
}
