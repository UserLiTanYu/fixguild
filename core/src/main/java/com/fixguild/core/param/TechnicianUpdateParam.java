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
 * 编辑技师参数。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@Schema(description = "编辑技师参数")
public class TechnicianUpdateParam {

    /** 技师业务 ID。 */
    @NotBlank(message = "技师业务 ID 不能为空")
    @Size(max = 32, message = "技师业务 ID 长度不能超过 32")
    @Schema(description = "技师业务 ID", example = "00000000000000000000000000000401")
    private String uid;

    /** 技师姓名。 */
    @Size(max = 64, message = "技师姓名长度不能超过 64")
    @Schema(description = "技师姓名")
    private String name;

    /** 绑定的技师端账号业务 ID。 */
    @Size(max = 32, message = "关联账号业务 ID 长度不能超过 32")
    @Schema(description = "绑定的技师端账号业务 ID")
    private String userUid;

    /** 是否解绑当前登录账号，与 userUid 互斥。 */
    @Schema(description = "是否解绑当前登录账号，传 true 表示解绑")
    private Boolean unbindUser;

    /** 技能标签，逗号分隔。 */
    @Size(max = 255, message = "技能标签长度不能超过 255")
    @Schema(description = "技能标签，逗号分隔")
    private String skillTags;

    /** 技师等级。 */
    @Min(value = 1, message = "技师等级最小为 1")
    @Max(value = 9, message = "技师等级最大为 9")
    @Schema(description = "技师等级")
    private Integer level;

    /** 最大并行工单数。 */
    @Min(value = 1, message = "最大并行工单数最小为 1")
    @Max(value = 100, message = "最大并行工单数最大为 100")
    @Schema(description = "最大并行工单数")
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
