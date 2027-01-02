package com.company.system.infra.repository.admin;

import com.company.system.application.exception.NotFoundException;
import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.admin.Directory;
import com.company.system.domain.model.admin.Directory.*;
import com.company.system.domain.repository.admin.AdminRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

public final class JdbcAdminRepository implements AdminRepository {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate read;
    private final TransactionTemplate write;

    public JdbcAdminRepository(JdbcTemplate jdbc, PlatformTransactionManager transactions) {
        this.jdbc = jdbc;
        this.write = new TransactionTemplate(transactions);
        this.read = new TransactionTemplate(transactions);
        read.setReadOnly(true);
        read.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    }

    @Override
    public Directory directory() {
        // 整个目录取自同一快照，用户和角色不会引用另一个版本的部门或岗位。
        return read.execute(status -> new Directory(
                jdbc.queryForObject("SELECT id, name FROM sys_organization",
                        (rs, row) -> new Organization(rs.getObject("id", UUID.class), rs.getString("name"))),
                departments(),
                jdbc.query("SELECT id, name, department_id FROM sys_position ORDER BY name, id",
                        (rs, row) -> new Position(rs.getObject("id", UUID.class), rs.getString("name"),
                                rs.getObject("department_id", UUID.class))),
                users(), roles()));
    }

    private List<Department> departments() {
        return jdbc.query("SELECT id, name, parent_id FROM sys_department ORDER BY name, id",
                (rs, row) -> new Department(rs.getObject("id", UUID.class), rs.getString("name"),
                        rs.getObject("parent_id", UUID.class)));
    }

    private List<User> users() {
        return jdbc.query("""
                SELECT id, username, display_name, department_id, position_id, enabled, built_in,
                       ARRAY(SELECT role_id FROM sys_user_role WHERE user_id = u.id ORDER BY role_id) AS role_ids
                FROM sys_user u ORDER BY built_in DESC, username
                """, (rs, row) -> new User(rs.getObject("id", UUID.class), rs.getString("username"),
                rs.getString("display_name"), rs.getObject("department_id", UUID.class),
                rs.getObject("position_id", UUID.class), rs.getBoolean("enabled"),
                List.of((UUID[]) rs.getArray("role_ids").getArray()), rs.getBoolean("built_in")));
    }

    private List<Role> roles() {
        return jdbc.query("""
                SELECT id, name, scope, built_in,
                       ARRAY(SELECT department_id FROM sys_role_department WHERE role_id = r.id ORDER BY department_id) AS departments,
                       ARRAY(SELECT permission FROM sys_role_permission WHERE role_id = r.id ORDER BY permission) AS permissions
                FROM sys_role r ORDER BY built_in DESC, name
                """, (rs, row) -> new Role(rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("scope"),
                List.of((UUID[]) rs.getArray("departments").getArray()),
                List.of((String[]) rs.getArray("permissions").getArray()), rs.getBoolean("built_in")));
    }

    @Override
    public UUID renameOrganization(String name) {
        return jdbc.queryForObject("UPDATE sys_organization SET name = ? RETURNING id", UUID.class, name);
    }

    @Override
    public void saveDepartment(Department item, boolean create) {
        edit(() -> {
            if (item.parentId() != null) item.checkParent(departments());
            if (create) {
                jdbc.update("INSERT INTO sys_department (id, name, parent_id) VALUES (?, ?, ?)",
                        item.id(), item.name(), item.parentId());
            } else {
                requireUpdate(jdbc.update("UPDATE sys_department SET name = ?, parent_id = ? WHERE id = ?",
                        item.name(), item.parentId(), item.id()));
            }
        });
    }

