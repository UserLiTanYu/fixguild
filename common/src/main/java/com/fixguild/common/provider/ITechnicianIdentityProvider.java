package com.fixguild.common.provider;

import com.fixguild.common.dto.TechnicianIdentityDTO;

/**
 * 技师身份跨模块提供者。
 *
 * <p>由 {@code core} 模块实现，供 {@code account} 模块在技师登录和查询当前用户信息时
 * 定位关联的技师档案，避免 {@code account} 直接依赖 {@code core}。</p>
 *
 * @author litanyu
 * @since 2026-12-07
 */
public interface ITechnicianIdentityProvider {

    /**
     * 按租户与登录用户主键查询未删除的技师身份信息。
     *
     * @param tenantId 租户编码
     * @param userId   系统用户主键 ID
     * @return 技师身份摘要，未绑定技师档案时返回 null
     */
    TechnicianIdentityDTO findByTenantAndUserId(String tenantId, Long userId);
}
