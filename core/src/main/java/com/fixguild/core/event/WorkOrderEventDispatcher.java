package com.fixguild.core.event;

import com.fixguild.core.dto.WorkOrderEventDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

/**
 * 工单领域事件事务后分发器。
 *
 * <p>在活跃事务内注册 {@link TransactionSynchronization#afterCommit()} 回调，
 * 确保数据库事务回滚时绝不发送事件；无活跃事务时立即分发。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Slf4j
@Component
public class WorkOrderEventDispatcher {

    /** 已注册的领域事件发布器列表。 */
    private final List<WorkOrderEventPublisher> publishers;

    /**
     * 构造事件分发器。
     *
     * @param publishers 领域事件发布器列表
     */
    public WorkOrderEventDispatcher(List<WorkOrderEventPublisher> publishers) {
        this.publishers = publishers;
    }

    /**
     * 在当前事务提交后发布领域事件；若无活跃事务则立即发布。
     *
     * @param event 领域事件
     */
    public void publishAfterCommit(WorkOrderEventDTO event) {
        if (event == null || publishers == null || publishers.isEmpty()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch(event);
                }
            });
            return;
        }
        dispatch(event);
    }

    /**
     * 依次通知各事件发布器，单个发布器异常不影响已提交的主事务结果。
     *
     * @param event 领域事件
     */
    private void dispatch(WorkOrderEventDTO event) {
        for (WorkOrderEventPublisher publisher : publishers) {
            try {
                publisher.publish(event);
            } catch (RuntimeException ex) {
                log.error("发布工单领域事件失败: publisher={}, eventId={}, eventType={}, orderNo={}",
                        publisher.getClass().getSimpleName(),
                        event.eventId(),
                        event.eventType(),
                        event.orderNo(),
                        ex);
            }
        }
    }
}
