package com.fixguild.core.param;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 技师工作量查询参数。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@Schema(description = "技师工作量查询参数")
public class TechnicianWorkloadParam {

    /** 关键字，匹配技师编码或姓名。 */
    @Size(max = 64, message = "关键字长度不能超过 64")
    @Schema(description = "关键字（技师编码/姓名）")
    private String keyword;

    /** 状态：1 可接单，2 忙碌，3 休息，4 停用。 */
    @Schema(description = "状态：1 可接单，2 忙碌，3 休息，4 停用")
    private Integer status;
}
