package com.fixguild.core.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 技师端今日概览视图对象。
 *
 * @author litanyu
 * @since 2026-12-11
 */
@Data
@Schema(description = "技师端今日工单概览")
public class TechnicianTodayVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 待接单数量（ASSIGNED）。 */
    @Schema(description = "待接单数量")
    private Integer pendingAcceptCount;

    /** 已接单待开始数量（ACCEPTED）。 */
    @Schema(description = "已接单数量")
    private Integer acceptedCount;

    /** 处理中数量（IN_PROGRESS）。 */
    @Schema(description = "处理中数量")
    private Integer inProgressCount;

    /** 今日完工数量（今日 finish_time 且处于 COMPLETED/CONFIRMED）。 */
    @Schema(description = "今日完工数量")
    private Integer todayCompletedCount;

    /** 当前在办工单列表（ASSIGNED/ACCEPTED/IN_PROGRESS）。 */
    @Schema(description = "当前在办工单列表")
    private List<WorkOrderVO> activeOrders;
}
