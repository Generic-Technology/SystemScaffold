package com.company.system.application.service.demo;

import java.util.Objects;
import java.util.UUID;

public record GetDemoQuery(UUID demoId) {
    public GetDemoQuery {
        Objects.requireNonNull(demoId, "demoId");
    }
}
