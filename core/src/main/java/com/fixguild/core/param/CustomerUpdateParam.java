package com.fixguild.core.param;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 编辑客户参数。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@Schema(description = "编辑客户参数")
public class CustomerUpdateParam {

    /** 客户业务 ID。 */
    @NotBlank(message = "客户业务 ID 不能为空")
    @Size(max = 32, message = "客户业务 ID 长度不能超过 32")
    @Schema(description = "客户业务 ID", example = "00000000000000000000000000000501")
    private String uid;

    /** 客户名称。 */
    @Size(max = 128, message = "客户名称长度不能超过 128")
    @Schema(description = "客户名称")
    private String name;

    /** 联系人姓名。 */
    @Size(max = 64, message = "联系人长度不能超过 64")
    @Schema(description = "联系人")
    private String contactName;

    /** 地址。 */
    @Size(max = 255, message = "地址长度不能超过 255")
    @Schema(description = "地址")
    private String address;

    /** 经度。 */
    @DecimalMin(value = "-180.0", message = "经度范围为 -180 到 180")
    @DecimalMax(value = "180.0", message = "经度范围为 -180 到 180")
    @Schema(description = "经度")
    private BigDecimal longitude;

    /** 纬度。 */
    @DecimalMin(value = "-90.0", message = "纬度范围为 -90 到 90")
    @DecimalMax(value = "90.0", message = "纬度范围为 -90 到 90")
    @Schema(description = "纬度")
    private BigDecimal latitude;

    /** 客户等级。 */
    @Min(value = 1, message = "客户等级最小为 1")
    @Max(value = 9, message = "客户等级最大为 9")
    @Schema(description = "客户等级")
    private Integer customerLevel;

    /** 状态：1 正常，0 停用。 */
    @Min(value = 0, message = "状态取值不合法")
    @Max(value = 1, message = "状态取值不合法")
    @Schema(description = "状态：1 正常，0 停用")
    private Integer status;

    /** 备注。 */
    @Size(max = 500, message = "备注长度不能超过 500")
    @Schema(description = "备注")
    private String remark;
}
