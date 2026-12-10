package com.fixguild.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 工单领域事件类型。
 *
 * <p>与 M4 RocketMQ Tag 一一对应，M3 先在事务提交后通过事件发布契约输出日志，
 * M4 直接切换为 MQ 生产者实现。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Getter
@AllArgsConstructor
public enum WorkOrderEventType {

    /** 工单已创建。 */
    WORK_ORDER_CREATED("工单已创建"),
    /** 工单已派单。 */
    WORK_ORDER_ASSIGNED("工单已派单"),
    /** 技师已接单。 */
    WORK_ORDER_ACCEPTED("技师已接单"),
    /** 技师已拒单。 */
    WORK_ORDER_REJECTED("技师已拒单"),
    /** 开始处理。 */
    WORK_ORDER_STARTED("开始处理"),
    /** 工单已完工。 */
    WORK_ORDER_COMPLETED("工单已完工"),
    /** 工单已确认。 */
    WORK_ORDER_CONFIRMED("工单已确认"),
    /** 工单已取消。 */
    WORK_ORDER_CANCELED("工单已取消"),
    /** 工单已返工。 */
    WORK_ORDER_REOPENED("工单已返工"),
    /** 工单超时提醒（M4 定时任务触发）。 */
    WORK_ORDER_TIMEOUT("工单超时提醒");

    /** 事件中文描述。 */
    private final String desc;

    /**
     * 将工单状态动作映射为对应领域事件类型。
     *
     * @param action 工单动作
     * @return 对应事件类型
     */
    public static WorkOrderEventType fromAction(WorkOrderAction action) {
        return switch (action) {
            case CREATE -> WORK_ORDER_CREATED;
            case ASSIGN -> WORK_ORDER_ASSIGNED;
            case ACCEPT -> WORK_ORDER_ACCEPTED;
            case REJECT -> WORK_ORDER_REJECTED;
            case START -> WORK_ORDER_STARTED;
            case COMPLETE -> WORK_ORDER_COMPLETED;
            case CONFIRM -> WORK_ORDER_CONFIRMED;
            case CANCEL -> WORK_ORDER_CANCELED;
            case REOPEN -> WORK_ORDER_REOPENED;
        };
    }
}
