package com.fixguild.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 工单来源。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Getter
@AllArgsConstructor
public enum WorkOrderSource {

    /** 租户端后台创建。 */
    TENANT(1, "租户创建"),
    /** 客户报修（二期）。 */
    CUSTOMER(2, "客户报修"),
    /** 批量导入。 */
    IMPORT(3, "导入");

    /** 来源编码。 */
    private final Integer code;

    /** 中文描述。 */
    private final String desc;

    /**
     * 按编码解析工单来源。
     *
     * @param code 来源编码
     * @return 对应枚举，不合法时返回 null
     */
    public static WorkOrderSource fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (WorkOrderSource source : values()) {
            if (source.code.equals(code)) {
                return source;
            }
        }
        return null;
    }
}
