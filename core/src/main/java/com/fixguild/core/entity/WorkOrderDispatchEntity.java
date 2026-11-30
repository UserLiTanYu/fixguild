package com.fixguild.core.entity;

import com.fixguild.common.domain.TenantEntity;
import com.mybatisflex.annotation.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 派工记录 work_order_dispatch。
 *
 * <p>一个工单可以多次派工，拒单后保留历史记录；remark 等审计字段继承 TenantEntity。</p>
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Table(value = "work_order_dispatch")
public class WorkOrderDispatchEntity extends TenantEntity {

    /** 业务 ID。 */
    private String uid;

    /** 工单 ID。 */
    private Long orderId;

    /** 技师 ID。 */
    private Long technicianId;

    /** 技师姓名（冗余）。 */
    private String technicianName;

    /** 派单人 ID。 */
    private Long dispatcherId;

    /** 派单类型：1 手动，2 自动。 */
    private Integer dispatchType;

    /** 状态：1 待接单，2 已接单，3 已拒绝，4 已取消。 */
    private Integer status;

    /** 派单时间。 */
    private LocalDateTime assignTime;

    /** 接单时间。 */
    private LocalDateTime acceptTime;

    /** 拒绝原因。 */
    private String rejectReason;
}
