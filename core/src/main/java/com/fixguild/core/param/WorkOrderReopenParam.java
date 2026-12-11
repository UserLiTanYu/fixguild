package com.fixguild.core.param;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 租户端工单返工参数。
 *
 * @author litanyu
 * @since 2026-12-11
 */
@Data
@Schema(description = "工单返工参数")
public class WorkOrderReopenParam {

    /** 工单业务 ID。 */
    @NotBlank(message = "工单业务 ID 不能为空")
    @Size(max = 32, message = "工单业务 ID 长度不能超过 32")
    @Schema(description = "工单业务 ID", example = "7f3c1a9b8d2e4f6a9c0b1d2e3f4a5b6c")
    private String orderUid;

    /** 返工原因。 */
    @NotBlank(message = "返工原因不能为空")
    @Size(max = 500, message = "返工原因长度不能超过 500")
    @Schema(description = "返工原因", example = "验收发现出风口仍有异响，需返工复检")
    private String reason;

    /** 请求幂等 ID（可选，优先读取请求头 X-Request-Id）。 */
    @Size(max = 64, message = "请求幂等 ID 长度不能超过 64")
    @Schema(description = "请求幂等 ID（可选，优先读取请求头 X-Request-Id）")
    private String requestId;
}
