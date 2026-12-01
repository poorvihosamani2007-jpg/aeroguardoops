package com.aeroguard.dao;

import com.aeroguard.abstractclasses.BaseAlert;
import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.config.DatabaseSchemaInspector.ColumnMeta;
import com.aeroguard.config.DatabaseSchemaInspector.SchemaSnapshot;
import com.aeroguard.config.DatabaseSchemaInspector.TableSchema;
import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.AlertStatus;
import com.aeroguard.enums.DataSourceType;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.model.AQIAlert;
import com.aeroguard.model.Reading;
import com.aeroguard.model.SensorAlert;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that DAO SQL builders and ResultSet mappers work safely against both:
 * 1) `database/mysql/schema.sql` (where `alerts` has no `sensor_id` column and `reading_id`/`pollutant` are NOT NULL)
 * 2) `aeroguard/database/schema.sql` (where `alerts` has `sensor_id` and nullable `reading_id`/`pollutant`)
 * 3) Partial/fallback schemas without optional columns.
 */
class SchemaCompatibilitySqlTest {

    private static SchemaSnapshot legacyMysqlSchemaWithoutAlertSensorId() {
        Map<String, ColumnMeta> alerts = Map.ofEntries(
                Map.entry("id", new ColumnMeta(false)),
                Map.entry("station_id", new ColumnMeta(false)),
                Map.entry("reading_id", new ColumnMeta(false)),
                Map.entry("alert_type", new ColumnMeta(false)),
                Map.entry("pollutant", new ColumnMeta(false)),
                Map.entry("observed_value", new ColumnMeta(true)),
                Map.entry("threshold_value", new ColumnMeta(false)),
                Map.entry("aqi_value", new ColumnMeta(false)),
                Map.entry("severity", new ColumnMeta(false)),
                Map.entry("status", new ColumnMeta(false)),
                Map.entry("title", new ColumnMeta(false)),
                Map.entry("description", new ColumnMeta(false)),
                Map.entry("triggered_at", new ColumnMeta(false))
        );
        Map<String, ColumnMeta> readings = Map.of(
                "id", new ColumnMeta(false),
                "station_id", new ColumnMeta(false),
                "sensor_id", new ColumnMeta(true)
        );
        Map<String, ColumnMeta> sensors = Map.of(
                "id", new ColumnMeta(false),
                "station_id", new ColumnMeta(false),
                "sensor_code", new ColumnMeta(false),
                "battery_level", new ColumnMeta(false)
        );
        return new SchemaSnapshot(Map.of(
                "alerts", new TableSchema(alerts),
                "pollution_readings", new TableSchema(readings),
                "sensors", new TableSchema(sensors)
        ));
    }

    private static SchemaSnapshot fullJavaSchemaWithAlertSensorId() {
        Map<String, ColumnMeta> alerts = Map.ofEntries(
                Map.entry("id", new ColumnMeta(false)),
                Map.entry("station_id", new ColumnMeta(false)),
                Map.entry("reading_id", new ColumnMeta(true)),
                Map.entry("sensor_id", new ColumnMeta(true)),
                Map.entry("alert_type", new ColumnMeta(false)),
                Map.entry("pollutant", new ColumnMeta(true)),
                Map.entry("observed_value", new ColumnMeta(true)),
                Map.entry("threshold_value", new ColumnMeta(false)),
                Map.entry("aqi_value", new ColumnMeta(false)),
                Map.entry("severity", new ColumnMeta(false)),
                Map.entry("status", new ColumnMeta(false)),
                Map.entry("title", new ColumnMeta(false)),
                Map.entry("description", new ColumnMeta(false)),
                Map.entry("triggered_at", new ColumnMeta(false))
        );
        Map<String, ColumnMeta> readings = Map.of(
                "id", new ColumnMeta(false),
                "station_id", new ColumnMeta(false),
                "sensor_id", new ColumnMeta(true)
        );
        Map<String, ColumnMeta> sensors = Map.of(
                "id", new ColumnMeta(false),
                "station_id", new ColumnMeta(false),
                "sensor_code", new ColumnMeta(false),
                "battery_level", new ColumnMeta(false)
        );
        return new SchemaSnapshot(Map.of(
                "alerts", new TableSchema(alerts),
                "pollution_readings", new TableSchema(readings),
                "sensors", new TableSchema(sensors)
        ));
    }

    @Test
    void alertSelectJoinOmitsAlertSensorIdWhenColumnDoesNotExist() {
        SchemaSnapshot schema = legacyMysqlSchemaWithoutAlertSensorId();
        String sql = AlertDAO.buildSelectJoinSql(schema);

        assertFalse(sql.contains("a.sensor_id"), "SQL must not reference missing a.sensor_id column");
        assertTrue(sql.contains("LEFT JOIN pollution_readings pr ON pr.id = a.reading_id"));
        assertTrue(sql.contains("LEFT JOIN sensors s ON s.id = pr.sensor_id"));
        assertTrue(sql.contains("pr.sensor_id AS resolved_sensor_id"));
        assertFalse(AlertDAO.supportsStandaloneSensorAlerts(schema));
    }

