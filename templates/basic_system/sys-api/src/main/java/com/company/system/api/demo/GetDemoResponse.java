package com.company.system.api.demo;

import java.util.UUID;

public record GetDemoResponse(UUID demoId, int itemCount) {
}
