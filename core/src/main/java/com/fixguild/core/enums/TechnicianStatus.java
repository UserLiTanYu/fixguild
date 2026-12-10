package com.fixguild.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 技师工作状态。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Getter
@AllArgsConstructor
public enum TechnicianStatus {

    /** 可接单。 */
    AVAILABLE(1, "可接单"),
    /** 忙碌。 */
    BUSY(2, "忙碌"),
    /** 休息。 */
    REST(3, "休息"),
    /** 停用。 */
    DISABLED(4, "停用");

    /** 状态编码。 */
    private final Integer code;

    /** 中文描述。 */
    private final String desc;

    /**
     * 按编码解析技师状态。
     *
     * @param code 状态编码
     * @return 对应枚举，不合法时返回 null
     */
    public static TechnicianStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (TechnicianStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return null;
    }
}
