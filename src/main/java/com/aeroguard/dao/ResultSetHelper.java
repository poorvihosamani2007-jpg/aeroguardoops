package com.aeroguard.dao;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Shared ResultSet column-inspection and safe extraction helpers for schema-adaptive JDBC DAOs.
 */
final class ResultSetHelper {

    private ResultSetHelper() {
    }

    static Set<String> extractColumnLabels(ResultSet rs) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        int count = meta.getColumnCount();
        Set<String> labels = new HashSet<>(count * 2);
        for (int i = 1; i <= count; i++) {
            String label = meta.getColumnLabel(i);
            if (label != null && !label.isBlank()) {
                labels.add(label.toLowerCase(Locale.ROOT));
            }
            String name = meta.getColumnName(i);
            if (name != null && !name.isBlank()) {
                labels.add(name.toLowerCase(Locale.ROOT));
            }
        }
        return labels;
    }

    static boolean hasColumn(Set<String> cols, String name) {
        return name != null && cols.contains(name.toLowerCase(Locale.ROOT));
    }

    static String getStringOrNull(ResultSet rs, Set<String> cols, String column) throws SQLException {
        return hasColumn(cols, column) ? rs.getString(column) : null;
    }

    static Integer getNullableInt(ResultSet rs, Set<String> cols, String column) throws SQLException {
        if (!hasColumn(cols, column)) {
            return null;
        }
        int val = rs.getInt(column);
        return rs.wasNull() ? null : val;
    }

    static int getIntOrDefault(ResultSet rs, Set<String> cols, String column, int fallback) throws SQLException {
        Integer val = getNullableInt(rs, cols, column);
        return val != null ? val : fallback;
    }

    static Double getNullableDouble(ResultSet rs, Set<String> cols, String column) throws SQLException {
        if (!hasColumn(cols, column)) {
            return null;
        }
        double val = rs.getDouble(column);
        return rs.wasNull() ? null : val;
    }

    static LocalDateTime getDateTimeOrNull(ResultSet rs, Set<String> cols, String column) throws SQLException {
        if (!hasColumn(cols, column)) {
            return null;
        }
        Timestamp ts = rs.getTimestamp(column);
        return ts != null ? ts.toLocalDateTime() : null;
    }

    static LocalDate getDateOrNull(ResultSet rs, Set<String> cols, String column) throws SQLException {
        if (!hasColumn(cols, column)) {
            return null;
        }
        Date d = rs.getDate(column);
        return d != null ? d.toLocalDate() : null;
    }

    static <E extends Enum<E>> E parseEnum(Class<E> enumClass, String raw, E fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Enum.valueOf(enumClass, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}

