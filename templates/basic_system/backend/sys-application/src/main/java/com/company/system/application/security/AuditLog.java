package com.company.system.application.security;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AuditLog {
    record Entry(String id, Instant occurredAt, String principalType, UUID principalId, UUID departmentId, UUID authorizedBy,
                 String username, String action, String target, int status, String traceId, String detail) {}

    void append(Entry event);
    List<Entry> recent();
}
