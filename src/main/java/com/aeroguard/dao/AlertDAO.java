package com.aeroguard.dao;

import com.aeroguard.abstractclasses.BaseAlert;
import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.config.DatabaseSchemaInspector;
import com.aeroguard.config.DatabaseSchemaInspector.SchemaSnapshot;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.AlertStatus;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.model.AQIAlert;
import com.aeroguard.model.SensorAlert;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * JDBC DAO for `alerts`. Polymorphically persists and reconstructs AQIAlert and SensorAlert subclasses,
 * adapting SQL JOINs and columns to the connected TiDB Cloud / MySQL schema.
 */
public class AlertDAO implements BaseDAO<BaseAlert, Integer> {

    static final class InsertStatementSpec {
        final String sql;
        final List<Object> values;
        final List<Integer> sqlTypes;

        InsertStatementSpec(String sql, List<Object> values, List<Integer> sqlTypes) {
            this.sql = sql;
            this.values = values;
            this.sqlTypes = sqlTypes;
        }
    }

    private final DatabaseConfig db = DatabaseConfig.getInstance();

    static String buildSelectJoinSql(SchemaSnapshot schema) {
        boolean alertHasSensorId = schema.hasColumn("alerts", "sensor_id");
        boolean alertHasReadingId = schema.hasColumn("alerts", "reading_id");
        boolean readingHasSensorId = schema.hasColumn("pollution_readings", "sensor_id");
        boolean sensorHasBattery = schema.hasColumn("sensors", "battery_level");
        String batteryExpr = sensorHasBattery
                ? "COALESCE(s.battery_level, 100) AS sensor_battery "
                : "100 AS sensor_battery ";

        if (alertHasSensorId && alertHasReadingId && readingHasSensorId) {
            return "SELECT a.*, ms.name AS station_name, ms.station_code AS station_code, "
                    + "COALESCE(a.sensor_id, pr.sensor_id) AS resolved_sensor_id, "
                    + "s.sensor_code AS sensor_code, " + batteryExpr
                    + "FROM alerts a "
                    + "JOIN monitoring_stations ms ON ms.id = a.station_id "
                    + "LEFT JOIN pollution_readings pr ON pr.id = a.reading_id "
                    + "LEFT JOIN sensors s ON s.id = COALESCE(a.sensor_id, pr.sensor_id) ";
        }
        if (alertHasSensorId) {
            return "SELECT a.*, ms.name AS station_name, ms.station_code AS station_code, "
                    + "a.sensor_id AS resolved_sensor_id, "
                    + "s.sensor_code AS sensor_code, " + batteryExpr
                    + "FROM alerts a "
                    + "JOIN monitoring_stations ms ON ms.id = a.station_id "
                    + "LEFT JOIN sensors s ON s.id = a.sensor_id ";
        }
        if (alertHasReadingId && readingHasSensorId) {
            return "SELECT a.*, ms.name AS station_name, ms.station_code AS station_code, "
                    + "pr.sensor_id AS resolved_sensor_id, "
                    + "s.sensor_code AS sensor_code, " + batteryExpr
                    + "FROM alerts a "
                    + "JOIN monitoring_stations ms ON ms.id = a.station_id "
                    + "LEFT JOIN pollution_readings pr ON pr.id = a.reading_id "
                    + "LEFT JOIN sensors s ON s.id = pr.sensor_id ";
        }
        return "SELECT a.*, ms.name AS station_name, ms.station_code AS station_code, "
                + "NULL AS resolved_sensor_id, NULL AS sensor_code, 100 AS sensor_battery "
                + "FROM alerts a "
                + "JOIN monitoring_stations ms ON ms.id = a.station_id ";
    }

    static boolean supportsStandaloneSensorAlerts(SchemaSnapshot schema) {
        boolean readingIdNullable = !schema.hasColumn("alerts", "reading_id")
                || schema.isNullable("alerts", "reading_id");
        return schema.hasColumn("alerts", "sensor_id") && readingIdNullable;
    }

