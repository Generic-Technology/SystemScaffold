package com.company.system.api.demo;

import com.company.system.api.ApiRequest;

public record CreateDemoRequest(String name, String description) implements ApiRequest {
}
