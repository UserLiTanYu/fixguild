package com.fixguild.common.dto;

/**
 * 用户账号摘要，供 core 等业务模块校验和展示绑定的登录账号。
 *
 * @param userId     用户主键 ID（仅内部外键关联，禁止暴露给客户端）
 * @param userUid    用户业务 ID
 * @param userCode   用户编码
 * @param username   登录名
 * @param nickname   昵称
 * @param clientCode 登录端编码
 * @param status     状态：1 启用，0 停用
 * @author litanyu
 * @since 2026-12-07
 */
public record UserAccountSummaryDTO(
        Long userId,
        String userUid,
        String userCode,
        String username,
        String nickname,
        String clientCode,
        Integer status) {
}
