package com.company.system.application.service.demo;

import com.company.system.application.command.Command;

import java.util.UUID;

public record UpdateDemoCommand(UUID demoId, String name, String description) implements Command {
}
