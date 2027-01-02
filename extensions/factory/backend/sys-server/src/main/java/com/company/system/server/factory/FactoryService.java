package com.company.system.server.factory;

import com.company.system.application.exception.ConflictException;
import com.company.system.application.exception.NotFoundException;
import com.company.system.application.factory.FactoryActions;
import com.company.system.application.factory.FactoryQuery;
import com.company.system.application.security.Actor;
import com.company.system.application.security.AuditTrail;
import com.company.system.application.security.CurrentActor;
import com.company.system.server.factory.FactoryData.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
public class FactoryService implements FactoryQuery, FactoryActions {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate db;

    public FactoryService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.db = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> board() {
        return snapshot(new Access(CurrentActor.require("factory.read"), false));
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ, propagation = Propagation.REQUIRES_NEW)
    public Map<String, Object> forAssistant() {
        CurrentActor.require("factory.ask");
        return snapshot(new Access(CurrentActor.require("factory.read"), true));
    }

    private Map<String, Object> snapshot(Access access) {
        var today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        return new FactoryBoard(access.actor(), today, lines(access, null)).build(materials(access), history(access));
    }

    @Override
    @Transactional
    public Result apply(Map<String, Object> input) {
        var actor = CurrentActor.require("factory.read");
        var request = FactoryWorkflow.Request.parse(input);
        // 与全量导入共享事务锁。取得锁后按当前版本、当前快照重新判断，防止审批覆盖并发变更。
        jdbc.execute("SELECT pg_advisory_xact_lock(7612027)");
        var line = lines(new Access(actor, false), request.id()).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("订单行不存在或所属快照已替换"));
        var state = request.change(actor, line);
        int version = line.version() + 1;
        try {
            jdbc.update("""
                    INSERT INTO factory_event (id, line_id, version, action, actor_id, actor_name, from_stage, to_stage,
                                               progress, assignee, planned_on, approval, issue, note)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, UUID.randomUUID(), line.id(), version, request.action(), actor.id(), actor.username(),
                    line.state().stage(), state.stage(), state.progress(), state.assignee(), state.plannedOn(),
                    state.approval(), state.issue(), request.note());
        } catch (DuplicateKeyException duplicate) {
            throw new ConflictException("此版本已处理，请刷新后重试");
        }
        jdbc.update("UPDATE factory_batch SET revision = revision + 1 WHERE id = ?", line.batchId());
        AuditTrail.change(line.id(), "订单跟单 " + request.action() + "，版本 " + version);
        return new Result(line.id(), version);
    }

    // 权限范围在数据库过滤，同时检查库存所属批次。不同权限的范围独立计算。
    private record Access(Actor actor, boolean assistant) {
        String scope(String alias) {
            String read = condition(alias, "read");
            return assistant ? read + " AND " + condition(alias, "ask") : read;
        }

        private String condition(String alias, String key) {
            String department = actor.departments("factory." + key).isEmpty() ? ""
                    : " OR " + alias + ".department_id IN (:" + key + "Depts)";
            return "(:" + key + "All OR (:" + key + "Self AND " + alias + ".owner_id = :actor)" + department + ")";
        }

        MapSqlParameterSource params() {
            var params = new MapSqlParameterSource().addValue("actor", actor.id());
            for (var key : List.of("read", "ask")) {
                params.addValue(key + "All", actor.all("factory." + key))
                        .addValue(key + "Self", actor.self("factory." + key))
                        .addValue(key + "Depts", actor.departments("factory." + key));
            }
            return params;
        }
    }

    private List<Line> lines(Access access, UUID id) {
        String sql = """
                SELECT l.*, b.source, b.imported_at, coalesce(e.version, 0) AS version,
                       coalesce(e.to_stage, l.stage) AS current_stage, coalesce(e.progress, l.progress) AS current_progress,
                       coalesce(e.assignee, l.assignee) AS current_assignee, coalesce(e.planned_on, l.planned_on) AS current_plan,
                       coalesce(e.approval, '未提交') AS approval, e.issue
                FROM factory_order_line l JOIN factory_batch b ON b.id = l.batch_id
                LEFT JOIN LATERAL (SELECT * FROM factory_event WHERE line_id = l.id ORDER BY version DESC LIMIT 1) e ON true
                WHERE l.active AND
                """ + access.scope("l") + (id == null ? " ORDER BY l.due_on, l.order_no, l.line_no" : " AND l.id = :id");
        return db.query(sql, access.params().addValue("id", id), (rs, n) -> {
            var owner = rs.getObject("owner_id", UUID.class);
            var department = rs.getObject("department_id", UUID.class);
            var state = new State(rs.getString("current_stage"), rs.getInt("current_progress"),
                    rs.getString("current_assignee"), rs.getObject("current_plan", LocalDate.class),
                    rs.getString("approval"), rs.getString("issue"));
            return new Line(rs.getObject("id", UUID.class), owner, department, rs.getString("order_no"),
                    rs.getString("line_no"), rs.getString("customer_code"), rs.getString("customer_name"),
                    rs.getString("product_code"), rs.getString("product_name"), rs.getInt("quantity"),
                    access.actor().allows("factory.finance", owner, department) ? rs.getBigDecimal("amount") : null,
                    rs.getString("currency"), rs.getObject("ordered_on", LocalDate.class),
                    rs.getObject("due_on", LocalDate.class), rs.getString("source"), rs.getInt("source_row"),
                    rs.getObject("batch_id", UUID.class), rs.getTimestamp("imported_at").toInstant(),
                    rs.getInt("version"), state);
        });
    }

    private List<Material> materials(Access access) {
        String sql = """
                SELECT m.*, b.source, u.line_id, u.per_unit, u.source_row AS bom_row
                FROM factory_material m JOIN factory_batch b ON m.batch_id = b.id
                LEFT JOIN (SELECT usage.*, l.batch_id FROM factory_usage usage
                    JOIN factory_order_line l ON l.id = usage.line_id WHERE l.active AND
                """ + access.scope("l") + """
                    ) u ON u.material_id = m.id AND u.batch_id = b.id
                WHERE EXISTS (SELECT 1 FROM factory_order_line l WHERE l.batch_id = b.id AND l.active AND
                """ + access.scope("l") + ") AND " + access.scope("b") + " ORDER BY m.code, m.id";
        return db.query(sql, access.params(), rs -> {
            var result = new LinkedHashMap<UUID, Material>();
            while (rs.next()) {
                var id = rs.getObject("id", UUID.class);
                if (!result.containsKey(id)) {
                    result.put(id, new Material(id, rs.getString("code"), rs.getString("name"), rs.getString("unit"),
                            rs.getBigDecimal("stock"), rs.getBigDecimal("reserved"), rs.getInt("lead_days"),
                            rs.getString("source"), rs.getInt("source_row"), rs.getObject("batch_id", UUID.class),
                            new ArrayList<>()));
                }
                var line = rs.getObject("line_id", UUID.class);
                if (line != null) result.get(id).usages().add(new Usage(line, rs.getBigDecimal("per_unit"), rs.getInt("bom_row")));
            }
            return List.copyOf(result.values());
        });
    }

    private List<Event> history(Access access) {
        String sql = """
                SELECT e.*, l.order_no, l.line_no
                FROM factory_event e JOIN factory_order_line l ON l.id = e.line_id
                WHERE l.active AND
                """ + access.scope("l") + " ORDER BY e.occurred_at DESC, e.version DESC";
        return db.query(sql, access.params(), (rs, n) -> new Event(rs.getObject("id", UUID.class),
                rs.getObject("line_id", UUID.class), rs.getString("order_no"), rs.getString("line_no"),
                rs.getInt("version"), rs.getString("action"), rs.getString("from_stage"), rs.getString("to_stage"),
                rs.getString("actor_name"), rs.getString("note"), rs.getTimestamp("occurred_at").toInstant(),
                rs.getString("assignee"), rs.getObject("planned_on", LocalDate.class), rs.getInt("progress")));
    }
}
