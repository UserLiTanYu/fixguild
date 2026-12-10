package com.fixguild.core.param;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 新增技师参数。
 *
 * <p>手机号与身份证密文录入在 M5 完成后开放，M3 暂不接收明文。</p>
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@Schema(description = "新增技师参数")
public class TechnicianCreateParam {

    /** 技师编码，租户内唯一。 */
    @NotBlank(message = "技师编码不能为空")
    @Size(max = 32, message = "技师编码长度不能超过 32")
    @Schema(description = "技师编码，租户内唯一", example = "TECH0010")
    private String technicianCode;

    /** 技师姓名。 */
    @NotBlank(message = "技师姓名不能为空")
    @Size(max = 64, message = "技师姓名长度不能超过 64")
    @Schema(description = "技师姓名", example = "王师傅")
    private String name;

    /** 绑定的技师端登录账号业务 ID，可为空表示暂不绑定。 */
    @Size(max = 32, message = "关联账号业务 ID 长度不能超过 32")
    @Schema(description = "关联的技师端账号业务 ID，可为空")
    private String userUid;

    /** 技能标签，逗号分隔。 */
    @Size(max = 255, message = "技能标签长度不能超过 255")
    @Schema(description = "技能标签，逗号分隔", example = "空调,水电")
    private String skillTags;

    /** 技师等级，默认 1。 */
    @Min(value = 1, message = "技师等级最小为 1")
    @Max(value = 9, message = "技师等级最大为 9")
    @Schema(description = "技师等级，默认 1", example = "1")
    private Integer level;

    /** 状态：1 可接单，2 忙碌，3 休息，4 停用，默认 1。 */
    @Schema(description = "状态：1 可接单，2 忙碌，3 休息，4 停用，默认 1", example = "1")
    private Integer status;

    /** 最大并行工单数，默认 5。 */
    @Min(value = 1, message = "最大并行工单数最小为 1")
    @Max(value = 100, message = "最大并行工单数最大为 100")
    @Schema(description = "最大并行工单数，默认 5", example = "5")
    private Integer maxOrderCount;

    /** 入职日期。 */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "入职日期", example = "2025-05-01")
    private LocalDate entryTime;

    /** 备注。 */
    @Size(max = 500, message = "备注长度不能超过 500")
    @Schema(description = "备注")
    private String remark;
}
