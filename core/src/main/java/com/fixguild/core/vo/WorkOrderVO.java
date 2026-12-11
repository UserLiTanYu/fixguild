package com.fixguild.core.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单列表视图对象。
 *
 * <p>对外仅暴露 {@code orderUid}、{@code orderNo} 及关联对象的业务 ID，不暴露任何自增主键。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Data
@Schema(description = "工单信息")
public class WorkOrderVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 工单业务 ID。 */
    @Schema(description = "工单业务 ID")
    private String orderUid;

    /** 工单号。 */
    @Schema(description = "工单号")
    private String orderNo;

    /** 客户业务 ID。 */
    @Schema(description = "客户业务 ID")
    private String customerUid;

    /** 客户名称。 */
    @Schema(description = "客户名称")
    private String customerName;

    /** 设备业务 ID，可为空。 */
    @Schema(description = "设备业务 ID")
    private String equipmentUid;

    /** 设备名称，可为空。 */
    @Schema(description = "设备名称")
    private String equipmentName;

    /** 当前指派技师业务 ID，可为空。 */
    @Schema(description = "技师业务 ID")
    private String technicianUid;

    /** 当前指派技师姓名，可为空。 */
    @Schema(description = "技师姓名")
    private String technicianName;

    /** 工单标题。 */
    @Schema(description = "工单标题")
    private String title;

    /** 问题描述。 */
    @Schema(description = "问题描述")
    private String description;

    /** 优先级：1 低，2 普通，3 高，4 紧急。 */
    @Schema(description = "优先级：1 低，2 普通，3 高，4 紧急")
    private Integer priority;

    /** 来源：1 租户创建，2 客户报修，3 导入。 */
    @Schema(description = "来源：1 租户创建，2 客户报修，3 导入")
    private Integer source;

    /** 工单状态。 */
    @Schema(description = "工单状态")
    private String status;

    /** 期望上门时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "期望上门时间")
    private LocalDateTime expectTime;

    /** 派单时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "派单时间")
    private LocalDateTime assignTime;

    /** 接单时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "接单时间")
    private LocalDateTime acceptTime;

    /** 开始处理时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "开始处理时间")
    private LocalDateTime startTime;

    /** 完工时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "完工时间")
    private LocalDateTime finishTime;

    /** 确认时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "确认时间")
    private LocalDateTime confirmTime;

    /** 取消时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "取消时间")
    private LocalDateTime cancelTime;

    /** 取消原因。 */
    @Schema(description = "取消原因")
    private String cancelReason;

    /** 完工说明。 */
    @Schema(description = "完工说明")
    private String finishRemark;

    /** 是否已超时提醒：0 否，1 是。 */
    @Schema(description = "是否已超时提醒：0 否，1 是")
    private Integer timeoutFlag;

    /** 评分。 */
    @Schema(description = "评分")
    private Integer evaluationScore;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    private Integer version;

    /** 备注。 */
    @Schema(description = "备注")
    private String remark;

    /** 创建时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /** 更新时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
