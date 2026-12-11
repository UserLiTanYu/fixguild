package com.fixguild.core.support;

import cn.hutool.core.bean.BeanUtil;
import com.fixguild.core.entity.CustomerEntity;
import com.fixguild.core.entity.EquipmentEntity;
import com.fixguild.core.entity.TechnicianEntity;
import com.fixguild.core.entity.WorkOrderAttachmentEntity;
import com.fixguild.core.entity.WorkOrderDispatchEntity;
import com.fixguild.core.entity.WorkOrderEntity;
import com.fixguild.core.entity.WorkOrderLogEntity;
import com.fixguild.core.mapper.CustomerMapper;
import com.fixguild.core.mapper.EquipmentMapper;
import com.fixguild.core.mapper.TechnicianMapper;
import com.fixguild.core.mapper.WorkOrderAttachmentMapper;
import com.fixguild.core.mapper.WorkOrderDispatchMapper;
import com.fixguild.core.mapper.WorkOrderLogMapper;
import com.fixguild.core.vo.CustomerVO;
import com.fixguild.core.vo.EquipmentVO;
import com.fixguild.core.vo.TechnicianVO;
import com.fixguild.core.vo.WorkOrderAttachmentVO;
import com.fixguild.core.vo.WorkOrderDetailVO;
import com.fixguild.core.vo.WorkOrderDispatchVO;
import com.fixguild.core.vo.WorkOrderLogVO;
import com.fixguild.core.vo.WorkOrderVO;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 工单查询视图组装支撑类。
 *
 * <p>集中完成工单列表批量关联（避免 N+1 查询）与工单详情聚合（客户/设备/技师/日志/附件/派工），
 * 供租户端、技师端、平台端复用，确保对外统一使用业务 ID（{@code uid}）且不暴露任何内部自增主键。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
@Component
@RequiredArgsConstructor
public class WorkOrderQuerySupport {

    /** 客户表 Mapper。 */
    private final CustomerMapper customerMapper;

    /** 设备表 Mapper。 */
    private final EquipmentMapper equipmentMapper;

    /** 技师表 Mapper。 */
    private final TechnicianMapper technicianMapper;

    /** 工单日志表 Mapper。 */
    private final WorkOrderLogMapper workOrderLogMapper;

    /** 工单附件表 Mapper。 */
    private final WorkOrderAttachmentMapper workOrderAttachmentMapper;

    /** 派工记录表 Mapper。 */
    private final WorkOrderDispatchMapper workOrderDispatchMapper;

    /**
     * 批量将工单实体列表转换为对外视图列表。
     *
     * @param tenantId 租户编码；平台跨租户查询时传 null（需在 {@code @IgnoreTenant} 下调用）
     * @param records  工单实体列表
     * @return 工单视图列表
     */
    public List<WorkOrderVO> toVOList(String tenantId, List<WorkOrderEntity> records) {
        if (records == null || records.isEmpty()) {
            return List.of();
        }
        Map<Long, String> customerUidMap = mapCustomerUids(tenantId, extractIds(records, WorkOrderEntity::getCustomerId));
        Map<Long, String> equipmentUidMap = mapEquipmentUids(tenantId, extractIds(records, WorkOrderEntity::getEquipmentId));
        Map<Long, String> technicianUidMap = mapTechnicianUids(tenantId, extractIds(records, WorkOrderEntity::getTechnicianId));

        return records.stream()
                .map(entity -> populateBaseVO(new WorkOrderVO(), entity, customerUidMap, equipmentUidMap, technicianUidMap))
                .toList();
    }

    /**
     * 填充工单基础视图字段，供普通视图及平台扩展视图复用。
     *
     * @param target           目标视图对象
     * @param entity           工单实体
     * @param customerUidMap   客户 ID 到 UID 映射
     * @param equipmentUidMap  设备 ID 到 UID 映射
     * @param technicianUidMap 技师 ID 到 UID 映射
     * @param <T>              视图类型
     * @return 填充后的视图对象
     */
    public <T extends WorkOrderVO> T populateBaseVO(T target,
                                                    WorkOrderEntity entity,
                                                    Map<Long, String> customerUidMap,
                                                    Map<Long, String> equipmentUidMap,
                                                    Map<Long, String> technicianUidMap) {
        BeanUtil.copyProperties(entity, target);
        target.setOrderUid(entity.getUid());
        target.setCustomerUid(customerUidMap.get(entity.getCustomerId()));
        target.setEquipmentUid(equipmentUidMap.get(entity.getEquipmentId()));
        target.setTechnicianUid(technicianUidMap.get(entity.getTechnicianId()));
        return target;
    }

