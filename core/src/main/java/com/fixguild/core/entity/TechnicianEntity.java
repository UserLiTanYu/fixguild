package com.fixguild.core.entity;

import com.fixguild.common.domain.TenantEntity;
import com.mybatisflex.annotation.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 技师档案 technician。
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Table(value = "technician")
public class TechnicianEntity extends TenantEntity {

    /** 业务 ID。 */
    private String uid;

    /** 关联 sys_user.id，可为空表示尚未绑定登录账号。 */
    private Long userId;

    /** 技师编码，租户内唯一。 */
    private String technicianCode;

    /** 姓名。 */
    private String name;

    /** 手机号密文，M5 加密能力完成后开放录入。 */
    private String mobileCipher;

    /** 手机号哈希，用于等值查询。 */
    private String mobileHash;

    /** 身份证密文，M5 加密能力完成后开放录入。 */
    private String idCardCipher;

    /** 身份证哈希。 */
    private String idCardHash;

    /** 技能标签，逗号分隔。 */
    private String skillTags;

    /** 等级。 */
    private Integer level;

    /** 状态：1 可接单，2 忙碌，3 休息，4 停用。 */
    private Integer status;

    /** 当前并行工单数。 */
    private Integer currentOrderCount;

    /** 最大并行工单数。 */
    private Integer maxOrderCount;

    /** 评分。 */
    private BigDecimal rating;

    /** 入职日期。 */
    private LocalDate entryTime;
}
