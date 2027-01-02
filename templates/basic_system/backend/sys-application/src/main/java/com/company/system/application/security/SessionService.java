package com.company.system.application.security;

import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.exception.UnauthorizedException;
import com.company.system.application.exception.LoginThrottledException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

public final class SessionService {
    public static final Duration LIFETIME = Duration.ofHours(8);
    private static final SecureRandom RANDOM = new SecureRandom();
    private final IdentityStore store;
    private final PasswordHasher passwords;
    private final String dummyHash;

    public SessionService(IdentityStore store, PasswordHasher passwords) {
        this.store = store;
        this.passwords = passwords;
        this.dummyHash = passwords.hash(token());
    }

    public static String normalize(String username) {
        String value = username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
        return value.matches("[a-z][a-z0-9._-]{0,63}") ? value : "";
    }

    public String login(String username, String password) {
        String name = normalize(username);
        if (name.isEmpty()) throw invalidLogin();
        if (store.throttled(name)) throw new LoginThrottledException();
        var credentials = store.credentials(name);
        boolean valid = passwords.matches(password, credentials.map(IdentityStore.Credentials::hash).orElse(dummyHash));
        if (!valid || credentials.isEmpty()) throw invalidLogin();

        String token = token();
        if (!store.issue(credentials.get(), digest(token), Instant.now().plus(LIFETIME))) throw invalidLogin();
        return token;
    }

    public IdentityStore.Session authenticate(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) throw new UnauthorizedException();
        return store.resolve(digest(token)).orElseThrow(UnauthorizedException::new);
    }

    public void logout(String token) {
        store.revoke(digest(token));
    }

    public void changePassword(String currentPassword, String newPassword) {
        var actor = CurrentActor.get();
        var credentials = store.credentials(actor.username()).orElseThrow(UnauthorizedException::new);
        if (!actor.id().equals(credentials.id()) || !passwords.matches(currentPassword, credentials.hash())) {
            throw new InvalidInputException("当前密码错误");
        }
        if (currentPassword.equals(newPassword)) throw new InvalidInputException("新密码与当前密码相同");
        if (!store.changePassword(credentials, passwords.hash(newPassword))) throw new UnauthorizedException();
        AuditTrail.change(actor.id(), "修改密码并撤销全部会话");
    }

    private static UnauthorizedException invalidLogin() {
        return new UnauthorizedException("账号或密码错误，连续失败请稍后再试");
    }

    private static String token() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String digest(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
