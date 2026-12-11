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
import com.fixguild.common.tenant.TenantContext;
import com.fixguild.core.entity.CustomerEntity;
import com.fixguild.core.entity.EquipmentEntity;
import com.fixguild.core.entity.TechnicianEntity;
import com.fixguild.core.entity.WorkOrderDispatchEntity;
import com.fixguild.core.entity.WorkOrderEntity;
import com.fixguild.core.enums.EquipmentStatus;
import com.fixguild.core.enums.TechnicianStatus;
import com.fixguild.core.enums.WorkOrderAction;
import com.fixguild.core.enums.WorkOrderDispatchStatus;
import com.fixguild.core.enums.WorkOrderDispatchType;
import com.fixguild.core.enums.WorkOrderOperatorType;
import com.fixguild.core.enums.WorkOrderPriority;
import com.fixguild.core.enums.WorkOrderSource;
import com.fixguild.core.enums.WorkOrderStatus;
import com.fixguild.core.mapper.CustomerMapper;
import com.fixguild.core.mapper.EquipmentMapper;
import com.fixguild.core.mapper.TechnicianMapper;
import com.fixguild.core.mapper.WorkOrderDispatchMapper;
import com.fixguild.core.mapper.WorkOrderMapper;
import com.fixguild.core.param.WorkOrderAssignParam;
import com.fixguild.core.param.WorkOrderCancelParam;
import com.fixguild.core.param.WorkOrderConfirmParam;
import com.fixguild.core.param.WorkOrderCreateParam;
import com.fixguild.core.param.WorkOrderPageParam;
import com.fixguild.core.param.WorkOrderReopenParam;
import com.fixguild.core.param.WorkOrderUpdateParam;
import com.fixguild.core.service.tenant.TenantWorkOrderService;
import com.fixguild.core.support.WorkOrderCommandExecutor;
import com.fixguild.core.support.WorkOrderCommandExecutor.CommandExecutionResult;
import com.fixguild.core.support.WorkOrderNoGenerator;
import com.fixguild.core.support.WorkOrderQuerySupport;
import com.fixguild.core.support.WorkOrderRequestIdResolver;
import com.fixguild.core.support.WorkOrderTransitionSupport;
import com.fixguild.core.vo.WorkOrderCreateVO;
import com.fixguild.core.vo.WorkOrderDetailVO;
import com.fixguild.core.vo.WorkOrderVO;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 租户端工单管理服务实现。
 *
 * <p>写命令统一通过 {@link WorkOrderCommandExecutor} 保证请求幂等与原子事务边界，
 * 事务内完成工单状态乐观锁更新、派工记录与技师工作量联动、附件元数据、时间线日志及幂等成功快照，
 * 事务提交后发布领域事件。</p>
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

    /** 派工记录表 Mapper。 */
    private final WorkOrderDispatchMapper workOrderDispatchMapper;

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

    /** 工单查询视图组装支撑。 */
    private final WorkOrderQuerySupport workOrderQuerySupport;

    /** 工单状态流转与写命令公共支撑。 */
    private final WorkOrderTransitionSupport workOrderTransitionSupport;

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
        WorkOrderEntity order = workOrderTransitionSupport.requireOrderByUid(tenantId, orderUid);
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
        workOrderTransitionSupport.validateAttachments(param.getAttachments());

        // 在进入主事务前独立校验档案并生成工单号，避免主事务嵌套 REQUIRES_NEW 引发高并发连接池饥饿
        return workOrderCommandExecutor.execute(
                tenantId,
                requestId,
                WorkOrderAction.CREATE,
                WorkOrderCreateVO.class,
                () -> prepareCreate(tenantId, param),
                prepared -> createInsideTransaction(tenantId, loginUser, param, priority, prepared));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(WorkOrderUpdateParam param) {
        String tenantId = TenantContext.requireTenantId();
        WorkOrderEntity existing = workOrderTransitionSupport.requireOrderByUid(tenantId, param.getOrderUid());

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

    /** {@inheritDoc} */
    @Override
    public void assign(WorkOrderAssignParam param, String headerRequestId) {
        String tenantId = TenantContext.requireTenantId();
        LoginUser loginUser = LoginContext.requireLoginUser();
        String requestId = WorkOrderRequestIdResolver.resolve(headerRequestId, param.getRequestId());

        workOrderCommandExecutor.execute(
                tenantId,
                requestId,
                WorkOrderAction.ASSIGN,
                Void.class,
                () -> assignInsideTransaction(tenantId, loginUser, param));
    }

    /** {@inheritDoc} */
    @Override
    public void cancel(WorkOrderCancelParam param, String headerRequestId) {
        String tenantId = TenantContext.requireTenantId();
        LoginUser loginUser = LoginContext.requireLoginUser();
        String requestId = WorkOrderRequestIdResolver.resolve(headerRequestId, param.getRequestId());

        workOrderCommandExecutor.execute(
                tenantId,
                requestId,
                WorkOrderAction.CANCEL,
                Void.class,
                () -> cancelInsideTransaction(tenantId, loginUser, param));
    }

    /** {@inheritDoc} */
    @Override
    public void confirm(WorkOrderConfirmParam param, String headerRequestId) {
        String tenantId = TenantContext.requireTenantId();
        LoginUser loginUser = LoginContext.requireLoginUser();
        String requestId = WorkOrderRequestIdResolver.resolve(headerRequestId, param.getRequestId());

        workOrderCommandExecutor.execute(
                tenantId,
                requestId,
                WorkOrderAction.CONFIRM,
                Void.class,
                () -> confirmInsideTransaction(tenantId, loginUser, param));
    }

    /** {@inheritDoc} */
    @Override
    public void reopen(WorkOrderReopenParam param, String headerRequestId) {
        String tenantId = TenantContext.requireTenantId();
        LoginUser loginUser = LoginContext.requireLoginUser();
        String requestId = WorkOrderRequestIdResolver.resolve(headerRequestId, param.getRequestId());

        workOrderCommandExecutor.execute(
                tenantId,
                requestId,
                WorkOrderAction.REOPEN,
                Void.class,
                () -> reopenInsideTransaction(tenantId, loginUser, param));
    }

    /**
     * 主事务前准备：校验客户/设备归属并独立生成当日唯一工单号。
     *
     * @param tenantId 租户编码
     * @param param    创建参数
     * @return 创建准备上下文
     */
    private PreparedCreate prepareCreate(String tenantId, WorkOrderCreateParam param) {
        CustomerEntity customer = requireActiveCustomer(param.getCustomerUid(), tenantId);
        EquipmentEntity equipment = null;
        if (StrUtil.isNotBlank(param.getEquipmentUid())) {
            equipment = requireValidEquipment(param.getEquipmentUid(), customer.getId(), tenantId);
        }
        String orderNo = workOrderNoGenerator.nextOrderNo(tenantId);
        return new PreparedCreate(customer, equipment, orderNo);
    }

    /**
     * 在主事务内执行工单落库、附件元数据保存、创建日志记录与事件注册。
     *
     * @param tenantId  当前租户编码
     * @param loginUser 当前登录用户
     * @param param     创建参数
     * @param priority  已校验的优先级
     * @param prepared  事务前准备的客户/设备与工单号
     * @return 命令执行结果
     */
    private CommandExecutionResult<WorkOrderCreateVO> createInsideTransaction(String tenantId,
                                                                              LoginUser loginUser,
                                                                              WorkOrderCreateParam param,
                                                                              Integer priority,
                                                                              PreparedCreate prepared) {
        CustomerEntity customer = prepared.customer();
        EquipmentEntity equipment = prepared.equipment();
        LocalDateTime now = LocalDateTime.now();

        WorkOrderEntity order = new WorkOrderEntity();
        order.setUid(IdUtil.fastSimpleUUID());
        order.setTenantId(tenantId);
        order.setOrderNo(prepared.orderNo());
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

        workOrderTransitionSupport.insertAttachments(
                tenantId, order.getId(), loginUser.userId(),
                WorkOrderOperatorType.TENANT, param.getAttachments(), now);

        workOrderTransitionSupport.recordLogAndPublishEvent(
                tenantId,
                order,
                WorkOrderAction.CREATE,
                null,
                WorkOrderStatus.PENDING,
                null,
                loginUser,
                WorkOrderOperatorType.TENANT,
                param.getRemark(),
                now);

        log.info("创建工单成功: tenantId={}, orderNo={}, orderUid={}, customerUid={}",
                tenantId, order.getOrderNo(), order.getUid(), customer.getUid());
        return new CommandExecutionResult<>(order.getId(), new WorkOrderCreateVO(order.getUid(), order.getOrderNo()));
    }

    /**
     * 主事务内执行派单：校验状态、校验技师可用且未满载、乐观锁更新工单、写入派工记录与日志。
     */
    private CommandExecutionResult<Void> assignInsideTransaction(String tenantId,
                                                                 LoginUser loginUser,
                                                                 WorkOrderAssignParam param) {
        WorkOrderEntity order = workOrderTransitionSupport.requireOrderByUid(tenantId, param.getOrderUid());
        WorkOrderStatus fromStatus = workOrderTransitionSupport.requireCurrentStatus(order);
        WorkOrderStatus targetStatus = fromStatus.transition(WorkOrderAction.ASSIGN);

        TechnicianEntity technician = technicianMapper.selectOneByQuery(QueryWrapper.create()
                .eq(TechnicianEntity::getTenantId, tenantId)
                .eq(TechnicianEntity::getUid, StrUtil.trim(param.getTechnicianUid())));
        if (technician == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "目标技师不存在");
        }
        if (!TechnicianStatus.AVAILABLE.getCode().equals(technician.getStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "目标技师当前状态不可接单");
        }
        int currentCount = technician.getCurrentOrderCount() == null ? 0 : technician.getCurrentOrderCount();
        int maxCount = technician.getMaxOrderCount() == null ? 0 : technician.getMaxOrderCount();
        if (currentCount >= maxCount) {
            throw new BusinessException(ErrorCode.CONFLICT, "目标技师当前在办工单已达上限");
        }

        LocalDateTime now = LocalDateTime.now();
        String operatorCode = workOrderTransitionSupport.resolveOperatorCode(loginUser);

        int techUpdated = technicianMapper.incrementOrderCountIfAvailable(
                technician.getId(),
                tenantId,
                TechnicianStatus.AVAILABLE.getCode(),
                operatorCode,
                now);
        if (techUpdated == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "目标技师状态已变更或已达接单上限，请刷新后重试");
        }

        int orderUpdated = workOrderMapper.assignWithOptimisticLock(
                order.getId(),
                tenantId,
                order.getVersion(),
                fromStatus.name(),
                targetStatus.name(),
                technician.getId(),
                technician.getName(),
                loginUser.userId(),
                now,
                operatorCode,
                now);
        workOrderTransitionSupport.assertOptimisticUpdated(orderUpdated);

        WorkOrderDispatchEntity dispatch = new WorkOrderDispatchEntity();
        dispatch.setUid(IdUtil.fastSimpleUUID());
        dispatch.setTenantId(tenantId);
        dispatch.setOrderId(order.getId());
        dispatch.setTechnicianId(technician.getId());
        dispatch.setTechnicianName(technician.getName());
        dispatch.setDispatcherId(loginUser.userId());
        dispatch.setDispatchType(WorkOrderDispatchType.MANUAL.getCode());
        dispatch.setStatus(WorkOrderDispatchStatus.PENDING.getCode());
        dispatch.setAssignTime(now);
        dispatch.setRemark(StrUtil.trim(param.getRemark()));
        workOrderDispatchMapper.insert(dispatch);

        workOrderTransitionSupport.recordLogAndPublishEvent(
                tenantId,
                order,
                WorkOrderAction.ASSIGN,
                fromStatus,
                targetStatus,
                technician.getId(),
                loginUser,
                WorkOrderOperatorType.TENANT,
                StrUtil.blankToDefault(StrUtil.trim(param.getRemark()), "派单给技师 " + technician.getName()),
                now);

        log.info("工单派单成功: tenantId={}, orderNo={}, technicianUid={}",
                tenantId, order.getOrderNo(), technician.getUid());
        return CommandExecutionResult.empty(order.getId());
    }

    /**
     * 主事务内执行取消工单：校验状态、乐观锁更新、取消活跃派工、释放技师工作量并记录日志。
     */
    private CommandExecutionResult<Void> cancelInsideTransaction(String tenantId,
                                                                 LoginUser loginUser,
                                                                 WorkOrderCancelParam param) {
        WorkOrderEntity order = workOrderTransitionSupport.requireOrderByUid(tenantId, param.getOrderUid());
        WorkOrderStatus fromStatus = workOrderTransitionSupport.requireCurrentStatus(order);
        WorkOrderStatus targetStatus = fromStatus.transition(WorkOrderAction.CANCEL);

        LocalDateTime now = LocalDateTime.now();
        String operatorCode = workOrderTransitionSupport.resolveOperatorCode(loginUser);
        String cancelReason = StrUtil.trim(param.getCancelReason());

        int updated = workOrderMapper.cancelWithOptimisticLock(
                order.getId(),
                tenantId,
                order.getVersion(),
                fromStatus.name(),
                targetStatus.name(),
                now,
                cancelReason,
                operatorCode,
                now);
        workOrderTransitionSupport.assertOptimisticUpdated(updated);

        if (workOrderTransitionSupport.isTechnicianActiveStatus(fromStatus)) {
            workOrderDispatchMapper.cancelActiveDispatches(
                    tenantId,
                    order.getId(),
                    WorkOrderDispatchStatus.CANCELED.getCode(),
                    WorkOrderDispatchStatus.PENDING.getCode(),
                    WorkOrderDispatchStatus.ACCEPTED.getCode(),
                    operatorCode,
                    now);
            if (order.getTechnicianId() != null) {
                technicianMapper.decrementOrderCount(order.getTechnicianId(), tenantId, operatorCode, now);
            }
        }

        workOrderTransitionSupport.recordLogAndPublishEvent(
                tenantId,
                order,
                WorkOrderAction.CANCEL,
                fromStatus,
                targetStatus,
                order.getTechnicianId(),
                loginUser,
                WorkOrderOperatorType.TENANT,
                cancelReason,
                now);

        log.info("取消工单成功: tenantId={}, orderNo={}, fromStatus={}",
                tenantId, order.getOrderNo(), fromStatus.name());
        return CommandExecutionResult.empty(order.getId());
    }

    /**
     * 主事务内执行确认完工：COMPLETED -> CONFIRMED。
     */
    private CommandExecutionResult<Void> confirmInsideTransaction(String tenantId,
                                                                  LoginUser loginUser,
                                                                  WorkOrderConfirmParam param) {
        WorkOrderEntity order = workOrderTransitionSupport.requireOrderByUid(tenantId, param.getOrderUid());
        WorkOrderStatus fromStatus = workOrderTransitionSupport.requireCurrentStatus(order);
        WorkOrderStatus targetStatus = fromStatus.transition(WorkOrderAction.CONFIRM);

        LocalDateTime now = LocalDateTime.now();
        String operatorCode = workOrderTransitionSupport.resolveOperatorCode(loginUser);

        int updated = workOrderMapper.confirmWithOptimisticLock(
                order.getId(),
                tenantId,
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
                WorkOrderAction.CONFIRM,
                fromStatus,
                targetStatus,
                order.getTechnicianId(),
                loginUser,
                WorkOrderOperatorType.TENANT,
                param.getRemark(),
                now);

        log.info("确认工单完工成功: tenantId={}, orderNo={}", tenantId, order.getOrderNo());
        return CommandExecutionResult.empty(order.getId());
    }

    /**
     * 主事务内执行返工：COMPLETED -> IN_PROGRESS，清空 finish_time 并恢复技师在办计数。
     */
    private CommandExecutionResult<Void> reopenInsideTransaction(String tenantId,
                                                                 LoginUser loginUser,
                                                                 WorkOrderReopenParam param) {
        WorkOrderEntity order = workOrderTransitionSupport.requireOrderByUid(tenantId, param.getOrderUid());
        WorkOrderStatus fromStatus = workOrderTransitionSupport.requireCurrentStatus(order);
        WorkOrderStatus targetStatus = fromStatus.transition(WorkOrderAction.REOPEN);

        LocalDateTime now = LocalDateTime.now();
        String operatorCode = workOrderTransitionSupport.resolveOperatorCode(loginUser);
        String reason = StrUtil.trim(param.getReason());

        int updated = workOrderMapper.reopenWithOptimisticLock(
                order.getId(),
                tenantId,
                order.getVersion(),
                fromStatus.name(),
                targetStatus.name(),
                operatorCode,
                now);
        workOrderTransitionSupport.assertOptimisticUpdated(updated);

        if (order.getTechnicianId() != null) {
            technicianMapper.incrementOrderCountUnchecked(order.getTechnicianId(), tenantId, operatorCode, now);
        }

        workOrderTransitionSupport.recordLogAndPublishEvent(
                tenantId,
                order,
                WorkOrderAction.REOPEN,
                fromStatus,
                targetStatus,
                order.getTechnicianId(),
                loginUser,
                WorkOrderOperatorType.TENANT,
                reason,
                now);

        log.info("工单返工成功: tenantId={}, orderNo={}", tenantId, order.getOrderNo());
        return CommandExecutionResult.empty(order.getId());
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

    /** 创建工单主事务前准备结果。 */
    private record PreparedCreate(CustomerEntity customer, EquipmentEntity equipment, String orderNo) {
    }
}
