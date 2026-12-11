package com.fixguild.core.param;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fixguild.common.domain.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 平台端全局工单分页查询参数。
 *
 * @author litanyu
 * @since 2026-12-11
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "平台端全局工单分页查询参数")
public class PlatformWorkOrderPageParam extends PageParam {

    /** 目标租户编码，可为空（为空时分页监管全部租户）。 */
    @Size(max = 32, message = "租户编码长度不能超过 32")
    @Schema(description = "租户编码（可选，传入时按指定租户精确过滤）", example = "T0001")
    private String tenantCode;

    /** 工单状态，对应 WorkOrderStatus 枚举名。 */
    @Size(max = 32, message = "工单状态长度不能超过 32")
    @Schema(description = "工单状态：PENDING/ASSIGNED/ACCEPTED/IN_PROGRESS/COMPLETED/CONFIRMED/CANCELED",
            example = "PENDING")
    private String status;

    /** 优先级：1 低，2 普通，3 高，4 紧急。 */
    @Schema(description = "优先级：1 低，2 普通，3 高，4 紧急", example = "3")
    private Integer priority;

    /** 关键字，匹配工单号、标题或客户名称。 */
    @Size(max = 128, message = "关键字长度不能超过 128")
    @Schema(description = "关键字（工单号/标题/客户名称）", example = "空调")
    private String keyword;

    /** 创建时间起。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "创建时间起（yyyy-MM-dd HH:mm:ss）", example = "2026-12-01 00:00:00")
    private LocalDateTime createTimeStart;

    /** 创建时间止。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "创建时间止（yyyy-MM-dd HH:mm:ss）", example = "2026-12-31 23:59:59")
    private LocalDateTime createTimeEnd;
}
