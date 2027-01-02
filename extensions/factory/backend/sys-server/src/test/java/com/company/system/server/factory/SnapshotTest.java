package com.company.system.server.factory;

import com.company.system.application.exception.InvalidInputException;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class SnapshotTest {
    // 每个订单行可对应多个用料行。此处单独列出模板表头，避免字段顺序变更时测试静默通过。
    static final String HEADER = "订单号,行号,客户编码,客户名称,产品款号,产品名称,数量,行金额,币种,下单日期,交期,节点,进度,责任人,节点计划日期,材料编码,材料名称,单位,库存,其他预留,采购周期天,单件用量";
    static final String SAMPLE = "SO-1,01,C01,客户甲,ER1,耳环,120,264.00,USD,2028-02-29,2028-03-20,生产,60,王一,2028-03-10,M1,水钻,颗,200,30,5,2";

    static Snapshot csv(String... rows) {
        return new Snapshot("orders.CSV", ("\uFEFF" + HEADER + "\r\n" + String.join("\r\n", rows)).getBytes(UTF_8));
    }

    private static String change(int column, String text) {
        var row = SAMPLE.split(",");
        row[column] = text;
        return String.join(",", row);
    }

    @Test
    void utf8BomQuotedCommasAndEscapedQuotesPreserveValueAndPhysicalLine() {
        var data = csv("", change(3, "\"北辰, \"\"首饰\"\"\""));
        var line = data.lines.values().iterator().next();
        assertEquals(3, line.row());
        assertEquals("北辰, \"首饰\"", line.data().get(3));
        assertEquals("01", line.data().get(1));
        assertEquals("264", line.data().get(7));
    }

    @Test
    void rowsForTwoMaterialsDoNotDuplicateOrderAmountOrLine() {
        var other = SAMPLE.replace(",M1,水钻,", ",M2,耳钩,");
        var data = csv(SAMPLE, other, change(1, "02"));
        assertEquals(3, data.count);
        assertEquals(1, data.orderCount);
        assertEquals(2, data.lines.size());
        assertEquals(2, data.materials.size());
        assertEquals(3, data.usages.size());
        assertEquals(data.usages.get(0).line(), data.usages.get(1).line());
        assertEquals(data.digest, csv(change(1, "02"), other, change(6, "120.0")).digest);
        assertNotEquals(data.digest, csv(SAMPLE, other, change(1, "03")).digest);
    }

    @Test
    void rejectsDuplicateMaterialAndInconsistentSharedKeys() {
        for (var conflict : List.of(SAMPLE, change(21, "1"), change(15, "M2").replace("120,", "121,"),
                change(1, "02").replace("USD", "CNY"), change(0, "SO-2").replace("客户甲", "客户乙"),
                change(0, "SO-2").replace("耳环", "戒指"), change(0, "SO-2").replace(",200,", ",201,"))) {
            assertThrows(InvalidInputException.class, () -> csv(SAMPLE, conflict), conflict);
        }
    }

    @Test
    void acceptsOmittedAmountAndEntireBomWithWarningsButNotPartialBom() {
        String noBom = String.join(",", Arrays.copyOf(change(7, "").split(","), 15)) + ",".repeat(7);
        var data = csv(noBom);
        assertEquals(2, data.warnings.size());
        assertTrue(data.materials.isEmpty());
        assertTrue(data.usages.isEmpty());
        assertThrows(InvalidInputException.class, () -> csv(change(21, "")));
        assertThrows(InvalidInputException.class, () -> csv(change(7, ""), noBom));
        assertThrows(InvalidInputException.class, () -> csv(noBom, change(7, "")));
    }

    @Test
    void validatesNumbersStatusesDatesAndPlainTextBeforeWriting() {
        var bad = Map.ofEntries(
                Map.entry(0, List.of("", "=1+1", "+SUM(A1)", "@x", "字".repeat(81))),
                Map.entry(6, List.of("0", "-1", "1.2", "1e3", "1000000001", "9999999999")),
                Map.entry(7, List.of("-0.01", "12.345", "100000000000000")),
                Map.entry(8, List.of("usd", "￥")), Map.entry(9, List.of("2027-02-29", "45355")),
                Map.entry(10, List.of("2028-02-01")), Map.entry(11, List.of("待确认", "出货")),
                Map.entry(12, List.of("101", "0.5")), Map.entry(14, List.of("2028-02-01")),
                Map.entry(18, List.of("1.0001", "10000000000000")), Map.entry(19, List.of("-1")),
                Map.entry(20, List.of("3651")), Map.entry(21, List.of("0", "0.00001")));
        bad.forEach((column, values) -> values.forEach(value ->
                assertThrows(InvalidInputException.class, () -> csv(change(column, value)), column + " " + value)));
        assertEquals(1, csv(change(6, "1000000000")).count);
        assertEquals(1, csv(change(7, "99999999999999.99")).count);
        assertEquals(1, csv(change(21, "0.0001")).count);
    }

    @Test
    void rejectsUnreadableCsvAndChangedHeaders() {
        assertThrows(InvalidInputException.class, () -> new Snapshot("x.csv", new byte[]{(byte) 0xFF, 1}));
        assertThrows(InvalidInputException.class, () -> new Snapshot("x.xls", SAMPLE.getBytes(UTF_8)));
        var swapped = HEADER.replace("订单号,行号", "行号,订单号");
        assertThrows(InvalidInputException.class, () -> new Snapshot("x.csv", (swapped + "\n" + SAMPLE).getBytes(UTF_8)));
        for (var bad : List.of("", "a,b", SAMPLE + ",", change(3, "\"未闭合"), change(3, "\"a\"b"), change(3, "\"a\nb\""))) {
            assertThrows(InvalidInputException.class, () -> csv(bad), bad);
        }
    }
}
