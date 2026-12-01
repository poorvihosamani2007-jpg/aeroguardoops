package com.aeroguard.dao;

import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.config.DatabaseSchemaInspector;
import com.aeroguard.config.DatabaseSchemaInspector.SchemaSnapshot;
import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.DataSourceType;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.model.Reading;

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
 * JDBC DAO for `pollution_readings` supporting full CRUD, filtered queries, and latest station lookups.
 */
public class ReadingDAO implements BaseDAO<Reading, Integer> {

    private final DatabaseConfig db = DatabaseConfig.getInstance();

    static String buildSelectJoinSql(SchemaSnapshot schema) {
        boolean schemaLoaded = !schema.table("pollution_readings").isEmpty();
        boolean hasSensorId = !schemaLoaded || schema.hasColumn("pollution_readings", "sensor_id");
        if (hasSensorId) {
            return "SELECT pr.*, ms.name AS station_name, ms.station_code AS station_code, s.sensor_code AS sensor_code "
                    + "FROM pollution_readings pr "
                    + "JOIN monitoring_stations ms ON ms.id = pr.station_id "
                    + "LEFT JOIN sensors s ON s.id = pr.sensor_id ";
        }
        return "SELECT pr.*, ms.name AS station_name, ms.station_code AS station_code, NULL AS sensor_code "
                + "FROM pollution_readings pr "
                + "JOIN monitoring_stations ms ON ms.id = pr.station_id ";
    }

