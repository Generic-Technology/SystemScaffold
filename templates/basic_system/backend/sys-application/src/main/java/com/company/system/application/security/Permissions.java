package com.company.system.application.security;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class Permissions {
    private Permissions() {}

    public static final Set<String> ASSIGNABLE = Set.of("demo.read", "demo.create", "demo.update",
            "demo.delete", "demo.cost", "demo.profit", "audit.read");
    public static final Set<String> ADMIN = Stream.concat(ASSIGNABLE.stream(), Stream.of("access.manage"))
            .collect(Collectors.toUnmodifiableSet());
}