    static InsertStatementSpec buildInsertSpec(SchemaSnapshot schema, BaseAlert alert) {
        boolean schemaLoaded = !schema.table("alerts").isEmpty();
        boolean hasReadingId = !schemaLoaded || schema.hasColumn("alerts", "reading_id");
        boolean hasSensorId = schemaLoaded && schema.hasColumn("alerts", "sensor_id");
        boolean hasAlertType = !schemaLoaded || schema.hasColumn("alerts", "alert_type");
        boolean hasPollutant = !schemaLoaded || schema.hasColumn("alerts", "pollutant");
        boolean hasObserved = !schemaLoaded || schema.hasColumn("alerts", "observed_value");
        boolean hasThreshold = !schemaLoaded || schema.hasColumn("alerts", "threshold_value");
        boolean hasAqiValue = !schemaLoaded || schema.hasColumn("alerts", "aqi_value");

        List<String> cols = new ArrayList<>();
        List<Object> vals = new ArrayList<>();
        List<Integer> types = new ArrayList<>();

        cols.add("station_id");
        vals.add(alert.getStationId());
        types.add(Types.INTEGER);

        Integer readingIdVal = null;
        Integer sensorIdVal = null;
        String alertTypeVal;
        String pollutantVal = null;
        Double observedVal = null;
        int thresholdVal = 0;
        int aqiVal = 0;

        if (alert instanceof AQIAlert aqiAlert) {
            if (aqiAlert.getReadingId() != null && aqiAlert.getReadingId() > 0) {
                readingIdVal = aqiAlert.getReadingId();
            }
            alertTypeVal = AQIAlert.TYPE_CODE;
            if (aqiAlert.getPollutant() != null) {
                pollutantVal = aqiAlert.getPollutant().name();
            } else if (schemaLoaded && !schema.isNullable("alerts", "pollutant")) {
                pollutantVal = PollutantType.PM2_5.name();
            }
            observedVal = aqiAlert.getObservedValue();
            thresholdVal = aqiAlert.getThresholdValue();
            aqiVal = aqiAlert.getAqiValue();
        } else if (alert instanceof SensorAlert sensorAlert) {
            if (sensorAlert.getSensorId() != null && sensorAlert.getSensorId() > 0) {
                sensorIdVal = sensorAlert.getSensorId();
            }
            alertTypeVal = SensorAlert.TYPE_CODE;
            if (schemaLoaded && !schema.isNullable("alerts", "pollutant")) {
                pollutantVal = PollutantType.PM2_5.name();
            }
            observedVal = (double) sensorAlert.getBatteryLevel();
            thresholdVal = 25;
            aqiVal = 0;
        } else {
            alertTypeVal = alert.getAlertType();
            if (schemaLoaded && !schema.isNullable("alerts", "pollutant")) {
                pollutantVal = PollutantType.PM2_5.name();
            }
        }

        if (hasReadingId) {
            cols.add("reading_id");
            vals.add(readingIdVal);
            types.add(Types.INTEGER);
        }
        if (hasSensorId) {
            cols.add("sensor_id");
            vals.add(sensorIdVal);
            types.add(Types.INTEGER);
        }
        if (hasAlertType) {
            cols.add("alert_type");
            vals.add(alertTypeVal);
            types.add(Types.VARCHAR);
        }
        if (hasPollutant) {
            cols.add("pollutant");
            vals.add(pollutantVal);
            types.add(Types.VARCHAR);
        }
        if (hasObserved) {
            cols.add("observed_value");
            vals.add(observedVal);
            types.add(Types.DECIMAL);
        }
        if (hasThreshold) {
            cols.add("threshold_value");
            vals.add(thresholdVal);
            types.add(Types.INTEGER);
        }
        if (hasAqiValue) {
            cols.add("aqi_value");
            vals.add(aqiVal);
            types.add(Types.INTEGER);
        }

        cols.add("severity");
        vals.add(alert.getSeverity().name());
        types.add(Types.VARCHAR);

        cols.add("status");
        vals.add(alert.getStatus().name());
        types.add(Types.VARCHAR);

        cols.add("title");
        vals.add(alert.getTitle());
        types.add(Types.VARCHAR);

        cols.add("description");
        vals.add(alert.getDescription());
        types.add(Types.VARCHAR);

        cols.add("triggered_at");
        vals.add(Timestamp.valueOf(alert.getTriggeredAt()));
        types.add(Types.TIMESTAMP);

        String placeholders = String.join(", ", cols.stream().map(c -> "?").toList());
        String sql = "INSERT INTO alerts (" + String.join(", ", cols) + ") VALUES (" + placeholders + ")";
        return new InsertStatementSpec(sql, vals, types);
    }

