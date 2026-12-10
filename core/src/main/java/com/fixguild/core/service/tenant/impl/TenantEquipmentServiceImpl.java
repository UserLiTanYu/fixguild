package com.fixguild.core.service.tenant.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.fixguild.common.domain.PageResult;
import com.fixguild.common.enums.EnableStatus;
import com.fixguild.common.enums.ErrorCode;
import com.fixguild.common.exception.BusinessException;
import com.fixguild.common.tenant.TenantContext;
import com.fixguild.core.entity.CustomerEntity;
import com.fixguild.core.entity.EquipmentEntity;
import com.fixguild.core.enums.EquipmentStatus;
import com.fixguild.core.mapper.CustomerMapper;
import com.fixguild.core.mapper.EquipmentMapper;
import com.fixguild.core.param.EquipmentCreateParam;
import com.fixguild.core.param.EquipmentPageParam;
import com.fixguild.core.param.EquipmentUpdateParam;
import com.fixguild.core.service.tenant.TenantEquipmentService;
import com.fixguild.core.vo.EquipmentVO;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 租户端设备档案管理服务实现。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantEquipmentServiceImpl implements TenantEquipmentService {

    /** 设备表 Mapper。 */
    private final EquipmentMapper equipmentMapper;

    /** 客户表 Mapper。 */
    private final CustomerMapper customerMapper;

    /** {@inheritDoc} */
    @Override
    public PageResult<EquipmentVO> page(EquipmentPageParam param) {
        String tenantId = TenantContext.requireTenantId();
        Long customerId = null;
        if (StrUtil.isNotBlank(param.getCustomerUid())) {
            CustomerEntity customer = findCustomerByUid(param.getCustomerUid(), tenantId);
            if (customer == null) {
                // 客户不存在或属于其他租户时直接返回空页，避免暴露跨租户存在性
                return PageResult.of(List.of(), 0L, param.getPageNum(), param.getPageSize());
            }
            customerId = customer.getId();
        }

        String keyword = StrUtil.trim(param.getKeyword());
        QueryWrapper query = QueryWrapper.create()
                .eq(EquipmentEntity::getTenantId, tenantId)
                .eq(EquipmentEntity::getCustomerId, customerId, customerId != null)
                .eq(EquipmentEntity::getStatus, param.getStatus(), param.getStatus() != null);
        if (StrUtil.isNotBlank(keyword)) {
            query.and((QueryWrapper w) -> {
                w.like(EquipmentEntity::getEquipmentName, keyword)
                        .or(EquipmentEntity::getEquipmentCode).like(keyword)
                        .or(EquipmentEntity::getModel).like(keyword)
                        .or(EquipmentEntity::getBrand).like(keyword);
            });
        }
        // 同一时间创建时按主键倒序保证分页稳定
        query.orderBy(EquipmentEntity::getCreateTime, false)
                .orderBy(EquipmentEntity::getId, false);

        Page<EquipmentEntity> page = equipmentMapper.paginate(param.getPageNum(), param.getPageSize(), query);
        List<EquipmentEntity> records = page.getRecords();
        Map<Long, CustomerEntity> customerMap = mapCustomersByIds(tenantId, records);
        List<EquipmentVO> vos = records.stream()
                .map(entity -> toVO(entity, customerMap.get(entity.getCustomerId())))
                .toList();
        return PageResult.of(vos, page.getTotalRow(), page.getPageNumber(), page.getPageSize());
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(EquipmentCreateParam param) {
        String tenantId = TenantContext.requireTenantId();
        CustomerEntity customer = requireActiveCustomer(param.getCustomerUid(), tenantId);

        String equipmentCode = StrUtil.trim(param.getEquipmentCode());
        long exists = equipmentMapper.selectCountByQuery(QueryWrapper.create()
                .eq(EquipmentEntity::getTenantId, tenantId)
                .eq(EquipmentEntity::getEquipmentCode, equipmentCode));
        if (exists > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "设备编码已存在");
        }

        Integer status = param.getStatus() == null ? EquipmentStatus.NORMAL.getCode() : param.getStatus();
        checkStatus(status);
        checkDateRange(param.getInstallDate(), param.getWarrantyEndDate());

        EquipmentEntity entity = new EquipmentEntity();
        entity.setUid(IdUtil.fastSimpleUUID());
        entity.setTenantId(tenantId);
        entity.setCustomerId(customer.getId());
        entity.setEquipmentCode(equipmentCode);
        entity.setEquipmentName(StrUtil.trim(param.getEquipmentName()));
        entity.setModel(StrUtil.trim(param.getModel()));
        entity.setBrand(StrUtil.trim(param.getBrand()));
        entity.setInstallDate(param.getInstallDate());
        entity.setWarrantyEndDate(param.getWarrantyEndDate());
        entity.setLocation(StrUtil.trim(param.getLocation()));
        entity.setStatus(status);
        entity.setRemark(param.getRemark());
        try {
            equipmentMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            // 并发创建时数据库唯一索引兜底
            throw new BusinessException(ErrorCode.CONFLICT, "设备编码已存在");
        }

        log.info("创建设备成功: tenantId={}, equipmentCode={}, customerUid={}, uid={}",
                tenantId, entity.getEquipmentCode(), customer.getUid(), entity.getUid());
        return entity.getUid();
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(EquipmentUpdateParam param) {
        String tenantId = TenantContext.requireTenantId();
        EquipmentEntity existing = requireByUid(param.getUid(), tenantId);
        if (param.getEquipmentName() != null && StrUtil.isBlank(param.getEquipmentName())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "设备名称不能为空");
        }
        if (param.getCustomerUid() != null && StrUtil.isBlank(param.getCustomerUid())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "所属客户不能为空");
        }
        if (param.getCustomerUid() == null && param.getEquipmentName() == null
                && param.getModel() == null && param.getBrand() == null
                && param.getInstallDate() == null && param.getWarrantyEndDate() == null
                && param.getLocation() == null && param.getStatus() == null
                && param.getRemark() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有需要更新的字段");
        }

        Long targetCustomerId = null;
        if (param.getCustomerUid() != null) {
            CustomerEntity customer = requireActiveCustomer(param.getCustomerUid(), tenantId);
            targetCustomerId = customer.getId();
        }
        if (param.getStatus() != null) {
            checkStatus(param.getStatus());
        }
        LocalDate mergedInstall = param.getInstallDate() != null
                ? param.getInstallDate() : existing.getInstallDate();
        LocalDate mergedWarranty = param.getWarrantyEndDate() != null
                ? param.getWarrantyEndDate() : existing.getWarrantyEndDate();
        checkDateRange(mergedInstall, mergedWarranty);

        EquipmentEntity update = new EquipmentEntity();
        update.setId(existing.getId());
        update.setCustomerId(targetCustomerId);
        update.setEquipmentName(StrUtil.trim(param.getEquipmentName()));
        update.setModel(StrUtil.trim(param.getModel()));
        update.setBrand(StrUtil.trim(param.getBrand()));
        update.setInstallDate(param.getInstallDate());
        update.setWarrantyEndDate(param.getWarrantyEndDate());
        update.setLocation(StrUtil.trim(param.getLocation()));
        update.setStatus(param.getStatus());
        update.setRemark(param.getRemark());
        equipmentMapper.update(update, true);

        log.info("更新设备成功: tenantId={}, equipmentCode={}, uid={}",
                tenantId, existing.getEquipmentCode(), existing.getUid());
    }

    /** {@inheritDoc} */
    @Override
    public EquipmentVO detail(String uid) {
        String tenantId = TenantContext.requireTenantId();
        EquipmentEntity entity = requireByUid(uid, tenantId);
        CustomerEntity customer = entity.getCustomerId() == null ? null
                : customerMapper.selectOneByQuery(QueryWrapper.create()
                .eq(CustomerEntity::getTenantId, tenantId)
                .eq(CustomerEntity::getId, entity.getCustomerId()));
        return toVO(entity, customer);
    }

    /**
     * 按业务 ID 查询当前租户下的设备，不存在时抛出 404。
     *
     * @param uid      设备业务 ID
     * @param tenantId 当前租户编码
     * @return 设备实体
     */
    private EquipmentEntity requireByUid(String uid, String tenantId) {
        EquipmentEntity entity = equipmentMapper.selectOneByQuery(QueryWrapper.create()
                .eq(EquipmentEntity::getTenantId, tenantId)
                .eq(EquipmentEntity::getUid, StrUtil.trim(uid)));
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "设备不存在");
        }
        return entity;
    }

    /**
     * 按业务 ID 查询当前租户下存在的客户，未找到时返回 null。
     *
     * @param customerUid 客户业务 ID
     * @param tenantId    当前租户编码
     * @return 客户实体
     */
    private CustomerEntity findCustomerByUid(String customerUid, String tenantId) {
        return customerMapper.selectOneByQuery(QueryWrapper.create()
                .eq(CustomerEntity::getTenantId, tenantId)
                .eq(CustomerEntity::getUid, StrUtil.trim(customerUid)));
    }

    /**
     * 校验目标客户归属当前租户且处于正常状态。
     *
     * @param customerUid 客户业务 ID
     * @param tenantId    当前租户编码
     * @return 客户实体
     */
    private CustomerEntity requireActiveCustomer(String customerUid, String tenantId) {
        CustomerEntity customer = findCustomerByUid(customerUid, tenantId);
        if (customer == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "所属客户不存在");
        }
        if (!EnableStatus.ENABLED.getCode().equals(customer.getStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "所属客户已停用");
        }
        return customer;
    }

    /**
     * 校验设备状态枚举取值合法。
     *
     * @param status 状态编码
     */
    private void checkStatus(Integer status) {
        if (EquipmentStatus.fromCode(status) == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "设备状态不合法");
        }
    }

    /**
     * 校验保修截止日期不能早于安装日期。
     *
     * @param installDate     安装日期
     * @param warrantyEndDate 保修截止日期
     */
    private void checkDateRange(LocalDate installDate, LocalDate warrantyEndDate) {
        if (installDate != null && warrantyEndDate != null && warrantyEndDate.isBefore(installDate)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "保修截止日期不能早于安装日期");
        }
    }

    /**
     * 批量查询设备关联的客户，避免分页转换时出现 N+1 查询。
     *
     * @param tenantId 租户编码
     * @param records  设备列表
     * @return 客户主键到实体的映射
     */
    private Map<Long, CustomerEntity> mapCustomersByIds(String tenantId, List<EquipmentEntity> records) {
        List<Long> customerIds = records.stream()
                .map(EquipmentEntity::getCustomerId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (customerIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<CustomerEntity> customers = customerMapper.selectListByQuery(QueryWrapper.create()
                .eq(CustomerEntity::getTenantId, tenantId)
                .in(CustomerEntity::getId, customerIds));
        Map<Long, CustomerEntity> map = new LinkedHashMap<>(customers.size());
        for (CustomerEntity customer : customers) {
            map.put(customer.getId(), customer);
        }
        return map;
    }

    /**
     * 实体转视图对象。
     *
     * @param entity   设备实体
     * @param customer 关联客户，可为空
     * @return 设备 VO
     */
    private EquipmentVO toVO(EquipmentEntity entity, CustomerEntity customer) {
        EquipmentVO vo = new EquipmentVO();
        BeanUtil.copyProperties(entity, vo);
        if (customer != null) {
            vo.setCustomerUid(customer.getUid());
            vo.setCustomerName(customer.getName());
        }
        return vo;
    }
}
