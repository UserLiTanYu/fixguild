package com.fixguild.account.service.common.impl;

import cn.hutool.core.util.StrUtil;
import com.fixguild.account.entity.SysUserEntity;
import com.fixguild.account.mapper.SysUserMapper;
import com.fixguild.common.dto.UserAccountSummaryDTO;
import com.fixguild.common.provider.IUserAccountProvider;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 用户账号跨模块提供者实现。
 *
 * <p>严格按租户编码显式过滤，只暴露业务模块所需的只读摘要字段，不返回密码或敏感字段。</p>
 *
 * @author litanyu
 * @since 2026-12-07
 */
@Service
@RequiredArgsConstructor
public class UserAccountProviderImpl implements IUserAccountProvider {

    /** 用户表 Mapper。 */
    private final SysUserMapper sysUserMapper;

    /** {@inheritDoc} */
    @Override
    public UserAccountSummaryDTO findByTenantAndUid(String tenantId, String userUid) {
        if (StrUtil.isBlank(tenantId) || StrUtil.isBlank(userUid)) {
            return null;
        }
        SysUserEntity user = sysUserMapper.selectOneByQuery(QueryWrapper.create()
                .eq(SysUserEntity::getTenantId, tenantId)
                .eq(SysUserEntity::getUid, StrUtil.trim(userUid)));
        return user == null ? null : toSummary(user);
    }

    /** {@inheritDoc} */
    @Override
    public Map<Long, UserAccountSummaryDTO> mapByTenantAndIds(String tenantId, Collection<Long> userIds) {
        if (StrUtil.isBlank(tenantId) || userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> validIds = userIds.stream().filter(Objects::nonNull).distinct().toList();
        if (validIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<SysUserEntity> users = sysUserMapper.selectListByQuery(QueryWrapper.create()
                .eq(SysUserEntity::getTenantId, tenantId)
                .in(SysUserEntity::getId, validIds));
        Map<Long, UserAccountSummaryDTO> result = new LinkedHashMap<>(users.size());
        for (SysUserEntity user : users) {
            result.put(user.getId(), toSummary(user));
        }
        return result;
    }

    /**
     * 转换为只读用户账号摘要。
     *
     * @param user 用户实体
     * @return 账号摘要
     */
    private UserAccountSummaryDTO toSummary(SysUserEntity user) {
        return new UserAccountSummaryDTO(
                user.getId(),
                user.getUid(),
                user.getUserCode(),
                user.getUsername(),
                user.getNickname(),
                user.getClientCode(),
                user.getStatus());
    }
}
