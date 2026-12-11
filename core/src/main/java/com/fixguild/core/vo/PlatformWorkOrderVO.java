package com.fixguild.core.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 平台端全局工单列表视图对象。
 *
 * <p>在基础工单视图上扩展 {@code tenantId} 供平台端跨租户识别归属租户。</p>
 *
 * @author litanyu
 * @since 2026-12-11
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "平台端工单列表信息")
public class PlatformWorkOrderVO extends WorkOrderVO {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 所属租户编码。 */
    @Schema(description = "所属租户编码", example = "T0001")
    private String tenantId;
}
