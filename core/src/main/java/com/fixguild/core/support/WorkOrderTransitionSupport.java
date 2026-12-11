package com.fixguild.core.support;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.fixguild.common.auth.LoginUser;
import com.fixguild.common.enums.ErrorCode;
import com.fixguild.common.exception.BusinessException;
import com.fixguild.common.filter.TraceIdFilter;
import com.fixguild.core.dto.WorkOrderEventDTO;
import com.fixguild.core.entity.WorkOrderAttachmentEntity;
import com.fixguild.core.entity.WorkOrderEntity;
import com.fixguild.core.entity.WorkOrderLogEntity;
import com.fixguild.core.enums.WorkOrderAction;
import com.fixguild.core.enums.WorkOrderAttachmentType;
import com.fixguild.core.enums.WorkOrderEventType;
import com.fixguild.core.enums.WorkOrderOperatorType;
import com.fixguild.core.enums.WorkOrderStatus;
import com.fixguild.core.event.WorkOrderEventDispatcher;
import com.fixguild.core.mapper.WorkOrderAttachmentMapper;
import com.fixguild.core.mapper.WorkOrderLogMapper;
import com.fixguild.core.mapper.WorkOrderMapper;
import com.fixguild.core.param.WorkOrderAttachmentParam;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 工单状态流转与写命令公共支撑类。
 *
 * <p>集中封装租户端与技师端共用的工单读取、状态解析、乐观锁结果断言、附件校验/写入、
 * 时间线日志记录以及事务提交后领域事件分发逻辑，保证两端的写路径约束一致。</p>
 *
 * @author litanyu
 * @since 2026-12-11
 */
@Component
@RequiredArgsConstructor
public class WorkOrderTransitionSupport {

    /** 计入技师在办工作量的工单状态集合，与技师工作量统计保持一致。 */
    private static final Set<WorkOrderStatus> ACTIVE_TECHNICIAN_STATUSES = Set.of(
            WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.ACCEPTED,
            WorkOrderStatus.IN_PROGRESS);

    /** 工单表 Mapper。 */
    private final WorkOrderMapper workOrderMapper;

    /** 工单日志表 Mapper。 */
    private final WorkOrderLogMapper workOrderLogMapper;

    /** 工单附件表 Mapper。 */
    private final WorkOrderAttachmentMapper workOrderAttachmentMapper;

    /** 工单领域事件事务后分发器。 */
    private final WorkOrderEventDispatcher workOrderEventDispatcher;

