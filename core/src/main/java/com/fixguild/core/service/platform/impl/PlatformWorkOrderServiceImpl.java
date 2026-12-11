package com.fixguild.core.service.platform.impl;

import cn.hutool.core.util.StrUtil;
import com.fixguild.common.annotation.IgnoreTenant;
import com.fixguild.common.auth.LoginContext;
import com.fixguild.common.auth.LoginUser;
import com.fixguild.common.domain.PageResult;
import com.fixguild.common.enums.ClientCode;
import com.fixguild.common.enums.DataScope;
import com.fixguild.common.enums.ErrorCode;
import com.fixguild.common.exception.BusinessException;
import com.fixguild.core.entity.WorkOrderEntity;
import com.fixguild.core.enums.WorkOrderPriority;
import com.fixguild.core.enums.WorkOrderStatus;
import com.fixguild.core.mapper.WorkOrderMapper;
import com.fixguild.core.param.PlatformWorkOrderPageParam;
import com.fixguild.core.service.platform.PlatformWorkOrderService;
import com.fixguild.core.support.WorkOrderQuerySupport;
import com.fixguild.core.vo.PlatformWorkOrderDetailVO;
import com.fixguild.core.vo.PlatformWorkOrderVO;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 平台端全局工单监管查询服务实现。
 *
 * <p>跨租户查询统一使用 {@code @IgnoreTenant} 并显式校验平台身份与全租户数据范围，
 * 每次调用必须记录跨租户查询审计日志。</p>
 *
 * @author litanyu
 * @since 2026-12-11
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformWorkOrderServiceImpl implements PlatformWorkOrderService {

    /** 工单表 Mapper。 */
    private final WorkOrderMapper workOrderMapper;

    /** 工单查询视图组装支撑。 */
    private final WorkOrderQuerySupport workOrderQuerySupport;

    /** {@inheritDoc} */
    @Override
    @IgnoreTenant
    public PageResult<PlatformWorkOrderVO> page(PlatformWorkOrderPageParam param) {
        LoginUser loginUser = requirePlatformGlobalOperator();

        String tenantFilter = StrUtil.trimToNull(param.getTenantCode());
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
                .eq(WorkOrderEntity::getTenantId, tenantFilter, tenantFilter != null)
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
        List<WorkOrderEntity> records = page.getRecords();
        List<PlatformWorkOrderVO> vos = toPlatformVOList(tenantFilter, records);

        // TODO(M5): 接入 @Log AOP 后将跨租户查询审计同步写入 sys_operate_log
        log.info("[CROSS-TENANT-AUDIT] operator={}, action=PLATFORM_WORK_ORDER_PAGE, tenantFilter={}, status={}, pageNum={}, pageSize={}, total={}",
                loginUser.userCode(),
                StrUtil.blankToDefault(tenantFilter, "ALL"),
                StrUtil.blankToDefault(status, "ALL"),
                page.getPageNumber(),
                page.getPageSize(),
                page.getTotalRow());
        return PageResult.of(vos, page.getTotalRow(), page.getPageNumber(), page.getPageSize());
    }

    /** {@inheritDoc} */
    @Override
    @IgnoreTenant
    public PlatformWorkOrderDetailVO detail(String orderUid) {
        LoginUser loginUser = requirePlatformGlobalOperator();

        WorkOrderEntity order = workOrderMapper.selectOneByQuery(QueryWrapper.create()
                .eq(WorkOrderEntity::getUid, StrUtil.trim(orderUid)));
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "工单不存在");
        }

        PlatformWorkOrderDetailVO detail = workOrderQuerySupport.populateDetailVO(new PlatformWorkOrderDetailVO(), order);
        detail.setTenantId(order.getTenantId());

        // TODO(M5): 接入 @Log AOP 后将跨租户查询审计同步写入 sys_operate_log
        log.info("[CROSS-TENANT-AUDIT] operator={}, action=PLATFORM_WORK_ORDER_DETAIL, targetTenantId={}, orderUid={}, orderNo={}",
                loginUser.userCode(), order.getTenantId(), order.getUid(), order.getOrderNo());
        return detail;
    }

    /**
     * 校验当前操作人为拥有全租户数据范围的平台端账号。
     *
     * @return 当前平台登录用户
     */
    private LoginUser requirePlatformGlobalOperator() {
        LoginUser loginUser = LoginContext.requireLoginUser();
        if (!ClientCode.PLATFORM.getCode().equals(loginUser.clientCode())
                || !DataScope.ALL.getCode().equals(loginUser.dataScope())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅平台全租户管理员可执行跨租户查询");
        }
        return loginUser;
    }

    /** 批量组装平台端工单列表视图，补充 tenantId。 */
    private List<PlatformWorkOrderVO> toPlatformVOList(String tenantFilter, List<WorkOrderEntity> records) {
        if (records == null || records.isEmpty()) {
            return List.of();
        }
        Map<Long, String> customerUidMap = workOrderQuerySupport.mapCustomerUids(
                tenantFilter, workOrderQuerySupport.extractIds(records, WorkOrderEntity::getCustomerId));
        Map<Long, String> equipmentUidMap = workOrderQuerySupport.mapEquipmentUids(
                tenantFilter, workOrderQuerySupport.extractIds(records, WorkOrderEntity::getEquipmentId));
        Map<Long, String> technicianUidMap = workOrderQuerySupport.mapTechnicianUids(
                tenantFilter, workOrderQuerySupport.extractIds(records, WorkOrderEntity::getTechnicianId));

        return records.stream().map(entity -> {
            PlatformWorkOrderVO vo = workOrderQuerySupport.populateBaseVO(
                    new PlatformWorkOrderVO(), entity, customerUidMap, equipmentUidMap, technicianUidMap);
            vo.setTenantId(entity.getTenantId());
            return vo;
        }).toList();
    }
}
