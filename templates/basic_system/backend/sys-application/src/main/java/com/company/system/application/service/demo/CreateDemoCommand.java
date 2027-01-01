package com.company.system.application.service.demo;

import com.company.system.application.command.Command;

public record CreateDemoCommand(String name, String description) implements Command {
}
