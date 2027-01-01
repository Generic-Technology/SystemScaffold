package com.company.system.apiimpl.web;

import org.slf4j.MDC;

public record ApiEnvelope<T>(String code, T data, String message, String traceId) {
    public static <T> ApiEnvelope<T> ok(T data) {
        return new ApiEnvelope<>("OK", data, "", MDC.get("traceId"));
    }

    static ApiEnvelope<Void> error(String code, String message) {
        return new ApiEnvelope<>(code, null, message, MDC.get("traceId"));
    }
}
