package com.company.system.application.security;

public interface PasswordHasher {
    String hash(String password);
    boolean matches(String password, String hash);
}
