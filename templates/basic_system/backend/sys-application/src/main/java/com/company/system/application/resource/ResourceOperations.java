package com.company.system.application.resource;

import com.company.system.application.command.Command;
import com.company.system.application.query.Query;
import com.company.system.application.result.ApplicationResult;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ResourceOperations {
    private ResourceOperations() {}

    public record ListQuery() implements Query {}
    public record GetQuery(UUID id) implements Query {}
    public record CreateCommand(Map<String, Object> fields) implements Command {}
    public record UpdateCommand(UUID id, Map<String, Object> fields) implements Command {}
    public record DeleteCommand(UUID id) implements Command {}

    public record Row(UUID id, UUID ownerId, UUID departmentId, Instant updatedAt,
                      boolean editable, boolean deletable, Map<String, Object> values,
                      List<String> visibleFields) implements ApplicationResult {}
    public record Rows(List<Row> items) implements ApplicationResult {}
    public record Removed(UUID id) implements ApplicationResult {}
}
