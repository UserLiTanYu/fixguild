package com.fixguild.core.param;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 租户端创建工单参数。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Data
@Schema(description = "创建工单参数")
public class WorkOrderCreateParam {

    /** 客户业务 ID。 */
    @NotBlank(message = "客户业务 ID 不能为空")
    @Size(max = 32, message = "客户业务 ID 长度不能超过 32")
    @Schema(description = "客户业务 ID", example = "00000000000000000000000000000501")
    private String customerUid;

    /** 设备业务 ID，可为空。 */
    @Size(max = 32, message = "设备业务 ID 长度不能超过 32")
    @Schema(description = "设备业务 ID，可为空", example = "00000000000000000000000000000601")
    private String equipmentUid;

    /** 工单标题。 */
    @NotBlank(message = "工单标题不能为空")
    @Size(max = 128, message = "工单标题长度不能超过 128")
    @Schema(description = "工单标题", example = "空调不制冷")
    private String title;

    /** 问题描述。 */
    @Size(max = 4000, message = "问题描述长度不能超过 4000")
    @Schema(description = "问题描述", example = "3 楼会议室空调开机后不制冷，出风口有异响")
    private String description;

    /** 优先级：1 低，2 普通，3 高，4 紧急，默认 2。 */
    @Schema(description = "优先级：1 低，2 普通，3 高，4 紧急，默认 2", example = "3")
    private Integer priority;

    /** 期望上门时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "期望上门时间（yyyy-MM-dd HH:mm:ss）", example = "2026-12-11 10:00:00")
    private LocalDateTime expectTime;

    /** 报修附件元数据列表，可为空。 */
    @Valid
    @Size(max = 20, message = "单次最多上传 20 个附件")
    @Schema(description = "报修附件元数据列表")
    private List<WorkOrderAttachmentParam> attachments;

    /** 备注。 */
    @Size(max = 500, message = "备注长度不能超过 500")
    @Schema(description = "备注")
    private String remark;

    /** 请求幂等 ID（优先使用请求头 X-Request-Id，请求体仅作兜底）。 */
    @Size(max = 64, message = "请求幂等 ID 长度不能超过 64")
    @Schema(description = "请求幂等 ID（可选，优先读取请求头 X-Request-Id）")
    private String requestId;
}
