package com.company.system.server.factory;

import com.company.system.application.exception.ConflictException;
import com.company.system.application.exception.ForbiddenException;
import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.security.Actor;
import com.company.system.application.security.Grant;
import com.company.system.server.factory.FactoryData.*;
import com.company.system.server.factory.FactoryWorkflow.Request;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class FactoryRulesTest {
    private static final LocalDate TODAY = LocalDate.of(2027, 1, 2);
    private static final UUID DEPARTMENT = UUID.randomUUID();
    private static final UUID BATCH = UUID.randomUUID();
    private static final Actor OPERATOR = new Actor(UUID.randomUUID(), "test", DEPARTMENT, List.of(
            new Grant("ALL", Set.of(), Set.of("factory.read", "factory.advance", "factory.approve"))));

    private static Line line(String order, String no, int due, int progress, BigDecimal amount) {
        var state = new State("生产", progress, "负责人", TODAY, "未提交", null);
        return new Line(UUID.randomUUID(), OPERATOR.id(), DEPARTMENT, order, no, "C", "客户", "P", "产品",
                10, amount, "CNY", TODAY.minusDays(1), TODAY.plusDays(due), "导出表", 2, BATCH, Instant.EPOCH, 0, state);
    }

    private static Map<?, ?> first(Map<String, Object> data, String key) {
        return (Map<?, ?>) ((List<?>) data.get(key)).getFirst();
    }

    @Test
    void allocatesStockOnceInDueDateOrderAndSeparatesSevenDayDemand() {
        var urgent = line("SO1", "1", -1, 50, BigDecimal.TEN);
        var later = line("SO2", "1", 7, 0, null);
        var material = new Material(UUID.randomUUID(), "M", "原料", "克", BigDecimal.TEN, BigDecimal.ONE,
                2, "导出表", 2, BATCH, List.of(new Usage(later.id(), BigDecimal.ONE, 3),
                        new Usage(urgent.id(), new BigDecimal("2.1"), 2)));
        var data = new FactoryBoard(OPERATOR, TODAY, List.of(later, urgent)).build(List.of(material), List.of());
        var result = first(data, "materials");
        assertEquals("10.5", result.get("demand7"));
        assertEquals("1.5", result.get("shortage7"));
        assertEquals("11.5", result.get("suggested"));
        assertEquals("2026-12-30", result.get("buyOn"));
        assertEquals(List.of("SO1", "SO2"), result.get("orderNos"));
        assertEquals(true, first(data, "tasks").get("escalated"));
        assertEquals(List.of(), first(data, "customers").get("amounts"));
        var summary = (Map<?, ?>) data.get("summary");
        assertEquals(1L, summary.get("repeatCustomers"));
        assertEquals(List.of(), summary.get("amounts"));
    }

    @Test
    void multipleLinesAreOneOrderAndCannotBeCountedAsRepurchase() {
        var a = line("SO1", "1", -1, 0, BigDecimal.ONE);
        var b = line("SO1", "2", 1, 0, BigDecimal.TEN);
        var data = new FactoryBoard(OPERATOR, TODAY, List.of(a, b)).build(List.of(), List.of());
        var summary = (Map<?, ?>) data.get("summary");
        assertEquals(1, summary.get("orders"));
        assertEquals(1, summary.get("overdue"));
        assertEquals(0, summary.get("atRisk"));
        assertEquals(0L, summary.get("repeatCustomers"));
        assertEquals(List.of(Map.of("currency", "CNY", "total", "11.00")), first(data, "customers").get("amounts"));
    }

    @Test
    void productionMustFinishBeforeRequestingApprovalAndCommandsAreVersioned() {
        var work = line("A", "1", 1, 80, null);
        var submit = Request.parse(Map.of("id", work.id().toString(), "version", 0, "action", "submit"));
        assertThrows(ConflictException.class, () -> submit.change(OPERATOR, work));
        var stale = Request.parse(Map.of("id", work.id().toString(), "version", 1, "action", "progress", "progress", 100));
        assertThrows(ConflictException.class, () -> stale.change(OPERATOR, work));
        assertThrows(InvalidInputException.class, () -> Request.parse(Map.of(
                "id", work.id().toString(), "version", 0, "action", "report", "note", " ")));
    }

    @Test
    void approvalRequiresAllScopeAndOnlyMovesOneStep() {
        var item = line("A", "1", 1, 100, null);
        var submitted = Request.parse(Map.of("id", item.id().toString(), "version", 0, "action", "submit"))
                .change(OPERATOR, item);
        var pending = new Line(item.id(), item.ownerId(), DEPARTMENT, "A", "1", "C", "客户", "P", "产品",
                10, null, "CNY", TODAY, TODAY.plusDays(1), "导出表", 2, BATCH, Instant.EPOCH, 1, submitted);
        var limited = new Actor(item.ownerId(), "limited", DEPARTMENT, List.of(
                new Grant("SELF", Set.of(), Set.of("factory.read", "factory.approve"))));
        var approve = Request.parse(Map.of("id", item.id().toString(), "version", 1, "action", "approve"));
        assertThrows(ForbiddenException.class, () -> approve.change(limited, pending));
        assertEquals("质检", approve.change(OPERATOR, pending).stage());
        assertEquals("生产", pending.state().stage());
    }
}
