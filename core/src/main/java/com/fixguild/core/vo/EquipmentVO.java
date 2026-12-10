package com.fixguild.core.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 设备档案视图对象。
 *
 * <p>对外以 {@code uid} 和 {@code customerUid} 标识设备与所属客户，不暴露自增主键。</p>
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@Schema(description = "设备档案信息")
public class EquipmentVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 设备业务 ID。 */
    @Schema(description = "设备业务 ID")
    private String uid;

    /** 所属客户业务 ID。 */
    @Schema(description = "所属客户业务 ID")
    private String customerUid;

    /** 所属客户名称。 */
    @Schema(description = "所属客户名称")
    private String customerName;

    /** 设备编码。 */
    @Schema(description = "设备编码")
    private String equipmentCode;

    /** 设备名称。 */
    @Schema(description = "设备名称")
    private String equipmentName;

    /** 型号。 */
    @Schema(description = "型号")
    private String model;

    /** 品牌。 */
    @Schema(description = "品牌")
    private String brand;

    /** 安装日期。 */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "安装日期")
    private LocalDate installDate;

    /** 保修截止日期。 */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "保修截止日期")
    private LocalDate warrantyEndDate;

    /** 安装位置。 */
    @Schema(description = "安装位置")
    private String location;

    /** 状态：1 正常，2 维修中，3 报废。 */
    @Schema(description = "状态：1 正常，2 维修中，3 报废")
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
