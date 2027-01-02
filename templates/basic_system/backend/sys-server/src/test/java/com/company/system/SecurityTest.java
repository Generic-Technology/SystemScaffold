package com.company.system;

import com.company.system.apiimpl.web.AccessInterceptor;
import com.company.system.apiimpl.web.RequiresPermission;
import com.company.system.application.exception.ForbiddenException;
import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.exception.UnauthorizedException;
import com.company.system.application.exception.LoginThrottledException;
import com.company.system.application.security.*;
import com.company.system.domain.identity.Principal;
import com.company.system.infra.security.BCryptPasswords;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SecurityTest {
    private final UUID id = UUID.randomUUID();
    private final UUID department = UUID.randomUUID();
    private final IdentityStore store = mock(IdentityStore.class);
    private final PasswordHasher passwords = mock(PasswordHasher.class);
    private final AuditLog audit = mock(AuditLog.class);

    @AfterEach
    void clear() {
        CurrentActor.clear();
        AuditTrail.clear();
    }

    @Test
    void passwordLimitsUseUtf8BytesAndDoNotTruncate() {
        var hasher = new BCryptPasswords();
        String valid = "字".repeat(24);
        String hash = hasher.hash(valid);
        assertNotEquals(valid, hash);
        assertTrue(hasher.matches(valid, hash));
        assertFalse(hasher.matches(valid + "a", hash));
        for (var invalid : List.of(valid + "a", "a".repeat(9), " ".repeat(20), "abc\0".repeat(4))) {
            assertThrows(InvalidInputException.class, () -> hasher.hash(invalid));
        }
    }

    @Test
    void throttledOrChangedAccountCannotStartSession() {
        var service = new SessionService(store, passwords);
        when(store.throttled("staff")).thenReturn(true, false);
        var credentials = new IdentityStore.Credentials(id, "stored");
        when(store.credentials("staff")).thenReturn(Optional.of(credentials));
        when(passwords.matches("password", credentials.hash())).thenReturn(true);
        assertThrows(LoginThrottledException.class, () -> service.login(" Staff ", "password"));
        verify(store, never()).credentials(any());
        when(store.issue(eq(credentials), anyString(), any())).thenReturn(false);
        assertThrows(UnauthorizedException.class, () -> service.login("staff", "password"));
        verify(store).issue(eq(credentials), matches("[0-9a-f]{64}"), any());
    }

    @Test
    void rawTokenNeverGoesToStore() {
        var service = new SessionService(store, passwords);
        var credentials = new IdentityStore.Credentials(id, "hash");
        when(store.credentials("staff")).thenReturn(Optional.of(credentials));
        when(passwords.matches("password", credentials.hash())).thenReturn(true);
        when(store.issue(eq(credentials), anyString(), any())).thenReturn(true);
        String token = service.login("staff", "password");
        var hash = ArgumentCaptor.forClass(String.class);
        verify(store).issue(eq(credentials), hash.capture(), any());
        assertNotEquals(hash.getValue(), token);
        assertThrows(UnauthorizedException.class, () -> service.authenticate(token));
        verify(store).resolve(hash.getValue());
        service.logout(token);
        verify(store).revoke(hash.getValue());
    }

    static class Example {
        public void missing() {}
        @RequiresPermission("sample.read")
        public void read() {}
    }

    @Test
    void unannotatedHandlerDeniedAndThreadCleared() throws Exception {
        var interceptor = new AccessInterceptor(new SessionService(store, passwords), audit);
        var request = requestFor(Actor.admin(id, department));
        var response = new MockHttpServletResponse();
        var endpoint = new HandlerMethod(new Example(), "missing");
        assertThrows(ForbiddenException.class, () -> interceptor.preHandle(request, response, endpoint));
        assertThrows(UnauthorizedException.class, CurrentActor::get);
        verify(audit).append(argThat(entry -> entry.status() == 403 && id.equals(entry.principalId())));
    }

    @Test
    void agentCarriesSeparateGrantorAndCannotInheritHumanAccess() throws Exception {
        UUID grantor = UUID.randomUUID();
        assertThrows(NullPointerException.class, () -> new Principal(Principal.Type.AGENT, id, "bot", null));
        var agent = new Actor(new Principal(Principal.Type.AGENT, id, "bot", grantor), department,
                List.of(new Grant("SELF", Set.of(), Set.of("sample.read"))));
        assertFalse(agent.allows("sample.read", grantor, department));
        var request = requestFor(agent);
        var response = new MockHttpServletResponse();
        var endpoint = new HandlerMethod(new Example(), "read");
        var interceptor = new AccessInterceptor(new SessionService(store, passwords), audit);
        assertTrue(interceptor.preHandle(request, response, endpoint));
        assertEquals(agent, CurrentActor.get());
        interceptor.afterCompletion(request, response, endpoint, null);
        verify(audit).append(argThat(entry -> entry.principalType().equals("AGENT")
                && entry.principalId().equals(id) && entry.authorizedBy().equals(grantor)));
        assertThrows(UnauthorizedException.class, CurrentActor::get);
        assertNull(AuditTrail.current());
    }

    private MockHttpServletRequest requestFor(Actor actor) {
        var session = new IdentityStore.Session(actor, "示例", "总部", null, "企业", List.of(), Instant.MAX);
        when(store.resolve(anyString())).thenReturn(Optional.of(session));
        var request = new MockHttpServletRequest("GET", "/api/example");
        request.setCookies(new Cookie("app_session", "A".repeat(43)));
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/example");
        return request;
    }
}
