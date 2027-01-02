package com.company.system.api.resource;

import com.company.system.api.ApiRequest;
import com.company.system.api.ApiResponse;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ResourceMessages {
    private ResourceMessages() {}

    public record ListRequest() implements ApiRequest {}
    public record GetRequest(UUID id) implements ApiRequest {}
    public record CreateRequest(Map<String, Object> fields) implements ApiRequest {}
    public record UpdateRequest(UUID id, Map<String, Object> fields) implements ApiRequest {}
    public record DeleteRequest(UUID id) implements ApiRequest {}

    public record RowResponse(UUID id, UUID ownerId, UUID departmentId, Instant updatedAt,
                              boolean editable, boolean deletable, Map<String, Object> values,
                              List<String> visibleFields) implements ApiResponse {}
    public record ListResponse(List<RowResponse> items) implements ApiResponse {}
    public record DeleteResponse(UUID id) implements ApiResponse {}
}
