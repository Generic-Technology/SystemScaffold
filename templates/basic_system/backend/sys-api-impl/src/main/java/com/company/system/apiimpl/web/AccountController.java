package com.company.system.apiimpl.web;

import com.company.system.application.security.AuditLog;
import com.company.system.application.security.IdentityStore;
import com.company.system.application.security.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class AccountController {
    public record Login(String username, String password) {
        @Override public String toString() { return "Login[redacted]"; }
    }
    public record Password(String currentPassword, String newPassword) {
        @Override public String toString() { return "Password[redacted]"; }
    }
    public record Profile(UUID id, String username, String displayName, UUID departmentId, String departmentName,
                          String positionName, String organizationName, List<String> roles, List<String> permissions,
                          List<String> selfPermissions, String principalType, Instant expiresAt) {
        static Profile from(IdentityStore.Session session) {
            var actor = session.actor();
            var permissions = actor.grants().stream().flatMap(g -> g.permissions().stream()).distinct().sorted().toList();
            return new Profile(actor.id(), actor.username(), session.displayName(), actor.departmentId(),
                    session.departmentName(), session.positionName(), session.organizationName(), session.roles(),
                    permissions, permissions.stream().filter(p -> actor.allows(p, actor.id(), actor.departmentId())).toList(),
                    actor.principalType(), session.expiresAt());
        }
    }

    private final SessionService sessions;
    private final AuditLog audit;
    private final boolean secureCookie;

    public AccountController(SessionService sessions, AuditLog audit,
                             @Value("${app.cookie.secure:false}") boolean secureCookie) {
        this.sessions = sessions;
        this.audit = audit;
        this.secureCookie = secureCookie;
    }

    @PostMapping("/auth/login")
    public ResponseEntity<ApiEnvelope<Profile>> login(@RequestBody Login input, HttpServletRequest request) {
        request.setAttribute(AccessInterceptor.LOGIN_NAME, SessionService.normalize(input.username()));
        String token = sessions.login(input.username(), input.password());
        var session = sessions.authenticate(token);
        AccessInterceptor.bind(request, session);
        return withCookie(request, token, Profile.from(session));
    }

    @GetMapping("/auth/me")
    @RequiresPermission
    public ApiEnvelope<Profile> profile(HttpServletRequest request) {
        return ApiEnvelope.ok(Profile.from((IdentityStore.Session) request.getAttribute(AccessInterceptor.SESSION)));
    }

    @PostMapping("/auth/logout")
    @RequiresPermission
    public ResponseEntity<ApiEnvelope<Void>> logout(HttpServletRequest request) {
        sessions.logout(AccessInterceptor.cookie(request));
        return withCookie(request, "", null);
    }

    @PostMapping("/auth/password")
    @RequiresPermission
    public ResponseEntity<ApiEnvelope<Void>> password(@RequestBody Password input, HttpServletRequest request) {
        sessions.changePassword(input.currentPassword(), input.newPassword());
        return withCookie(request, "", null);
    }

    @GetMapping("/audit")
    @RequiresPermission("audit.read")
    public ApiEnvelope<List<AuditLog.Entry>> recent() {
        return ApiEnvelope.ok(audit.recent());
    }

    private <T> ResponseEntity<ApiEnvelope<T>> withCookie(HttpServletRequest request, String value, T body) {
        var cookie = ResponseCookie.from(AccessInterceptor.COOKIE, value)
                .httpOnly(true).secure(secureCookie || request.isSecure()).sameSite("Strict").path("/api")
                .maxAge(value.isEmpty() ? Duration.ZERO : SessionService.LIFETIME).build();
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie.toString()).body(ApiEnvelope.ok(body));
    }
}
