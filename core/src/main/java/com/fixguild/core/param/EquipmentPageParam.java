package com.fixguild.core.param;

import com.fixguild.common.domain.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 设备分页查询参数。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "设备分页查询参数")
public class EquipmentPageParam extends PageParam {

    /** 所属客户业务 ID。 */
    @Size(max = 32, message = "客户业务 ID 长度不能超过 32")
    @Schema(description = "所属客户业务 ID", example = "00000000000000000000000000000501")
    private String customerUid;

    /** 关键字，匹配设备编码、设备名称、型号或品牌。 */
    @Size(max = 128, message = "关键字长度不能超过 128")
    @Schema(description = "关键字（设备编码/名称/型号/品牌）", example = "空调")
    private String keyword;

    /** 状态：1 正常，2 维修中，3 报废。 */
    @Schema(description = "状态：1 正常，2 维修中，3 报废", example = "1")
    private Integer status;
}
