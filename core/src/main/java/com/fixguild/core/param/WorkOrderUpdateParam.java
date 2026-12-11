package com.fixguild.core.param;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 租户端编辑工单参数。
 *
 * <p>仅允许在 {@code PENDING} 或 {@code ASSIGNED} 状态修改标题、描述、优先级、期望时间与备注。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Data
@Schema(description = "编辑工单参数")
public class WorkOrderUpdateParam {

    /** 工单业务 ID。 */
    @NotBlank(message = "工单业务 ID 不能为空")
    @Size(max = 32, message = "工单业务 ID 长度不能超过 32")
    @Schema(description = "工单业务 ID")
    private String orderUid;

    /** 工单标题，不为空时更新。 */
    @Size(max = 128, message = "工单标题长度不能超过 128")
    @Schema(description = "工单标题", example = "空调不制冷（加急）")
    private String title;

    /** 问题描述，不为 null 时更新。 */
    @Size(max = 4000, message = "问题描述长度不能超过 4000")
    @Schema(description = "问题描述")
    private String description;

    /** 优先级：1 低，2 普通，3 高，4 紧急，不为 null 时更新。 */
    @Schema(description = "优先级：1 低，2 普通，3 高，4 紧急", example = "4")
    private Integer priority;

    /** 期望上门时间，不为 null 时更新。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "期望上门时间（yyyy-MM-dd HH:mm:ss）", example = "2026-12-11 14:00:00")
    private LocalDateTime expectTime;

    /** 备注，不为 null 时更新。 */
    @Size(max = 500, message = "备注长度不能超过 500")
    @Schema(description = "备注")
    private String remark;
}
