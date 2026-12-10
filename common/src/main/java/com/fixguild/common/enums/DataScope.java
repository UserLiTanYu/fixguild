package com.fixguild.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 角色数据范围。
 *
 * <p>用于区分平台全租户、租户内全量、本人（如技师）与客户数据权限范围，
 * 数值越小代表数据可见范围越宽。</p>
 *
 * @author litanyu
 * @since 2026-11-27
 */
@Getter
@AllArgsConstructor
public enum DataScope {

    /** 全部租户（仅平台端使用，配合 @IgnoreTenant）。 */
    ALL(1, "全部"),
    /** 本租户全量数据。 */
    TENANT(2, "本租户"),
    /** 仅本人相关数据（如技师只看自己的工单）。 */
    SELF(3, "本人"),
    /** 仅本客户相关数据（二期客户 H5 预留）。 */
    CUSTOMER(4, "本客户");

    /** 数据范围编码。 */
    private final Integer code;

    /** 中文描述。 */
    private final String desc;
}
