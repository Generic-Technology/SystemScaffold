package com.company.system.application.service.admin.impl;

import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.security.AuditTrail;
import com.company.system.application.security.CurrentActor;
import com.company.system.application.security.PasswordHasher;
import com.company.system.application.security.Permissions;
import com.company.system.application.service.admin.AdminApplicationService;
import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.admin.Directory;
import com.company.system.domain.repository.admin.AdminRepository;

import java.util.UUID;
import java.util.function.Supplier;

public final class AdminApplicationServiceImpl implements AdminApplicationService {
    private final AdminRepository repository;
    private final PasswordHasher hasher;

    public AdminApplicationServiceImpl(AdminRepository repository, PasswordHasher hasher) {
        this.repository = repository;
        this.hasher = hasher;
    }

    @Override
    public DirectoryResult directory(DirectoryQuery query) {
        CurrentActor.require("access.manage");
        var directory = repository.directory();
        return new DirectoryResult(
                new Organization(directory.organization().id(), directory.organization().name()),
                directory.departments().stream().map(d -> new Department(d.id(), d.name(), d.parentId())).toList(),
                directory.positions().stream().map(p -> new Position(p.id(), p.name(), p.departmentId())).toList(),
                directory.users().stream().map(u -> new User(u.id(), u.username(), u.displayName(), u.departmentId(),
                        u.positionId(), u.enabled(), u.roleIds(), u.builtIn())).toList(),
                directory.roles().stream().map(r -> new Role(r.id(), r.name(), r.scope(), r.departmentIds(),
                        r.permissions(), r.builtIn())).toList());
    }

    @Override
    public SavedResult renameOrganization(OrganizationCommand command) {
        return change(() -> {
            UUID id = repository.renameOrganization(Directory.requiredName(command.name()));
            AuditTrail.change(id, "修改组织名称");
            return id;
        });
    }

    @Override
    public SavedResult saveDepartment(DepartmentCommand command) {
        return change(() -> {
            var item = new Directory.Department(idOrNew(command.id()), command.name(), command.parentId());
            repository.saveDepartment(item, command.id() == null);
            AuditTrail.change(item.id(), item.parentId() == null ? "一级部门" : "上级部门=" + item.parentId());
            return item.id();
        });
    }

    @Override
    public SavedResult savePosition(PositionCommand command) {
        return change(() -> {
            var item = new Directory.Position(idOrNew(command.id()), command.name(), command.departmentId());
            repository.savePosition(item, command.id() == null);
            AuditTrail.change(item.id(), "岗位所属部门=" + item.departmentId());
            return item.id();
        });
    }

    @Override
    public SavedResult saveUser(UserCommand command) {
        return change(() -> {
            if (command.enabled() == null) throw new InvalidInputException("请选择账号状态");
            var item = new Directory.User(idOrNew(command.id()), command.username(), command.displayName(),
                    command.departmentId(), command.positionId(), command.enabled(), command.roleIds(), false);
            boolean create = command.id() == null;
            boolean setPassword = command.password() != null && !command.password().isEmpty();
            if (create && !setPassword) throw new InvalidInputException("创建用户需要设置密码");
            repository.saveUser(item, create, setPassword ? hasher.hash(command.password()) : null);
            AuditTrail.change(item.id(), (item.enabled() ? "启用" : "停用")
                    + (setPassword ? (create ? "，设置初始密码" : "，重置密码") : "")
                    + "，部门=" + item.departmentId() + "，岗位=" + (item.positionId() == null ? "无" : item.positionId())
                    + "，角色=" + item.roleIds());
            return item.id();
        });
    }

    @Override
    public SavedResult saveRole(RoleCommand command) {
        return change(() -> {
            var item = new Directory.Role(idOrNew(command.id()), command.name(), command.scope(),
                    command.departmentIds(), command.permissions(), false);
            if (!Permissions.ASSIGNABLE.containsAll(item.permissions())) {
                throw new InvalidInputException("包含不可授予的权限");
            }
            for (String permission : item.permissions()) {
                String read = permission.substring(0, permission.indexOf('.')) + ".read";
                if (!item.permissions().contains(read)) {
                    throw new InvalidInputException("使用此权限需要同时授予 " + read);
                }
            }
            repository.saveRole(item, command.id() == null);
            AuditTrail.change(item.id(), "范围=" + item.scope() + "，部门=" + item.departmentIds()
                    + "，权限=" + item.permissions());
            return item.id();
        });
    }

    private static UUID idOrNew(UUID id) {
        return id == null ? UUID.randomUUID() : id;
    }

    private static SavedResult change(Supplier<UUID> operation) {
        CurrentActor.require("access.manage");
        try {
            return new SavedResult(operation.get());
        } catch (DomainException error) {
            throw new InvalidInputException(error.getMessage(), error);
        }
    }
}
