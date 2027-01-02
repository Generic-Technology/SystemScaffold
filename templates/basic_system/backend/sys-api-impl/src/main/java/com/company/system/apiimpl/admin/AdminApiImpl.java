package com.company.system.apiimpl.admin;

import com.company.system.api.admin.AdminApi;
import com.company.system.application.service.admin.AdminApplicationService;
import com.company.system.application.service.admin.AdminApplicationService.*;

public final class AdminApiImpl implements AdminApi {
    private final AdminApplicationService service;

    public AdminApiImpl(AdminApplicationService service) {
        this.service = service;
    }

    @Override
    public DirectoryResponse directory(DirectoryRequest request) {
        var directory = service.directory(new DirectoryQuery());
        return new DirectoryResponse(
                new Organization(directory.organization().id(), directory.organization().name()),
                directory.departments().stream().map(d -> new Department(d.id(), d.name(), d.parentId())).toList(),
                directory.positions().stream().map(p -> new Position(p.id(), p.name(), p.departmentId())).toList(),
                directory.users().stream().map(u -> new User(u.id(), u.username(), u.displayName(), u.departmentId(),
                        u.positionId(), u.enabled(), u.roleIds(), u.builtIn())).toList(),
                directory.roles().stream().map(r -> new Role(r.id(), r.name(), r.scope(), r.departmentIds(),
                        r.permissions(), r.builtIn())).toList());
    }

    @Override
    public SavedResponse renameOrganization(OrganizationRequest request) {
        return new SavedResponse(service.renameOrganization(new OrganizationCommand(request.name())).id());
    }

    @Override
    public SavedResponse saveDepartment(DepartmentRequest request) {
        var input = request.input();
        return new SavedResponse(service.saveDepartment(new DepartmentCommand(request.id(), input.name(),
                input.parentId())).id());
    }

    @Override
    public SavedResponse savePosition(PositionRequest request) {
        var input = request.input();
        return new SavedResponse(service.savePosition(new PositionCommand(request.id(), input.name(),
                input.departmentId())).id());
    }

    @Override
    public SavedResponse saveUser(UserRequest request) {
        var input = request.input();
        return new SavedResponse(service.saveUser(new UserCommand(request.id(), input.username(), input.displayName(),
                input.departmentId(), input.positionId(), input.enabled(), input.roleIds(), input.password())).id());
    }

    @Override
    public SavedResponse saveRole(RoleRequest request) {
        var input = request.input();
        return new SavedResponse(service.saveRole(new RoleCommand(request.id(), input.name(), input.scope(),
                input.departmentIds(), input.permissions())).id());
    }
}
