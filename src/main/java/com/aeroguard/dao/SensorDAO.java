package com.aeroguard.dao;

import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.config.DatabaseSchemaInspector;
import com.aeroguard.config.DatabaseSchemaInspector.SchemaSnapshot;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.enums.SensorType;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.model.SensorFactory;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * JDBC DAO for `sensors`. Returns concrete polymorphic BaseSensor subclasses via SensorFactory.
 */
public class SensorDAO implements BaseDAO<BaseSensor, Integer> {

    private final DatabaseConfig db = DatabaseConfig.getInstance();

    private static final String SELECT_JOIN =
            "SELECT s.*, ms.name AS station_name FROM sensors s "
            + "JOIN monitoring_stations ms ON ms.id = s.station_id ";

    @Override
    public BaseSensor save(BaseSensor sensor) throws DatabaseOperationException {
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            boolean schemaLoaded = !schema.table("sensors").isEmpty();
            boolean hasBattery = !schemaLoaded || schema.hasColumn("sensors", "battery_level");

            String sql = hasBattery
                    ? "INSERT INTO sensors "
                        + "(station_id, sensor_code, serial_number, model_name, sensor_type, measured_pollutant, "
                        + "unit, status, battery_level, installation_date, last_calibrated_at, last_reading_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
                    : "INSERT INTO sensors "
                        + "(station_id, sensor_code, serial_number, model_name, sensor_type, measured_pollutant, "
                        + "unit, status, installation_date, last_calibrated_at, last_reading_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                int idx = 1;
                ps.setInt(idx++, sensor.getStationId());
                ps.setString(idx++, sensor.getSensorCode().trim().toUpperCase());
                ps.setString(idx++, sensor.getSerialNumber().trim().toUpperCase());
                ps.setString(idx++, sensor.getModelName().trim());
                ps.setString(idx++, sensor.getSensorType().name());
                ps.setString(idx++, sensor.getMeasuredPollutantCode().trim().toUpperCase());
                ps.setString(idx++, sensor.getUnit().trim());
                ps.setString(idx++, sensor.getStatus().name());
                if (hasBattery) {
                    ps.setInt(idx++, sensor.getBatteryLevel());
                }
                ps.setDate(idx++, Date.valueOf(sensor.getInstallationDate()));
                ps.setTimestamp(idx++, sensor.getLastCalibratedAt() != null ? Timestamp.valueOf(sensor.getLastCalibratedAt()) : null);
                ps.setTimestamp(idx, sensor.getLastReadingAt() != null ? Timestamp.valueOf(sensor.getLastReadingAt()) : null);
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        sensor.setId(keys.getInt(1));
                    }
                }
                return sensor;
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to create sensor: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public Optional<BaseSensor> findById(Integer id) throws DatabaseOperationException {
        String sql = SELECT_JOIN + "WHERE s.id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch sensor #" + id + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public List<BaseSensor> findAll() throws DatabaseOperationException {
        return findFiltered(null, null, null);
    }

    public List<BaseSensor> findByStationId(int stationId) throws DatabaseOperationException {
        return findFiltered(stationId, null, null);
    }

    public List<BaseSensor> findFiltered(Integer stationId, SensorStatus status, String search)
            throws DatabaseOperationException {
        StringBuilder sql = new StringBuilder(SELECT_JOIN).append("WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (stationId != null && stationId > 0) {
            sql.append("AND s.station_id = ? ");
            params.add(stationId);
        }
        if (status != null) {
            sql.append("AND s.status = ? ");
            params.add(status.name());
        }
        if (search != null && !search.isBlank()) {
            sql.append("AND (LOWER(s.sensor_code) LIKE ? OR LOWER(s.serial_number) LIKE ? "
                    + "OR LOWER(s.model_name) LIKE ? OR LOWER(ms.name) LIKE ?) ");
            String like = "%" + search.trim().toLowerCase() + "%";
            for (int i = 0; i < 4; i++) params.add(like);
        }
        sql.append("ORDER BY s.id ASC");

        List<BaseSensor> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to query sensors: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public boolean update(BaseSensor sensor) throws DatabaseOperationException {
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            boolean schemaLoaded = !schema.table("sensors").isEmpty();
            boolean hasBattery = !schemaLoaded || schema.hasColumn("sensors", "battery_level");

            String sql = hasBattery
                    ? "UPDATE sensors SET station_id = ?, sensor_code = ?, serial_number = ?, "
                        + "model_name = ?, sensor_type = ?, measured_pollutant = ?, unit = ?, status = ?, "
                        + "battery_level = ?, installation_date = ?, last_calibrated_at = ? WHERE id = ?"
                    : "UPDATE sensors SET station_id = ?, sensor_code = ?, serial_number = ?, "
                        + "model_name = ?, sensor_type = ?, measured_pollutant = ?, unit = ?, status = ?, "
                        + "installation_date = ?, last_calibrated_at = ? WHERE id = ?";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                int idx = 1;
                ps.setInt(idx++, sensor.getStationId());
                ps.setString(idx++, sensor.getSensorCode().trim().toUpperCase());
                ps.setString(idx++, sensor.getSerialNumber().trim().toUpperCase());
                ps.setString(idx++, sensor.getModelName().trim());
                ps.setString(idx++, sensor.getSensorType().name());
                ps.setString(idx++, sensor.getMeasuredPollutantCode().trim().toUpperCase());
                ps.setString(idx++, sensor.getUnit().trim());
                ps.setString(idx++, sensor.getStatus().name());
                if (hasBattery) {
                    ps.setInt(idx++, sensor.getBatteryLevel());
                }
                ps.setDate(idx++, Date.valueOf(sensor.getInstallationDate()));
                ps.setTimestamp(idx++, sensor.getLastCalibratedAt() != null ? Timestamp.valueOf(sensor.getLastCalibratedAt()) : null);
                ps.setInt(idx, sensor.getId());
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update sensor: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public boolean markCalibrated(int sensorId) throws DatabaseOperationException {
        String sql = "UPDATE sensors SET status = 'ONLINE', last_calibrated_at = ? WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(LocalDateTime.now()));
            ps.setInt(2, sensorId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to calibrate sensor #" + sensorId + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public void touchLastReading(int sensorId, LocalDateTime timestamp) throws DatabaseOperationException {
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            if (!schema.table("sensors").isEmpty() && !schema.hasColumn("sensors", "last_reading_at")) {
                return;
            }
            String sql = "UPDATE sensors SET last_reading_at = ? WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setTimestamp(1, Timestamp.valueOf(timestamp != null ? timestamp : LocalDateTime.now()));
                ps.setInt(2, sensorId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update sensor last_reading_at: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public boolean deleteById(Integer id) throws DatabaseOperationException {
        String sql = "DELETE FROM sensors WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to delete sensor #" + id + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    static BaseSensor mapRow(ResultSet rs) throws SQLException {
        Set<String> cols = ResultSetHelper.extractColumnLabels(rs);
        LocalDate inst = ResultSetHelper.getDateOrNull(rs, cols, "installation_date");
        LocalDateTime cal = ResultSetHelper.getDateTimeOrNull(rs, cols, "last_calibrated_at");
        LocalDateTime lastRead = ResultSetHelper.getDateTimeOrNull(rs, cols, "last_reading_at");
        LocalDateTime created = ResultSetHelper.getDateTimeOrNull(rs, cols, "created_at");
        LocalDateTime updated = ResultSetHelper.getDateTimeOrNull(rs, cols, "updated_at");

        BaseSensor sensor = SensorFactory.create(
                ResultSetHelper.getIntOrDefault(rs, cols, "id", 0),
                ResultSetHelper.getIntOrDefault(rs, cols, "station_id", 0),
                ResultSetHelper.getStringOrNull(rs, cols, "sensor_code"),
                ResultSetHelper.getStringOrNull(rs, cols, "serial_number"),
                ResultSetHelper.getStringOrNull(rs, cols, "model_name"),
                ResultSetHelper.parseEnum(SensorType.class,
                        ResultSetHelper.getStringOrNull(rs, cols, "sensor_type"), SensorType.PARTICULATE),
                ResultSetHelper.getStringOrNull(rs, cols, "measured_pollutant"),
                ResultSetHelper.getStringOrNull(rs, cols, "unit"),
                ResultSetHelper.parseEnum(SensorStatus.class,
                        ResultSetHelper.getStringOrNull(rs, cols, "status"), SensorStatus.ONLINE),
                ResultSetHelper.getIntOrDefault(rs, cols, "battery_level", 100),
                inst != null ? inst : LocalDate.now(),
                cal,
                lastRead,
                created != null ? created : LocalDateTime.now(),
                updated != null ? updated : LocalDateTime.now()
        );
        sensor.setStationName(ResultSetHelper.getStringOrNull(rs, cols, "station_name"));
        return sensor;
    }
}
