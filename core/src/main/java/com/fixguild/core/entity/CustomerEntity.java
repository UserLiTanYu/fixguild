package com.fixguild.core.entity;

import com.fixguild.common.domain.TenantEntity;
import com.mybatisflex.annotation.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 客户档案 customer。
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Table(value = "customer")
public class CustomerEntity extends TenantEntity {

    /** 业务 ID。 */
    private String uid;

    /** 客户编码，租户内唯一。 */
    private String customerCode;

    /** 客户名称。 */
    private String name;

    /** 联系人。 */
    private String contactName;

    /** 联系人手机号密文，M5 加密能力完成后开放录入。 */
    private String contactMobileCipher;

    /** 联系人手机号哈希，用于等值查询。 */
    private String contactMobileHash;

    /** 地址。 */
    private String address;

    /** 经度。 */
    private BigDecimal longitude;

    /** 纬度。 */
    private BigDecimal latitude;

    /** 客户等级。 */
    private Integer customerLevel;

    /** 状态：1 正常，0 停用。 */
    private Integer status;
}
