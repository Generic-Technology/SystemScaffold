package com.company.system.api.demo;

import com.company.system.api.ApiResponse;

import java.util.List;

public record ListDemosResponse(List<DemoResponse> items) implements ApiResponse {
}
