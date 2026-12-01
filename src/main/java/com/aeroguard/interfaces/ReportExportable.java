package com.aeroguard.interfaces;

import com.aeroguard.exceptions.AeroGuardException;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/**
 * Contract for report generators supporting CSV file export and structured preview generation.
 */
public interface ReportExportable {

    enum ReportType {
        STATIONS("Monitoring Stations Report"),
        SENSORS("Sensor Inventory & Health Report"),
        READINGS("Pollution Readings Report"),
        AQI_TRENDS("AQI Daily Trends Report"),
        ALERTS("Pollution & Sensor Alerts Report"),
        ANALYTICS("Station Analytics Summary Report");

        private final String displayName;

        ReportType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    Path exportToCsv(ReportType type, Path targetFile) throws AeroGuardException;

    Path exportToCsv(ReportType type, Path targetFile, Integer stationId, LocalDate from, LocalDate to)
            throws AeroGuardException;

    String buildTextPreview(ReportType type, Integer stationId, LocalDate from, LocalDate to)
            throws AeroGuardException;

    List<String> getColumnHeaders(ReportType type);
}
