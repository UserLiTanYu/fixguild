package com.fixguild.core.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单附件元数据 work_order_attachment。
 *
 * <p>附件表只有创建时间和逻辑删除，没有 create_by/update_by/update_time/remark，
 * 因此使用轻量实体；M3 只存元数据，真实文件上传在 M5 实现。</p>
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Data
@Table(value = "work_order_attachment")
public class WorkOrderAttachmentEntity {

    /** 主键，数据库自增。 */
    @Id(keyType = KeyType.Auto)
    private Long id;

    /** 业务 ID。 */
    private String uid;

    /** 租户编码。 */
    @Column(tenantId = true)
    private String tenantId;

    /** 工单 ID。 */
    private Long orderId;

    /** 文件名。 */
    private String fileName;

    /** 对象存储 key。 */
    private String fileKey;

    /** 文件类型：1 图片，2 视频，3 PDF，9 其他。 */
    private Integer fileType;

    /** 文件大小（字节）。 */
    private Long fileSize;

    /** 上传人 ID。 */
    private Long uploaderId;

    /** 上传人类型：1 平台，2 租户，3 技师，5 客户。 */
    private Integer uploaderType;

    /** 创建时间。 */
    @Column(value = "create_time", onInsertValue = "now()")
    private LocalDateTime createTime;

    /** 逻辑删除标记。 */
    @Column(value = "is_delete", isLogicDelete = true)
    private Integer isDelete;
}
