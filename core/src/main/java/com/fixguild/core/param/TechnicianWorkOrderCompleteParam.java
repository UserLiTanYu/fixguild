package com.fixguild.core.param;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 技师端完工提交参数。
 *
 * <p>完工必须填写完工说明并至少提交 1 张图片类型照片元数据。</p>
 *
 * @author litanyu
 * @since 2026-12-11
 */
@Data
@Schema(description = "技师端完工参数")
public class TechnicianWorkOrderCompleteParam {

    /** 工单业务 ID。 */
    @NotBlank(message = "工单业务 ID 不能为空")
    @Size(max = 32, message = "工单业务 ID 长度不能超过 32")
    @Schema(description = "工单业务 ID", example = "7f3c1a9b8d2e4f6a9c0b1d2e3f4a5b6c")
    private String orderUid;

    /** 完工说明。 */
    @NotBlank(message = "完工说明不能为空")
    @Size(max = 1000, message = "完工说明长度不能超过 1000")
    @Schema(description = "完工说明", example = "更换启动电容并清洗滤网，制冷恢复正常")
    private String finishRemark;

    /** 完工附件元数据列表，至少包含 1 张图片类型附件。 */
    @Valid
    @NotEmpty(message = "完工时至少上传 1 张照片")
    @Size(max = 20, message = "单次最多上传 20 个附件")
    @Schema(description = "完工照片/附件元数据列表（至少包含 1 张图片）")
    private List<WorkOrderAttachmentParam> attachments;

    /** 请求幂等 ID（可选，优先读取请求头 X-Request-Id）。 */
    @Size(max = 64, message = "请求幂等 ID 长度不能超过 64")
    @Schema(description = "请求幂等 ID（可选，优先读取请求头 X-Request-Id）")
    private String requestId;
}
