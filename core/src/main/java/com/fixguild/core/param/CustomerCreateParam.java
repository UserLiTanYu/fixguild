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
 * 新增客户参数。
 *
 * <p>联系人手机号加密录入在 M5 完成后开放，M3 暂不接收明文手机号。</p>
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@Schema(description = "新增客户参数")
public class CustomerCreateParam {

    /** 客户编码，租户内唯一。 */
    @NotBlank(message = "客户编码不能为空")
    @Size(max = 32, message = "客户编码长度不能超过 32")
    @Schema(description = "客户编码，租户内唯一", example = "CUS0010")
    private String customerCode;

    /** 客户名称。 */
    @NotBlank(message = "客户名称不能为空")
    @Size(max = 128, message = "客户名称长度不能超过 128")
    @Schema(description = "客户名称", example = "星辰科技园")
    private String name;

    /** 联系人姓名。 */
    @Size(max = 64, message = "联系人长度不能超过 64")
    @Schema(description = "联系人", example = "陈经理")
    private String contactName;

    /** 客户地址。 */
    @Size(max = 255, message = "地址长度不能超过 255")
    @Schema(description = "地址", example = "上海市浦东新区科苑路 88 号")
    private String address;

    /** 经度。 */
    @DecimalMin(value = "-180.0", message = "经度范围为 -180 到 180")
    @DecimalMax(value = "180.0", message = "经度范围为 -180 到 180")
    @Schema(description = "经度", example = "121.589123")
    private BigDecimal longitude;

    /** 纬度。 */
    @DecimalMin(value = "-90.0", message = "纬度范围为 -90 到 90")
    @DecimalMax(value = "90.0", message = "纬度范围为 -90 到 90")
    @Schema(description = "纬度", example = "31.215678")
    private BigDecimal latitude;

    /** 客户等级，默认 1。 */
    @Min(value = 1, message = "客户等级最小为 1")
    @Max(value = 9, message = "客户等级最大为 9")
    @Schema(description = "客户等级，默认 1", example = "1")
    private Integer customerLevel;

    /** 状态：1 正常，0 停用，默认 1。 */
    @Min(value = 0, message = "状态取值不合法")
    @Max(value = 1, message = "状态取值不合法")
    @Schema(description = "状态：1 正常，0 停用，默认 1", example = "1")
    private Integer status;

    /** 备注。 */
    @Size(max = 500, message = "备注长度不能超过 500")
    @Schema(description = "备注")
    private String remark;
}
