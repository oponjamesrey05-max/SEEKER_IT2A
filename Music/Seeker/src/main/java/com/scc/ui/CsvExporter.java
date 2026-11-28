package com.scc.ui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Writes report data to a CSV file in the "reports" folder. The file opens in Excel or Google Sheets. */
final class CsvExporter {

    private CsvExporter(){
    }

    /** Returns the full path of the file written, or null if writing failed. */
    static Path export(String baseName, String[] header, List<String[]> rows){
        Path dir = Paths.get("reports");
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path file = dir.resolve(baseName + "_" + stamp + ".csv");

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // byte-order mark so Excel reads the file as UTF-8
        appendRow(sb, header);
        for (String[] row : rows) {
            appendRow(sb, row);
        }

        try {
            Files.createDirectories(dir);
            Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
            return file.toAbsolutePath();
        } catch (IOException e) {
            System.err.println("Error writing CSV file: " + e.getMessage());
            return null;
        }
    }

    private static void appendRow(StringBuilder sb, String[] cells){
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(escape(cells[i]));
        }
        sb.append("\r\n");
    }

    private static String escape(String value){
        if (value == null) return "";

        String v = value;

        // text that starts like a formula would be run by Excel, so mark it as plain text
        if (!v.isEmpty()) {
            char first = v.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                v = "'" + v;
            }
        }

        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}