package com.company.system.application.security;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IdentityStore {
    record Credentials(UUID id, String hash) {
        @Override public String toString() { return "Credentials[id=" + id + "]"; }
    }
    record Session(Actor actor, String displayName, String departmentName, String positionName,
                   String organizationName, List<String> roles, Instant expiresAt) {}

    void initialize(String initialPassword);
    boolean throttled(String username);
    Optional<Credentials> credentials(String username);
    boolean issue(Credentials credentials, String tokenHash, Instant expiresAt);
    Optional<Session> resolve(String tokenHash);
    void revoke(String tokenHash);
    boolean changePassword(Credentials credentials, String newHash);
}
