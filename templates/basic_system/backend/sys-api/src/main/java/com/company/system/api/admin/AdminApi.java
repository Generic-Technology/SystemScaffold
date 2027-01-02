package com.company.system.api.admin;

import com.company.system.api.Api;
import com.company.system.api.ApiRequest;
import com.company.system.api.ApiResponse;

import java.util.List;
import java.util.UUID;

public interface AdminApi extends Api {
    DirectoryResponse directory(DirectoryRequest request);
    SavedResponse renameOrganization(OrganizationRequest request);
    SavedResponse saveDepartment(DepartmentRequest request);
    SavedResponse savePosition(PositionRequest request);
    SavedResponse saveUser(UserRequest request);
    SavedResponse saveRole(RoleRequest request);

    record DirectoryRequest() implements ApiRequest {}
    record OrganizationRequest(String name) implements ApiRequest {}

    // ID 仅来自更新路径。请求体不接受 id、builtIn 或密码哈希。
    record DepartmentRequest(UUID id, DepartmentInput input) implements ApiRequest {}
    record PositionRequest(UUID id, PositionInput input) implements ApiRequest {}
    record UserRequest(UUID id, UserInput input) implements ApiRequest {}
    record RoleRequest(UUID id, RoleInput input) implements ApiRequest {}
    record DepartmentInput(String name, UUID parentId) {}
    record PositionInput(String name, UUID departmentId) {}
    record UserInput(String username, String displayName, UUID departmentId, UUID positionId,
                     Boolean enabled, List<UUID> roleIds, String password) {
        @Override
        public String toString() {
            return "UserInput[redacted]";
        }
    }
    record RoleInput(String name, String scope, List<UUID> departmentIds, List<String> permissions) {}

    record SavedResponse(UUID id) implements ApiResponse {}
    record DirectoryResponse(Organization organization, List<Department> departments, List<Position> positions,
                             List<User> users, List<Role> roles) implements ApiResponse {}
    record Organization(UUID id, String name) {}
    record Department(UUID id, String name, UUID parentId) {}
    record Position(UUID id, String name, UUID departmentId) {}
    record User(UUID id, String username, String displayName, UUID departmentId, UUID positionId,
                boolean enabled, List<UUID> roleIds, boolean builtIn) {}
    record Role(UUID id, String name, String scope, List<UUID> departmentIds,
                List<String> permissions, boolean builtIn) {}
}
