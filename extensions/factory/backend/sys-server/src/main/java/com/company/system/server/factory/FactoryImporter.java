package com.company.system.server.factory;

import com.company.system.application.exception.ConflictException;
import com.company.system.application.exception.ForbiddenException;
import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.factory.SnapshotImport;
import com.company.system.application.security.Actor;
import com.company.system.application.security.AuditTrail;
import com.company.system.application.security.CurrentActor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class FactoryImporter implements SnapshotImport {
    private final JdbcTemplate db;
    public FactoryImporter(JdbcTemplate db) { this.db = db; }

    private static Actor operator(String source) {
        Actor user = CurrentActor.require("factory.import");
        if (!"HUMAN".equals(user.principalType()) || !user.all("factory.import") || !user.all("factory.read"))
            throw new ForbiddenException();
        if (source == null || source.isBlank() || source.length() > 80 || source.chars().anyMatch(Character::isISOControl))
            throw new InvalidInputException("请填写来源名称或导出批号，最多 80 个字符");
        return user;
    }

    private String baseId() {
        return db.queryForObject("""
                SELECT COALESCE((SELECT b.id::text || ':' || b.revision FROM factory_batch b
                   JOIN factory_order_line l ON l.batch_id=b.id WHERE l.active LIMIT 1), 'none')
                """, String.class);
    }

    private boolean duplicate(String digest) {
        return Boolean.TRUE.equals(db.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM factory_batch WHERE digest=?)", Boolean.class, digest));
    }

    private Map<String, Object> report(Snapshot batch, String base, boolean duplicate) {
        return Map.of("digest", batch.digest, "baseId", base, "rows", batch.count, "orders", batch.orderCount,
                "lines", batch.lines.size(), "materials", batch.materials.size(), "duplicate", duplicate,
                "warnings", batch.warnings, "sample", batch.lines.values().stream().limit(5).map(line -> {
                    var c = line.data();
                    return Map.of("orderNo", c.get(0), "customer", c.get(3), "product", c.get(5),
                            "quantity", Integer.parseInt(c.get(6)), "dueOn", c.get(10));
                }).toList());
    }

    @Override
    public Map<String, Object> preview(String source, String filename, byte[] bytes) {
        Actor user = operator(source);
        var batch = new Snapshot(filename, bytes);
        String base = baseId();
        boolean duplicate = duplicate(batch.digest);
        if (!base.equals("none")) {
            batch.warnings.add("全量替换当前快照，历史跟单将封存。请确认新文件已包含最新进度及所有仍需跟踪的订单。");
        }
        if (duplicate) batch.warnings.add("相同业务数据已导入，不能重复提交。");
        db.update("""
                INSERT INTO factory_preview(owner_id,source,digest,base_id,expires_at)
                VALUES(?,?,?,?,now()+interval '15 minutes') ON CONFLICT(owner_id) DO UPDATE
                SET source=excluded.source,digest=excluded.digest,base_id=excluded.base_id,expires_at=excluded.expires_at
                """, user.id(), source.strip(), batch.digest, base);
        AuditTrail.change(user.id(), "预览经营数据，共 " + batch.count + " 行");
        return report(batch, base, duplicate);
    }

    @Override
    public Map<String, Object> commit(String source, String filename, byte[] bytes, String digest, String base) {
        Actor user = operator(source);
        var batch = new Snapshot(filename, bytes);
        // 与跟单操作串行提交，避免用户预览后的审批或进度变化被静默替换。
        db.execute("SELECT pg_advisory_xact_lock(7612027)");
        if (duplicate(batch.digest)) throw new ConflictException("此批数据已导入，请勿重复确认");
        if (!batch.digest.equals(digest) || !baseId().equals(base) || db.update("""
                DELETE FROM factory_preview WHERE owner_id=? AND source=? AND digest=? AND base_id=?
                AND expires_at>clock_timestamp()
                """, user.id(), source.strip(), digest, base) != 1)
            throw new ConflictException("预览失效或数据已变化，请重新预览并确认");
        if (Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM factory_order_line l JOIN LATERAL
                    (SELECT approval,issue FROM factory_event WHERE line_id=l.id ORDER BY version DESC LIMIT 1) e
                    ON true WHERE l.active AND (e.approval='待审批' OR e.issue IS NOT NULL))
                """, Boolean.class)))
            throw new ConflictException("当前快照仍有待审批事项或未解决异常，请先处理");
        UUID id = UUID.randomUUID();
        db.update("""
                INSERT INTO factory_batch(id,source,owner_id,department_id,digest,rows_count) VALUES(?,?,?,?,?,?)
                """, id, source.strip(), user.id(), user.departmentId(), digest, batch.count);
        db.update("UPDATE factory_order_line SET active=false WHERE active");
        db.batchUpdate("""
                INSERT INTO factory_order_line(id,batch_id,owner_id,department_id,source_row,order_no,line_no,
                  customer_code,customer_name,product_code,product_name,quantity,amount,currency,ordered_on,due_on,
                  stage,progress,assignee,planned_on) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """, batch.lines.values().stream().map(line -> {
            var c = line.data();
            return new Object[] {line.id(),id,user.id(),user.departmentId(),line.row(),c.get(0),c.get(1),c.get(2),
                c.get(3),c.get(4),c.get(5),Integer.parseInt(c.get(6)),c.get(7).isEmpty() ? null : new BigDecimal(c.get(7)),
                c.get(8),LocalDate.parse(c.get(9)),LocalDate.parse(c.get(10)),c.get(11),Integer.parseInt(c.get(12)),
                c.get(13),LocalDate.parse(c.get(14))};
        }).toList());
        if (!batch.materials.isEmpty()) {
            db.batchUpdate("""
                    INSERT INTO factory_material(id,batch_id,code,name,unit,stock,reserved,lead_days,source_row)
                    VALUES(?,?,?,?,?,?,?,?,?)
                    """, batch.materials.values().stream().map(m -> {
                var c = m.data();
                return new Object[]{m.id(),id,c.get(0),c.get(1),c.get(2),new BigDecimal(c.get(3)),
                    new BigDecimal(c.get(4)),Integer.parseInt(c.get(5)),m.row()};
            }).toList());
            db.batchUpdate("INSERT INTO factory_usage(line_id,material_id,per_unit,source_row) VALUES(?,?,?,?)",
                    batch.usages.stream().map(u -> new Object[]{u.line(),u.material(),u.perUnit(),u.row()}).toList());
        }
        AuditTrail.change(id, "人工确认经营快照，订单 " + batch.orderCount + " 张，明细 " + batch.lines.size() + " 行");
        return report(batch, base, false);
    }
}
