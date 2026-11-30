package com.fixguild.core.entity;

import com.fixguild.common.domain.TenantEntity;
import com.mybatisflex.annotation.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 设备档案 equipment。
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Table(value = "equipment")
public class EquipmentEntity extends TenantEntity {

    /** 业务 ID。 */
    private String uid;

    /** 所属客户 ID。 */
    private Long customerId;

    /** 设备编码，租户内唯一。 */
    private String equipmentCode;

    /** 设备名称。 */
    private String equipmentName;

    /** 型号。 */
    private String model;

    /** 品牌。 */
    private String brand;

    /** 安装日期。 */
    private LocalDate installDate;

    /** 保修截止日期。 */
    private LocalDate warrantyEndDate;

    /** 安装位置。 */
    private String location;

    /** 状态：1 正常，2 维修中，3 报废。 */
    private Integer status;
}
