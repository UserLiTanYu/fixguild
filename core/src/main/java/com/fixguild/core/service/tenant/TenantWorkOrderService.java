package com.fixguild.core.service.tenant;

import com.fixguild.common.domain.PageResult;
import com.fixguild.core.param.WorkOrderAssignParam;
import com.fixguild.core.param.WorkOrderCancelParam;
import com.fixguild.core.param.WorkOrderConfirmParam;
import com.fixguild.core.param.WorkOrderCreateParam;
import com.fixguild.core.param.WorkOrderPageParam;
import com.fixguild.core.param.WorkOrderReopenParam;
import com.fixguild.core.param.WorkOrderUpdateParam;
import com.fixguild.core.vo.WorkOrderCreateVO;
import com.fixguild.core.vo.WorkOrderDetailVO;
import com.fixguild.core.vo.WorkOrderVO;

/**
 * 租户端工单管理服务。
 *
 * @author litanyu
 * @since 2026-12-10
 */
public interface TenantWorkOrderService {

    /**
     * 租户端工单分页查询。
     *
     * @param param 分页与筛选参数
     * @return 工单分页结果
     */
    PageResult<WorkOrderVO> page(WorkOrderPageParam param);

    /**
     * 租户端工单详情查询。
     *
     * @param orderUid 工单业务 ID
     * @return 工单完整详情
     */
    WorkOrderDetailVO detail(String orderUid);

    /**
     * 租户端创建工单（支持请求幂等）。
     *
     * @param param           创建参数
     * @param headerRequestId 请求头 X-Request-Id
     * @return 新建工单业务 ID 与工单号
     */
    WorkOrderCreateVO create(WorkOrderCreateParam param, String headerRequestId);

    /**
     * 租户端编辑工单（仅待派单/已派单状态允许编辑，带乐观锁）。
     *
     * @param param 编辑参数
     */
    void update(WorkOrderUpdateParam param);

    /**
     * 租户端派单（PENDING -> ASSIGNED，带乐观锁与请求幂等）。
     *
     * @param param           派单参数
     * @param headerRequestId 请求头 X-Request-Id
     */
    void assign(WorkOrderAssignParam param, String headerRequestId);

    /**
     * 租户端取消工单（非终态 -> CANCELED，带乐观锁与请求幂等）。
     *
     * @param param           取消参数
     * @param headerRequestId 请求头 X-Request-Id
     */
    void cancel(WorkOrderCancelParam param, String headerRequestId);

    /**
     * 租户端确认完工（COMPLETED -> CONFIRMED，带乐观锁与请求幂等）。
     *
     * @param param           确认参数
     * @param headerRequestId 请求头 X-Request-Id
     */
    void confirm(WorkOrderConfirmParam param, String headerRequestId);

    /**
     * 租户端发起返工（COMPLETED -> IN_PROGRESS，带乐观锁与请求幂等）。
     *
     * @param param           返工参数
     * @param headerRequestId 请求头 X-Request-Id
     */
    void reopen(WorkOrderReopenParam param, String headerRequestId);
}
