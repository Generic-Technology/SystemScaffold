package com.company.system.application.service.admin;

import com.company.system.application.command.Command;
import com.company.system.application.query.Query;
import com.company.system.application.result.ApplicationResult;
import com.company.system.application.service.ApplicationService;

import java.util.List;
import java.util.UUID;

public interface AdminApplicationService extends ApplicationService {
    DirectoryResult directory(DirectoryQuery query);
    SavedResult renameOrganization(OrganizationCommand command);
    SavedResult saveDepartment(DepartmentCommand command);
    SavedResult savePosition(PositionCommand command);
    SavedResult saveUser(UserCommand command);
    SavedResult saveRole(RoleCommand command);

    record DirectoryQuery() implements Query {}
    record OrganizationCommand(String name) implements Command {}
    record DepartmentCommand(UUID id, String name, UUID parentId) implements Command {}
    record PositionCommand(UUID id, String name, UUID departmentId) implements Command {}
    record UserCommand(UUID id, String username, String displayName, UUID departmentId, UUID positionId,
                       Boolean enabled, List<UUID> roleIds, String password) implements Command {
        @Override
        public String toString() {
            return "UserCommand[id=" + id + "]";
        }
    }
    record RoleCommand(UUID id, String name, String scope, List<UUID> departmentIds,
                       List<String> permissions) implements Command {}

    record SavedResult(UUID id) implements ApplicationResult {}
    record DirectoryResult(Organization organization, List<Department> departments, List<Position> positions,
                           List<User> users, List<Role> roles) implements ApplicationResult {}
    record Organization(UUID id, String name) {}
    record Department(UUID id, String name, UUID parentId) {}
    record Position(UUID id, String name, UUID departmentId) {}
    record User(UUID id, String username, String displayName, UUID departmentId, UUID positionId,
                boolean enabled, List<UUID> roleIds, boolean builtIn) {}
    record Role(UUID id, String name, String scope, List<UUID> departmentIds,
                List<String> permissions, boolean builtIn) {}
}
