package com.fixguild.core.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.util.List;

/**
 * 工单详情视图对象。
 *
 * <p>包含工单主信息、关联客户/设备/技师档案、状态日志时间线、附件元数据与派工历史。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "工单详情信息")
public class WorkOrderDetailVO extends WorkOrderVO {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关联客户信息。 */
    @Schema(description = "关联客户信息")
    private CustomerVO customer;

    /** 关联设备信息，未绑定设备时为空。 */
    @Schema(description = "关联设备信息")
    private EquipmentVO equipment;

    /** 当前指派技师信息，未派单时为空。 */
    @Schema(description = "当前指派技师信息")
    private TechnicianVO technician;

    /** 状态流转日志时间线（按时间升序）。 */
    @Schema(description = "状态日志时间线")
    private List<WorkOrderLogVO> logs;

    /** 工单附件元数据列表。 */
    @Schema(description = "附件元数据列表")
    private List<WorkOrderAttachmentVO> attachments;

    /** 派工历史记录（按时间倒序）。 */
    @Schema(description = "派工历史记录")
    private List<WorkOrderDispatchVO> dispatches;
}
