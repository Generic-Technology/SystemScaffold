package com.company.system.application.service.demo;

import com.company.system.application.command.Command;

import java.util.Objects;
import java.util.UUID;

public record CreateDemoCommand(UUID demoId) implements Command {
    public CreateDemoCommand {
        Objects.requireNonNull(demoId, "demoId");
    }
}
