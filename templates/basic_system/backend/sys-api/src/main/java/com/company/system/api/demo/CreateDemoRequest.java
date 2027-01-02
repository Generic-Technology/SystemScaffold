package com.company.system.api.demo;

import com.company.system.api.ApiRequest;

public record CreateDemoRequest(DemoFields fields) implements ApiRequest {
}
