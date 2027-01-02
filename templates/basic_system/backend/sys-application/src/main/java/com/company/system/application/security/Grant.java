package com.company.system.application.security;

import java.util.Set;
import java.util.UUID;

public record Grant(String scope, Set<UUID> departmentIds, Set<String> permissions) {
    public Grant {
        departmentIds = Set.copyOf(departmentIds);
        permissions = Set.copyOf(permissions);
    }

    boolean grants(String permission, String expectedScope) {
        return scope.equals(expectedScope) && permissions.contains(permission);
    }
}
