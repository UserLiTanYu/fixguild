package com.fixguild.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 工单请求幂等记录状态。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Getter
@AllArgsConstructor
public enum WorkOrderCommandStatus {

    /** 处理中。 */
    PROCESSING(0, "处理中"),
    /** 执行成功。 */
    SUCCESS(1, "成功"),
    /** 执行失败，允许同 requestId 重试。 */
    FAILED(2, "失败");

    /** 状态编码。 */
    private final Integer code;

    /** 中文描述。 */
    private final String desc;

    /**
     * 按编码解析幂等状态。
     *
     * @param code 状态编码
     * @return 对应枚举，不合法时返回 null
     */
    public static WorkOrderCommandStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (WorkOrderCommandStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return null;
    }
}
