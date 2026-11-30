package com.fixguild.core.enums;

import com.fixguild.common.enums.ErrorCode;
import com.fixguild.common.exception.BusinessException;
import lombok.Getter;

import java.util.Set;

/**
 * 工单状态动作。
 *
 * <p>每个动作显式声明允许的来源状态和目标状态，状态机以本表为唯一事实来源。
 * {@link #CREATE} 没有来源状态，只允许在工单尚未创建时执行；其余动作都必须
 * 在指定的来源状态下执行。</p>
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Getter
public enum WorkOrderAction {

    /** 创建工单 */
    CREATE("创建", Set.of(), WorkOrderStatus.PENDING),
    /** 派单 */
    ASSIGN("派单", Set.of(WorkOrderStatus.PENDING), WorkOrderStatus.ASSIGNED),
    /** 接单 */
    ACCEPT("接单", Set.of(WorkOrderStatus.ASSIGNED), WorkOrderStatus.ACCEPTED),
    /** 拒单，回到待派单 */
    REJECT("拒单", Set.of(WorkOrderStatus.ASSIGNED), WorkOrderStatus.PENDING),
    /** 开始处理 */
    START("开始", Set.of(WorkOrderStatus.ACCEPTED), WorkOrderStatus.IN_PROGRESS),
    /** 完工 */
    COMPLETE("完工", Set.of(WorkOrderStatus.IN_PROGRESS), WorkOrderStatus.COMPLETED),
    /** 确认完工 */
    CONFIRM("确认", Set.of(WorkOrderStatus.COMPLETED), WorkOrderStatus.CONFIRMED),
    /** 取消工单 */
    CANCEL("取消", Set.of(
            WorkOrderStatus.PENDING,
            WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.ACCEPTED,
            WorkOrderStatus.IN_PROGRESS), WorkOrderStatus.CANCELED),
    /** 返工，从已完工回到处理中 */
    REOPEN("返工", Set.of(WorkOrderStatus.COMPLETED), WorkOrderStatus.IN_PROGRESS);

    /** 动作中文描述 */
    private final String desc;

    /** 允许执行本动作的来源状态，CREATE 为空集合 */
    private final Set<WorkOrderStatus> fromStatuses;

    /** 动作执行后的目标状态 */
    private final WorkOrderStatus targetStatus;

    WorkOrderAction(String desc, Set<WorkOrderStatus> fromStatuses, WorkOrderStatus targetStatus) {
        this.desc = desc;
        this.fromStatuses = fromStatuses;
        this.targetStatus = targetStatus;
    }

    /**
     * 判断本动作是否可以在指定来源状态下执行。
     *
     * @param fromStatus 来源状态，创建场景传 null
     * @return 允许执行返回 true
     */
    public boolean canApplyTo(WorkOrderStatus fromStatus) {
        if (this == CREATE) {
            return fromStatus == null;
        }
        return fromStatus != null && fromStatuses.contains(fromStatus);
    }

    /**
     * 校验来源状态并返回目标状态。
     *
     * @param fromStatus 来源状态，创建场景传 null
     * @return 目标状态
     * @throws BusinessException 当前状态不允许执行本动作时抛出
     */
    public WorkOrderStatus resolveTarget(WorkOrderStatus fromStatus) {
        if (!canApplyTo(fromStatus)) {
            String current = fromStatus == null ? "未创建" : fromStatus.getDesc();
            throw new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "工单当前状态为「" + current + "」，不允许执行「" + desc + "」");
        }
        return targetStatus;
    }
}
