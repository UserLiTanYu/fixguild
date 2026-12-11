package com.fixguild.core.event;

import com.fixguild.core.dto.WorkOrderEventDTO;

/**
 * 工单领域事件发布契约。
 *
 * <p>M3 阶段由日志占位实现承接，M4 接入 RocketMQ 时直接提供 MQ 生产者实现，
 * 主链路业务服务无需修改。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
public interface WorkOrderEventPublisher {

    /**
     * 发布工单领域事件。
     *
     * <p>该方法总是在数据库事务提交之后被调用。</p>
     *
     * @param event 领域事件
     */
    void publish(WorkOrderEventDTO event);
}
