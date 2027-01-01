package com.company.system.application.service.demo;

import com.company.system.application.result.ApplicationResult;

import java.util.UUID;

public record CreateDemoResult(UUID demoId) implements ApplicationResult {
}
