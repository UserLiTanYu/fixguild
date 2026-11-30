package com.fixguild.core.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单日志 work_order_log。
 *
 * <p>日志表只有创建时间，没有 update_by/update_time/remark/is_delete，
 * 因此使用轻量实体，不继承 BaseEntity；tenant_id 必须显式标记租户列。</p>
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Data
@Table(value = "work_order_log")
public class WorkOrderLogEntity {

    /** 主键，数据库自增。 */
    @Id(keyType = KeyType.Auto)
    private Long id;

    /** 租户编码。 */
    @Column(tenantId = true)
    private String tenantId;

    /** 工单 ID。 */
    private Long orderId;

    /** 工单号（冗余）。 */
    private String orderNo;

    /** 动作：CREATE/ASSIGN/ACCEPT/REJECT/START/COMPLETE/CONFIRM/CANCEL/REOPEN。 */
    private String action;

    /** 原状态。 */
    private String fromStatus;

    /** 新状态。 */
    private String toStatus;

    /** 操作人 ID，对应 sys_user.id。 */
    private Long operatorId;

    /** 操作人名称。 */
    private String operatorName;

    /** 操作人类型：1 平台，2 租户，3 技师，4 系统，5 客户。 */
    private Integer operatorType;

    /** 操作备注。 */
    private String remark;

    /** 链路 ID。 */
    private String traceId;

    /** 创建时间。 */
    @Column(value = "create_time", onInsertValue = "now()")
    private LocalDateTime createTime;
}
