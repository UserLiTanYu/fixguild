package com.fixguild.core.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单派工记录视图对象。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Data
@Schema(description = "派工记录")
public class WorkOrderDispatchVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 派工记录业务 ID。 */
    @Schema(description = "派工记录业务 ID")
    private String uid;

    /** 技师业务 ID。 */
    @Schema(description = "技师业务 ID")
    private String technicianUid;

    /** 技师姓名。 */
    @Schema(description = "技师姓名")
    private String technicianName;

    /** 派单类型：1 手动，2 自动。 */
    @Schema(description = "派单类型：1 手动，2 自动")
    private Integer dispatchType;

    /** 状态：1 待接单，2 已接单，3 已拒绝，4 已取消。 */
    @Schema(description = "状态：1 待接单，2 已接单，3 已拒绝，4 已取消")
    private Integer status;

    /** 派单时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "派单时间")
    private LocalDateTime assignTime;

    /** 接单时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "接单时间")
    private LocalDateTime acceptTime;

    /** 拒绝原因。 */
    @Schema(description = "拒绝原因")
    private String rejectReason;

    /** 备注。 */
    @Schema(description = "备注")
    private String remark;
}
