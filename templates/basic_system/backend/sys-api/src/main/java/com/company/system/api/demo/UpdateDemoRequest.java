package com.company.system.api.demo;

import com.company.system.api.ApiRequest;

import java.util.UUID;

public record UpdateDemoRequest(UUID demoId, String name, String description) implements ApiRequest {
}
