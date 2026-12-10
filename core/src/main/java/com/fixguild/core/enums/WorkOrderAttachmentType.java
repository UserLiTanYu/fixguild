package com.fixguild.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 工单附件类型。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Getter
@AllArgsConstructor
public enum WorkOrderAttachmentType {

    /** 图片。 */
    IMAGE(1, "图片"),
    /** 视频。 */
    VIDEO(2, "视频"),
    /** PDF 文档。 */
    PDF(3, "PDF"),
    /** 其他文件。 */
    OTHER(9, "其他");

    /** 文件类型编码。 */
    private final Integer code;

    /** 中文描述。 */
    private final String desc;

    /**
     * 按编码解析附件类型。
     *
     * @param code 文件类型编码
     * @return 对应枚举，不合法时返回 null
     */
    public static WorkOrderAttachmentType fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (WorkOrderAttachmentType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }
}
