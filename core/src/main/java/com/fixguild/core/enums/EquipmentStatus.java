package com.fixguild.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 设备运行状态。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Getter
@AllArgsConstructor
public enum EquipmentStatus {

    /** 正常。 */
    NORMAL(1, "正常"),
    /** 维修中。 */
    REPAIRING(2, "维修中"),
    /** 报废。 */
    SCRAPPED(3, "报废");

    /** 状态编码。 */
    private final Integer code;

    /** 中文描述。 */
    private final String desc;

    /**
     * 按编码解析设备状态。
     *
     * @param code 状态编码
     * @return 对应枚举，不合法时返回 null
     */
    public static EquipmentStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (EquipmentStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return null;
    }
}
