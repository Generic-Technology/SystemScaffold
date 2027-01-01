package com.company.system.api.demo;

import com.company.system.api.ApiRequest;

import java.util.UUID;

public record DeleteDemoRequest(UUID demoId) implements ApiRequest {
}
