package com.fixguild.core.param;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fixguild.common.domain.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 技师端我的工单分页查询参数。
 *
 * <p>技师端强制按当前登录技师身份过滤，不接受外部传入技师标识。</p>
 *
 * @author litanyu
 * @since 2026-12-11
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "技师端工单分页查询参数")
public class TechnicianWorkOrderPageParam extends PageParam {

    /** 工单状态，对应 WorkOrderStatus 枚举名。 */
    @Size(max = 32, message = "工单状态长度不能超过 32")
    @Schema(description = "工单状态：ASSIGNED/ACCEPTED/IN_PROGRESS/COMPLETED/CONFIRMED/CANCELED",
            example = "ASSIGNED")
    private String status;

    /** 优先级：1 低，2 普通，3 高，4 紧急。 */
    @Schema(description = "优先级：1 低，2 普通，3 高，4 紧急", example = "3")
    private Integer priority;

    /** 关键字，匹配工单号、标题或客户名称。 */
    @Size(max = 128, message = "关键字长度不能超过 128")
    @Schema(description = "关键字（工单号/标题/客户名称）", example = "空调")
    private String keyword;

    /** 创建时间起。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "创建时间起（yyyy-MM-dd HH:mm:ss）", example = "2026-12-01 00:00:00")
    private LocalDateTime createTimeStart;

    /** 创建时间止。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "创建时间止（yyyy-MM-dd HH:mm:ss）", example = "2026-12-31 23:59:59")
    private LocalDateTime createTimeEnd;
}
