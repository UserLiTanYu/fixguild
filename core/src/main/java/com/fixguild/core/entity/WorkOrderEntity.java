package com.fixguild.core.entity;

import com.fixguild.common.domain.TenantEntity;
import com.mybatisflex.annotation.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 工单 work_order。
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Table(value = "work_order")
public class WorkOrderEntity extends TenantEntity {

    /** 业务 ID。 */
    private String uid;

    /** 工单号，格式 WO + yyyyMMdd + 6 位序号。 */
    private String orderNo;

    /** 客户 ID。 */
    private Long customerId;

    /** 设备 ID，可为空。 */
    private Long equipmentId;

    /** 客户名称（冗余）。 */
    private String customerName;

    /** 设备名称（冗余）。 */
    private String equipmentName;

    /** 技师姓名（冗余）。 */
    private String technicianName;

    /** 标题。 */
    private String title;

    /** 问题描述。 */
    private String description;

    /** 优先级：1 低，2 普通，3 高，4 紧急。 */
    private Integer priority;

    /** 来源：1 租户创建，2 客户报修，3 导入。 */
    private Integer source;

    /** 状态，对应 WorkOrderStatus.name()。 */
    private String status;

    /** 当前技师 ID。 */
    private Long technicianId;

    /** 派单人 ID。 */
    private Long dispatcherId;

    /** 期望上门时间。 */
    private LocalDateTime expectTime;

    /** 派单时间。 */
    private LocalDateTime assignTime;

    /** 接单时间。 */
    private LocalDateTime acceptTime;

    /** 开始处理时间。 */
    private LocalDateTime startTime;

    /** 完工时间。 */
    private LocalDateTime finishTime;

    /** 确认时间。 */
    private LocalDateTime confirmTime;

    /** 取消时间。 */
    private LocalDateTime cancelTime;

    /** 取消原因。 */
    private String cancelReason;

    /** 完工说明。 */
    private String finishRemark;

    /** 是否已超时提醒：0 否，1 是。 */
    private Integer timeoutFlag;

    /** 超时提醒时间。 */
    private LocalDateTime timeoutNotifyTime;

    /** 评分（冗余）。 */
    private Integer evaluationScore;

    /** 乐观锁版本。 */
    private Integer version;
}
