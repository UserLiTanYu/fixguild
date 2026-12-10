package com.fixguild.common.provider;

import com.fixguild.common.dto.UserAccountSummaryDTO;

import java.util.Collection;
import java.util.Map;

/**
 * 用户账号跨模块提供者。
 *
 * <p>由 {@code account} 模块实现，供 {@code core} 模块在技师绑定账号等场景下校验
 * 并反查同租户用户信息，避免 {@code core} 直接依赖 {@code account}。</p>
 *
 * @author litanyu
 * @since 2026-12-07
 */
public interface IUserAccountProvider {

    /**
     * 按租户与用户业务 ID 查询未删除的用户账号摘要。
     *
     * @param tenantId 租户编码
     * @param userUid  用户业务 ID
     * @return 用户账号摘要，不存在时返回 null
     */
    UserAccountSummaryDTO findByTenantAndUid(String tenantId, String userUid);

    /**
     * 按租户与用户主键集合批量查询未删除的用户账号摘要。
     *
     * @param tenantId 租户编码
     * @param userIds  用户主键 ID 集合
     * @return key 为 userId 的摘要映射，空集合时返回空 Map
     */
    Map<Long, UserAccountSummaryDTO> mapByTenantAndIds(String tenantId, Collection<Long> userIds);
}