    static String buildExistsOpenSensorAlertSql(SchemaSnapshot schema) {
        boolean hasAlertType = schema.hasColumn("alerts", "alert_type");
        if (schema.hasColumn("alerts", "sensor_id")) {
            return hasAlertType
                    ? "SELECT COUNT(*) FROM alerts WHERE sensor_id = ? AND alert_type = ? AND status != 'RESOLVED'"
                    : "SELECT COUNT(*) FROM alerts WHERE sensor_id = ? AND status != 'RESOLVED'";
        }
        if (schema.hasColumn("alerts", "reading_id") && schema.hasColumn("pollution_readings", "sensor_id")) {
            return hasAlertType
                    ? "SELECT COUNT(*) FROM alerts a JOIN pollution_readings pr ON pr.id = a.reading_id "
                        + "WHERE pr.sensor_id = ? AND a.alert_type = ? AND a.status != 'RESOLVED'"
                    : "SELECT COUNT(*) FROM alerts a JOIN pollution_readings pr ON pr.id = a.reading_id "
                        + "WHERE pr.sensor_id = ? AND a.status != 'RESOLVED'";
        }
        return null;
    }

    public boolean supportsStandaloneSensorAlerts() throws DatabaseOperationException {
        try (Connection conn = db.getConnection()) {
            return supportsStandaloneSensorAlerts(DatabaseSchemaInspector.getSnapshot(conn));
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to inspect alert schema: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public BaseAlert save(BaseAlert alert) throws DatabaseOperationException {
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            if (alert instanceof SensorAlert
                    && schema.hasColumn("alerts", "reading_id")
                    && !schema.isNullable("alerts", "reading_id")) {
                throw new DatabaseOperationException(
                        "Connected database `alerts.reading_id` is NOT NULL; standalone SensorAlert cannot be inserted without a reading_id.");
            }
            InsertStatementSpec spec = buildInsertSpec(schema, alert);
            try (PreparedStatement ps = conn.prepareStatement(spec.sql, Statement.RETURN_GENERATED_KEYS)) {
                for (int i = 0; i < spec.values.size(); i++) {
                    Object val = spec.values.get(i);
                    if (val == null) {
                        ps.setNull(i + 1, spec.sqlTypes.get(i));
                    } else if (val instanceof Integer iv) {
                        ps.setInt(i + 1, iv);
                    } else if (val instanceof Double dv) {
                        ps.setDouble(i + 1, dv);
                    } else if (val instanceof Timestamp ts) {
                        ps.setTimestamp(i + 1, ts);
                    } else {
                        ps.setObject(i + 1, val);
                    }
                }
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        alert.setId(keys.getInt(1));
                    }
                }
                return alert;
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to save alert: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public Optional<BaseAlert> findById(Integer id) throws DatabaseOperationException {
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            String sql = buildSelectJoinSql(schema) + "WHERE a.id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch alert #" + id + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public List<BaseAlert> findAll() throws DatabaseOperationException {
        return findFiltered(null, null, null);
    }

    public List<BaseAlert> findFiltered(AlertStatus status, AlertSeverity severity, Integer stationId)
            throws DatabaseOperationException {
        List<BaseAlert> list = new ArrayList<>();
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            StringBuilder sql = new StringBuilder(buildSelectJoinSql(schema)).append("WHERE 1=1 ");
            List<Object> params = new ArrayList<>();

            if (status != null) {
                sql.append("AND a.status = ? ");
                params.add(status.name());
            }
            if (severity != null) {
                sql.append("AND a.severity = ? ");
                params.add(severity.name());
            }
            if (stationId != null && stationId > 0) {
                sql.append("AND a.station_id = ? ");
                params.add(stationId);
            }
            sql.append("ORDER BY a.triggered_at DESC, a.id DESC");

            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapRow(rs));
                    }
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to list alerts: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    /** Checks if an OPEN alert of the same type/severity already exists recently for this station to avoid duplicates. */
    public boolean existsRecentOpenAqiAlert(int stationId, AlertSeverity severity, int withinMinutes)
            throws DatabaseOperationException {
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            boolean hasAlertType = schema.hasColumn("alerts", "alert_type");
            String sql = hasAlertType
                    ? "SELECT COUNT(*) FROM alerts WHERE station_id = ? AND (alert_type IS NULL OR alert_type != ?) "
                        + "AND severity = ? AND status = 'OPEN' AND triggered_at >= ?"
                    : "SELECT COUNT(*) FROM alerts WHERE station_id = ? "
                        + "AND severity = ? AND status = 'OPEN' AND triggered_at >= ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                int idx = 1;
                ps.setInt(idx++, stationId);
                if (hasAlertType) {
                    ps.setString(idx++, SensorAlert.TYPE_CODE);
                }
                ps.setString(idx++, severity.name());
                ps.setTimestamp(idx, Timestamp.valueOf(LocalDateTime.now().minusMinutes(withinMinutes)));
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() && rs.getInt(1) > 0;
                }
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed duplicate alert check: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public boolean existsOpenSensorAlert(int sensorId) throws DatabaseOperationException {
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            String sql = buildExistsOpenSensorAlertSql(schema);
            if (sql == null) {
                return false;
            }
            boolean hasAlertType = schema.hasColumn("alerts", "alert_type");
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, sensorId);
                if (hasAlertType) {
                    ps.setString(2, SensorAlert.TYPE_CODE);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() && rs.getInt(1) > 0;
                }
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed sensor duplicate alert check: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public boolean acknowledge(int alertId, String actorFullName) throws DatabaseOperationException {
        String sql = "UPDATE alerts SET status = 'ACKNOWLEDGED', acknowledged_by = ?, acknowledged_at = ? "
                + "WHERE id = ? AND status = 'OPEN'";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, actorFullName);
            ps.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));
            ps.setInt(3, alertId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to acknowledge alert #" + alertId + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public boolean resolve(int alertId, String actorFullName, String notes) throws DatabaseOperationException {
        String sql = "UPDATE alerts SET status = 'RESOLVED', resolved_by = ?, resolved_at = ?, resolution_notes = ? "
                + "WHERE id = ? AND status != 'RESOLVED'";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, actorFullName);
            ps.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));
            ps.setString(3, notes);
            ps.setInt(4, alertId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to resolve alert #" + alertId + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public boolean update(BaseAlert alert) throws DatabaseOperationException {
        String sql = "UPDATE alerts SET status = ?, acknowledged_by = ?, acknowledged_at = ?, "
                + "resolved_by = ?, resolved_at = ?, resolution_notes = ? WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, alert.getStatus().name());
            ps.setString(2, alert.getAcknowledgedBy());
            ps.setTimestamp(3, alert.getAcknowledgedAt() != null ? Timestamp.valueOf(alert.getAcknowledgedAt()) : null);
            ps.setString(4, alert.getResolvedBy());
            ps.setTimestamp(5, alert.getResolvedAt() != null ? Timestamp.valueOf(alert.getResolvedAt()) : null);
            ps.setString(6, alert.getResolutionNotes());
            ps.setInt(7, alert.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update alert: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public boolean deleteById(Integer id) throws DatabaseOperationException {
        String sql = "DELETE FROM alerts WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to delete alert #" + id + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    static BaseAlert mapRow(ResultSet rs) throws SQLException {
        Set<String> cols = ResultSetHelper.extractColumnLabels(rs);
        String type = ResultSetHelper.getStringOrNull(rs, cols, "alert_type");
        int id = ResultSetHelper.getIntOrDefault(rs, cols, "id", 0);
        int stationId = ResultSetHelper.getIntOrDefault(rs, cols, "station_id", 0);
        AlertSeverity sev = ResultSetHelper.parseEnum(AlertSeverity.class,
                ResultSetHelper.getStringOrNull(rs, cols, "severity"), AlertSeverity.MODERATE);
        AlertStatus st = ResultSetHelper.parseEnum(AlertStatus.class,
                ResultSetHelper.getStringOrNull(rs, cols, "status"), AlertStatus.OPEN);
        String title = ResultSetHelper.getStringOrNull(rs, cols, "title");
        String desc = ResultSetHelper.getStringOrNull(rs, cols, "description");
        LocalDateTime trig = ResultSetHelper.getDateTimeOrNull(rs, cols, "triggered_at");
        String ackBy = ResultSetHelper.getStringOrNull(rs, cols, "acknowledged_by");
        LocalDateTime ackAt = ResultSetHelper.getDateTimeOrNull(rs, cols, "acknowledged_at");
        String resBy = ResultSetHelper.getStringOrNull(rs, cols, "resolved_by");
        LocalDateTime resAt = ResultSetHelper.getDateTimeOrNull(rs, cols, "resolved_at");
        String resNotes = ResultSetHelper.getStringOrNull(rs, cols, "resolution_notes");
        LocalDateTime created = ResultSetHelper.getDateTimeOrNull(rs, cols, "created_at");
        LocalDateTime updated = ResultSetHelper.getDateTimeOrNull(rs, cols, "updated_at");

        BaseAlert alert;
        if (SensorAlert.TYPE_CODE.equalsIgnoreCase(type)) {
            Integer sensorId = ResultSetHelper.getNullableInt(rs, cols, "resolved_sensor_id");
            if (sensorId == null) {
                sensorId = ResultSetHelper.getNullableInt(rs, cols, "sensor_id");
            }
            int battery = ResultSetHelper.getIntOrDefault(rs, cols, "sensor_battery", 100);
            String sensorCode = ResultSetHelper.getStringOrNull(rs, cols, "sensor_code");
            alert = new SensorAlert(id, stationId, sensorId, sensorCode, battery,
                    sev, st, title, desc,
                    trig != null ? trig : LocalDateTime.now(),
                    ackBy, ackAt, resBy, resAt, resNotes,
                    created != null ? created : LocalDateTime.now(),
                    updated != null ? updated : LocalDateTime.now());
        } else {
            Integer readingId = ResultSetHelper.getNullableInt(rs, cols, "reading_id");
            PollutantType pol = ResultSetHelper.parseEnum(PollutantType.class,
                    ResultSetHelper.getStringOrNull(rs, cols, "pollutant"), PollutantType.PM2_5);
            Double obsVal = ResultSetHelper.getNullableDouble(rs, cols, "observed_value");
            int threshold = ResultSetHelper.getIntOrDefault(rs, cols, "threshold_value", 150);
            int aqiValue = ResultSetHelper.getIntOrDefault(rs, cols, "aqi_value", 0);

            alert = new AQIAlert(id, stationId, readingId, pol, obsVal,
                    threshold, aqiValue,
                    sev, st, title, desc,
                    trig != null ? trig : LocalDateTime.now(),
                    ackBy, ackAt, resBy, resAt, resNotes,
                    created != null ? created : LocalDateTime.now(),
                    updated != null ? updated : LocalDateTime.now());
        }
        alert.setStationName(ResultSetHelper.getStringOrNull(rs, cols, "station_name"));
        alert.setStationCode(ResultSetHelper.getStringOrNull(rs, cols, "station_code"));
        return alert;
    }
}
