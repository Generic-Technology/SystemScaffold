package com.company.system.server.factory;

import com.company.system.application.security.Actor;
import com.company.system.server.factory.FactoryData.*;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import static java.math.BigDecimal.ZERO;

/** 同一份可见明细驱动经营总览、跟单、缺料预警和客户复购。每次查询独立计算。 */
final class FactoryBoard {
    private final Actor actor;
    private final LocalDate today;
    private final Map<UUID, Line> lines = new LinkedHashMap<>();
    private final Map<UUID, List<String>> codes = new HashMap<>();
    private final Set<UUID> shortLines = new HashSet<>();
    private final List<Map<String, Object>> tasks = new ArrayList<>();
    private int shortages;

    FactoryBoard(Actor actor, LocalDate today, List<Line> source) {
        this.actor = actor;
        this.today = today;
        for (Line line : source) lines.put(line.id(), line);
    }

    Map<String, Object> build(List<Material> stock, List<Event> events) {
        var materials = stock.stream().map(this::material).toList();
        var orders = lines.values().stream().map(this::order).toList();
        var grouped = lines.values().stream().collect(Collectors.groupingBy(Line::customerCode, TreeMap::new, Collectors.toList()));
        var customers = grouped.values().stream().map(this::customer).toList();
        long repeats = grouped.values().stream().filter(items -> items.stream().map(Line::orderNo).distinct().count() > 1).count();
        tasks.sort(Comparator.<Map<String, Object>>comparingInt(task -> List.of("高", "中", "低").indexOf(task.get("priority")))
                .thenComparing(task -> task.get("plannedOn").toString()));
        return row("asOf", today.toString(), "summary", summary(repeats), "orders", orders, "materials", materials,
                "customers", customers, "tasks", tasks, "history", events.stream().map(FactoryBoard::event).toList());
    }

    private Map<String, Object> summary(long repeats) {
        var orders = new HashSet<String>();
        var added = new HashSet<String>();
        var pending = new HashSet<String>();
        var late = new HashSet<String>();
        var warned = new HashSet<String>();
        for (var line : lines.values()) {
            var key = line.orderNo();
            orders.add(key);
            if (line.orderedOn().equals(today)) added.add(key);
            if (!line.shipped()) pending.add(key);
            switch (risk(line)) {
                case "延期" -> late.add(key);
                case "预警" -> warned.add(key);
            }
        }
        warned.removeAll(late);
        return row("orders", orders.size(), "lines", lines.size(), "newToday", added.size(), "pending", pending.size(),
                "completed", orders.size() - pending.size(), "overdue", late.size(), "atRisk", warned.size(),
                "shortages", shortages, "repeatCustomers", repeats, "openTasks", tasks.size(),
                "amounts", amounts(lines.values(), true));
    }

    private String risk(Line line) {
        if (line.shipped()) return "已出货";
        if (line.dueOn().isBefore(today)) return "延期";
        var state = line.state();
        if (shortLines.contains(line.id()) || state.issue() != null || state.approval().equals("已驳回")
                || state.plannedOn().isBefore(today) || (!line.dueOn().isAfter(today.plusDays(3)) && state.progress() < 80)) {
            return "预警";
        }
        return "正常";
    }

    private Map<String, Object> order(Line line) {
        var state = line.state();
        var risk = risk(line);
        if (!line.shipped()) {
            String kind = "跟单";
            String title = "完成" + state.stage() + "并提交审批";
            if (state.issue() != null) {
                kind = "异常";
                title = "处理异常 · " + state.issue();
            } else if (state.approval().equals("待审批")) {
                kind = "审批";
                title = "确认是否进入" + FactoryWorkflow.next(line);
            } else if (state.approval().equals("已驳回")) {
                kind = "驳回";
                title = "核对驳回原因并重新提交";
            } else if (state.stage().equals("生产") && state.progress() < 100) {
                title = "更新生产进度，完工后提交质检";
            }
            String priority = state.issue() != null || risk.equals("延期") ? "高" : risk.equals("正常") ? "低" : "中";
            task(line, "stage", kind, title, state.plannedOn(), priority);
            if (state.progress() < 100 && !codes.containsKey(line.id())) {
                task(line, "bom", "数据核对", "缺少材料用量，无法预测缺料", state.plannedOn(), "中");
            }
        }
        return row("id", line.id().toString(), "orderNo", line.orderNo(), "lineNo", line.lineNo(),
                "customerCode", line.customerCode(), "customerName", line.customerName(),
                "productCode", line.productCode(), "productName", line.productName(), "quantity", line.quantity(),
                "amount", line.amount() == null ? null : money(line.amount()), "currency", line.currency(),
                "orderedOn", line.orderedOn().toString(), "dueOn", line.dueOn().toString(), "stage", state.stage(),
                "progress", state.progress(), "assignee", state.assignee(), "plannedOn", state.plannedOn().toString(),
                "source", line.source(), "sourceRow", line.sourceRow(), "batchId", line.batchId().toString(),
                "importedAt", line.importedAt().toString(), "version", line.version(), "risk", risk,
                "nextStage", FactoryWorkflow.next(line), "approval", state.approval(), "issue", state.issue(),
                "actions", FactoryWorkflow.actions(actor, line), "materialCodes", codes.getOrDefault(line.id(), List.of()));
    }

    private void task(Line line, String key, String kind, String title, LocalDate plan, String priority) {
        boolean escalated = plan.isBefore(today) || line.dueOn().isBefore(today);
        tasks.add(row("id", line.id() + "-" + key, "lineId", line.id().toString(), "orderNo", line.orderNo(),
                "lineNo", line.lineNo(), "stage", line.state().stage(), "assignee", line.state().assignee(),
                "plannedOn", plan.toString(), "kind", kind, "title", title, "priority", escalated ? "高" : priority,
                "escalated", escalated));
    }