    /**
     * 按业务 ID 查询当前租户下的工单，不存在时抛出 404。
     *
     * @param tenantId 租户编码
     * @param orderUid 工单业务 ID
     * @return 工单实体
     */
    public WorkOrderEntity requireOrderByUid(String tenantId, String orderUid) {
        WorkOrderEntity order = workOrderMapper.selectOneByQuery(QueryWrapper.create()
                .eq(WorkOrderEntity::getTenantId, tenantId)
                .eq(WorkOrderEntity::getUid, StrUtil.trim(orderUid)));
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "工单不存在");
        }
        return order;
    }

    /**
     * 解析工单当前状态枚举，异常数据时抛出系统异常防止脏状态流转。
     *
     * @param order 工单实体
     * @return 工单状态枚举
     */
    public WorkOrderStatus requireCurrentStatus(WorkOrderEntity order) {
        WorkOrderStatus status = WorkOrderStatus.fromName(order.getStatus());
        if (status == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "工单状态数据异常");
        }
        return status;
    }

    /**
     * 判断指定状态是否计入技师当前在办工单数。
     *
     * @param status 工单状态
     * @return 属于在办态返回 true
     */
    public boolean isTechnicianActiveStatus(WorkOrderStatus status) {
        return status != null && ACTIVE_TECHNICIAN_STATUSES.contains(status);
    }

    /**
     * 校验乐观锁更新行数，为 0 时抛出 409 冲突提示刷新重试。
     *
     * @param updatedRows SQL 影响行数
     */
    public void assertOptimisticUpdated(int updatedRows) {
        if (updatedRows == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "工单状态已变更，请刷新后重试");
        }
    }

    /**
     * 解析更新人编码。
     *
     * @param loginUser 当前登录用户
     * @return 用户编码或 system
     */
    public String resolveOperatorCode(LoginUser loginUser) {
        return StrUtil.blankToDefault(loginUser.userCode(), "system");
    }

    /**
     * 解析操作人展示名。
     *
     * @param loginUser 当前登录用户
     * @return 昵称或登录名
     */
    public String resolveOperatorName(LoginUser loginUser) {
        return StrUtil.blankToDefault(loginUser.nickname(), loginUser.username());
    }

    /**
     * 校验附件元数据列表的文件类型是否合法。
     *
     * @param attachments 附件元数据列表，可为空
     */
    public void validateAttachments(List<WorkOrderAttachmentParam> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return;
        }
        for (WorkOrderAttachmentParam item : attachments) {
            if (item.getFileType() != null && WorkOrderAttachmentType.fromCode(item.getFileType()) == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "附件文件类型不合法");
            }
        }
    }

    /**
     * 校验完工附件列表：不能为空、所有类型合法，且至少包含 1 张图片附件。
     *
     * @param attachments 完工附件元数据列表
     */
    public void requireAtLeastOneImageAttachment(List<WorkOrderAttachmentParam> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "完工时至少上传 1 张照片");
        }
        validateAttachments(attachments);
        boolean hasImage = attachments.stream().anyMatch(item ->
                item.getFileType() == null
                        || WorkOrderAttachmentType.IMAGE.getCode().equals(item.getFileType()));
        if (!hasImage) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "完工时至少上传 1 张图片类型照片");
        }
    }

    /**
     * 批量保存工单附件元数据。
     *
     * @param tenantId     租户编码
     * @param orderId      工单主键
     * @param uploaderId   上传人主键
     * @param uploaderType 上传人类型
     * @param attachments  附件元数据列表
     * @param now          写入时间
     */
    public void insertAttachments(String tenantId,
                                  Long orderId,
                                  Long uploaderId,
                                  WorkOrderOperatorType uploaderType,
                                  List<WorkOrderAttachmentParam> attachments,
                                  LocalDateTime now) {
        if (attachments == null || attachments.isEmpty()) {
            return;
        }
        for (WorkOrderAttachmentParam item : attachments) {
            WorkOrderAttachmentEntity entity = new WorkOrderAttachmentEntity();
            entity.setUid(IdUtil.fastSimpleUUID());
            entity.setTenantId(tenantId);
            entity.setOrderId(orderId);
            entity.setFileName(StrUtil.trim(item.getFileName()));
            entity.setFileKey(StrUtil.trim(item.getFileKey()));
            entity.setFileType(item.getFileType() == null
                    ? WorkOrderAttachmentType.IMAGE.getCode() : item.getFileType());
            entity.setFileSize(item.getFileSize());
            entity.setUploaderId(uploaderId);
            entity.setUploaderType(uploaderType.getCode());
            entity.setCreateTime(now);
            entity.setIsDelete(0);
            workOrderAttachmentMapper.insert(entity);
        }
    }

    /**
     * 在当前事务内写入工单时间线日志，并注册事务提交后的领域事件分发。
     *
     * @param tenantId     租户编码
     * @param order        工单实体
     * @param action       触发动作
     * @param fromStatus   来源状态（创建动作传 null）
     * @param toStatus     目标状态
     * @param technicianId 关联技师主键，可为空
     * @param loginUser    当前登录用户
     * @param operatorType 操作人类型
     * @param remark       日志与事件备注
     * @param occurredAt   发生时间
     */
    public void recordLogAndPublishEvent(String tenantId,
                                         WorkOrderEntity order,
                                         WorkOrderAction action,
                                         WorkOrderStatus fromStatus,
                                         WorkOrderStatus toStatus,
                                         Long technicianId,
                                         LoginUser loginUser,
                                         WorkOrderOperatorType operatorType,
                                         String remark,
                                         LocalDateTime occurredAt) {
        String operatorName = resolveOperatorName(loginUser);
        String traceId = MDC.get(TraceIdFilter.TRACE_ID);
        String resolvedRemark = StrUtil.blankToDefault(StrUtil.trim(remark), action.getDesc() + "工单");

        WorkOrderLogEntity logEntity = new WorkOrderLogEntity();
        logEntity.setTenantId(tenantId);
        logEntity.setOrderId(order.getId());
        logEntity.setOrderNo(order.getOrderNo());
        logEntity.setAction(action.name());
        logEntity.setFromStatus(fromStatus == null ? null : fromStatus.name());
        logEntity.setToStatus(toStatus.name());
        logEntity.setOperatorId(loginUser.userId());
        logEntity.setOperatorName(operatorName);
        logEntity.setOperatorType(operatorType.getCode());
        logEntity.setRemark(resolvedRemark);
        logEntity.setTraceId(traceId);
        logEntity.setCreateTime(occurredAt);
        workOrderLogMapper.insert(logEntity);

        WorkOrderEventDTO event = new WorkOrderEventDTO(
                IdUtil.fastSimpleUUID(),
                WorkOrderEventType.fromAction(action),
                tenantId,
                traceId,
                order.getId(),
                order.getUid(),
                order.getOrderNo(),
                action,
                fromStatus,
                toStatus,
                technicianId,
                loginUser.userId(),
                operatorName,
                resolvedRemark,
                occurredAt);
        workOrderEventDispatcher.publishAfterCommit(event);
    }
}
