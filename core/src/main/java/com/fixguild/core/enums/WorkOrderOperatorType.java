package com.fixguild.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 工单操作人/上传人类型。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Getter
@AllArgsConstructor
public enum WorkOrderOperatorType {

    /** 平台端管理员。 */
    PLATFORM(1, "平台"),
    /** 租户端管理员或调度员。 */
    TENANT(2, "租户"),
    /** 技师端技师。 */
    TECHNICIAN(3, "技师"),
    /** 系统自动任务。 */
    SYSTEM(4, "系统"),
    /** 客户（二期）。 */
    CUSTOMER(5, "客户");

    /** 操作人类型编码。 */
    private final Integer code;

    /** 中文描述。 */
    private final String desc;

    /**
     * 按编码解析操作人类型。
     *
     * @param code 类型编码
     * @return 对应枚举，不合法时返回 null
     */
    public static WorkOrderOperatorType fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (WorkOrderOperatorType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }
}
