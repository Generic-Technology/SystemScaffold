package com.company.system.application.service.demo;

import com.company.system.application.result.ApplicationResult;

import java.util.UUID;

public record GetDemoResult(UUID demoId, int itemCount) implements ApplicationResult {
}
