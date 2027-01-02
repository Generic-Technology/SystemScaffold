package com.company.system.admin;

import com.company.system.application.exception.ForbiddenException;
import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.security.Actor;
import com.company.system.application.security.AuditTrail;
import com.company.system.application.security.CurrentActor;
import com.company.system.application.security.PasswordHasher;
import com.company.system.application.service.admin.AdminApplicationService.*;
import com.company.system.application.service.admin.impl.AdminApplicationServiceImpl;
import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.admin.Directory;
import com.company.system.domain.repository.admin.AdminRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminApplicationTest {
    private final UUID department = UUID.randomUUID();
    private final AdminRepository repository = mock(AdminRepository.class);
    private final PasswordHasher hasher = mock(PasswordHasher.class);
    private final AdminApplicationServiceImpl service = new AdminApplicationServiceImpl(repository, hasher);

    @BeforeEach
    void bind() {
        CurrentActor.bind(Actor.admin(UUID.randomUUID(), department));
    }

    @AfterEach
    void clear() {
        CurrentActor.clear();
        AuditTrail.clear();
    }

    @Test
    void managementRequiresPermissionEvenOutsideHttp() {
        CurrentActor.bind(new Actor(UUID.randomUUID(), "staff", department, List.of()));
        assertThrows(ForbiddenException.class, () -> service.directory(new DirectoryQuery()));
        assertThrows(ForbiddenException.class, () -> service.renameOrganization(new OrganizationCommand("测试")));
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsSelfParentDescendantAndUnknownParent() {
        var root = new Directory.Department(department, "总部", null);
        var child = new Directory.Department(UUID.randomUUID(), "分部", root.id());
        var leaf = new Directory.Department(UUID.randomUUID(), "小组", child.id());
        var tree = List.of(root, child, leaf);
        leaf.checkParent(tree);
        for (var parent : List.of(root.id(), leaf.id(), UUID.randomUUID())) {
            var moved = new Directory.Department(root.id(), root.name(), parent);
            assertThrows(DomainException.class, () -> moved.checkParent(tree));
        }
    }

    @Test
    void rejectsPrivilegedGrantsAndInconsistentScope() {
        for (var command : List.of(
                new RoleCommand(null, "角色", "ALL", List.of(), List.of("access.manage")),
                new RoleCommand(null, "角色", "SELF", List.of(), List.of("missing.field.cost")),
                new RoleCommand(null, "角色", "CUSTOM", List.of(), List.of("audit.read")),
                new RoleCommand(null, "角色", "DEPARTMENT", List.of(department), List.of("audit.read")),
                new RoleCommand(null, "角色", "CUSTOM", List.of(department, department), List.of("audit.read")))) {
            assertThrows(InvalidInputException.class, () -> service.saveRole(command));
        }
        verifyNoInteractions(repository);
        assertNull(AuditTrail.current());
    }

    @Test
    void onlyPersistsHashAndKeepsPasswordOutOfAudit() {
        var password = UUID.randomUUID().toString();
        var hash = UUID.randomUUID().toString();
        when(hasher.hash(password)).thenReturn(hash);
        var command = new UserCommand(null, "tester", " 测试 ", department, null, true, List.of(), password);
        var result = service.saveUser(command);
        verify(hasher).hash(password);
        var user = new Directory.User(result.id(), "tester", "测试", department, null, true, List.of(), false);
        verify(repository).saveUser(user, true, hash);
        assertEquals(result.id(), AuditTrail.current().target());
        assertFalse(command.toString().contains(password));
        assertFalse(AuditTrail.current().detail().contains(password));
        assertFalse(AuditTrail.current().detail().contains(hash));

        service.saveUser(new UserCommand(result.id(), "tester", "测试", department, null, true, List.of(), ""));
        verify(repository).saveUser(user, false, null);
        verifyNoMoreInteractions(hasher);
    }

    @Test
    void rejectsInvalidUsersBeforeHashing() {
        for (var command : List.of(
                new UserCommand(null, "tester", "测试", department, null, true, List.of(), null),
                new UserCommand(null, "Bad Name", "测试", department, null, true, List.of(), "invalid"),
                new UserCommand(null, "tester", "测试", null, null, true, List.of(), "invalid"),
                new UserCommand(null, "tester", "测试", department, null, null, List.of(), "invalid"))) {
            assertThrows(InvalidInputException.class, () -> service.saveUser(command));
        }
        verifyNoInteractions(repository, hasher);
    }
}