    @Test
    void alertSelectJoinUsesCoalesceWhenBothAlertAndReadingHaveSensorId() {
        SchemaSnapshot schema = fullJavaSchemaWithAlertSensorId();
        String sql = AlertDAO.buildSelectJoinSql(schema);

        assertTrue(sql.contains("COALESCE(a.sensor_id, pr.sensor_id) AS resolved_sensor_id"));
        assertTrue(sql.contains("LEFT JOIN sensors s ON s.id = COALESCE(a.sensor_id, pr.sensor_id)"));
        assertTrue(AlertDAO.supportsStandaloneSensorAlerts(schema));
    }

    @Test
    void alertSelectJoinWorksEvenWhenSchemaSnapshotIsEmptyFallback() {
        SchemaSnapshot empty = new SchemaSnapshot(Map.of());
        String sql = AlertDAO.buildSelectJoinSql(empty);

        assertFalse(sql.contains("a.sensor_id"));
        assertTrue(sql.contains("JOIN monitoring_stations ms ON ms.id = a.station_id"));
        assertTrue(sql.contains("NULL AS resolved_sensor_id"));
    }

    @Test
    void alertInsertOmitsSensorIdWhenMissingAndHandlesOpenSensorAlertSql() {
        SchemaSnapshot legacy = legacyMysqlSchemaWithoutAlertSensorId();
        AQIAlert alert = new AQIAlert(2, 45, PollutantType.PM2_5, 132.5, 150, 295,
                AlertSeverity.POOR, "Poor AQI Alert", "High PM2.5");
        AlertDAO.InsertStatementSpec spec = AlertDAO.buildInsertSpec(legacy, alert);

        assertFalse(spec.sql.contains("sensor_id"), "INSERT must omit sensor_id when column is absent");
        assertTrue(spec.sql.contains("reading_id"));

        String openSensorSql = AlertDAO.buildExistsOpenSensorAlertSql(legacy);
        assertNotNull(openSensorSql);
        assertFalse(openSensorSql.contains("a.sensor_id"));
        assertTrue(openSensorSql.contains("pr.sensor_id = ?"));
    }

    @Test
    void alertMapRowWorksWithoutAlertSensorIdColumnInResultSet() throws Exception {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", 101);
        row.put("station_id", 1);
        row.put("reading_id", 55);
        row.put("alert_type", "CRITICAL_POLLUTION_SPIKE");
        row.put("pollutant", "PM2_5");
        row.put("observed_value", 142.0);
        row.put("threshold_value", 150);
        row.put("aqi_value", 318);
        row.put("severity", "VERY_POOR");
        row.put("status", "OPEN");
        row.put("title", "Very Poor AQI Alert — Silk Board");
        row.put("description", "PM2.5 spike");
        row.put("triggered_at", Timestamp.valueOf(LocalDateTime.of(2026, 12, 1, 10, 0)));
        row.put("acknowledged_by", null);
        row.put("acknowledged_at", null);
        row.put("resolved_by", null);
        row.put("resolved_at", null);
        row.put("resolution_notes", null);
        row.put("created_at", Timestamp.valueOf(LocalDateTime.of(2026, 12, 1, 10, 0)));
        row.put("updated_at", Timestamp.valueOf(LocalDateTime.of(2026, 12, 1, 10, 0)));
        row.put("station_name", "Silk Board Junction CAAQMS");
        row.put("station_code", "BLR-SLK-01");
        row.put("resolved_sensor_id", 3);
        row.put("sensor_code", "SNS-SLK-PM");
        row.put("sensor_battery", 94);

        ResultSet rs = proxyResultSet(row);
        BaseAlert mapped = AlertDAO.mapRow(rs);

        assertInstanceOf(AQIAlert.class, mapped);
        AQIAlert aqi = (AQIAlert) mapped;
        assertEquals(101, aqi.getId());
        assertEquals(55, aqi.getReadingId());
        assertEquals(PollutantType.PM2_5, aqi.getPollutant());
        assertEquals(318, aqi.getAqiValue());
        assertEquals("Silk Board Junction CAAQMS", aqi.getStationName());
        assertEquals(AlertStatus.OPEN, aqi.getStatus());
    }

    @Test
    void alertMapRowBuildsSensorAlertFromResolvedSensorId() throws Exception {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", 102);
        row.put("station_id", 2);
        row.put("alert_type", SensorAlert.TYPE_CODE);
        row.put("severity", "MODERATE");
        row.put("status", "OPEN");
        row.put("title", "Low Battery");
        row.put("description", "Battery below 25%");
        row.put("triggered_at", Timestamp.valueOf(LocalDateTime.of(2026, 12, 1, 11, 0)));
        row.put("station_name", "Peenya");
        row.put("station_code", "BLR-PNY-02");
        row.put("resolved_sensor_id", 9);
        row.put("sensor_code", "SNS-PNY-PM");
        row.put("sensor_battery", 18);

        BaseAlert mapped = AlertDAO.mapRow(proxyResultSet(row));
        assertInstanceOf(SensorAlert.class, mapped);
        SensorAlert sa = (SensorAlert) mapped;
        assertEquals(9, sa.getSensorId());
        assertEquals("SNS-PNY-PM", sa.getSensorCode());
        assertEquals(18, sa.getBatteryLevel());
    }

