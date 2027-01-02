package com.company.system.application.factory;

import java.util.Map;
import java.util.UUID;

public interface FactoryActions {
    record Result(UUID id, int version) {}

    Result apply(Map<String, Object> input);
}
