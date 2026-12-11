package com.fixguild.core.param;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 工单附件元数据入参。
 *
 * <p>M3 阶段只接收并保存附件元数据，真实文件直传与校验在 M5 补齐。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Data
@Schema(description = "工单附件元数据参数")
public class WorkOrderAttachmentParam {

    /** 文件名。 */
    @NotBlank(message = "附件文件名不能为空")
    @Size(max = 255, message = "附件文件名长度不能超过 255")
    @Schema(description = "文件名", example = "before.jpg")
    private String fileName;

    /** 对象存储 key。 */
    @NotBlank(message = "附件存储键不能为空")
    @Size(max = 500, message = "附件存储键长度不能超过 500")
    @Schema(description = "对象存储 key", example = "workorder/2026/12/10/demo-1.jpg")
    private String fileKey;

    /** 文件类型：1 图片，2 视频，3 PDF，9 其他，默认 1。 */
    @Schema(description = "文件类型：1 图片，2 视频，3 PDF，9 其他，默认 1", example = "1")
    private Integer fileType;

    /** 文件大小（字节），可为空。 */
    @Min(value = 0, message = "附件大小不能小于 0")
    @Schema(description = "文件大小（字节）", example = "102400")
    private Long fileSize;
}
