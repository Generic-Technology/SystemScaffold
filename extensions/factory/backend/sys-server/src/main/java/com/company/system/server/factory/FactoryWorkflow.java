package com.company.system.server.factory;

import com.company.system.application.exception.ConflictException;
import com.company.system.application.exception.ForbiddenException;
import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.security.Actor;
import com.company.system.domain.identity.Principal;
import com.company.system.server.factory.FactoryData.Line;
import com.company.system.server.factory.FactoryData.State;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

/** 每次确认只前进一个节点。发起、审批和驳回均由人操作，审批期间冻结其他变更。 */
final class FactoryWorkflow {
    static final List<String> STAGES = List.of("接单", "确认", "材料准备", "采购", "生产", "质检", "包装", "出货");
    private static final Set<String> COMMANDS = Set.of("submit", "approve", "reject", "report", "resolve", "assign", "progress");
    private static final Set<String> REVIEW = Set.of("approve", "reject");
    private static final Set<String> REQUIRED_NOTE = Set.of("reject", "report", "resolve");
    private static final Set<String> KEYS = Set.of("id", "version", "action", "note", "assignee", "plannedOn", "progress");

    private FactoryWorkflow() {}

    static String next(Line line) {
        return line.shipped() ? null : STAGES.get(STAGES.indexOf(line.state().stage()) + 1);
    }

    static List<String> actions(Actor actor, Line line) {
        if (line.shipped() || actor.principal().type() != Principal.Type.HUMAN) return List.of();
        var state = line.state();
        if (state.approval().equals("待审批")) {
            return actor.all("factory.approve") ? List.of("approve", "reject") : List.of();
        }
        if (!actor.allows("factory.advance", line.ownerId(), line.departmentId())) return List.of();
        if (state.issue() != null) return List.of("resolve", "assign");
        if (!state.stage().equals("生产")) return List.of("submit", "assign", "report");
        return state.progress() == 100 ? List.of("submit", "progress", "assign", "report")
                : List.of("progress", "assign", "report");
    }

    record Request(UUID id, int version, String action, String note, String assignee, LocalDate plannedOn, Integer progress) {
        static Request parse(Map<String, Object> input) {
            if (!KEYS.containsAll(input.keySet())) throw new InvalidInputException("存在未知的跟单参数");
            UUID id;
            try {
                var value = text(input, "id", 36, true);
                id = UUID.fromString(value);
                if (!id.toString().equalsIgnoreCase(value)) throw new IllegalArgumentException();
            } catch (IllegalArgumentException e) {
                throw new InvalidInputException("订单行编号无效");
            }
            if (!(input.get("version") instanceof Integer version) || version < 0) {
                throw new InvalidInputException("订单行版本无效");
            }
            var action = text(input, "action", 12, true);
            if (!COMMANDS.contains(action)) throw new InvalidInputException("未支持的操作");
            var note = text(input, "note", 300, REQUIRED_NOTE.contains(action));
            String assignee = null;
            LocalDate plannedOn = null;
            Integer progress = null;
            if (action.equals("assign")) {
                assignee = text(input, "assignee", 80, true);
                try {
                    plannedOn = LocalDate.parse(text(input, "plannedOn", 10, true));
                    if (plannedOn.getYear() < 1) throw new InvalidInputException("计划日期无效");
                } catch (DateTimeParseException e) {
                    throw new InvalidInputException("计划日期无效");
                }
            } else if (input.get("assignee") != null || input.get("plannedOn") != null) {
                throw new InvalidInputException("请使用改派操作变更负责人和计划日期");
            }
            if (action.equals("progress")) {
                if (!(input.get("progress") instanceof Integer value) || value < 0 || value > 100) {
                    throw new InvalidInputException("生产进度须为 0 到 100 的整数");
                }
                progress = value;
            } else if (input.get("progress") != null) {
                throw new InvalidInputException("请使用报工操作变更生产进度");
            }
            return new Request(id, version, action, note, assignee, plannedOn, progress);
        }

        State change(Actor actor, Line line) {
            if (actor.principal().type() != Principal.Type.HUMAN || (REVIEW.contains(action)
                    ? !actor.all("factory.approve")
                    : !actor.allows("factory.advance", line.ownerId(), line.departmentId()))) {
                throw new ForbiddenException();
            }
            if (version != line.version()) throw new ConflictException("记录已变更，请刷新后重试");
            if (!actions(actor, line).contains(action)) throw new ConflictException("当前节点或审批状态不允许该操作");
            if (plannedOn != null && plannedOn.isBefore(line.orderedOn())) {
                throw new InvalidInputException("节点计划日期不能早于下单日期");
            }
            var prior = line.state();
            String stage = action.equals("approve") ? next(line) : prior.stage();
            int done = stage.equals("出货") ? 100 : progress == null ? prior.progress() : progress;
            var approval = switch (action) {
                case "submit" -> "待审批";
                case "approve" -> "已通过";
                case "reject" -> "已驳回";
                default -> prior.approval();
            };
            var issue = switch (action) {
                case "report" -> note;
                case "resolve" -> null;
                default -> prior.issue();
            };
            var updated = new State(stage, done, assignee == null ? prior.assignee() : assignee,
                    plannedOn == null ? prior.plannedOn() : plannedOn, approval, issue);
            if (prior.equals(updated)) throw new ConflictException("无变更，请勿重复提交");
            return updated;
        }

        private static String text(Map<String, Object> input, String key, int max, boolean required) {
            var raw = input.get(key);
            if (raw == null || raw instanceof String s && s.isBlank()) {
                if (required) throw new InvalidInputException("缺少必填项 " + key);
                return null;
            }
            if (!(raw instanceof String s) || s.strip().length() > max || s.indexOf('\0') >= 0) {
                throw new InvalidInputException(key + " 需为不超过 " + max + " 个字符的文本");
            }
            return s.strip();
        }
    }
}
