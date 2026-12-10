package com.fixguild.core.service.common.impl;

import cn.hutool.core.util.StrUtil;
import com.fixguild.common.dto.TechnicianIdentityDTO;
import com.fixguild.common.provider.ITechnicianIdentityProvider;
import com.fixguild.core.entity.TechnicianEntity;
import com.fixguild.core.mapper.TechnicianMapper;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 技师身份跨模块提供者实现。
 *
 * <p>在技师端登录阶段，请求尚未进入鉴权后的租户上下文，因此必须显式按 {@code tenant_id}
 * 与 {@code user_id} 查询，确保多租户下不会串用其他租户的技师档案。</p>
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Service
@RequiredArgsConstructor
public class TechnicianIdentityProviderImpl implements ITechnicianIdentityProvider {

    /** 技师表 Mapper。 */
    private final TechnicianMapper technicianMapper;

    /** {@inheritDoc} */
    @Override
    public TechnicianIdentityDTO findByTenantAndUserId(String tenantId, Long userId) {
        if (StrUtil.isBlank(tenantId) || userId == null) {
            return null;
        }
        TechnicianEntity entity = technicianMapper.selectOneByQuery(QueryWrapper.create()
                .eq(TechnicianEntity::getTenantId, tenantId)
                .eq(TechnicianEntity::getUserId, userId));
        if (entity == null) {
            return null;
        }
        return new TechnicianIdentityDTO(
                entity.getId(),
                entity.getUid(),
                entity.getTechnicianCode(),
                entity.getName());
    }
}
