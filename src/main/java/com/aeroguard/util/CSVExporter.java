package com.aeroguard.util;

import com.aeroguard.exceptions.AeroGuardException;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * File handling utility for exporting structured datasets to RFC-4180 CSV and plain-text summary reports.
 * Protects exported cells against spreadsheet formula injection (=, +, -, @).
 */
public final class CSVExporter {

    private CSVExporter() {
    }

    public static Path writeCsv(Path targetPath, List<String> headers, List<List<String>> rows)
            throws AeroGuardException {
        if (targetPath == null) {
            throw new AeroGuardException("Export destination file path cannot be null.");
        }
        try {
            Path parent = targetPath.toAbsolutePath().getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            try (BufferedWriter writer = Files.newBufferedWriter(targetPath, StandardCharsets.UTF_8)) {
                writer.write(joinCsvRow(headers));
                writer.newLine();
                for (List<String> row : rows) {
                    writer.write(joinCsvRow(row));
                    writer.newLine();
                }
            }
            return targetPath;
        } catch (IOException e) {
            throw new AeroGuardException("Failed to export CSV file to " + targetPath + ": " + e.getMessage(), e);
        }
    }

    public static Path writeTextFile(Path targetPath, String content) throws AeroGuardException {
        if (targetPath == null) {
            throw new AeroGuardException("Export destination file path cannot be null.");
        }
        try {
            Path parent = targetPath.toAbsolutePath().getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            Files.writeString(targetPath, content == null ? "" : content, StandardCharsets.UTF_8);
            return targetPath;
        } catch (IOException e) {
            throw new AeroGuardException("Failed to write report file to " + targetPath + ": " + e.getMessage(), e);
        }
    }

    public static String joinCsvRow(List<String> cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(escapeCell(cells.get(i)));
        }
        return sb.toString();
    }

    public static String escapeCell(String raw) {
        String val = raw == null ? "" : raw;
        if (!val.isEmpty()) {
            char first = val.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                val = "'" + val;
            }
        }
        return "\"" + val.replace("\"", "\"\"") + "\"";
    }
}
