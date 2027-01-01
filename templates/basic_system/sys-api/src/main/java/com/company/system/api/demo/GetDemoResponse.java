package com.company.system.api.demo;

import com.company.system.api.ApiResponse;

import java.util.UUID;

public record GetDemoResponse(UUID demoId, int itemCount) implements ApiResponse {
}