    @Override
    public void savePosition(Position item, boolean create) {
        edit(() -> {
            if (create) {
                jdbc.update("INSERT INTO sys_position (id, name, department_id) VALUES (?, ?, ?)",
                        item.id(), item.name(), item.departmentId());
            } else {
                if (jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM sys_user WHERE position_id = ? AND department_id <> ?)",
                        Boolean.class, item.id(), item.departmentId())) {
                    throw new DomainException("岗位已分配用户，不能跨部门移动");
                }
                requireUpdate(jdbc.update("UPDATE sys_position SET name = ?, department_id = ? WHERE id = ?",
                        item.name(), item.departmentId(), item.id()));
            }
        });
    }

    @Override
    public void saveUser(User item, boolean create, String newPasswordHash) {
        edit(() -> {
            if (item.positionId() != null && !jdbc.queryForObject(
                    "SELECT EXISTS (SELECT 1 FROM sys_position WHERE id = ? AND department_id = ?)",
                    Boolean.class, item.positionId(), item.departmentId())) {
                throw new DomainException("岗位不属于所选部门");
            }
            if (create) {
                jdbc.update("""
                        INSERT INTO sys_user (id, username, display_name, department_id, position_id, enabled, password_hash)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """, item.id(), item.username(), item.displayName(), item.departmentId(),
                        item.positionId(), item.enabled(), newPasswordHash);
            } else {
                int rows = jdbc.update("""
                        UPDATE sys_user SET display_name = ?, department_id = ?, position_id = ?, enabled = ?,
                            password_hash = COALESCE(?, password_hash)
                        WHERE id = ? AND username = ? AND NOT built_in
                        """, item.displayName(), item.departmentId(), item.positionId(), item.enabled(),
                        newPasswordHash, item.id(), item.username());
                if (rows == 0 && jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM sys_user WHERE id = ?)",
                        Boolean.class, item.id())) {
                    throw new DomainException("不能修改内置用户或变更账号");
                }
                requireUpdate(rows);
                if (!item.enabled() || newPasswordHash != null) {
                    jdbc.update("DELETE FROM sys_session WHERE user_id = ?", item.id());
                }
                jdbc.update("DELETE FROM sys_user_role WHERE user_id = ?", item.id());
            }
            for (var roleId : item.roleIds()) {
                int rows = jdbc.update("""
                        INSERT INTO sys_user_role (user_id, role_id)
                        SELECT ?, id FROM sys_role WHERE id = ? AND NOT built_in
                        """, item.id(), roleId);
                if (rows != 1) throw new DomainException("角色不存在或为不可授予的内置角色");
            }
        });
    }

    @Override
    public void saveRole(Role item, boolean create) {
        edit(() -> {
            if (create) {
                jdbc.update("INSERT INTO sys_role (id, name, scope) VALUES (?, ?, ?)",
                        item.id(), item.name(), item.scope());
            } else {
                int rows = jdbc.update("UPDATE sys_role SET name = ?, scope = ? WHERE id = ? AND NOT built_in",
                        item.name(), item.scope(), item.id());
                if (rows == 0 && jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM sys_role WHERE id = ?)",
                        Boolean.class, item.id())) {
                    throw new DomainException("不能修改内置角色");
                }
                requireUpdate(rows);
                jdbc.update("DELETE FROM sys_role_permission WHERE role_id = ?", item.id());
                jdbc.update("DELETE FROM sys_role_department WHERE role_id = ?", item.id());
            }
            for (var permission : item.permissions()) {
                jdbc.update("INSERT INTO sys_role_permission (role_id, permission) VALUES (?, ?)", item.id(), permission);
            }
            for (var department : item.departmentIds()) {
                jdbc.update("INSERT INTO sys_role_department (role_id, department_id) VALUES (?, ?)", item.id(), department);
            }
        });
    }

    private void edit(Runnable changes) {
        try {
            write.executeWithoutResult(status -> {
                // 单企业以组织行锁串行化目录修改，锁定后再校验父链和岗位归属。
                jdbc.queryForObject("SELECT id FROM sys_organization FOR UPDATE", UUID.class);
                changes.run();
            });
        } catch (DuplicateKeyException duplicate) {
            throw new DomainException("名称或账号已存在");
        } catch (DataIntegrityViolationException invalid) {
            throw new DomainException("请检查目录字段和关联的部门、岗位或角色");
        }
    }

    private static void requireUpdate(int rows) {
        if (rows == 0) throw new NotFoundException("目录记录不存在或已删除");
    }
}
