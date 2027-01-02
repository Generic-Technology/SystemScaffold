package com.company.system.server.factory;

import com.company.system.application.exception.InvalidInputException;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class SheetReaderTest {
    private static final String NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final String SHEET = "xl/worksheets/sheet1.xml";

    private static byte[] zip(Map<String, String> parts) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var stream = new ZipOutputStream(bytes, UTF_8)) {
            for (var part : parts.entrySet()) {
                stream.putNextEntry(new ZipEntry(part.getKey()));
                stream.write(part.getValue().getBytes(UTF_8));
                stream.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private static String inlineRow(int number, String csv) {
        var fields = csv.split(",", -1);
        var row = new StringBuilder("<row r=\"" + number + "\">");
        for (int i = 0; i < fields.length; i++) {
            if (fields[i].isEmpty()) continue;
            row.append("<c r=\"").append((char) ('A' + i)).append(number)
                    .append("\" t=\"inlineStr\"><is><t>").append(fields[i]).append("</t></is></c>");
        }
        return row.append("</row>").toString();
    }

    private static String sheet(String data) {
        return "<worksheet xmlns=\"" + NS + "\"><sheetData>" + inlineRow(1, SnapshotTest.HEADER)
                + data + "</sheetData></worksheet>";
    }

    @Test
    void xlsxMixedCellTypesMatchCsvAndRetainPhysicalRowEvenWithMissingAmount() throws IOException {
        var data = SnapshotTest.SAMPLE.replace("264.00", "");
        var row = inlineRow(6, data)
                .replace("t=\"inlineStr\"><is><t>耳环</t></is>", "t=\"s\"><v>0</v>")
                .replace("t=\"inlineStr\"><is><t>120</t></is>", "t=\"n\"><v>120.0</v>");
        String texts = "<sst xmlns=\"" + NS + "\"><si><r><t>耳</t></r><r><t>环</t></r>"
                + "<rPh sb=\"0\" eb=\"2\"><t>erhuan</t></rPh></si></sst>";
        var xlsx = new Snapshot("orders.XLSX", zip(Map.of(SHEET, sheet(row), "xl/sharedStrings.xml", texts)));
        assertEquals(SnapshotTest.csv(data).digest, xlsx.digest);
        assertEquals(6, xlsx.lines.values().iterator().next().row());
        assertEquals(1, xlsx.warnings.size());
    }

    @Test
    void rejectsFormulaEvenWhenTheFileContainsCachedNumericAnswer() throws IOException {
        var row = inlineRow(2, SnapshotTest.SAMPLE).replace(
                "t=\"inlineStr\"><is><t>120</t></is>", "t=\"n\"><f>60*2</f><v>120</v>");
        var bytes = zip(Map.of(SHEET, sheet(row)));
        var error = assertThrows(InvalidInputException.class, () -> new Snapshot("orders.xlsx", bytes));
        assertTrue(error.getMessage().contains("公式"));
    }

    @Test
    void rejectsMissingSharedStringsErrorsAndMisalignedCellCoordinates() throws IOException {
        for (var cell : List.of("<c t=\"s\"><v>9</v></c>", "<c t=\"e\"><v>#N/A</v></c>",
                "<c r=\"A2\"/><c r=\"A2\"/>", "<c r=\"W2\"/>", "<c r=\"A3\"><v>1</v></c>",
                "<c t=\"b\"><v>1</v></c>")) {
            var bytes = zip(Map.of(SHEET, sheet("<row r=\"2\">" + cell + "</row>")));
            assertThrows(InvalidInputException.class, () -> SheetReader.parse("x.xlsx", bytes), cell);
        }
    }

    @Test
    void rejectsMalformedArchivesMultipleWorksheetsAndOverLimitContent() throws IOException {
        for (var parts : List.of(Map.of("readme.txt", "empty"), Map.of(SHEET, "<worksheet>"),
                Map.of(SHEET, sheet(""), "xl/worksheets/sheet2.xml", sheet("")),
                Map.of(SHEET, sheet(""), "xl/unused.xml", " ".repeat(8 * 1024 * 1024)))) {
            var bytes = zip(parts);
            assertThrows(InvalidInputException.class, () -> SheetReader.parse("x.xlsx", bytes));
        }
    }

    @Test
    void exactlyTwoThousandDataRowsFitTheImportWindow() {
        String csv = SnapshotTest.HEADER + "\n" + (SnapshotTest.SAMPLE + "\n").repeat(2000);
        assertEquals(2001, SheetReader.parse("x.csv", csv.getBytes(UTF_8)).size());
        var tooLarge = (csv + SnapshotTest.SAMPLE).getBytes(UTF_8);
        assertThrows(InvalidInputException.class, () -> SheetReader.parse("x.csv", tooLarge));
    }
}