    /**
     * 组装工单完整详情视图。
     *
     * @param order 工单实体
     * @return 工单详情视图
     */
    public WorkOrderDetailVO toDetailVO(WorkOrderEntity order) {
        return populateDetailVO(new WorkOrderDetailVO(), order);
    }

    /**
     * 填充工单完整详情字段，供租户端、技师端及平台扩展详情视图复用。
     *
     * @param detail 目标详情视图
     * @param order  工单实体
     * @param <T>    详情视图类型
     * @return 填充后的详情视图
     */
    public <T extends WorkOrderDetailVO> T populateDetailVO(T detail, WorkOrderEntity order) {
        String tenantId = order.getTenantId();
        CustomerEntity customer = order.getCustomerId() == null ? null
                : customerMapper.selectOneByQuery(QueryWrapper.create()
                .eq(CustomerEntity::getTenantId, tenantId)
                .eq(CustomerEntity::getId, order.getCustomerId()));
        EquipmentEntity equipment = order.getEquipmentId() == null ? null
                : equipmentMapper.selectOneByQuery(QueryWrapper.create()
                .eq(EquipmentEntity::getTenantId, tenantId)
                .eq(EquipmentEntity::getId, order.getEquipmentId()));
        TechnicianEntity technician = order.getTechnicianId() == null ? null
                : technicianMapper.selectOneByQuery(QueryWrapper.create()
                .eq(TechnicianEntity::getTenantId, tenantId)
                .eq(TechnicianEntity::getId, order.getTechnicianId()));

        BeanUtil.copyProperties(order, detail);
        detail.setOrderUid(order.getUid());
        detail.setCustomerUid(customer == null ? null : customer.getUid());
        detail.setEquipmentUid(equipment == null ? null : equipment.getUid());
        detail.setTechnicianUid(technician == null ? null : technician.getUid());

        if (customer != null) {
            CustomerVO customerVO = new CustomerVO();
            BeanUtil.copyProperties(customer, customerVO);
            detail.setCustomer(customerVO);
        }
        if (equipment != null) {
            EquipmentVO equipmentVO = new EquipmentVO();
            BeanUtil.copyProperties(equipment, equipmentVO);
            if (customer != null) {
                equipmentVO.setCustomerUid(customer.getUid());
                equipmentVO.setCustomerName(customer.getName());
            }
            detail.setEquipment(equipmentVO);
        }
        if (technician != null) {
            TechnicianVO technicianVO = new TechnicianVO();
            BeanUtil.copyProperties(technician, technicianVO);
            detail.setTechnician(technicianVO);
        }

        List<WorkOrderLogEntity> logs = workOrderLogMapper.selectListByQuery(QueryWrapper.create()
                .eq(WorkOrderLogEntity::getTenantId, tenantId)
                .eq(WorkOrderLogEntity::getOrderId, order.getId())
                .orderBy(WorkOrderLogEntity::getId, true));
        detail.setLogs(logs.stream().map(this::toLogVO).toList());

        List<WorkOrderAttachmentEntity> attachments = workOrderAttachmentMapper.selectListByQuery(QueryWrapper.create()
                .eq(WorkOrderAttachmentEntity::getTenantId, tenantId)
                .eq(WorkOrderAttachmentEntity::getOrderId, order.getId())
                .orderBy(WorkOrderAttachmentEntity::getId, true));
        detail.setAttachments(attachments.stream().map(this::toAttachmentVO).toList());

        List<WorkOrderDispatchEntity> dispatches = workOrderDispatchMapper.selectListByQuery(QueryWrapper.create()
                .eq(WorkOrderDispatchEntity::getTenantId, tenantId)
                .eq(WorkOrderDispatchEntity::getOrderId, order.getId())
                .orderBy(WorkOrderDispatchEntity::getId, false));
        List<Long> dispatchTechIds = dispatches.stream()
                .map(WorkOrderDispatchEntity::getTechnicianId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, String> dispatchTechUidMap = mapTechnicianUids(tenantId, dispatchTechIds);
        detail.setDispatches(dispatches.stream()
                .map(dispatch -> toDispatchVO(dispatch, dispatchTechUidMap.get(dispatch.getTechnicianId())))
                .toList());

        return detail;
    }

    /**
     * 批量查询客户主键到业务 ID 的映射。
     *
     * @param tenantId    租户编码，可为空（平台跨租户场景）
     * @param customerIds 客户主键列表
     * @return ID 到 UID 映射
     */
    public Map<Long, String> mapCustomerUids(String tenantId, List<Long> customerIds) {
        if (customerIds == null || customerIds.isEmpty()) {
            return Collections.emptyMap();
        }
        QueryWrapper query = QueryWrapper.create()
                .select(CustomerEntity::getId, CustomerEntity::getUid)
                .eq(CustomerEntity::getTenantId, tenantId, tenantId != null)
                .in(CustomerEntity::getId, customerIds);
        List<CustomerEntity> list = customerMapper.selectListByQuery(query);
        Map<Long, String> map = new LinkedHashMap<>(list.size());
        for (CustomerEntity item : list) {
            map.put(item.getId(), item.getUid());
        }
        return map;
    }

    /**
     * 批量查询设备主键到业务 ID 的映射。
     *
     * @param tenantId     租户编码，可为空（平台跨租户场景）
     * @param equipmentIds 设备主键列表
     * @return ID 到 UID 映射
     */
    public Map<Long, String> mapEquipmentUids(String tenantId, List<Long> equipmentIds) {
        if (equipmentIds == null || equipmentIds.isEmpty()) {
            return Collections.emptyMap();
        }
        QueryWrapper query = QueryWrapper.create()
                .select(EquipmentEntity::getId, EquipmentEntity::getUid)
                .eq(EquipmentEntity::getTenantId, tenantId, tenantId != null)
                .in(EquipmentEntity::getId, equipmentIds);
        List<EquipmentEntity> list = equipmentMapper.selectListByQuery(query);
        Map<Long, String> map = new LinkedHashMap<>(list.size());
        for (EquipmentEntity item : list) {
            map.put(item.getId(), item.getUid());
        }
        return map;
    }

    /**
     * 批量查询技师主键到业务 ID 的映射。
     *
     * @param tenantId      租户编码，可为空（平台跨租户场景）
     * @param technicianIds 技师主键列表
     * @return ID 到 UID 映射
     */
    public Map<Long, String> mapTechnicianUids(String tenantId, List<Long> technicianIds) {
        if (technicianIds == null || technicianIds.isEmpty()) {
            return Collections.emptyMap();
        }
        QueryWrapper query = QueryWrapper.create()
                .select(TechnicianEntity::getId, TechnicianEntity::getUid)
                .eq(TechnicianEntity::getTenantId, tenantId, tenantId != null)
                .in(TechnicianEntity::getId, technicianIds);
        List<TechnicianEntity> list = technicianMapper.selectListByQuery(query);
        Map<Long, String> map = new LinkedHashMap<>(list.size());
        for (TechnicianEntity item : list) {
            map.put(item.getId(), item.getUid());
        }
        return map;
    }

    /** 提取非空去重的主键列表。 */
    public List<Long> extractIds(List<WorkOrderEntity> records,
                                 java.util.function.Function<WorkOrderEntity, Long> extractor) {
        return records.stream()
                .map(extractor)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    private WorkOrderLogVO toLogVO(WorkOrderLogEntity entity) {
        WorkOrderLogVO vo = new WorkOrderLogVO();
        BeanUtil.copyProperties(entity, vo);
        return vo;
    }

    private WorkOrderAttachmentVO toAttachmentVO(WorkOrderAttachmentEntity entity) {
        WorkOrderAttachmentVO vo = new WorkOrderAttachmentVO();
        BeanUtil.copyProperties(entity, vo);
        return vo;
    }

    private WorkOrderDispatchVO toDispatchVO(WorkOrderDispatchEntity entity, String technicianUid) {
        WorkOrderDispatchVO vo = new WorkOrderDispatchVO();
        BeanUtil.copyProperties(entity, vo);
        vo.setTechnicianUid(technicianUid);
        return vo;
    }
}
