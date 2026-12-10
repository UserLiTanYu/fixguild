package com.fixguild.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 派工记录状态。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Getter
@AllArgsConstructor
public enum WorkOrderDispatchStatus {

    /** 待技师接单。 */
    PENDING(1, "待接单"),
    /** 技师已接单。 */
    ACCEPTED(2, "已接单"),
    /** 技师已拒绝。 */
    REJECTED(3, "已拒绝"),
    /** 派工已取消。 */
    CANCELED(4, "已取消");

    /** 状态编码。 */
    private final Integer code;

    /** 中文描述。 */
    private final String desc;

    /**
     * 按编码解析派工状态。
     *
     * @param code 状态编码
     * @return 对应枚举，不合法时返回 null
     */
    public static WorkOrderDispatchStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (WorkOrderDispatchStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return null;
    }
}
