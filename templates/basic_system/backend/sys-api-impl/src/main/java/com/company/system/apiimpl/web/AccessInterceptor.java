package com.company.system.apiimpl.web;

import com.company.system.application.exception.ForbiddenException;
import com.company.system.application.exception.UnauthorizedException;
import com.company.system.application.security.Actor;
import com.company.system.application.security.AuditLog;
import com.company.system.application.security.AuditTrail;
import com.company.system.application.security.CurrentActor;
import com.company.system.application.security.IdentityStore;
import com.company.system.application.security.SessionService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;
import java.util.Set;

@Component
public final class AccessInterceptor implements HandlerInterceptor {
    static final String COOKIE = "app_session";
    static final String SESSION = IdentityStore.Session.class.getName();
    static final String LOGIN_NAME = "attemptedUsername";
    private static final String AUDITED = AccessInterceptor.class.getName() + ".audited";
    private final SessionService sessions;
    private final AuditLog audit;

    public AccessInterceptor(SessionService sessions, AuditLog audit) {
        this.sessions = sessions;
        this.audit = audit;
    }

    static String cookie(HttpServletRequest request) {
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (COOKIE.equals(cookie.getName())) return cookie.getValue();
            }
        }
        return null;
    }

    static void bind(HttpServletRequest request, IdentityStore.Session session) {
        CurrentActor.bind(session.actor());
        request.setAttribute(SESSION, session);
    }

    private static String route(HttpServletRequest request) {
        return String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        response.setHeader("Cache-Control", "no-store");
        String method = request.getMethod();
        String path = route(request);
        if (path.equals("/api/health") && method.equals("GET")) return true;
        try {
            boolean login = path.equals("/api/auth/login") && method.equals("POST");
            if (!login) bind(request, sessions.authenticate(cookie(request)));
            if (!Set.of("GET", "HEAD", "OPTIONS").contains(method)
                    && (!"XMLHttpRequest".equals(request.getHeader("X-Requested-With"))
                    || "cross-site".equals(request.getHeader("Sec-Fetch-Site")))) {
                throw new ForbiddenException();
            }
            if (login) return true;
            if (!(handler instanceof HandlerMethod endpoint)) throw new ForbiddenException();
            var required = endpoint.getMethodAnnotation(RequiresPermission.class);
            if (required == null) required = endpoint.getBeanType().getAnnotation(RequiresPermission.class);
            if (required == null) throw new ForbiddenException();
            if (!required.value().isEmpty()) CurrentActor.require(required.value());
            return true;
        } catch (RuntimeException failure) {
            // preHandle 抛出异常时，Spring 不会调用本拦截器的 afterCompletion。
            finish(request, failure instanceof UnauthorizedException ? 401 :
                    failure instanceof ForbiddenException ? 403 : 500);
            throw failure;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        finish(request, ex == null ? response.getStatus() : 500);
    }

    private void finish(HttpServletRequest request, int status) {
        try {
            if (request.getAttribute(AUDITED) == null) record(request, status);
        } finally {
            CurrentActor.clear();
            AuditTrail.clear();
        }
    }

    /** 在业务事务提交前写入成功事件，失败时由请求结束逻辑记录错误。 */
    public void record(HttpServletRequest request, int status) {
        String path = route(request);
        if (path.equals("/api/health") || (path.equals("/api/auth/me") && status == 401)) return;
        var session = (IdentityStore.Session) request.getAttribute(SESSION);
        Actor actor = session == null ? null : session.actor();
        var change = status < 400 ? AuditTrail.current() : null;
        String username = (String) request.getAttribute(LOGIN_NAME);
        String target = path;
        if (request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> params
                && params.get("id") instanceof String id && id.matches("[0-9a-fA-F-]{36}")) target = id;
        String detail = status < 400 ? "成功" : status == 401 ? "认证失败" :
                status == 403 ? "拒绝访问" : "请求失败";
        audit.append(new AuditLog.Entry(null, null, actor == null ? "HUMAN" : actor.principalType(),
                actor == null ? null : actor.id(), actor == null ? null : actor.departmentId(),
                actor == null ? null : actor.authorizedBy(),
                actor != null ? actor.username() : username == null || username.isEmpty() ? "匿名" : username,
                request.getMethod() + " " + path, change == null ? target : change.target().toString(),
                status, MDC.get("traceId"), change == null ? detail : change.detail()));
    }

    public void committed(HttpServletRequest request) {
        request.setAttribute(AUDITED, Boolean.TRUE);
    }
}
