package com.company.system.application.service.demo;

import java.util.Objects;
import java.util.UUID;

public record CreateDemoCommand(UUID demoId) {
    public CreateDemoCommand {
        Objects.requireNonNull(demoId, "demoId");
    }
}
