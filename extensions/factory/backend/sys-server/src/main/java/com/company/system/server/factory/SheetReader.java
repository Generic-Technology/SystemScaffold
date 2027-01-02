package com.company.system.server.factory;

import com.company.system.application.exception.InvalidInputException;
import javax.xml.stream.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipInputStream;

/** 单工作表文本导入。限制解压规模，不解析外部实体，不使用公式缓存或推断工作簿日期。 */
final class SheetReader {
    private SheetReader() {}
    record Row(int number, List<String> cells) {}
    private static final int MAX_ROWS = 2001;
    private static final int WIDTH = 22;

    static List<Row> parse(String filename, byte[] content) {
        try {
            var name = Objects.toString(filename, "").toLowerCase(Locale.ROOT);
            if (name.endsWith(".csv")) return csv(StandardCharsets.UTF_8.newDecoder()
                    .decode(ByteBuffer.wrap(content)).toString().replaceFirst("^\uFEFF", ""));
            if (name.endsWith(".xlsx")) return xlsx(content);
            throw new InvalidInputException("仅支持 UTF-8 CSV 或单表 XLSX");
        } catch (IOException | XMLStreamException | IllegalArgumentException | IndexOutOfBoundsException invalid) {
            throw new InvalidInputException("无法读取表格，请检查文件格式、文本编码或共享字符串");
        }
    }

    private static void add(List<Row> rows, int number, List<String> cells) {
        if (cells.stream().allMatch(String::isBlank)) return;
        if (rows.size() >= MAX_ROWS || cells.size() != WIDTH || cells.stream().anyMatch(s -> s.length() > 256)) {
            throw new InvalidInputException("第 " + number + " 行格式错误，仅支持 22 列、最多 2000 行数据、每格最多 256 字符");
        }
        rows.add(new Row(number, cells.stream().map(String::strip).toList()));
    }

    private static List<Row> csv(String text) {
        List<Row> rows = new ArrayList<>();
        List<String> cells = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false, closed = false;
        int line = 1;
        for (int i = 0; i <= text.length(); i++) {
            char c = i == text.length() ? '\n' : text.charAt(i);
            if (c == '\n' || c == '\r' || c == ',') {
                if (quoted) {
                    if (c != ',') throw new InvalidInputException("不支持跨行单元格或未闭合的引号");
                    value.append(',');
                    continue;
                }
                if (cells.size() == WIDTH) throw new InvalidInputException("第 " + line + " 行超过模板列数");
                cells.add(value.toString());
                value.setLength(0);
                closed = false;
                if (c != ',') {
                    add(rows, line++, cells);
                    cells.clear();
                    if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                }
            } else if (c == '"') {
                if (quoted && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    value.append('"');
                    i++;
                } else if (quoted) {
                    quoted = false;
                    closed = true;
                } else if (value.isEmpty() && !closed) quoted = true;
                else throw new InvalidInputException("请检查第 " + line + " 行引号");
            } else {
                if (closed) throw new InvalidInputException("第 " + line + " 行引号后有多余内容");
                value.append(c);
            }
        }
        return rows;
    }

    private static XMLStreamReader reader(byte[] xml) throws XMLStreamException {
        var factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        return factory.createXMLStreamReader(new ByteArrayInputStream(xml));
    }

    // Excel 将东亚文字的读音作为 rPh 单独保存，其内容不属于单元格的实际值。
    private static int next(XMLStreamReader xml) throws XMLStreamException {
        while (true) {
            int event = xml.next();
            if (event == XMLStreamConstants.DTD) throw new InvalidInputException("工作簿中不允许使用 DTD");
            if (event != XMLStreamConstants.START_ELEMENT || !xml.getLocalName().equals("rPh")) return event;
            int level = 1;
            while (level > 0) {
                int nested = xml.next();
                if (nested == XMLStreamConstants.START_ELEMENT) level++;
                else if (nested == XMLStreamConstants.END_ELEMENT) level--;
            }
        }
    }

    private static List<Row> xlsx(byte[] content) throws IOException, XMLStreamException {
        byte[] sheet = null;
        List<String> strings = new ArrayList<>();
        int remaining = 8 * 1024 * 1024, entries = 0;
        try (var zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                byte[] part = zip.readNBytes(remaining + 1);
                remaining -= part.length;
                if (++entries > 128 || remaining < 0) throw new InvalidInputException("工作簿超过解压限制，请分批导出 CSV");
                String path = entry.getName();
                if (path.matches("xl/worksheets/[^/]+\\.xml")) {
                    if (sheet != null) throw new InvalidInputException("请只保留一张待导入的工作表");
                    sheet = part;
                } else if (path.equals("xl/sharedStrings.xml")) {
                    var xml = reader(part);
                    var value = new StringBuilder();
                    while (xml.hasNext()) {
                        int event = next(xml);
                        if (event == XMLStreamConstants.START_ELEMENT && xml.getLocalName().equals("t")) {
                            value.append(xml.getElementText());
                        } else if (event == XMLStreamConstants.END_ELEMENT && xml.getLocalName().equals("si")) {
                            if (strings.size() >= MAX_ROWS * WIDTH) throw new InvalidInputException("工作簿文本项过多");
                            if (value.length() > 256) throw new InvalidInputException("工作簿共享文本过长");
                            strings.add(value.toString());
                            value.setLength(0);
                        }
                    }
                    xml.close();
                }
            }
        }
        if (sheet == null) throw new InvalidInputException("未找到有效工作表");
        List<Row> rows = new ArrayList<>();
        var xml = reader(sheet);
        int number = 0, column = -1;
        List<String> cells = null;
        String type = null;
        StringBuilder value = new StringBuilder();
        while (xml.hasNext()) {
            int event = next(xml);
            if (event == XMLStreamConstants.START_ELEMENT) {
                switch (xml.getLocalName()) {
                    case "row" -> {
                        if (cells != null) throw new InvalidInputException("工作表行结构无效");
                        var raw = xml.getAttributeValue(null, "r");
                        int next = raw == null ? number + 1 : Integer.parseInt(raw);
                        if (next <= number || next > 1000000) throw new InvalidInputException("工作表行号无效");
                        number = next;
                        column = -1;
                        cells = new ArrayList<>(Collections.nCopies(WIDTH, ""));
                    }
                    case "c" -> {
                        String ref = xml.getAttributeValue(null, "r");
                        int index = ref == null ? column + 1 : ref.matches("[A-V][0-9]+") ? ref.charAt(0) - 'A' : WIDTH;
                        if (cells == null || index <= column || index >= WIDTH ||
                                (ref != null && Integer.parseInt(ref.substring(1)) != number))
                            throw new InvalidInputException("第 " + number + " 行单元格坐标无效");
                        column = index;
                        type = xml.getAttributeValue(null, "t");
                        value.setLength(0);
                    }
                    case "f" -> throw new InvalidInputException("第 " + number + " 行有公式，请先转换为值");
                    case "t", "v" -> value.append(xml.getElementText());
                }
            } else if (event == XMLStreamConstants.END_ELEMENT) {
                if (xml.getLocalName().equals("c") && cells != null) {
                    String item = value.toString();
                    if ("s".equals(type)) item = strings.get(Integer.parseInt(item));
                    if ("e".equals(type)) throw new InvalidInputException("第 " + number + " 行含错误值");
                    if ("b".equals(type)) throw new InvalidInputException("第 " + number + " 行布尔值不能作为文本或数值导入");
                    cells.set(column, item);
                } else if (xml.getLocalName().equals("row") && cells != null) {
                    add(rows, number, cells);
                    cells = null;
                }
            }
        }
        xml.close();
        return rows;
    }
}
