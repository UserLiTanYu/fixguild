package com.fixguild.core.service.platform;

import com.fixguild.common.domain.PageResult;
import com.fixguild.core.param.PlatformWorkOrderPageParam;
import com.fixguild.core.vo.PlatformWorkOrderDetailVO;
import com.fixguild.core.vo.PlatformWorkOrderVO;

/**
 * 平台端全局工单监管查询服务。
 *
 * @author litanyu
 * @since 2026-12-11
 */
public interface PlatformWorkOrderService {

    /**
     * 平台端跨租户工单分页查询。
     *
     * @param param 分页与筛选参数
     * @return 全局工单分页结果
     */
    PageResult<PlatformWorkOrderVO> page(PlatformWorkOrderPageParam param);

    /**
     * 平台端跨租户工单详情查询。
     *
     * @param orderUid 工单业务 ID
     * @return 工单完整详情（含所属租户编码）
     */
    PlatformWorkOrderDetailVO detail(String orderUid);
}
