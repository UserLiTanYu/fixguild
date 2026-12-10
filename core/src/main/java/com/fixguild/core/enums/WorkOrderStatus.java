package com.fixguild.core.enums;

import com.fixguild.common.exception.BusinessException;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 工单状态。
 *
 * <p>状态之间的合法流转由 {@link WorkOrderAction} 统一定义，本枚举只负责状态本身、
 * 终态判断和按动作执行流转，避免维护第二份流转表。</p>
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Getter
@AllArgsConstructor
public enum WorkOrderStatus {

    /** 待派单 */
    PENDING("待派单"),
    /** 已派单，待技师接单 */
    ASSIGNED("已派单"),
    /** 技师已接单 */
    ACCEPTED("已接单"),
    /** 处理中 */
    IN_PROGRESS("处理中"),
    /** 已完工，待确认 */
    COMPLETED("已完工"),
    /** 已确认，终态 */
    CONFIRMED("已确认"),
    /** 已取消，终态 */
    CANCELED("已取消");

    /** 状态中文描述 */
    private final String desc;

    /**
     * 判断当前状态是否为终态。
     *
     * @return 已确认或已取消返回 true
     */
    public boolean isTerminal() {
        return this == CONFIRMED || this == CANCELED;
    }

    /**
     * 判断当前状态是否允许流转到目标状态。
     *
     * @param target 目标状态
     * @return 存在合法动作时返回 true
     */
    public boolean canTransitionTo(WorkOrderStatus target) {
        return Arrays.stream(WorkOrderAction.values())
                .anyMatch(action -> action.getTargetStatus() == target && action.canApplyTo(this));
    }

    /**
     * 按状态名称解析工单状态枚举。
     *
     * @param name 状态名称，如 PENDING
     * @return 对应枚举，空值或非法值返回 null
     */
    public static WorkOrderStatus fromName(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String trimmed = name.trim();
        for (WorkOrderStatus status : values()) {
            if (status.name().equals(trimmed)) {
                return status;
            }
        }
        return null;
    }

    /**
     * 按动作执行状态流转，返回目标状态。
     *
     * @param action 动作
     * @return 目标状态
     * @throws BusinessException 当前状态不允许该动作时抛出
     */
    public WorkOrderStatus transition(WorkOrderAction action) {
        return action.resolveTarget(this);
    }
}
