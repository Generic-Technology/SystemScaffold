package com.company.system.server.factory;

import com.company.system.application.exception.InvalidInputException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

final class Snapshot {
    static final String HEADER = "订单号,行号,客户编码,客户名称,产品款号,产品名称,数量,行金额,币种,下单日期,交期,节点,进度,责任人,节点计划日期,材料编码,材料名称,单位,库存,其他预留,采购周期天,单件用量";
    private static final Set<String> STAGES = Set.of("接单","确认","材料准备","采购","生产","质检","包装","出货");
    record Line(UUID id, int row, List<String> data) {}
    record Material(UUID id, int row, List<String> data) {}
    record Usage(UUID line, UUID material, BigDecimal perUnit, int row) {}
    final Map<String,Line> lines = new LinkedHashMap<>();
    final Map<String,Material> materials = new LinkedHashMap<>();
    final List<Usage> usages = new ArrayList<>();
    final List<String> warnings = new ArrayList<>();
    final String digest;
    final int count;
    final int orderCount;

    Snapshot(String filename, byte[] bytes) {
        var rows = SheetReader.parse(filename, bytes);
        if (rows.size() < 2 || !List.of(HEADER.split(",")).equals(rows.getFirst().cells()))
            throw new InvalidInputException("表头与导入模板不一致或缺少数据，请下载示例核对列名与顺序");
        var orders = new HashMap<String, List<String>>();
        var identities = new HashMap<String,String>();
        var seen = new HashSet<String>();
        var normalized = new TreeSet<String>();
        var missing = new HashSet<String>();
        int unknownAmount = 0;
        for (var row : rows.subList(1, rows.size())) {
            var c = new ArrayList<>(row.cells());
            int n = row.number();
            for (int i = 0; i < c.size(); i++) {
                var text = c.get(i);
                if (text.length() > 80 || text.chars().anyMatch(Character::isISOControl)
                        || (!text.isEmpty() && "=+@".indexOf(text.charAt(0)) >= 0))
                    throw invalid(n, "请使用不超过 80 个字符的纯文本或数值");
                if (i < 15 && i != 7 && text.isBlank()) throw invalid(n, HEADER.split(",")[i] + "不能为空");
            }
            integer(c, 6, 1, 1_000_000_000, n);
            if (!c.get(7).isEmpty()) decimal(c, 7, 2, false, n);
            if (!c.get(8).matches("[A-Z]{3}")) throw invalid(n, "币种应为三位大写字母");
            var ordered = date(c.get(9), n);
            if (date(c.get(10), n).isBefore(ordered) || date(c.get(14), n).isBefore(ordered))
                throw invalid(n, "交期和节点计划不能早于下单日期");
            int progress = integer(c, 12, 0, 100, n);
            if (!STAGES.contains(c.get(11)) || (c.get(11).equals("出货") && progress != 100))
                throw invalid(n, "节点无效或已出货订单的进度不是 100");
            checkName(identities, "C:" + c.get(2), c.get(3), n);
            checkName(identities, "P:" + c.get(4), c.get(5), n);
            var order = List.of(c.get(2), c.get(8), c.get(9));
            var existing = orders.putIfAbsent(c.get(0), order);
            if (existing != null && !existing.equals(order)) throw invalid(n, "同订单号的客户、币种或下单日期不一致");
            String key = c.get(0) + "\t" + c.get(1);
            var data = List.copyOf(c.subList(0, 15));
            if (!lines.containsKey(key) && c.get(7).isEmpty()) unknownAmount++;
            var line = lines.computeIfAbsent(key, k -> new Line(UUID.randomUUID(), n, data));
            if (!line.data().equals(data)) throw invalid(n, "同一订单行的数量、金额或业务属性不一致");
            if (!seen.add(key + "\t" + c.get(15))) throw invalid(n, "订单行与材料编码重复");
            if (c.subList(15, 22).stream().allMatch(String::isBlank)) {
                if (line.row() != n) throw invalid(n, "同一订单行的 BOM 信息冲突");
                missing.add(key);
            } else {
                if (missing.contains(key) || c.subList(15, 22).stream().anyMatch(String::isBlank))
                    throw invalid(n, "材料信息、库存、预留与 BOM 用量必须成组提供");
                decimal(c, 18, 3, false, n);
                decimal(c, 19, 3, false, n);
                integer(c, 20, 0, 3650, n);
                decimal(c, 21, 4, true, n);
                var stock = List.copyOf(c.subList(15, 21));
                var material = materials.computeIfAbsent(c.get(15), k -> new Material(UUID.randomUUID(), n, stock));
                if (!material.data().equals(stock)) throw invalid(n, "同材料的名称、库存、预留、单位或采购周期不一致");
                usages.add(new Usage(line.id(), material.id(), new BigDecimal(c.get(21)), n));
            }
            normalized.add(String.join("\t", c));
        }
        if (!missing.isEmpty()) warnings.add(missing.size() + " 条订单行缺少 BOM，不参与缺料预测。");
        if (unknownAmount > 0) warnings.add(unknownAmount + " 条订单行缺少金额，涉及的金额合计暂不展示。");
        count = normalized.size();
        orderCount = orders.size();
        try {
            digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(String.join("\n", normalized).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static void checkName(Map<String, String> names, String code, String name, int row) {
        String previous = names.putIfAbsent(code, name);
        if (previous != null && !previous.equals(name)) throw invalid(row, "同一客户或产品编码对应多个名称");
    }

    private static int integer(List<String> values, int i, int min, int max, int row) {
        int value = -1;
        if (values.get(i).matches("[0-9]{1,10}(?:\\.0+)?")) {
            try { value = new BigDecimal(values.get(i)).intValueExact(); }
            catch (ArithmeticException ignored) { /* 统一报错 */ }
        }
        if (value < min || value > max) throw invalid(row, HEADER.split(",")[i] + "超出整数范围");
        values.set(i, Integer.toString(value));
        return value;
    }

    private static void decimal(List<String> values, int i, int scale, boolean positive, int row) {
        var text = values.get(i);
        if (!text.matches("[0-9]+(\\.[0-9]+)?")) throw invalid(row, HEADER.split(",")[i] + "不是非负数");
        var value = new BigDecimal(text).stripTrailingZeros();
        if (value.scale() > scale || value.precision() - value.scale() > 16 - scale || positive && value.signum() == 0)
            throw invalid(row, HEADER.split(",")[i] + "超出范围或精度");
        values.set(i, value.toPlainString());
    }

    private static LocalDate date(String text, int row) {
        if (text.matches("[1-9][0-9]{3}-[0-9]{2}-[0-9]{2}")) {
            try { return LocalDate.parse(text); }
            catch (DateTimeParseException ignored) { /* 提示文本日期格式 */ }
        }
        throw invalid(row, "请使用 YYYY-MM-DD 格式的有效文本日期");
    }

    private static InvalidInputException invalid(int row, String reason) {
        return new InvalidInputException("第 " + row + " 行，" + reason);
    }
}
