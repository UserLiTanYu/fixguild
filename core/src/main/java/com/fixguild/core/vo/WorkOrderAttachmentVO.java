package com.fixguild.core.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单附件元数据视图对象。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Data
@Schema(description = "工单附件元数据")
public class WorkOrderAttachmentVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 附件业务 ID。 */
    @Schema(description = "附件业务 ID")
    private String uid;

    /** 文件名。 */
    @Schema(description = "文件名")
    private String fileName;

    /** 对象存储 key。 */
    @Schema(description = "对象存储 key")
    private String fileKey;

    /** 文件类型：1 图片，2 视频，3 PDF，9 其他。 */
    @Schema(description = "文件类型：1 图片，2 视频，3 PDF，9 其他")
    private Integer fileType;

    /** 文件大小（字节）。 */
    @Schema(description = "文件大小（字节）")
    private Long fileSize;

    /** 上传人类型：1 平台，2 租户，3 技师，5 客户。 */
    @Schema(description = "上传人类型：1 平台，2 租户，3 技师，5 客户")
    private Integer uploaderType;

    /** 创建时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
