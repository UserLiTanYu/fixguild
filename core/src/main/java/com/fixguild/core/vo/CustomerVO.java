package com.fixguild.core.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 客户档案视图对象。
 *
 * <p>不暴露数据库自增 ID 及手机号密文/哈希列。</p>
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@Schema(description = "客户档案信息")
public class CustomerVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 客户业务 ID。 */
    @Schema(description = "客户业务 ID")
    private String uid;

    /** 客户编码。 */
    @Schema(description = "客户编码")
    private String customerCode;

    /** 客户名称。 */
    @Schema(description = "客户名称")
    private String name;

    /** 联系人。 */
    @Schema(description = "联系人")
    private String contactName;

    /** 地址。 */
    @Schema(description = "地址")
    private String address;

    /** 经度。 */
    @Schema(description = "经度")
    private BigDecimal longitude;

    /** 纬度。 */
    @Schema(description = "纬度")
    private BigDecimal latitude;

    /** 客户等级。 */
    @Schema(description = "客户等级")
    private Integer customerLevel;

    /** 状态：1 正常，0 停用。 */
    @Schema(description = "状态：1 正常，0 停用")
    private Integer status;

    /** 备注。 */
    @Schema(description = "备注")
    private String remark;

    /** 创建时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /** 更新时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