    @Override
    public Reading save(Reading r) throws DatabaseOperationException {
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            boolean schemaLoaded = !schema.table("pollution_readings").isEmpty();
            boolean hasSensorId = !schemaLoaded || schema.hasColumn("pollution_readings", "sensor_id");

            String sql = hasSensorId
                    ? "INSERT INTO pollution_readings "
                        + "(station_id, sensor_id, pm25, pm10, no2, so2, co, o3, temperature, humidity, "
                        + "aqi_value, aqi_category, dominant_pollutant, data_source, recorded_by, recorded_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
                    : "INSERT INTO pollution_readings "
                        + "(station_id, pm25, pm10, no2, so2, co, o3, temperature, humidity, "
                        + "aqi_value, aqi_category, dominant_pollutant, data_source, recorded_by, recorded_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                int idx = 1;
                ps.setInt(idx++, r.getStationId());
                if (hasSensorId) {
                    if (r.getSensorId() != null && r.getSensorId() > 0) {
                        ps.setInt(idx++, r.getSensorId());
                    } else {
                        ps.setNull(idx++, Types.INTEGER);
                    }
                }
                ps.setDouble(idx++, r.getPm25());
                ps.setDouble(idx++, r.getPm10());
                ps.setDouble(idx++, r.getNo2());
                ps.setDouble(idx++, r.getSo2());
                ps.setDouble(idx++, r.getCo());
                ps.setDouble(idx++, r.getO3());
                ps.setDouble(idx++, r.getTemperature());
                ps.setDouble(idx++, r.getHumidity());
                ps.setInt(idx++, r.getAqiValue());
                ps.setString(idx++, r.getAqiCategory().name());
                ps.setString(idx++, r.getDominantPollutant().name());
                ps.setString(idx++, r.getDataSource().name());
                ps.setString(idx++, r.getRecordedBy());
                ps.setTimestamp(idx, Timestamp.valueOf(r.getRecordedAt()));
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        r.setId(keys.getInt(1));
                    }
                }
                return r;
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to save pollution reading: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public Optional<Reading> findById(Integer id) throws DatabaseOperationException {
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            String sql = buildSelectJoinSql(schema) + "WHERE pr.id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch reading #" + id + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public List<Reading> findAll() throws DatabaseOperationException {
        return findFiltered(null, null, null, null, null, 500);
    }

    public List<Reading> findFiltered(Integer stationId, PollutantType dominantPollutant,
                                      DataSourceType source, LocalDateTime from, LocalDateTime to,
                                      int limit) throws DatabaseOperationException {
        List<Reading> list = new ArrayList<>();
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            StringBuilder sql = new StringBuilder(buildSelectJoinSql(schema)).append("WHERE 1=1 ");
            List<Object> params = new ArrayList<>();

            if (stationId != null && stationId > 0) {
                sql.append("AND pr.station_id = ? ");
                params.add(stationId);
            }
            if (dominantPollutant != null) {
                sql.append("AND pr.dominant_pollutant = ? ");
                params.add(dominantPollutant.name());
            }
            if (source != null) {
                sql.append("AND pr.data_source = ? ");
                params.add(source.name());
            }
            if (from != null) {
                sql.append("AND pr.recorded_at >= ? ");
                params.add(Timestamp.valueOf(from));
            }
            if (to != null) {
                sql.append("AND pr.recorded_at <= ? ");
                params.add(Timestamp.valueOf(to));
            }
            sql.append("ORDER BY pr.recorded_at DESC, pr.id DESC LIMIT ?");
            params.add(Math.max(1, Math.min(2000, limit)));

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
            throw new DatabaseOperationException("Failed to query pollution readings: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public Optional<Reading> findLatestByStationId(int stationId) throws DatabaseOperationException {
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            String sql = buildSelectJoinSql(schema)
                    + "WHERE pr.station_id = ? ORDER BY pr.recorded_at DESC, pr.id DESC LIMIT 1";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, stationId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch latest reading for station #" + stationId + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public int countAll() throws DatabaseOperationException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM pollution_readings");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to count readings: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public boolean update(Reading r) throws DatabaseOperationException {
        try (Connection conn = db.getConnection()) {
            SchemaSnapshot schema = DatabaseSchemaInspector.getSnapshot(conn);
            boolean schemaLoaded = !schema.table("pollution_readings").isEmpty();
            boolean hasSensorId = !schemaLoaded || schema.hasColumn("pollution_readings", "sensor_id");

            String sql = hasSensorId
                    ? "UPDATE pollution_readings SET station_id = ?, sensor_id = ?, "
                        + "pm25 = ?, pm10 = ?, no2 = ?, so2 = ?, co = ?, o3 = ?, temperature = ?, humidity = ?, "
                        + "aqi_value = ?, aqi_category = ?, dominant_pollutant = ?, recorded_at = ? "
                        + "WHERE id = ?"
                    : "UPDATE pollution_readings SET station_id = ?, "
                        + "pm25 = ?, pm10 = ?, no2 = ?, so2 = ?, co = ?, o3 = ?, temperature = ?, humidity = ?, "
                        + "aqi_value = ?, aqi_category = ?, dominant_pollutant = ?, recorded_at = ? "
                        + "WHERE id = ?";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                int idx = 1;
                ps.setInt(idx++, r.getStationId());
                if (hasSensorId) {
                    if (r.getSensorId() != null && r.getSensorId() > 0) {
                        ps.setInt(idx++, r.getSensorId());
                    } else {
                        ps.setNull(idx++, Types.INTEGER);
                    }
                }
                ps.setDouble(idx++, r.getPm25());
                ps.setDouble(idx++, r.getPm10());
                ps.setDouble(idx++, r.getNo2());
                ps.setDouble(idx++, r.getSo2());
                ps.setDouble(idx++, r.getCo());
                ps.setDouble(idx++, r.getO3());
                ps.setDouble(idx++, r.getTemperature());
                ps.setDouble(idx++, r.getHumidity());
                ps.setInt(idx++, r.getAqiValue());
                ps.setString(idx++, r.getAqiCategory().name());
                ps.setString(idx++, r.getDominantPollutant().name());
                ps.setTimestamp(idx++, Timestamp.valueOf(r.getRecordedAt()));
                ps.setInt(idx, r.getId());
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update pollution reading #" + r.getId() + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public boolean deleteById(Integer id) throws DatabaseOperationException {
        String sql = "DELETE FROM pollution_readings WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to delete pollution reading #" + id + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    static Reading mapRow(ResultSet rs) throws SQLException {
        Set<String> cols = ResultSetHelper.extractColumnLabels(rs);
        Integer sensorId = ResultSetHelper.getNullableInt(rs, cols, "sensor_id");
        LocalDateTime recAt = ResultSetHelper.getDateTimeOrNull(rs, cols, "recorded_at");
        LocalDateTime created = ResultSetHelper.getDateTimeOrNull(rs, cols, "created_at");
        LocalDateTime updated = ResultSetHelper.getDateTimeOrNull(rs, cols, "updated_at");
        int aqiValue = ResultSetHelper.getIntOrDefault(rs, cols, "aqi_value", 0);

        Reading r = new Reading(
                ResultSetHelper.getIntOrDefault(rs, cols, "id", 0),
                ResultSetHelper.getIntOrDefault(rs, cols, "station_id", 0),
                sensorId,
                rs.getDouble("pm25"),
                rs.getDouble("pm10"),
                rs.getDouble("no2"),
                rs.getDouble("so2"),
                rs.getDouble("co"),
                rs.getDouble("o3"),
                rs.getDouble("temperature"),
                rs.getDouble("humidity"),
                aqiValue,
                ResultSetHelper.parseEnum(AQICategory.class,
                        ResultSetHelper.getStringOrNull(rs, cols, "aqi_category"), AQICategory.fromAqi(aqiValue)),
                ResultSetHelper.parseEnum(PollutantType.class,
                        ResultSetHelper.getStringOrNull(rs, cols, "dominant_pollutant"), PollutantType.PM2_5),
                ResultSetHelper.parseEnum(DataSourceType.class,
                        ResultSetHelper.getStringOrNull(rs, cols, "data_source"), DataSourceType.MANUAL),
                ResultSetHelper.getStringOrNull(rs, cols, "recorded_by"),
                recAt != null ? recAt : LocalDateTime.now(),
                created != null ? created : LocalDateTime.now(),
                updated != null ? updated : LocalDateTime.now()
        );
        r.setStationName(ResultSetHelper.getStringOrNull(rs, cols, "station_name"));
        r.setStationCode(ResultSetHelper.getStringOrNull(rs, cols, "station_code"));
        r.setSensorCode(ResultSetHelper.getStringOrNull(rs, cols, "sensor_code"));
        return r;
    }
}
