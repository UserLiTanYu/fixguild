package com.fixguild.account.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 当前登录用户信息。
 *
 * @author litanyu
 * @since 2026-11-19
 */
@Data
@Schema(description = "当前登录用户信息")
public class UserInfoVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 用户业务 ID。 */
    @Schema(description = "用户业务 ID")
    private String uid;

    /** 用户编码。 */
    @Schema(description = "用户编码")
    private String userCode;

    /** 登录名。 */
    @Schema(description = "登录名")
    private String username;

    /** 昵称。 */
    @Schema(description = "昵称")
    private String nickname;

    /** 租户编码。 */
    @Schema(description = "租户编码")
    private String tenantId;

    /** 登录端。 */
    @Schema(description = "登录端")
    private String clientCode;

    /** 头像。 */
    @Schema(description = "头像")
    private String avatar;

    /** 邮箱。 */
    @Schema(description = "邮箱")
    private String email;

    /** 数据范围：1 全部，2 本租户，3 本人，4 本客户。 */
    @Schema(description = "数据范围：1 全部，2 本租户，3 本人，4 本客户")
    private Integer dataScope;

    /** 关联技师业务 ID（仅技师端绑定档案后返回）。 */
    @Schema(description = "关联技师业务 ID，仅技师端绑定档案后返回")
    private String technicianUid;
}
