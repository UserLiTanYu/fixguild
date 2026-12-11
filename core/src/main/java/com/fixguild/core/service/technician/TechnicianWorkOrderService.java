package com.fixguild.core.service.technician;

import com.fixguild.common.domain.PageResult;
import com.fixguild.core.param.TechnicianWorkOrderActionParam;
import com.fixguild.core.param.TechnicianWorkOrderCompleteParam;
import com.fixguild.core.param.TechnicianWorkOrderPageParam;
import com.fixguild.core.param.TechnicianWorkOrderRejectParam;
import com.fixguild.core.vo.TechnicianTodayVO;
import com.fixguild.core.vo.WorkOrderDetailVO;
import com.fixguild.core.vo.WorkOrderVO;

/**
 * 技师端工单服务。
 *
 * <p>所有查询与写命令强制绑定当前登录技师身份，严格执行租户隔离与本人数据范围控制。</p>
 *
 * @author litanyu
 * @since 2026-12-11
 */
public interface TechnicianWorkOrderService {

    /**
     * 技师端我的工单分页查询。
     *
     * @param param 分页与筛选参数
     * @return 工单分页结果
     */
    PageResult<WorkOrderVO> page(TechnicianWorkOrderPageParam param);

    /**
     * 技师端工单详情查询（仅可查看指派给本人的工单）。
     *
     * @param orderUid 工单业务 ID
     * @return 工单完整详情
     */
    WorkOrderDetailVO detail(String orderUid);

    /**
     * 技师端今日概览（各在办状态计数、今日完工数及在办工单列表）。
     *
     * @return 今日概览
     */
    TechnicianTodayVO today();

    /**
     * 技师接单（ASSIGNED -> ACCEPTED，带乐观锁与请求幂等）。
     *
     * @param param           接单参数
     * @param headerRequestId 请求头 X-Request-Id
     */
    void accept(TechnicianWorkOrderActionParam param, String headerRequestId);

    /**
     * 技师拒单（ASSIGNED -> PENDING，带乐观锁与请求幂等）。
     *
     * @param param           拒单参数
     * @param headerRequestId 请求头 X-Request-Id
     */
    void reject(TechnicianWorkOrderRejectParam param, String headerRequestId);

    /**
     * 技师开始处理（ACCEPTED -> IN_PROGRESS，带乐观锁与请求幂等）。
     *
     * @param param           开始处理参数
     * @param headerRequestId 请求头 X-Request-Id
     */
    void start(TechnicianWorkOrderActionParam param, String headerRequestId);

    /**
     * 技师提交完工（IN_PROGRESS -> COMPLETED，带乐观锁与请求幂等）。
     *
     * @param param           完工参数
     * @param headerRequestId 请求头 X-Request-Id
     */
    void complete(TechnicianWorkOrderCompleteParam param, String headerRequestId);
}
