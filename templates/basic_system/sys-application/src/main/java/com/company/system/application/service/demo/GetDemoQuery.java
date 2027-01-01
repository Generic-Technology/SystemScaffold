package com.company.system.application.service.demo;

import com.company.system.application.query.Query;

import java.util.Objects;
import java.util.UUID;

public record GetDemoQuery(UUID demoId) implements Query {
    public GetDemoQuery {
        Objects.requireNonNull(demoId, "demoId");
    }
}
