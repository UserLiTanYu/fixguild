package com.fixguild.core.param;

import com.fixguild.common.domain.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 客户分页查询参数。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "客户分页查询参数")
public class CustomerPageParam extends PageParam {

    /** 关键字，匹配客户编码或客户名称。 */
    @Size(max = 128, message = "关键字长度不能超过 128")
    @Schema(description = "关键字（客户编码/客户名称）", example = "演示客户")
    private String keyword;

    /** 客户等级。 */
    @Schema(description = "客户等级", example = "1")
    private Integer customerLevel;

    /** 状态：1 正常，0 停用。 */
    @Schema(description = "状态：1 正常，0 停用", example = "1")
    private Integer status;
}
