package com.company.system.infra.security;

import com.company.system.application.security.AuditLog;
import com.company.system.application.security.CurrentActor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class JdbcAuditLog implements AuditLog {
    private final JdbcTemplate db;

    public JdbcAuditLog(JdbcTemplate db) {
        this.db = db;
    }

    @Override
    public void append(Entry event) {
        db.update("""
                INSERT INTO sys_audit(principal_type, principal_id, department_id, authorized_by, username,
                                      action, target, status, trace_id, detail)
                VALUES (?,?,?,?,?,?,?,?,?,?)
                """, event.principalType(), event.principalId(), event.departmentId(), event.authorizedBy(), event.username(),
                event.action(), event.target(), event.status(), event.traceId(), event.detail());
    }

    @Override
    public List<Entry> recent() {
        var actor = CurrentActor.require("audit.read");
        var departments = actor.departments("audit.read");
        var args = new MapSqlParameterSource()
                .addValue("allRows", actor.all("audit.read"))
                .addValue("self", actor.self("audit.read"))
                .addValue("actorId", actor.id())
                .addValue("departments", departments);
        String scope = ":allRows OR (:self AND principal_id = :actorId)";
        if (!departments.isEmpty()) scope += " OR department_id IN (:departments)";
        // 先按事件发生时的主体和部门过滤，再截取最近 200 条。
        String sql = "SELECT * FROM sys_audit WHERE " + scope + " ORDER BY id DESC LIMIT 200";
        return new NamedParameterJdbcTemplate(db).query(sql, args, (rs, row) ->
                new Entry(rs.getString("id"), rs.getTimestamp("occurred_at").toInstant(),
                        rs.getString("principal_type"), rs.getObject("principal_id", UUID.class),
                        rs.getObject("department_id", UUID.class), rs.getObject("authorized_by", UUID.class),
                        rs.getString("username"),
                        rs.getString("action"), rs.getString("target"), rs.getInt("status"),
                        rs.getString("trace_id"), rs.getString("detail")));
    }
}
