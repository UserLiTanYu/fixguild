package com.fixguild.core.param;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 业务 ID 通用请求参数。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@Schema(description = "业务 ID 参数")
public class CoreUidParam {

    /** 资源业务 ID。 */
    @NotBlank(message = "业务 ID 不能为空")
    @Size(max = 32, message = "业务 ID 长度不能超过 32")
    @Schema(description = "资源业务 ID", example = "00000000000000000000000000000501")
    private String uid;
}