    private Map<String, Object> material(Material material) {
        var orders = new LinkedHashSet<String>();
        BigDecimal available = material.stock().subtract(material.reserved()).max(ZERO);
        BigDecimal demand = ZERO;
        BigDecimal week = ZERO;
        LocalDate need = null;
        var trace = new ArrayList<Map<String, Object>>();
        // 按交期分摊同一份可用库存，防止多张订单重复使用。逾期未交的用量也计入七天窗口。
        var usages = material.usages().stream().filter(u -> lines.containsKey(u.lineId()))
                .sorted(Comparator.<Usage, LocalDate>comparing(u -> lines.get(u.lineId()).dueOn())
                        .thenComparing(u -> lines.get(u.lineId()).orderNo())
                        .thenComparing(u -> lines.get(u.lineId()).lineNo())).toList();
        for (var usage : usages) {
            var line = lines.get(usage.lineId());
            codes.computeIfAbsent(line.id(), key -> new ArrayList<>()).add(material.code());
            if (line.shipped() || line.state().progress() == 100) continue;
            var quantity = BigDecimal.valueOf(line.quantity()).multiply(usage.perUnit())
                    .multiply(BigDecimal.valueOf(100 - line.state().progress())).movePointLeft(2);
            var gap = quantity.subtract(available.subtract(demand).max(ZERO)).max(ZERO);
            demand = demand.add(quantity);
            if (line.dueOn().isBefore(today.plusDays(7))) week = week.add(quantity);
            orders.add(line.orderNo());
            trace.add(row("lineId", line.id().toString(), "orderNo", line.orderNo(), "lineNo", line.lineNo(),
                    "sourceRow", usage.sourceRow(), "perUnit", number(usage.perUnit()),
                    "demand", number(quantity), "shortage", number(gap)));
            if (gap.signum() > 0) {
                if (need == null) need = line.dueOn();
                shortLines.add(line.id());
                var buy = line.dueOn().minusDays(material.leadDays());
                task(line, material.id().toString(), "缺料", "核对采购建议 · " + material.name() + " " + number(gap)
                        + material.unit(), buy, buy.isAfter(today) ? "中" : "高");
            }
        }
        var shortage = demand.subtract(available).max(ZERO);
        if (shortage.signum() > 0) shortages++;
        return row("id", material.id().toString(), "code", material.code(), "name", material.name(),
                "unit", material.unit(), "stock", number(material.stock()), "reserved", number(material.reserved()),
                "available", number(available), "demand", number(demand), "shortage", number(shortage),
                "demand7", number(week), "shortage7", number(week.subtract(available).max(ZERO)),
                "suggested", number(shortage), "leadDays", material.leadDays(), "needOn", need == null ? null : need.toString(),
                "buyOn", need == null ? null : need.minusDays(material.leadDays()).toString(), "orderNos", List.copyOf(orders),
                "source", material.source(), "sourceRow", material.sourceRow(), "batchId", material.batchId().toString(),
                "usage", trace);
    }

    private Map<String, Object> customer(List<Line> items) {
        var latest = items.stream().max(Comparator.comparing(Line::orderedOn)).orElseThrow();
        var orders = items.stream().map(Line::orderNo).distinct().toList();
        return row("code", latest.customerCode(), "name", latest.customerName(), "orders", orders.size(),
                "lastOrderDate", latest.orderedOn().toString(), "orderNos", orders,
                "productCodes", items.stream().map(Line::productCode).distinct().toList(), "amounts", amounts(items, false));
    }

    private List<Map<String, Object>> amounts(Collection<Line> items, boolean periods) {
        // 任一明细无权查看或缺少金额时，不能将部分金额当作总额返回。
        if (items.stream().anyMatch(line -> line.amount() == null)) return List.of();
        var groups = items.stream().collect(Collectors.groupingBy(Line::currency, TreeMap::new, Collectors.toList()));
        var amounts = new ArrayList<Map<String, Object>>();
        groups.forEach((currency, lines) -> amounts.add(periods
                ? row("currency", currency, "week", total(lines, today.with(DayOfWeek.MONDAY)),
                        "month", total(lines, today.withDayOfMonth(1)))
                : row("currency", currency, "total", total(lines, null))));
        return amounts;
    }

    private String total(List<Line> items, LocalDate start) {
        return money(items.stream().filter(line -> start == null ||
                        (!line.orderedOn().isBefore(start) && !line.orderedOn().isAfter(today)))
                .map(Line::amount).reduce(ZERO, BigDecimal::add));
    }

    private static Map<String, Object> event(Event event) {
        return row("id", event.id().toString(), "lineId", event.lineId().toString(), "orderNo", event.orderNo(),
                "lineNo", event.lineNo(), "version", event.version(), "action", event.action(),
                "fromStage", event.fromStage(), "toStage", event.toStage(), "actor", event.actor(),
                "note", event.note(), "at", event.at().toString(), "assignee", event.assignee(),
                "plannedOn", event.plannedOn().toString(), "progress", event.progress());
    }

    private static String money(BigDecimal value) { return value.setScale(2).toPlainString(); }

    private static String number(BigDecimal value) { return value.stripTrailingZeros().toPlainString(); }

    private static Map<String, Object> row(Object... entries) {
        var row = new LinkedHashMap<String, Object>();
        for (int i = 0; i < entries.length; i += 2) row.put((String) entries[i], entries[i + 1]);
        return row;
    }
}
