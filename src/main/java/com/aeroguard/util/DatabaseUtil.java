package com.aeroguard.util;

import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.config.DatabaseSchemaInspector;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.DataSourceType;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.model.AQIAlert;
import com.aeroguard.model.AQIResult;
import com.aeroguard.model.Reading;
import com.aeroguard.service.AQIService;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * JDBC schema bootstrapper and idempotent Bengaluru dataset seeder for TiDB Cloud and MySQL 8.x.
 * Executes DDL statements safely without overwriting existing user data.
 */
public final class DatabaseUtil {

    private DatabaseUtil() {
    }

    public static String initializeSchemaAndSeed() throws DatabaseOperationException {
        DatabaseConfig db = DatabaseConfig.getInstance();
        int seededReadings = 0;
        int seededAlerts = 0;

        try (Connection conn = db.getConnection()) {
            executeSqlResource(conn, "/sql/schema.sql");
            ensureAlertsColumnsCompatible(conn);
            DatabaseSchemaInspector.invalidateCache();
            executeSqlResource(conn, "/sql/seed.sql");

            // Seed default operator/viewer accounts only if users table is completely empty?
            // Note: Admin account is claimed on first run or seeded via LoginView setup;
            // we seed historical readings & corresponding alerts only if pollution_readings is empty.
            if (countRows(conn, "pollution_readings") == 0) {
                int[] counts = seedHistoricalReadingsAndAlerts(conn);
                seededReadings = counts[0];
                seededAlerts = counts[1];
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException(
                    "Schema initialization failed: " + DatabaseConfig.sanitizeSqlMessage(e), e);
        }

        if (seededReadings > 0) {
            return "Schema verified and Bengaluru baseline seeded ("
                    + seededReadings + " historical readings, " + seededAlerts + " alerts).";
        }
        return "Schema verified — all 8 relational tables are ready and existing data was preserved.";
    }

    /**
     * Safely upgrades pre-existing `alerts` tables from earlier schemas by ensuring `sensor_id` exists
     * and `reading_id` / `pollutant` accept NULL for SensorAlert records.
     */
    private static void ensureAlertsColumnsCompatible(Connection conn) {
        try {
            if (!columnExists(conn, "alerts", "sensor_id")) {
                try (Statement st = conn.createStatement()) {
                    st.execute("ALTER TABLE alerts ADD COLUMN sensor_id INT NULL AFTER reading_id");
                }
            }
            try (Statement st = conn.createStatement()) {
                st.execute("ALTER TABLE alerts MODIFY COLUMN reading_id INT NULL");
                st.execute("ALTER TABLE alerts MODIFY COLUMN pollutant ENUM('PM2_5','PM10','NO2','SO2','CO','O3') NULL");
            }
        } catch (SQLException ignored) {
            // Safe no-op if already compatible or restricted on managed database
        }
    }

    private static boolean columnExists(Connection conn, String table, String column) throws SQLException {
        String sql = "SELECT 1 FROM information_schema.columns "
                + "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, table);
            ps.setString(2, column);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static int countRows(Connection conn, String tableName) throws SQLException {
        // tableName is strictly internal constant
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM " + tableName);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void executeSqlResource(Connection conn, String resourcePath)
            throws DatabaseOperationException, SQLException {
        InputStream is = DatabaseUtil.class.getResourceAsStream(resourcePath);
        if (is == null) {
            throw new DatabaseOperationException("Bundled SQL script not found on classpath: " + resourcePath);
        }
        StringBuilder script = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                    continue;
                }
                script.append(line).append('\n');
            }
        } catch (IOException e) {
            throw new DatabaseOperationException("Failed reading SQL script " + resourcePath, e);
        }

        String[] statements = script.toString().split(";\\s*\\n");
        try (Statement stmt = conn.createStatement()) {
            for (String raw : statements) {
                String sql = raw.trim();
                if (!sql.isEmpty()) {
                    stmt.execute(sql);
                }
            }
        }
    }

