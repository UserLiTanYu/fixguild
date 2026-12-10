package com.fixguild.common.auth;

/**
 * 当前请求的登录用户信息。
 *
 * <p>{@code userId} 与 {@code technicianId} 仅用于服务端内部外键关联与数据权限过滤，
 * 禁止直接暴露给前端。</p>
 *
 * @param userId       用户主键 ID
 * @param userCode     用户编码，Sa-Token loginId
 * @param userUid      用户业务 ID
 * @param tenantId     租户编码，平台端为 "0"
 * @param clientCode   登录端
 * @param username     登录名
 * @param nickname     昵称
 * @param dataScope    数据范围（1 全部，2 本租户，3 本人，4 本客户）
 * @param technicianId 关联技师主键 ID，非技师端或未绑定档案时为 null
 * @author litanyu
 * @since 2026-11-23
 */
public record LoginUser(
        Long userId,
        String userCode,
        String userUid,
        String tenantId,
        String clientCode,
        String username,
        String nickname,
        Integer dataScope,
        Long technicianId) {
}
