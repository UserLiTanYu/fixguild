package com.fixguild.core.param;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 技师状态变更参数。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@Schema(description = "技师状态变更参数")
public class TechnicianStatusParam {

    /** 技师业务 ID。 */
    @NotBlank(message = "技师业务 ID 不能为空")
    @Size(max = 32, message = "技师业务 ID 长度不能超过 32")
    @Schema(description = "技师业务 ID", example = "00000000000000000000000000000401")
    private String uid;

    /** 状态：1 可接单，2 忙碌，3 休息，4 停用。 */
    @NotNull(message = "状态不能为空")
    @Schema(description = "状态：1 可接单，2 忙碌，3 休息，4 停用", example = "1")
    private Integer status;
}
