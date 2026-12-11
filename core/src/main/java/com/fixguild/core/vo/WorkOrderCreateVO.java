package com.fixguild.core.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 创建工单响应视图。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "创建工单响应")
public class WorkOrderCreateVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 工单业务 ID。 */
    @Schema(description = "工单业务 ID")
    private String orderUid;

    /** 工单号，格式 WO + yyyyMMdd + 6 位序号。 */
    @Schema(description = "工单号", example = "WO20261210000001")
    private String orderNo;
}
