package com.company.system.application.security;

import java.util.UUID;

/** 同步 HTTP 请求内的变更摘要，只允许写入对象标识与脱敏后的字段说明。 */
public final class AuditTrail {
    public record Change(UUID target, String detail) {}

    private static final ThreadLocal<Change> CHANGE = new ThreadLocal<>();

    private AuditTrail() {}

    public static void change(UUID target, String detail) {
        CHANGE.set(new Change(target, detail));
    }

    public static Change current() { return CHANGE.get(); }
    public static void clear() { CHANGE.remove(); }
}
