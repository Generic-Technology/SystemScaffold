package com.company.system.apiimpl.factory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** 计算和引用使用同一次有权限的快照。岗位仅用于提示语。 */
final class FactoryAnswer {
    static final Map<String,String> TIPS = Map.of(
            "老板","按交期核对异常订单，确认优先级。", "总经理","在待办中核对责任人和节点计划。",
            "业务员","联系客户前核实款号、交期与上次交易记录。", "跟单员","请向责任人核实进度，再提交节点审批。",
            "采购","请核对可用量、在途量和供应商交期，再决定采购量。", "仓库","请按材料编码复核库存和其他预留。",
            "生产主管","请核对工单和报工数量，异常订单先处理再送检。", "设计人员","可从复购款号筛选打样方向，注意新品保密。",
            "财务","请按币种与原始订单核对，订单金额不代表实收。");
    static final List<String> INTENTS = List.of("经营待办","延期风险","七日缺料","生产进度","复购客户","返单款式","本月贡献");
    final Set<String> sources = new LinkedHashSet<>();
    final LocalDate today;
    private final List<Map<String,Object>> orders, materials, tasks;

    @SuppressWarnings("unchecked")
    FactoryAnswer(Map<String,Object> board) {
        today = LocalDate.parse(board.get("asOf").toString());
        orders = (List<Map<String,Object>>) board.get("orders");
        materials = (List<Map<String,Object>>) board.get("materials");
        tasks = (List<Map<String,Object>>) board.get("tasks");
    }

    static String match(String q) {
        if (q.matches("(?s).*(成本|利润|毛利|净利|工资).*")) return "无成本";
        if (q.matches("(?s).*(缺料|短缺|不足|补货|采购建议).*")) return "七日缺料";
        if (q.matches("(?s).*(延期|逾期|延误|延迟).*")) return "延期风险";
        if (q.matches("(?s).*(贡献|金额排名).*")) return "本月贡献";
        if (q.matches("(?s).*(复购|返单|回购).*")) return q.contains("客户") ? "复购客户" : "返单款式";
        if (q.matches("(?s).*(生产|进度|工序).*")) return "生产进度";
        if (q.matches("(?s).*(待办|关注|经营问题|优先|异常).*")) return "经营待办";
        return null;
    }

    private void cite(Map<String,Object> line) {
        if (sources.size() < 12) sources.add("%s 第%s行 · %s / %s · %s · 批次 %s · v%s".formatted(
                line.get("source"), line.get("sourceRow"), line.get("orderNo"), line.get("lineNo"),
                line.get("productCode"), line.get("batchId"), line.get("version")));
    }

    String analyze(String intent, String question) {
        if (orders.isEmpty()) return "当前可见范围没有订单，请检查数据导入和权限。";
        if ("无成本".equals(intent)) return "未接入经核实的成本、预算和实收数据，无法计算。";
        var numbers = orders.stream().map(o -> o.get("orderNo").toString())
                .filter(n -> question.equalsIgnoreCase(n) || n.length() >= 4 && question.toLowerCase(Locale.ROOT)
                        .contains(n.toLowerCase(Locale.ROOT))).max(Comparator.comparingInt(String::length));
        if (numbers.isPresent()) return status(orders.stream().filter(o -> o.get("orderNo").equals(numbers.get())).toList());
        if (intent == null) return "暂时无法回答。请提供订单号，或查询交期、缺料、生产、复购、本月贡献及经营待办。";
        return switch (intent) {
            case "经营待办" -> {
                var list = new ArrayList<String>();
                for (var t : tasks.stream().limit(3).toList()) {
                    orders.stream().filter(o -> o.get("id").equals(t.get("lineId"))).forEach(this::cite);
                    list.add("%s · %s · %s，%s 负责，计划 %s".formatted(t.get("priority"), t.get("orderNo"),
                            t.get("title"), t.get("assignee"), t.get("plannedOn")));
                }
                yield list.isEmpty() ? "当前没有待办。" : "按优先级和计划日期，最先处理\n" + String.join("\n", list);
            }
            case "延期风险" -> status(orders.stream().filter(o -> Set.of("延期","预警").contains(o.get("risk")))
                    .sorted(Comparator.comparing(o -> o.get("dueOn").toString())).toList());
            case "生产进度" -> status(orders.stream().filter(o -> "生产".equals(o.get("stage"))).toList());
            case "七日缺料" -> stock();
            case "复购客户" -> repeat(false);
            case "返单款式" -> repeat(true);
            case "本月贡献" -> contribution();
            default -> throw new IllegalStateException("未知分析项");
        };
    }

