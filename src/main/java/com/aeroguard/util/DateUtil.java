package com.aeroguard.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Consistent date and timestamp formatting utilities across UI tables, charts, and CSV exports.
 */
public final class DateUtil {

    public static final DateTimeFormatter DISPLAY_DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    public static final DateTimeFormatter DISPLAY_DATETIME_SEC = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final DateTimeFormatter SHORT_DATETIME = DateTimeFormatter.ofPattern("dd MMM HH:mm");
    public static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    public static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private DateUtil() {
    }

    public static String formatDateTime(LocalDateTime dt) {
        return dt == null ? "—" : dt.format(DISPLAY_DATETIME);
    }

    public static String formatShort(LocalDateTime dt) {
        return dt == null ? "—" : dt.format(SHORT_DATETIME);
    }

    public static String formatDate(LocalDate d) {
        return d == null ? "—" : d.format(ISO_DATE);
    }

    public static String formatFileTimestamp() {
        return LocalDateTime.now().format(FILE_STAMP);
    }

    public static LocalDateTime parseDateTimeFlexible(String text) {
        if (text == null || text.isBlank()) {
            return LocalDateTime.now();
        }
        String trimmed = text.trim().replace('T', ' ');
        try {
            return LocalDateTime.parse(trimmed, DISPLAY_DATETIME_SEC);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(trimmed, DISPLAY_DATETIME);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Timestamp must match 'yyyy-MM-dd HH:mm' or 'yyyy-MM-dd HH:mm:ss'.");
            }
        }
    }
}
