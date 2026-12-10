package com.fixguild.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 工单优先级。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Getter
@AllArgsConstructor
public enum WorkOrderPriority {

    /** 低优先级。 */
    LOW(1, "低"),
    /** 普通优先级。 */
    NORMAL(2, "普通"),
    /** 高优先级。 */
    HIGH(3, "高"),
    /** 紧急优先级。 */
    URGENT(4, "紧急");

    /** 优先级编码。 */
    private final Integer code;

    /** 中文描述。 */
    private final String desc;

    /**
     * 按编码解析工单优先级。
     *
     * @param code 优先级编码
     * @return 对应枚举，不合法时返回 null
     */
    public static WorkOrderPriority fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (WorkOrderPriority priority : values()) {
            if (priority.code.equals(code)) {
                return priority;
            }
        }
        return null;
    }
}
