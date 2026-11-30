package com.fixguild.core.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 工单号数据库序列 work_order_seq。
 *
 * <p>M3 用数据库行锁保证同一租户同一天序号不重复，M5 迁移到 Redis。</p>
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Data
@Table(value = "work_order_seq")
public class WorkOrderSeqEntity {

    /** 主键，数据库自增。 */
    @Id(keyType = KeyType.Auto)
    private Long id;

    /** 租户编码。 */
    @Column(tenantId = true)
    private String tenantId;

    /** 序列日期。 */
    private LocalDate seqDate;

    /** 当前序号。 */
    private Integer currentValue;

    /** 更新时间。 */
    @Column(value = "update_time", onInsertValue = "now()", onUpdateValue = "now()")
    private LocalDateTime updateTime;
}
