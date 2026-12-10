package com.fixguild.core.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 技师档案视图对象。
 *
 * <p>不暴露数据库自增 ID、用户自增 ID 以及手机号/身份证密文和哈希字段。</p>
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@Schema(description = "技师档案信息")
public class TechnicianVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 技师业务 ID。 */
    @Schema(description = "技师业务 ID")
    private String uid;

    /** 技师编码。 */
    @Schema(description = "技师编码")
    private String technicianCode;

    /** 姓名。 */
    @Schema(description = "姓名")
    private String name;

    /** 绑定登录账号业务 ID，未绑定时为 null。 */
    @Schema(description = "绑定登录账号业务 ID")
    private String userUid;

    /** 绑定登录账号用户名，未绑定时为 null。 */
    @Schema(description = "绑定登录账号用户名")
    private String username;

    /** 技能标签，逗号分隔。 */
    @Schema(description = "技能标签，逗号分隔")
    private String skillTags;

    /** 等级。 */
    @Schema(description = "等级")
    private Integer level;

    /** 状态：1 可接单，2 忙碌，3 休息，4 停用。 */
    @Schema(description = "状态：1 可接单，2 忙碌，3 休息，4 停用")
    private Integer status;

    /** 当前并行工单数。 */
    @Schema(description = "当前并行工单数")
    private Integer currentOrderCount;

    /** 最大并行工单数。 */
    @Schema(description = "最大并行工单数")
    private Integer maxOrderCount;

    /** 评分。 */
    @Schema(description = "评分")
    private BigDecimal rating;

    /** 入职日期。 */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "入职日期")
    private LocalDate entryTime;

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