    @Test
    void readingAndSensorMappingAndSqlHandleMissingOptionalColumns() throws Exception {
        SchemaSnapshot noReadingSensor = new SchemaSnapshot(Map.of(
                "pollution_readings", new TableSchema(Map.of(
                        "id", new ColumnMeta(false),
                        "station_id", new ColumnMeta(false)
                ))
        ));
        String readingSql = ReadingDAO.buildSelectJoinSql(noReadingSensor);
        assertFalse(readingSql.contains("pr.sensor_id"));
        assertTrue(readingSql.contains("NULL AS sensor_code"));

        Map<String, Object> readingRow = new LinkedHashMap<>();
        readingRow.put("id", 7);
        readingRow.put("station_id", 1);
        readingRow.put("pm25", 42.0);
        readingRow.put("pm10", 85.0);
        readingRow.put("no2", 32.0);
        readingRow.put("so2", 12.0);
        readingRow.put("co", 1.1);
        readingRow.put("o3", 40.0);
        readingRow.put("temperature", 27.5);
        readingRow.put("humidity", 60.0);
        readingRow.put("aqi_value", 85);
        readingRow.put("aqi_category", "SATISFACTORY");
        readingRow.put("dominant_pollutant", "PM10");
        readingRow.put("data_source", "SEEDED");
        readingRow.put("recorded_by", "Seeder");
        readingRow.put("recorded_at", Timestamp.valueOf(LocalDateTime.of(2026, 12, 1, 9, 0)));
        readingRow.put("station_name", "Silk Board");
        readingRow.put("station_code", "BLR-SLK-01");
        readingRow.put("sensor_code", null);

        Reading reading = ReadingDAO.mapRow(proxyResultSet(readingRow));
        assertEquals(AQICategory.SATISFACTORY, reading.getAqiCategory());
        assertEquals(PollutantType.PM10, reading.getDominantPollutant());
        assertEquals(DataSourceType.SEEDED, reading.getDataSource());
        assertNull(reading.getSensorId());

        Map<String, Object> sensorRow = new LinkedHashMap<>();
        sensorRow.put("id", 4);
        sensorRow.put("station_id", 1);
        sensorRow.put("sensor_code", "SNS-SLK-PM");
        sensorRow.put("serial_number", "SN-1");
        sensorRow.put("model_name", "BAM-1020");
        sensorRow.put("sensor_type", "PARTICULATE");
        sensorRow.put("measured_pollutant", "PM2_5");
        sensorRow.put("unit", "ug/m3");
        sensorRow.put("status", "ONLINE");
        sensorRow.put("installation_date", Date.valueOf(LocalDate.of(2024, 2, 14)));
        sensorRow.put("station_name", "Silk Board");

        BaseSensor sensor = SensorDAO.mapRow(proxyResultSet(sensorRow));
        assertEquals(100, sensor.getBatteryLevel());
        assertEquals(SensorStatus.ONLINE, sensor.getStatus());
        assertEquals("Silk Board", sensor.getStationName());
    }

    private static ResultSet proxyResultSet(Map<String, Object> data) {
        List<String> keys = List.copyOf(data.keySet());
        final boolean[] lastWasNull = {false};

        ResultSetMetaData meta = (ResultSetMetaData) Proxy.newProxyInstance(
                ResultSetMetaData.class.getClassLoader(),
                new Class<?>[]{ResultSetMetaData.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getColumnCount" -> keys.size();
                    case "getColumnLabel", "getColumnName" -> keys.get(((Integer) args[0]) - 1);
                    default -> throw new UnsupportedOperationException(method.getName());
                });

        return (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(),
                new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("getMetaData".equals(name)) {
                        return meta;
                    }
                    if ("wasNull".equals(name)) {
                        return lastWasNull[0];
                    }
                    String col = (String) args[0];
                    if (!data.containsKey(col)) {
                        throw new java.sql.SQLException("Unknown column '" + col + "'");
                    }
                    Object val = data.get(col);
                    lastWasNull[0] = (val == null);
                    return switch (name) {
                        case "getString" -> val != null ? String.valueOf(val) : null;
                        case "getInt" -> val != null ? ((Number) val).intValue() : 0;
                        case "getDouble" -> val != null ? ((Number) val).doubleValue() : 0.0;
                        case "getTimestamp" -> (Timestamp) val;
                        case "getDate" -> (Date) val;
                        default -> throw new UnsupportedOperationException(name);
                    };
                });
    }
}

