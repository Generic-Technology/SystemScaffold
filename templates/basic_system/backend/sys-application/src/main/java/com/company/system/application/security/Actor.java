package com.company.system.application.security;

import com.company.system.domain.identity.Principal;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** 只合并授予同一权限的角色范围，避免跨角色扩大授权。 */
public record Actor(Principal principal, UUID departmentId, List<Grant> grants) {
    public Actor {
        Objects.requireNonNull(principal);
        Objects.requireNonNull(departmentId);
        grants = List.copyOf(grants);
    }

    public Actor(UUID id, String username, UUID departmentId, List<Grant> grants) {
        this(new Principal(Principal.Type.HUMAN, id, username, null), departmentId, grants);
    }

    public static Actor admin(UUID id, UUID departmentId) {
        return new Actor(id, "admin", departmentId, List.of(new Grant("ALL", Set.of(), Permissions.ADMIN)));
    }

    public UUID id() { return principal.id(); }
    public String username() { return principal.name(); }
    public String principalType() { return principal.type().name(); }
    public UUID authorizedBy() { return principal.authorizedBy(); }

    public boolean has(String permission) {
        return grants.stream().anyMatch(grant -> grant.permissions().contains(permission));
    }

    public boolean all(String permission) {
        return grants.stream().anyMatch(grant -> grant.grants(permission, "ALL"));
    }

    public boolean self(String permission) {
        return grants.stream().anyMatch(grant -> grant.grants(permission, "SELF"));
    }

    public Set<UUID> departments(String permission) {
        var ids = new HashSet<UUID>();
        for (Grant grant : grants) {
            if (grant.grants(permission, "DEPARTMENT")) ids.add(departmentId);
            if (grant.grants(permission, "CUSTOM")) ids.addAll(grant.departmentIds());
        }
        return Set.copyOf(ids);
    }

    public boolean allows(String permission, UUID ownerId, UUID rowDepartment) {
        return all(permission) || (self(permission) && id().equals(ownerId))
                || (rowDepartment != null && departments(permission).contains(rowDepartment));
    }
}
