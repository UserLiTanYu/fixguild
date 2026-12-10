package com.fixguild.core.param;

import com.fixguild.common.domain.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 技师分页查询参数。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "技师分页查询参数")
public class TechnicianPageParam extends PageParam {

    /** 关键字，匹配技师编码、姓名或技能标签。 */
    @Size(max = 128, message = "关键字长度不能超过 128")
    @Schema(description = "关键字（技师编码/姓名/技能标签）", example = "空调")
    private String keyword;

    /** 状态：1 可接单，2 忙碌，3 休息，4 停用。 */
    @Schema(description = "状态：1 可接单，2 忙碌，3 休息，4 停用", example = "1")
    private Integer status;

    /** 等级。 */
    @Schema(description = "技师等级", example = "2")
    private Integer level;
}
