package com.fixguild.core.param;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 技师端通用工单命令参数（接单、开始处理）。
 *
 * @author litanyu
 * @since 2026-12-11
 */
@Data
@Schema(description = "技师端工单动作参数")
public class TechnicianWorkOrderActionParam {

    /** 工单业务 ID。 */
    @NotBlank(message = "工单业务 ID 不能为空")
    @Size(max = 32, message = "工单业务 ID 长度不能超过 32")
    @Schema(description = "工单业务 ID", example = "7f3c1a9b8d2e4f6a9c0b1d2e3f4a5b6c")
    private String orderUid;

    /** 操作备注，可为空。 */
    @Size(max = 500, message = "备注长度不能超过 500")
    @Schema(description = "操作备注", example = "已联系客户，正在出发")
    private String remark;

    /** 请求幂等 ID（可选，优先读取请求头 X-Request-Id）。 */
    @Size(max = 64, message = "请求幂等 ID 长度不能超过 64")
    @Schema(description = "请求幂等 ID（可选，优先读取请求头 X-Request-Id）")
    private String requestId;
}
