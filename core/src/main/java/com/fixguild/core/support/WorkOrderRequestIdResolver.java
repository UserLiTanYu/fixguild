package com.fixguild.core.support;

import cn.hutool.core.util.StrUtil;
import com.fixguild.common.enums.ErrorCode;
import com.fixguild.common.exception.BusinessException;

/**
 * 工单写命令请求幂等 ID 解析器。
 *
 * <p>优先使用 {@code X-Request-Id} 请求头，未传时回退请求体中的 {@code requestId}；
 * 若两者同时传入但不一致，则直接拒绝，防止调用方误用。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
public final class WorkOrderRequestIdResolver {

    /** 幂等 ID 最大长度，与 work_order_command.request_id 列长一致。 */
    private static final int MAX_REQUEST_ID_LENGTH = 64;

    private WorkOrderRequestIdResolver() {
    }

    /**
     * 解析并校验请求幂等 ID。
     *
     * @param headerRequestId 请求头 X-Request-Id
     * @param bodyRequestId   请求体 requestId
     * @return 校验通过的幂等 ID
     */
    public static String resolve(String headerRequestId, String bodyRequestId) {
        String header = StrUtil.trim(headerRequestId);
        String body = StrUtil.trim(bodyRequestId);
        if (StrUtil.isNotBlank(header) && StrUtil.isNotBlank(body) && !header.equals(body)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请求头 X-Request-Id 与请求体 requestId 不一致");
        }
        String resolved = StrUtil.isNotBlank(header) ? header : body;
        if (StrUtil.isBlank(resolved)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少请求幂等 ID（X-Request-Id）");
        }
        if (resolved.length() > MAX_REQUEST_ID_LENGTH) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请求幂等 ID 长度不能超过 64");
        }
        return resolved;
    }
}
