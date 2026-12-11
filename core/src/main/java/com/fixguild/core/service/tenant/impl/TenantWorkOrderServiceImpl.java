package com.fixguild.core.service.tenant.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.fixguild.common.auth.LoginContext;
import com.fixguild.common.auth.LoginUser;
import com.fixguild.common.domain.PageResult;
import com.fixguild.common.enums.EnableStatus;
import com.fixguild.common.enums.ErrorCode;
import com.fixguild.common.enums.YesNo;
import com.fixguild.common.exception.BusinessException;
import com.fixguild.common.filter.TraceIdFilter;
import com.fixguild.common.tenant.TenantContext;
import com.fixguild.core.dto.WorkOrderEventDTO;
import com.fixguild.core.entity.CustomerEntity;
import com.fixguild.core.entity.EquipmentEntity;
import com.fixguild.core.entity.TechnicianEntity;
import com.fixguild.core.entity.WorkOrderAttachmentEntity;
import com.fixguild.core.entity.WorkOrderEntity;
import com.fixguild.core.entity.WorkOrderLogEntity;
import com.fixguild.core.enums.EquipmentStatus;
import com.fixguild.core.enums.WorkOrderAction;
import com.fixguild.core.enums.WorkOrderAttachmentType;
import com.fixguild.core.enums.WorkOrderEventType;
import com.fixguild.core.enums.WorkOrderOperatorType;
import com.fixguild.core.enums.WorkOrderPriority;
import com.fixguild.core.enums.WorkOrderSource;
import com.fixguild.core.enums.WorkOrderStatus;
import com.fixguild.core.event.WorkOrderEventDispatcher;
import com.fixguild.core.mapper.CustomerMapper;
import com.fixguild.core.mapper.EquipmentMapper;
import com.fixguild.core.mapper.TechnicianMapper;
import com.fixguild.core.mapper.WorkOrderAttachmentMapper;
import com.fixguild.core.mapper.WorkOrderLogMapper;
import com.fixguild.core.mapper.WorkOrderMapper;
import com.fixguild.core.param.WorkOrderAttachmentParam;
import com.fixguild.core.param.WorkOrderCreateParam;
import com.fixguild.core.param.WorkOrderPageParam;
import com.fixguild.core.param.WorkOrderUpdateParam;
import com.fixguild.core.service.tenant.TenantWorkOrderService;
import com.fixguild.core.support.WorkOrderCommandExecutor;
import com.fixguild.core.support.WorkOrderCommandExecutor.CommandExecutionResult;
import com.fixguild.core.support.WorkOrderNoGenerator;
import com.fixguild.core.support.WorkOrderQuerySupport;
import com.fixguild.core.support.WorkOrderRequestIdResolver;
import com.fixguild.core.vo.WorkOrderCreateVO;
import com.fixguild.core.vo.WorkOrderDetailVO;
import com.fixguild.core.vo.WorkOrderVO;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 租户端工单管理服务实现。
 *
 * <p>写命令通过 {@link WorkOrderCommandExecutor} 保证请求幂等与原子事务边界，
 * 事务内写入工单、附件元数据、时间线日志与幂等成功快照，事务提交后发布领域事件。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantWorkOrderServiceImpl implements TenantWorkOrderService {

    /** 允许执行基础信息编辑的工单状态集合。 */
    private static final Set<WorkOrderStatus> EDITABLE_STATUSES = Set.of(
            WorkOrderStatus.PENDING,
            WorkOrderStatus.ASSIGNED);

    /** 工单表 Mapper。 */
    private final WorkOrderMapper workOrderMapper;

    /** 工单日志表 Mapper。 */
    private final WorkOrderLogMapper workOrderLogMapper;

    /** 工单附件表 Mapper。 */
    private final WorkOrderAttachmentMapper workOrderAttachmentMapper;

    /** 客户表 Mapper。 */
    private final CustomerMapper customerMapper;

    /** 设备表 Mapper。 */
    private final EquipmentMapper equipmentMapper;

    /** 技师表 Mapper。 */
    private final TechnicianMapper technicianMapper;

    /** 工单号并发生成器。 */
    private final WorkOrderNoGenerator workOrderNoGenerator;

    /** 工单两阶段幂等执行器。 */
    private final WorkOrderCommandExecutor workOrderCommandExecutor;

    /** 工单领域事件事务后分发器。 */
    private final WorkOrderEventDispatcher workOrderEventDispatcher;

    /** 工单查询视图组装支撑。 */
    private final WorkOrderQuerySupport workOrderQuerySupport;

    /** {@inheritDoc} */
    @Override
    public PageResult<WorkOrderVO> page(WorkOrderPageParam param) {
        String tenantId = TenantContext.requireTenantId();

        String status = null;
        if (StrUtil.isNotBlank(param.getStatus())) {
            WorkOrderStatus parsedStatus = WorkOrderStatus.fromName(param.getStatus());
            if (parsedStatus == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "工单状态不合法");
            }
            status = parsedStatus.name();
        }
        if (param.getPriority() != null && WorkOrderPriority.fromCode(param.getPriority()) == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "工单优先级不合法");
        }
        if (param.getCreateTimeStart() != null && param.getCreateTimeEnd() != null
                && param.getCreateTimeEnd().isBefore(param.getCreateTimeStart())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "创建结束时间不能早于开始时间");
        }

        Long technicianId = null;
        if (StrUtil.isNotBlank(param.getTechnicianUid())) {
            TechnicianEntity technician = technicianMapper.selectOneByQuery(QueryWrapper.create()
                    .select(TechnicianEntity::getId)
                    .eq(TechnicianEntity::getTenantId, tenantId)
                    .eq(TechnicianEntity::getUid, StrUtil.trim(param.getTechnicianUid())));
            if (technician == null) {
                // 不暴露跨租户技师存在性，直接返回空页
                return PageResult.of(List.of(), 0L, param.getPageNum(), param.getPageSize());
            }
            technicianId = technician.getId();
        }

        Long customerId = null;
        if (StrUtil.isNotBlank(param.getCustomerUid())) {
            CustomerEntity customer = customerMapper.selectOneByQuery(QueryWrapper.create()
                    .select(CustomerEntity::getId)
                    .eq(CustomerEntity::getTenantId, tenantId)
                    .eq(CustomerEntity::getUid, StrUtil.trim(param.getCustomerUid())));
            if (customer == null) {
                return PageResult.of(List.of(), 0L, param.getPageNum(), param.getPageSize());
            }
            customerId = customer.getId();
        }

        String keyword = StrUtil.trim(param.getKeyword());
        QueryWrapper query = QueryWrapper.create()
                .eq(WorkOrderEntity::getTenantId, tenantId)
                .eq(WorkOrderEntity::getStatus, status, status != null)
                .eq(WorkOrderEntity::getPriority, param.getPriority(), param.getPriority() != null)
                .eq(WorkOrderEntity::getTechnicianId, technicianId, technicianId != null)
                .eq(WorkOrderEntity::getCustomerId, customerId, customerId != null)
                .ge(WorkOrderEntity::getCreateTime, param.getCreateTimeStart(), param.getCreateTimeStart() != null)
                .le(WorkOrderEntity::getCreateTime, param.getCreateTimeEnd(), param.getCreateTimeEnd() != null);
        if (StrUtil.isNotBlank(keyword)) {
            query.and((QueryWrapper w) -> {
                w.like(WorkOrderEntity::getOrderNo, keyword)
                        .or(WorkOrderEntity::getTitle).like(keyword)
                        .or(WorkOrderEntity::getCustomerName).like(keyword);
            });
        }
        // 列表默认按创建时间倒序、主键倒序保证分页稳定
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
        WorkOrderEntity order = requireByUid(orderUid, tenantId);
        return workOrderQuerySupport.toDetailVO(order);
    }

    /** {@inheritDoc} */
    @Override
    public WorkOrderCreateVO create(WorkOrderCreateParam param, String headerRequestId) {
        String tenantId = TenantContext.requireTenantId();
        LoginUser loginUser = LoginContext.requireLoginUser();
        String requestId = WorkOrderRequestIdResolver.resolve(headerRequestId, param.getRequestId());

        Integer priority = param.getPriority() == null
                ? WorkOrderPriority.NORMAL.getCode() : param.getPriority();
        if (WorkOrderPriority.fromCode(priority) == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "工单优先级不合法");
        }
        validateAttachments(param.getAttachments());

        return workOrderCommandExecutor.execute(
                tenantId,
                requestId,
                WorkOrderAction.CREATE,
                WorkOrderCreateVO.class,
                () -> createInsideTransaction(tenantId, loginUser, param, priority));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(WorkOrderUpdateParam param) {
        String tenantId = TenantContext.requireTenantId();
        WorkOrderEntity existing = requireByUid(param.getOrderUid(), tenantId);

        WorkOrderStatus currentStatus = WorkOrderStatus.fromName(existing.getStatus());
        if (currentStatus == null || !EDITABLE_STATUSES.contains(currentStatus)) {
            throw new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "仅待派单或已派单状态的工单允许编辑");
        }
        if (param.getTitle() != null && StrUtil.isBlank(param.getTitle())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "工单标题不能为空");
        }
        if (param.getTitle() == null && param.getDescription() == null
                && param.getPriority() == null && param.getExpectTime() == null
                && param.getRemark() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有需要更新的字段");
        }
        if (param.getPriority() != null && WorkOrderPriority.fromCode(param.getPriority()) == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "工单优先级不合法");
        }

        String mergedTitle = param.getTitle() != null ? StrUtil.trim(param.getTitle()) : existing.getTitle();
        String mergedDesc = param.getDescription() != null ? param.getDescription() : existing.getDescription();
        Integer mergedPriority = param.getPriority() != null ? param.getPriority() : existing.getPriority();
        LocalDateTime mergedExpectTime = param.getExpectTime() != null
                ? param.getExpectTime() : existing.getExpectTime();
        String mergedRemark = param.getRemark() != null ? param.getRemark() : existing.getRemark();
        String operator = StrUtil.blankToDefault(LoginContext.getUserCode(), "system");

        int updated = workOrderMapper.updateEditableFieldsWithOptimisticLock(
                existing.getId(),
                tenantId,
                existing.getVersion(),
                existing.getStatus(),
                mergedTitle,
                mergedDesc,
                mergedPriority,
                mergedExpectTime,
                mergedRemark,
                operator,
                LocalDateTime.now());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "工单状态或内容已被修改，请刷新后重试");
        }

        log.info("编辑工单成功: tenantId={}, orderNo={}, orderUid={}",
                tenantId, existing.getOrderNo(), existing.getUid());
    }

    /**
     * 在幂等执行器开启的主事务内执行工单落库、附件元数据保存、创建日志记录与事件注册。
     *
     * @param tenantId  当前租户编码
     * @param loginUser 当前登录用户
     * @param param     创建参数
     * @param priority  已校验的优先级
     * @return 命令执行结果
     */
    private CommandExecutionResult<WorkOrderCreateVO> createInsideTransaction(String tenantId,
                                                                              LoginUser loginUser,
                                                                              WorkOrderCreateParam param,
                                                                              Integer priority) {
        CustomerEntity customer = requireActiveCustomer(param.getCustomerUid(), tenantId);
        EquipmentEntity equipment = null;
        if (StrUtil.isNotBlank(param.getEquipmentUid())) {
            equipment = requireValidEquipment(param.getEquipmentUid(), customer.getId(), tenantId);
        }

        String orderNo = workOrderNoGenerator.nextOrderNo(tenantId);
        LocalDateTime now = LocalDateTime.now();

        WorkOrderEntity order = new WorkOrderEntity();
        order.setUid(IdUtil.fastSimpleUUID());
        order.setTenantId(tenantId);
        order.setOrderNo(orderNo);
        order.setCustomerId(customer.getId());
        order.setCustomerName(customer.getName());
        if (equipment != null) {
            order.setEquipmentId(equipment.getId());
            order.setEquipmentName(equipment.getEquipmentName());
        }
        order.setTitle(StrUtil.trim(param.getTitle()));
        order.setDescription(param.getDescription());
        order.setPriority(priority);
        order.setSource(WorkOrderSource.TENANT.getCode());
        order.setStatus(WorkOrderStatus.PENDING.name());
        order.setExpectTime(param.getExpectTime());
        order.setTimeoutFlag(YesNo.NO.getCode());
        order.setVersion(0);
        order.setRemark(param.getRemark());
        workOrderMapper.insert(order);

        insertAttachments(tenantId, order.getId(), loginUser.userId(), param.getAttachments(), now);

        String operatorName = StrUtil.blankToDefault(loginUser.nickname(), loginUser.username());
        String traceId = MDC.get(TraceIdFilter.TRACE_ID);
        WorkOrderLogEntity logEntity = new WorkOrderLogEntity();
        logEntity.setTenantId(tenantId);
        logEntity.setOrderId(order.getId());
        logEntity.setOrderNo(order.getOrderNo());
        logEntity.setAction(WorkOrderAction.CREATE.name());
        logEntity.setFromStatus(null);
        logEntity.setToStatus(WorkOrderStatus.PENDING.name());
        logEntity.setOperatorId(loginUser.userId());
        logEntity.setOperatorName(operatorName);
        logEntity.setOperatorType(WorkOrderOperatorType.TENANT.getCode());
        logEntity.setRemark(StrUtil.blankToDefault(param.getRemark(), "创建工单"));
        logEntity.setTraceId(traceId);
        logEntity.setCreateTime(now);
        workOrderLogMapper.insert(logEntity);

        WorkOrderEventDTO event = new WorkOrderEventDTO(
                IdUtil.fastSimpleUUID(),
                WorkOrderEventType.fromAction(WorkOrderAction.CREATE),
                tenantId,
                traceId,
                order.getId(),
                order.getUid(),
                order.getOrderNo(),
                WorkOrderAction.CREATE,
                null,
                WorkOrderStatus.PENDING,
                null,
                loginUser.userId(),
                operatorName,
                logEntity.getRemark(),
                now);
        workOrderEventDispatcher.publishAfterCommit(event);

        log.info("创建工单成功: tenantId={}, orderNo={}, orderUid={}, customerUid={}",
                tenantId, order.getOrderNo(), order.getUid(), customer.getUid());
        return new CommandExecutionResult<>(order.getId(), new WorkOrderCreateVO(order.getUid(), order.getOrderNo()));
    }

    /** 按业务 ID 查询当前租户工单，不存在时抛出 404。 */
    private WorkOrderEntity requireByUid(String orderUid, String tenantId) {
        WorkOrderEntity order = workOrderMapper.selectOneByQuery(QueryWrapper.create()
                .eq(WorkOrderEntity::getTenantId, tenantId)
                .eq(WorkOrderEntity::getUid, StrUtil.trim(orderUid)));
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "工单不存在");
        }
        return order;
    }

    /** 校验客户属于当前租户且处于启用状态。 */
    private CustomerEntity requireActiveCustomer(String customerUid, String tenantId) {
        CustomerEntity customer = customerMapper.selectOneByQuery(QueryWrapper.create()
                .eq(CustomerEntity::getTenantId, tenantId)
                .eq(CustomerEntity::getUid, StrUtil.trim(customerUid)));
        if (customer == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "所属客户不存在");
        }
        if (!EnableStatus.ENABLED.getCode().equals(customer.getStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "所属客户已停用");
        }
        return customer;
    }

    /** 校验设备属于当前租户、归属目标客户且未报废。 */
    private EquipmentEntity requireValidEquipment(String equipmentUid, Long customerId, String tenantId) {
        EquipmentEntity equipment = equipmentMapper.selectOneByQuery(QueryWrapper.create()
                .eq(EquipmentEntity::getTenantId, tenantId)
                .eq(EquipmentEntity::getUid, StrUtil.trim(equipmentUid)));
        if (equipment == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "关联设备不存在");
        }
        if (!customerId.equals(equipment.getCustomerId())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "所选设备不属于该客户");
        }
        if (EquipmentStatus.SCRAPPED.getCode().equals(equipment.getStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "关联设备已报废，无法创建工单");
        }
        return equipment;
    }

    /** 校验附件元数据列表的类型合法性。 */
    private void validateAttachments(List<WorkOrderAttachmentParam> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return;
        }
        for (WorkOrderAttachmentParam item : attachments) {
            if (item.getFileType() != null && WorkOrderAttachmentType.fromCode(item.getFileType()) == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "附件文件类型不合法");
            }
        }
    }

    /** 批量写入工单附件元数据。 */
    private void insertAttachments(String tenantId,
                                   Long orderId,
                                   Long uploaderId,
                                   List<WorkOrderAttachmentParam> attachments,
                                   LocalDateTime now) {
        if (attachments == null || attachments.isEmpty()) {
            return;
        }
        for (WorkOrderAttachmentParam item : attachments) {
            WorkOrderAttachmentEntity entity = new WorkOrderAttachmentEntity();
            entity.setUid(IdUtil.fastSimpleUUID());
            entity.setTenantId(tenantId);
            entity.setOrderId(orderId);
            entity.setFileName(StrUtil.trim(item.getFileName()));
            entity.setFileKey(StrUtil.trim(item.getFileKey()));
            entity.setFileType(item.getFileType() == null
                    ? WorkOrderAttachmentType.IMAGE.getCode() : item.getFileType());
            entity.setFileSize(item.getFileSize());
            entity.setUploaderId(uploaderId);
            entity.setUploaderType(WorkOrderOperatorType.TENANT.getCode());
            entity.setCreateTime(now);
            entity.setIsDelete(0);
            workOrderAttachmentMapper.insert(entity);
        }
    }
}
