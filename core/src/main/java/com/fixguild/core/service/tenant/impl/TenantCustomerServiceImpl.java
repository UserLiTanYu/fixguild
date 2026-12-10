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
import com.fixguild.core.mapper.CustomerMapper;
import com.fixguild.core.param.CustomerCreateParam;
import com.fixguild.core.param.CustomerPageParam;
import com.fixguild.core.param.CustomerUpdateParam;
import com.fixguild.core.service.tenant.TenantCustomerService;
import com.fixguild.core.vo.CustomerVO;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 租户端客户档案管理服务实现。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantCustomerServiceImpl implements TenantCustomerService {

    /** 默认客户等级。 */
    private static final int DEFAULT_CUSTOMER_LEVEL = 1;

    /** 客户表 Mapper。 */
    private final CustomerMapper customerMapper;

    /** {@inheritDoc} */
    @Override
    public PageResult<CustomerVO> page(CustomerPageParam param) {
        String tenantId = TenantContext.requireTenantId();
        String keyword = StrUtil.trim(param.getKeyword());
        QueryWrapper query = QueryWrapper.create()
                .eq(CustomerEntity::getTenantId, tenantId)
                .eq(CustomerEntity::getCustomerLevel, param.getCustomerLevel(), param.getCustomerLevel() != null)
                .eq(CustomerEntity::getStatus, param.getStatus(), param.getStatus() != null);
        if (StrUtil.isNotBlank(keyword)) {
            query.and((QueryWrapper w) -> {
                w.like(CustomerEntity::getName, keyword)
                        .or(CustomerEntity::getCustomerCode).like(keyword);
            });
        }
        // 同一时间创建时按主键倒序保证分页稳定
        query.orderBy(CustomerEntity::getCreateTime, false)
                .orderBy(CustomerEntity::getId, false);

        Page<CustomerEntity> page = customerMapper.paginate(param.getPageNum(), param.getPageSize(), query);
        return PageResult.of(page.map(this::toVO));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(CustomerCreateParam param) {
        String tenantId = TenantContext.requireTenantId();
        String customerCode = StrUtil.trim(param.getCustomerCode());
        long exists = customerMapper.selectCountByQuery(QueryWrapper.create()
                .eq(CustomerEntity::getTenantId, tenantId)
                .eq(CustomerEntity::getCustomerCode, customerCode));
        if (exists > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "客户编码已存在");
        }

        CustomerEntity entity = new CustomerEntity();
        entity.setUid(IdUtil.fastSimpleUUID());
        entity.setTenantId(tenantId);
        entity.setCustomerCode(customerCode);
        entity.setName(StrUtil.trim(param.getName()));
        entity.setContactName(StrUtil.trim(param.getContactName()));
        entity.setAddress(StrUtil.trim(param.getAddress()));
        entity.setLongitude(param.getLongitude());
        entity.setLatitude(param.getLatitude());
        entity.setCustomerLevel(param.getCustomerLevel() == null
                ? DEFAULT_CUSTOMER_LEVEL : param.getCustomerLevel());
        entity.setStatus(param.getStatus() == null
                ? EnableStatus.ENABLED.getCode() : param.getStatus());
        entity.setRemark(param.getRemark());
        try {
            customerMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            // 并发创建时数据库唯一索引兜底
            throw new BusinessException(ErrorCode.CONFLICT, "客户编码已存在");
        }

        log.info("创建客户成功: tenantId={}, customerCode={}, uid={}",
                tenantId, entity.getCustomerCode(), entity.getUid());
        return entity.getUid();
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(CustomerUpdateParam param) {
        String tenantId = TenantContext.requireTenantId();
        CustomerEntity existing = requireByUid(param.getUid(), tenantId);
        if (param.getName() != null && StrUtil.isBlank(param.getName())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "客户名称不能为空");
        }
        if (param.getName() == null && param.getContactName() == null && param.getAddress() == null
                && param.getLongitude() == null && param.getLatitude() == null
                && param.getCustomerLevel() == null && param.getStatus() == null
                && param.getRemark() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有需要更新的字段");
        }

        CustomerEntity update = new CustomerEntity();
        update.setId(existing.getId());
        update.setName(StrUtil.trim(param.getName()));
        update.setContactName(StrUtil.trim(param.getContactName()));
        update.setAddress(StrUtil.trim(param.getAddress()));
        update.setLongitude(param.getLongitude());
        update.setLatitude(param.getLatitude());
        update.setCustomerLevel(param.getCustomerLevel());
        update.setStatus(param.getStatus());
        update.setRemark(param.getRemark());
        customerMapper.update(update, true);

        log.info("更新客户成功: tenantId={}, customerCode={}, uid={}",
                tenantId, existing.getCustomerCode(), existing.getUid());
    }

    /** {@inheritDoc} */
    @Override
    public CustomerVO detail(String uid) {
        String tenantId = TenantContext.requireTenantId();
        return toVO(requireByUid(uid, tenantId));
    }

    /**
     * 按业务 ID 查询当前租户下的客户，不存在时抛出 404。
     *
     * @param uid      客户业务 ID
     * @param tenantId 当前租户编码
     * @return 客户实体
     */
    private CustomerEntity requireByUid(String uid, String tenantId) {
        CustomerEntity entity = customerMapper.selectOneByQuery(QueryWrapper.create()
                .eq(CustomerEntity::getTenantId, tenantId)
                .eq(CustomerEntity::getUid, StrUtil.trim(uid)));
        if (entity == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "客户不存在");
        }
        return entity;
    }

    /**
     * 实体转视图对象。
     *
     * @param entity 客户实体
     * @return 客户 VO
     */
    private CustomerVO toVO(CustomerEntity entity) {
        CustomerVO vo = new CustomerVO();
        BeanUtil.copyProperties(entity, vo);
        return vo;
    }
}
