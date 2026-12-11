package com.fixguild.core.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单时间线日志视图对象。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Data
@Schema(description = "工单日志记录")
public class WorkOrderLogVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 操作动作。 */
    @Schema(description = "操作动作")
    private String action;

    /** 原状态。 */
    @Schema(description = "原状态")
    private String fromStatus;

    /** 新状态。 */
    @Schema(description = "新状态")
    private String toStatus;

    /** 操作人名称。 */
    @Schema(description = "操作人名称")
    private String operatorName;

    /** 操作人类型：1 平台，2 租户，3 技师，4 系统，5 客户。 */
    @Schema(description = "操作人类型：1 平台，2 租户，3 技师，4 系统，5 客户")
    private Integer operatorType;

    /** 备注或操作原因。 */
    @Schema(description = "备注")
    private String remark;

    /** 链路追踪 ID。 */
    @Schema(description = "链路 ID")
    private String traceId;

    /** 操作时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "操作时间")
    private LocalDateTime createTime;
}
