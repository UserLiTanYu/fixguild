package com.fixguild.core.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单请求幂等记录 work_order_command。
 *
 * <p>只有 tenant_id 和创建/更新时间，没有审计人、备注和逻辑删除，
 * 使用轻量实体；tenant_id 必须显式标记租户列。</p>
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Data
@Table(value = "work_order_command")
public class WorkOrderCommandEntity {

    /** 主键，数据库自增。 */
    @Id(keyType = KeyType.Auto)
    private Long id;

    /** 租户编码。 */
    @Column(tenantId = true)
    private String tenantId;

    /** 请求幂等 ID。 */
    private String requestId;

    /** 工单 ID，创建命令成功前可为空。 */
    private Long orderId;

    /** 命令类型：CREATE/ASSIGN/ACCEPT/REJECT/START/COMPLETE/CONFIRM/CANCEL/REOPEN。 */
    private String commandType;

    /** 状态：0 处理中，1 成功，2 失败。 */
    private Integer status;

    /** 成功结果快照，JSON 字符串。 */
    private String resultJson;

    /** 失败原因。 */
    private String errorMsg;

    /** 创建时间。 */
    @Column(value = "create_time", onInsertValue = "now()")
    private LocalDateTime createTime;

    /** 更新时间。 */
    @Column(value = "update_time", onInsertValue = "now()", onUpdateValue = "now()")
    private LocalDateTime updateTime;
}
