package com.fixguild.common.interceptor;

import cn.hutool.core.util.StrUtil;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpUtil;
import com.fixguild.common.auth.AuthConstants;
import com.fixguild.common.auth.AuthWhitelist;
import com.fixguild.common.auth.LoginContext;
import com.fixguild.common.auth.LoginUser;
import com.fixguild.common.enums.ClientCode;
import com.fixguild.common.enums.ErrorCode;
import com.fixguild.common.exception.BusinessException;
import com.fixguild.common.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Sa-Token 鉴权拦截器。
 *
 * <p>负责校验登录态、校验登录端、写入租户/登录用户上下文、续期，并在请求结束后清理线程变量。</p>
 *
 * @author litanyu
 * @since 2026-11-23
 */
@Component
@RequiredArgsConstructor
public class SaTokenAuthInterceptor implements HandlerInterceptor {

    private final AuthWhitelist authWhitelist;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 防御式清理，避免容器线程复用导致上下文串数据
        TenantContext.clear();
        LoginContext.clear();
        MDC.remove(AuthConstants.MDC_TENANT_ID);
        MDC.remove(AuthConstants.MDC_USER_CODE);
        MDC.remove(AuthConstants.MDC_CLIENT_CODE);

        if (CorsUtils.isPreFlightRequest(request)) {
            return true;
        }
        if (authWhitelist.matches(request.getRequestURI())) {
            return true;
        }

        StpUtil.checkLogin();

        String clientCodeHeader = request.getHeader(AuthConstants.HEADER_CLIENT_CODE);
        ClientCode clientCode = ClientCode.fromCode(clientCodeHeader);
        if (clientCode == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "client-code 不合法");
        }
        if (!clientCode.getCode().equals(StpUtil.getLoginDeviceType())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "登录端不匹配");
        }

        SaSession tokenSession = StpUtil.getTokenSession();
        String tenantId = asString(tokenSession.get(AuthConstants.SESSION_TENANT_ID));
        if (StrUtil.isBlank(tenantId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "登录会话缺少租户信息");
        }

        Long userId = asLong(tokenSession.get(AuthConstants.SESSION_USER_ID));
        String userCode = String.valueOf(StpUtil.getLoginId());
        String userUid = asString(tokenSession.get(AuthConstants.SESSION_USER_UID));
        String username = asString(tokenSession.get(AuthConstants.SESSION_USERNAME));
        String nickname = asString(tokenSession.get(AuthConstants.SESSION_NICKNAME));
        Integer dataScope = asInteger(tokenSession.get(AuthConstants.SESSION_DATA_SCOPE));
        Long technicianId = asLong(tokenSession.get(AuthConstants.SESSION_TECHNICIAN_ID));

        TenantContext.set(tenantId);
        LoginContext.set(new LoginUser(
                userId, userCode, userUid, tenantId, clientCode.getCode(),
                username, nickname, dataScope, technicianId));

        MDC.put(AuthConstants.MDC_TENANT_ID, tenantId);
        MDC.put(AuthConstants.MDC_USER_CODE, userCode);
        MDC.put(AuthConstants.MDC_CLIENT_CODE, clientCode.getCode());

        if (StpUtil.getTokenTimeout() < AuthConstants.RENEW_THRESHOLD_SECONDS) {
            StpUtil.renewTimeout(AuthConstants.TOKEN_TIMEOUT_SECONDS);
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        TenantContext.clear();
        LoginContext.clear();
        MDC.remove(AuthConstants.MDC_TENANT_ID);
        MDC.remove(AuthConstants.MDC_USER_CODE);
        MDC.remove(AuthConstants.MDC_CLIENT_CODE);
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        String text = StrUtil.trim(String.valueOf(value));
        return StrUtil.isBlank(text) ? null : Long.valueOf(text);
    }

    private Integer asInteger(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        String text = StrUtil.trim(String.valueOf(value));
        return StrUtil.isBlank(text) ? null : Integer.valueOf(text);
    }
}