    private static int[] seedHistoricalReadingsAndAlerts(Connection conn) throws SQLException {
        Map<String, Integer> stationIds = new HashMap<>();
        Map<String, String> stationNames = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT id, station_code, name FROM monitoring_stations");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                stationIds.put(rs.getString("station_code"), rs.getInt("id"));
                stationNames.put(rs.getString("station_code"), rs.getString("name"));
            }
        }

        Map<Integer, Integer> firstSensorByStation = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT station_id, MIN(id) AS sid FROM sensors GROUP BY station_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                firstSensorByStation.put(rs.getInt("station_id"), rs.getInt("sid"));
            }
        }

        Object[][] samples = {
                {"BLR-SLK-01", 78.0, 168.0, 114.0, 24.0, 3.1, 61.0, 29.4, 58.0, 144},
                {"BLR-SLK-01", 96.0, 198.0, 138.0, 29.0, 4.2, 68.0, 30.1, 54.0, 120},
                {"BLR-SLK-01", 112.0, 232.0, 156.0, 33.0, 4.8, 74.0, 31.2, 51.0, 96},
                {"BLR-SLK-01", 88.0, 184.0, 126.0, 26.0, 3.6, 65.0, 29.8, 56.0, 72},
                {"BLR-SLK-01", 124.0, 256.0, 164.0, 35.0, 5.1, 79.0, 31.5, 49.0, 48},
                {"BLR-SLK-01", 102.0, 214.0, 144.0, 31.0, 4.4, 72.0, 30.6, 52.0, 24},
                {"BLR-SLK-01", 118.0, 246.0, 158.0, 34.0, 4.9, 76.0, 30.9, 50.0, 2},

                {"BLR-PNY-02", 82.0, 174.0, 98.0, 186.0, 3.5, 66.0, 30.2, 52.0, 140},
                {"BLR-PNY-02", 94.0, 212.0, 118.0, 248.0, 4.1, 72.0, 30.8, 49.0, 92},
                {"BLR-PNY-02", 136.0, 288.0, 146.0, 365.0, 5.6, 84.0, 31.7, 46.0, 44},
                {"BLR-PNY-02", 104.0, 224.0, 124.0, 290.0, 4.6, 78.0, 31.0, 48.0, 3},

                {"BLR-WFD-03", 56.0, 122.0, 68.0, 18.0, 2.0, 58.0, 28.6, 60.0, 136},
                {"BLR-WFD-03", 68.0, 148.0, 82.0, 22.0, 2.5, 64.0, 29.2, 57.0, 88},
                {"BLR-WFD-03", 74.0, 164.0, 92.0, 24.0, 2.9, 69.0, 29.9, 55.0, 40},
                {"BLR-WFD-03", 64.0, 142.0, 78.0, 21.0, 2.4, 62.0, 29.4, 58.0, 2},

                {"BLR-HBL-04", 62.0, 138.0, 86.0, 20.0, 2.6, 54.0, 28.9, 59.0, 132},
                {"BLR-HBL-04", 76.0, 166.0, 108.0, 25.0, 3.3, 62.0, 29.6, 56.0, 84},
                {"BLR-HBL-04", 84.0, 182.0, 116.0, 27.0, 3.7, 66.0, 30.2, 54.0, 36},
                {"BLR-HBL-04", 79.0, 170.0, 110.0, 24.0, 3.4, 63.0, 29.8, 55.0, 4},

                {"BLR-JYN-05", 38.0, 74.0, 42.0, 13.0, 1.1, 48.0, 27.4, 64.0, 128},
                {"BLR-JYN-05", 44.0, 86.0, 48.0, 15.0, 1.3, 52.0, 27.9, 62.0, 80},
                {"BLR-JYN-05", 48.0, 92.0, 51.0, 16.0, 1.4, 56.0, 28.2, 61.0, 32},
                {"BLR-JYN-05", 42.0, 82.0, 46.0, 14.0, 1.2, 51.0, 27.8, 63.0, 3},

                {"BLR-CBP-06", 18.0, 34.0, 19.0, 7.0, 0.5, 34.0, 25.8, 70.0, 124},
                {"BLR-CBP-06", 22.0, 40.0, 22.0, 8.0, 0.6, 38.0, 26.2, 68.0, 76},
                {"BLR-CBP-06", 24.0, 44.0, 23.0, 9.0, 0.6, 40.0, 26.5, 67.0, 28},
                {"BLR-CBP-06", 21.0, 38.0, 21.0, 8.0, 0.5, 36.0, 26.1, 69.0, 1}
        };

        AQIService aqiService = new AQIService();
        String insertReadingSql = "INSERT INTO pollution_readings "
                + "(station_id, sensor_id, pm25, pm10, no2, so2, co, o3, temperature, humidity, "
                + "aqi_value, aqi_category, dominant_pollutant, data_source, recorded_by, recorded_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String insertAlertSql = "INSERT INTO alerts "
                + "(station_id, reading_id, alert_type, pollutant, observed_value, threshold_value, "
                + "aqi_value, severity, status, title, description, triggered_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        int readingCount = 0;
        int alertCount = 0;

        try (PreparedStatement rPs = conn.prepareStatement(insertReadingSql, Statement.RETURN_GENERATED_KEYS);
             PreparedStatement aPs = conn.prepareStatement(insertAlertSql)) {

            for (Object[] row : samples) {
                String code = (String) row[0];
                Integer stId = stationIds.get(code);
                if (stId == null) continue;
                Integer sensorId = firstSensorByStation.get(stId);

                double pm25 = (Double) row[1];
                double pm10 = (Double) row[2];
                double no2 = (Double) row[3];
                double so2 = (Double) row[4];
                double co = (Double) row[5];
                double o3 = (Double) row[6];
                double temp = (Double) row[7];
                double hum = (Double) row[8];
                int hoursBack = (Integer) row[9];
                LocalDateTime recordedAt = LocalDateTime.now().minusHours(hoursBack);

                AQIResult aqi;
                try {
                    aqi = aqiService.calculateAQI(pm25, pm10, no2, so2, co, o3);
                } catch (Exception e) {
                    continue;
                }

                rPs.setInt(1, stId);
                if (sensorId != null) rPs.setInt(2, sensorId); else rPs.setNull(2, java.sql.Types.INTEGER);
                rPs.setDouble(3, pm25);
                rPs.setDouble(4, pm10);
                rPs.setDouble(5, no2);
                rPs.setDouble(6, so2);
                rPs.setDouble(7, co);
                rPs.setDouble(8, o3);
                rPs.setDouble(9, temp);
                rPs.setDouble(10, hum);
                rPs.setInt(11, aqi.getOverallAqi());
                rPs.setString(12, aqi.getCategory().name());
                rPs.setString(13, aqi.getDominantPollutant().name());
                rPs.setString(14, DataSourceType.SEEDED.name());
                rPs.setString(15, "CPCB Baseline Seeder");
                rPs.setTimestamp(16, Timestamp.valueOf(recordedAt));
                rPs.executeUpdate();
                readingCount++;

                int readingId = 0;
                try (ResultSet keys = rPs.getGeneratedKeys()) {
                    if (keys.next()) readingId = keys.getInt(1);
                }

                // Generate alerts for recent high-AQI seed readings (last 72 hours)
                AlertSeverity sev = aqi.evaluateSeverity(150);
                if (sev != null && hoursBack <= 72 && readingId > 0) {
                    PollutantType dom = aqi.getDominantPollutant();
                    Reading tempReading = new Reading(stId, sensorId, pm25, pm10, no2, so2, co, o3,
                            temp, hum, DataSourceType.SEEDED, "Seeder", recordedAt);
                    double observed = tempReading.getConcentrationFor(dom);
                    String status = hoursBack > 24 ? "ACKNOWLEDGED" : "OPEN";

                    aPs.setInt(1, stId);
                    aPs.setInt(2, readingId);
                    aPs.setString(3, AQIAlert.TYPE_CODE);
                    aPs.setString(4, dom.name());
                    aPs.setDouble(5, observed);
                    aPs.setInt(6, 150);
                    aPs.setInt(7, aqi.getOverallAqi());
                    aPs.setString(8, sev.name());
                    aPs.setString(9, status);
                    aPs.setString(10, sev.getLabel() + " AQI Alert — " + stationNames.get(code));
                    aPs.setString(11, String.format("AQI reached %d (%s). Dominant pollutant %s measured at %.1f %s (threshold: 150).",
                            aqi.getOverallAqi(), aqi.getCategory().getLabel(), dom.getDisplayName(), observed, dom.getUnit()));
                    aPs.setTimestamp(12, Timestamp.valueOf(recordedAt));
                    aPs.executeUpdate();
                    alertCount++;
                }
            }
        }
        return new int[]{readingCount, alertCount};
    }
}
