package com.fixguild.core.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 技师工作量视图对象。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@Schema(description = "技师工作量统计")
public class TechnicianWorkloadVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 技师业务 ID。 */
    @Schema(description = "技师业务 ID")
    private String uid;

    /** 技师编码。 */
    @Schema(description = "技师编码")
    private String technicianCode;

    /** 技师姓名。 */
    @Schema(description = "技师姓名")
    private String name;

    /** 技师状态：1 可接单，2 忙碌，3 休息，4 停用。 */
    @Schema(description = "状态：1 可接单，2 忙碌，3 休息，4 停用")
    private Integer status;

    /** 当前并行工单数（派单占位计数）。 */
    @Schema(description = "当前并行工单数")
    private Integer currentOrderCount;

    /** 最大并行工单数。 */
    @Schema(description = "最大并行工单数")
    private Integer maxOrderCount;

    /** 剩余可接单容量。 */
    @Schema(description = "剩余可接单容量")
    private Integer availableSlots;

    /** 待接单工单数（ASSIGNED）。 */
    @Schema(description = "待接单工单数")
    private Integer assignedCount;

    /** 已接单工单数（ACCEPTED）。 */
    @Schema(description = "已接单工单数")
    private Integer acceptedCount;

    /** 处理中工单数（IN_PROGRESS）。 */
    @Schema(description = "处理中工单数")
    private Integer inProgressCount;
}
