package com.company.system.infra.security;

import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.security.PasswordHasher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public final class BCryptPasswords implements PasswordHasher {
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);

    @Override
    public String hash(String password) {
        if (!valid(password)) throw new InvalidInputException("密码需为 10 至 72 个 UTF-8 字节，不能全为空白");
        return encoder.encode(password);
    }

    @Override
    public boolean matches(String password, String hash) {
        return valid(password) && hash != null && encoder.matches(password, hash);
    }

    private static boolean valid(String password) {
        if (password == null || password.isBlank() || password.length() > 72 || password.indexOf(0) >= 0) return false;
        int length = password.getBytes(StandardCharsets.UTF_8).length;
        return length >= 10 && length <= 72;
    }
}