    private String status(List<Map<String,Object>> rows) {
        if (rows.isEmpty()) return "当前可见范围没有符合条件的订单行。";
        return "符合条件的订单行共 " + rows.size() + " 条，最多显示 6 条。\n" + rows.stream().limit(6).map(o -> {
            cite(o);
            return "%s / %s · %s · %s %s%% · 交期 %s · %s%s".formatted(o.get("orderNo"), o.get("lineNo"),
                    o.get("risk"), o.get("stage"), o.get("progress"), o.get("dueOn"), o.get("assignee"),
                    o.get("issue") == null ? "" : " · " + o.get("issue"));
        }).collect(Collectors.joining("\n"));
    }

    private String stock() {
        var gaps = materials.stream().filter(m -> new BigDecimal(m.get("shortage7").toString()).signum() > 0)
                .sorted(Comparator.comparing(m -> m.get("buyOn").toString())).toList();
        var result = new ArrayList<String>();
        result.add("按已知用量估算，未来七天（含逾期未交）缺料 " + gaps.size() + " 种，最多显示 6 种。");
        for (var m : gaps.stream().limit(6).toList()) {
            result.add("%s %s · 需求 %s，可用 %s，缺 %s%s，建议最迟 %s 采购".formatted(m.get("code"),
                    m.get("name"), m.get("demand7"), m.get("available"), m.get("shortage7"), m.get("unit"), m.get("buyOn")));
            sources.add("%s 第%s行 · %s · 批次 %s".formatted(m.get("source"), m.get("sourceRow"), m.get("code"), m.get("batchId")));
            orders.stream().filter(o -> ((List<?>)o.get("materialCodes")).contains(m.get("code"))
                    && LocalDate.parse(o.get("dueOn").toString()).isBefore(today.plusDays(7))
                    && (int)o.get("progress") < 100 && !o.get("stage").equals("出货")).limit(3).forEach(this::cite);
        }
        if (tasks.stream().anyMatch(t -> "数据核对".equals(t.get("kind")))) result.add("部分订单缺少材料用量，请补齐后复核。");
        return String.join("\n", result);
    }

    private String repeat(boolean product) {
        String key = product ? "productCode" : "customerCode";
        var groups = new LinkedHashMap<String,Map<String,Map<String,Object>>>();
        for (var o : orders) {
            var date = LocalDate.parse(o.get("orderedOn").toString());
            if (date.isAfter(today) || product && date.isBefore(today.minusDays(89))) continue;
            groups.computeIfAbsent(o.get(key).toString(), k -> new LinkedHashMap<>()).putIfAbsent(o.get("orderNo").toString(), o);
        }
        var ranked = groups.values().stream().filter(g -> g.size() > 1).sorted((a,b) -> Integer.compare(b.size(), a.size()))
                .limit(5).map(g -> {
                    g.values().stream().limit(2).forEach(this::cite);
                    var o = g.values().iterator().next();
                    return o.get(product ? "productName" : "customerName") + " " + o.get(key) + " · " + g.size() + " 张订单";
                }).toList();
        return (product ? "近 90 天重复下单的款式" : "当前快照中的复购客户") + "（按不同订单号，最多 5 项）\n"
                + (ranked.isEmpty() ? "未发现重复下单。" : String.join("\n", ranked));
    }

    private String contribution() {
        var month = orders.stream().filter(o -> {
            var date = LocalDate.parse(o.get("orderedOn").toString());
            return !date.isBefore(today.withDayOfMonth(1)) && !date.isAfter(today);
        }).toList();
        if (month.isEmpty()) return "本月暂无可见订单。";
        if (month.stream().anyMatch(o -> o.get("amount") == null)) return "本月金额缺失或无权查看，无法排名。";
        var result = new ArrayList<String>();
        month.stream().collect(Collectors.groupingBy(o -> o.get("currency").toString(), TreeMap::new, Collectors.toList()))
                .forEach((currency, rows) -> {
                    var totals = new LinkedHashMap<String,BigDecimal>();
                    rows.forEach(o -> totals.merge(o.get("customerCode").toString(),
                            new BigDecimal(o.get("amount").toString()), BigDecimal::add));
                    var top = Collections.max(totals.values());
                    totals.forEach((code, total) -> {
                        if (total.compareTo(top) != 0) return;
                        var evidence = rows.stream().filter(o -> code.equals(o.get("customerCode"))).toList();
                        evidence.forEach(this::cite);
                        result.add(evidence.getFirst().get("customerName") + " " + code + " · " + currency + " " + total.toPlainString());
                    });
                });
        return "本月截至今日，各币种下单金额最高的客户\n" + String.join("\n", result);
    }
}
