package com.fixguild.common.dto;

/**
 * 技师身份摘要，供跨模块解析技师登录态绑定信息。
 *
 * @param technicianId   技师主键 ID（仅内部使用，禁止暴露给客户端）
 * @param technicianUid  技师业务 ID
 * @param technicianCode 技师编码
 * @param name           技师姓名
 * @author litanyu
 * @since 2026-12-07
 */
public record TechnicianIdentityDTO(
        Long technicianId,
        String technicianUid,
        String technicianCode,
        String name) {
}
