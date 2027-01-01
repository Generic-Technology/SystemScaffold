package com.company.system.api.demo;

import com.company.system.api.ApiResponse;

import java.util.UUID;

public record CreateDemoResponse(UUID demoId) implements ApiResponse {
}
