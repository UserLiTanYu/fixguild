package com.fixguild.core.event;

import com.fixguild.core.dto.WorkOrderEventDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * M3 工单领域事件日志占位发布器。
 *
 * <p>仅在事务提交后输出结构化日志，验证事件触发时机；M4 接入 RocketMQ 后由 MQ 发布器承接。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Slf4j
@Component
public class LoggingWorkOrderEventPublisher implements WorkOrderEventPublisher {

    /** {@inheritDoc} */
    @Override
    public void publish(WorkOrderEventDTO event) {
        log.info("工单领域事件触发: eventId={}, eventType={}, tenantId={}, orderNo={}, action={}, fromStatus={}, toStatus={}",
                event.eventId(),
                event.eventType(),
                event.tenantId(),
                event.orderNo(),
                event.action(),
                event.fromStatus(),
                event.toStatus());
    }
}
