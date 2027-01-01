package com.company.system.application.service.demo;

import com.company.system.application.result.ApplicationResult;

import java.util.UUID;

public record DeleteDemoResult(UUID id) implements ApplicationResult {
}
