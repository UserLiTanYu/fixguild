package com.fixguild.core.param;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 新增设备参数。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@Schema(description = "新增设备参数")
public class EquipmentCreateParam {

    /** 所属客户业务 ID。 */
    @NotBlank(message = "所属客户不能为空")
    @Size(max = 32, message = "客户业务 ID 长度不能超过 32")
    @Schema(description = "所属客户业务 ID", example = "00000000000000000000000000000501")
    private String customerUid;

    /** 设备编码，租户内唯一。 */
    @NotBlank(message = "设备编码不能为空")
    @Size(max = 32, message = "设备编码长度不能超过 32")
    @Schema(description = "设备编码，租户内唯一", example = "EQ0010")
    private String equipmentCode;

    /** 设备名称。 */
    @NotBlank(message = "设备名称不能为空")
    @Size(max = 128, message = "设备名称长度不能超过 128")
    @Schema(description = "设备名称", example = "变频冷水机组")
    private String equipmentName;

    /** 型号。 */
    @Size(max = 64, message = "型号长度不能超过 64")
    @Schema(description = "型号", example = "CH-500")
    private String model;

    /** 品牌。 */
    @Size(max = 64, message = "品牌长度不能超过 64")
    @Schema(description = "品牌", example = "开利")
    private String brand;

    /** 安装日期。 */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "安装日期", example = "2025-01-15")
    private LocalDate installDate;

    /** 保修截止日期。 */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "保修截止日期", example = "2028-01-15")
    private LocalDate warrantyEndDate;

    /** 安装位置。 */
    @Size(max = 255, message = "安装位置长度不能超过 255")
    @Schema(description = "安装位置", example = "B1 制冷机房")
    private String location;

    /** 状态：1 正常，2 维修中，3 报废，默认 1。 */
    @Schema(description = "状态：1 正常，2 维修中，3 报废，默认 1", example = "1")
    private Integer status;

    /** 备注。 */
    @Size(max = 500, message = "备注长度不能超过 500")
    @Schema(description = "备注")
    private String remark;
}
