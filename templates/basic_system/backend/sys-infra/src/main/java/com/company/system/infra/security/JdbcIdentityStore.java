package com.company.system.infra.security;

import com.company.system.application.security.Actor;
import com.company.system.application.security.AuditLog;
import com.company.system.application.security.Grant;
import com.company.system.application.security.IdentityStore;
import com.company.system.application.security.PasswordHasher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public class JdbcIdentityStore implements IdentityStore {
    private final JdbcTemplate db;
    private final PasswordHasher passwords;
    private final AuditLog audit;

    public JdbcIdentityStore(JdbcTemplate db, PasswordHasher passwords, AuditLog audit) {
        this.db = db;
        this.passwords = passwords;
        this.audit = audit;
    }

    @Override
    @Transactional
    public void initialize(String initialPassword) {
        var admin = db.queryForObject("SELECT id, password_hash FROM sys_user WHERE built_in FOR UPDATE",
                (rs, n) -> new Credentials(rs.getObject("id", UUID.class), rs.getString("password_hash")));
        if (admin.hash() != null) return;
        if (initialPassword == null || initialPassword.isBlank()) {
            throw new IllegalStateException("首次启动请设置 APP_ADMIN_PASSWORD");
        }
        db.update("UPDATE sys_user SET password_hash = ?, enabled = true WHERE id = ?",
                passwords.hash(initialPassword), admin.id());
        audit.append(new AuditLog.Entry(null, null, "SYSTEM", null, null, null, "system", "BOOTSTRAP",
                admin.id().toString(), 200, UUID.randomUUID().toString(), "初始化系统管理员"));
    }

    @Override
    public boolean throttled(String username) {
        return Boolean.TRUE.equals(db.queryForObject("""
                SELECT count(*) >= 10 FROM (
                    SELECT status FROM sys_audit WHERE username = ? AND action = 'POST /api/auth/login'
                    AND status IN (200, 401) AND occurred_at > now() - interval '5 minutes' ORDER BY id DESC LIMIT 10
                ) attempts WHERE status = 401
                """, Boolean.class, username));
    }

    @Override
    public Optional<Credentials> credentials(String username) {
        return db.query("SELECT id, password_hash FROM sys_user WHERE username = ? AND enabled",
                (rs, n) -> new Credentials(rs.getObject("id", UUID.class), rs.getString("password_hash")),
                username).stream().findFirst();
    }

    @Override
    @Transactional
    public boolean issue(Credentials credentials, String tokenHash, Instant expiresAt) {
        // 哈希校验在锁外，发放会话时再次检查，防止并发停用或重置后用旧密码登录。
        var users = db.query("SELECT id FROM sys_user WHERE id = ? AND enabled AND password_hash = ? FOR UPDATE",
                (rs, n) -> rs.getObject("id", UUID.class), credentials.id(), credentials.hash());
        if (users.isEmpty()) return false;
        db.update("DELETE FROM sys_session WHERE expires_at <= now()");
        db.update("INSERT INTO sys_session(token_hash,user_id,expires_at) VALUES (?,?,?)",
                tokenHash, credentials.id(), Timestamp.from(expiresAt));
        return true;
    }

    @Override
    public Optional<Session> resolve(String tokenHash) {
        // 单条查询读取同一快照中的启用状态、角色、权限与范围。会话不缓存授权结果。
        return db.query("""
                SELECT u.id, u.username, u.display_name, u.department_id, d.name AS department,
                       p.name AS position, o.name AS organization, s.expires_at, r.name AS role, r.scope,
                       ARRAY(SELECT permission FROM sys_role_permission WHERE role_id = r.id) AS permissions,
                       ARRAY(SELECT department_id FROM sys_role_department WHERE role_id = r.id) AS departments
                FROM sys_session s JOIN sys_user u ON u.id = s.user_id
                JOIN sys_department d ON d.id = u.department_id
                CROSS JOIN sys_organization o
                LEFT JOIN sys_position p ON p.id = u.position_id
                LEFT JOIN sys_user_role ur ON ur.user_id = u.id
                LEFT JOIN sys_role r ON r.id = ur.role_id
                WHERE s.token_hash = ? AND s.expires_at > now() AND u.enabled
                ORDER BY r.name
                """, rs -> {
            if (!rs.next()) return Optional.empty();
            UUID id = rs.getObject("id", UUID.class);
            UUID departmentId = rs.getObject("department_id", UUID.class);
            String username = rs.getString("username");
            String displayName = rs.getString("display_name");
            String department = rs.getString("department");
            String position = rs.getString("position");
            String organization = rs.getString("organization");
            Instant expires = rs.getTimestamp("expires_at").toInstant();
            var grants = new ArrayList<Grant>();
            var roles = new ArrayList<String>();
            do {
                if (rs.getString("role") == null) continue;
                roles.add(rs.getString("role"));
                grants.add(new Grant(rs.getString("scope"),
                        Set.of((UUID[]) rs.getArray("departments").getArray()),
                        Set.of((String[]) rs.getArray("permissions").getArray())));
            } while (rs.next());
            return Optional.of(new Session(new Actor(id, username, departmentId, grants),
                    displayName, department, position, organization, roles, expires));
        }, tokenHash);
    }

    @Override
    public void revoke(String tokenHash) {
        db.update("DELETE FROM sys_session WHERE token_hash = ?", tokenHash);
    }

    @Override
    @Transactional
    public boolean changePassword(Credentials credentials, String newHash) {
        int count = db.update("UPDATE sys_user SET password_hash = ? WHERE id = ? AND password_hash = ? AND enabled",
                newHash, credentials.id(), credentials.hash());
        if (count != 1) return false;
        db.update("DELETE FROM sys_session WHERE user_id = ?", credentials.id());
        return true;
    }
}
