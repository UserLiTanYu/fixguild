package com.fixguild.core.dto;

import com.fixguild.core.enums.WorkOrderAction;
import com.fixguild.core.enums.WorkOrderEventType;
import com.fixguild.core.enums.WorkOrderStatus;

import java.time.LocalDateTime;

/**
 * 工单领域事件传输对象。
 *
 * <p>字段设计直接对齐 M4 RocketMQ 消息信封与载荷约定，包含事件 ID、事件类型、
 * 租户编码、链路 ID、工单与操作人上下文。</p>
 *
 * @param eventId      事件唯一 ID
 * @param eventType    事件类型（对应 M4 MQ Tag）
 * @param tenantId     租户编码
 * @param traceId      链路追踪 ID
 * @param orderId      工单主键 ID（内部使用）
 * @param orderUid     工单业务 ID
 * @param orderNo      工单号
 * @param action       触发动作
 * @param fromStatus   变更前状态，创建事件为 null
 * @param toStatus     变更后状态
 * @param technicianId 关联技师主键 ID，可为空
 * @param operatorId   操作人主键 ID
 * @param operatorName 操作人名称
 * @param remark       事件备注或原因
 * @param occurredAt   事件发生时间
 * @author litanyu
 * @since 2026-12-10
 */
public record WorkOrderEventDTO(
        String eventId,
        WorkOrderEventType eventType,
        String tenantId,
        String traceId,
        Long orderId,
        String orderUid,
        String orderNo,
        WorkOrderAction action,
        WorkOrderStatus fromStatus,
        WorkOrderStatus toStatus,
        Long technicianId,
        Long operatorId,
        String operatorName,
        String remark,
        LocalDateTime occurredAt) {
}
