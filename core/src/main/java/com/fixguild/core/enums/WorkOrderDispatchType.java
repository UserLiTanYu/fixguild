package com.fixguild.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 派单方式。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Getter
@AllArgsConstructor
public enum WorkOrderDispatchType {

    /** 调度员手动派单。 */
    MANUAL(1, "手动"),
    /** 自动派单（二期）。 */
    AUTO(2, "自动");

    /** 方式编码。 */
    private final Integer code;

    /** 中文描述。 */
    private final String desc;

    /**
     * 按编码解析派单方式。
     *
     * @param code 方式编码
     * @return 对应枚举，不合法时返回 null
     */
    public static WorkOrderDispatchType fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (WorkOrderDispatchType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }
}
