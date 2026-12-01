package com.aeroguard.dao;

import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.enums.StationStatus;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.model.Station;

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
 * JDBC DAO for `monitoring_stations` using parameterized PreparedStatements and try-with-resources.
 */
public class StationDAO implements BaseDAO<Station, Integer> {

    private final DatabaseConfig db = DatabaseConfig.getInstance();

    private static final String SELECT_ENRICHED =
            "SELECT ms.*, "
            + "(SELECT COUNT(*) FROM sensors s WHERE s.station_id = ms.id) AS sensor_count, "
            + "(SELECT COUNT(*) FROM pollution_readings pr WHERE pr.station_id = ms.id) AS reading_count, "
            + "(SELECT pr.aqi_value FROM pollution_readings pr WHERE pr.station_id = ms.id ORDER BY pr.recorded_at DESC, pr.id DESC LIMIT 1) AS latest_aqi, "
            + "(SELECT pr.aqi_category FROM pollution_readings pr WHERE pr.station_id = ms.id ORDER BY pr.recorded_at DESC, pr.id DESC LIMIT 1) AS latest_category "
            + "FROM monitoring_stations ms ";

    @Override
    public Station save(Station station) throws DatabaseOperationException {
        String sql = "INSERT INTO monitoring_stations "
                + "(station_code, name, area, zone, city, latitude, longitude, status, installation_date, description) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, station.getStationCode().trim().toUpperCase());
            ps.setString(2, station.getName().trim());
            ps.setString(3, station.getArea().trim());
            ps.setString(4, station.getZone().trim());
            ps.setString(5, station.getCity().trim());
            ps.setDouble(6, station.getLatitude());
            ps.setDouble(7, station.getLongitude());
            ps.setString(8, station.getStatus().name());
            ps.setDate(9, Date.valueOf(station.getInstallationDate()));
            ps.setString(10, station.getDescription());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    station.setId(keys.getInt(1));
                }
            }
            return station;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to create monitoring station: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public Optional<Station> findById(Integer id) throws DatabaseOperationException {
        String sql = SELECT_ENRICHED + "WHERE ms.id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch station #" + id + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public Optional<Station> findByCode(String stationCode) throws DatabaseOperationException {
        String sql = SELECT_ENRICHED + "WHERE ms.station_code = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, stationCode.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to query station by code: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public List<Station> findAll() throws DatabaseOperationException {
        return findFiltered(null, null);
    }

    public List<Station> findFiltered(String search, StationStatus status) throws DatabaseOperationException {
        StringBuilder sql = new StringBuilder(SELECT_ENRICHED).append("WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (search != null && !search.isBlank()) {
            sql.append("AND (LOWER(ms.station_code) LIKE ? OR LOWER(ms.name) LIKE ? "
                    + "OR LOWER(ms.area) LIKE ? OR LOWER(ms.zone) LIKE ? OR LOWER(ms.city) LIKE ?) ");
            String like = "%" + search.trim().toLowerCase() + "%";
            for (int i = 0; i < 5; i++) params.add(like);
        }
        if (status != null) {
            sql.append("AND ms.status = ? ");
            params.add(status.name());
        }
        sql.append("ORDER BY ms.id ASC");

        List<Station> list = new ArrayList<>();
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
            throw new DatabaseOperationException("Failed to list monitoring stations: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public boolean update(Station station) throws DatabaseOperationException {
        String sql = "UPDATE monitoring_stations SET station_code = ?, name = ?, area = ?, zone = ?, "
                + "city = ?, latitude = ?, longitude = ?, status = ?, installation_date = ?, description = ? "
                + "WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, station.getStationCode().trim().toUpperCase());
            ps.setString(2, station.getName().trim());
            ps.setString(3, station.getArea().trim());
            ps.setString(4, station.getZone().trim());
            ps.setString(5, station.getCity().trim());
            ps.setDouble(6, station.getLatitude());
            ps.setDouble(7, station.getLongitude());
            ps.setString(8, station.getStatus().name());
            ps.setDate(9, Date.valueOf(station.getInstallationDate()));
            ps.setString(10, station.getDescription());
            ps.setInt(11, station.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update monitoring station: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public boolean deleteById(Integer id) throws DatabaseOperationException {
        String sql = "DELETE FROM monitoring_stations WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to delete monitoring station: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    private Station mapRow(ResultSet rs) throws SQLException {
        Set<String> cols = ResultSetHelper.extractColumnLabels(rs);
        LocalDate instDate = ResultSetHelper.getDateOrNull(rs, cols, "installation_date");
        LocalDateTime created = ResultSetHelper.getDateTimeOrNull(rs, cols, "created_at");
        LocalDateTime updated = ResultSetHelper.getDateTimeOrNull(rs, cols, "updated_at");

        Station s = new Station(
                ResultSetHelper.getIntOrDefault(rs, cols, "id", 0),
                ResultSetHelper.getStringOrNull(rs, cols, "station_code"),
                ResultSetHelper.getStringOrNull(rs, cols, "name"),
                ResultSetHelper.getStringOrNull(rs, cols, "area"),
                ResultSetHelper.getStringOrNull(rs, cols, "zone"),
                ResultSetHelper.getStringOrNull(rs, cols, "city"),
                rs.getDouble("latitude"),
                rs.getDouble("longitude"),
                ResultSetHelper.parseEnum(StationStatus.class,
                        ResultSetHelper.getStringOrNull(rs, cols, "status"), StationStatus.ONLINE),
                instDate != null ? instDate : LocalDate.now(),
                ResultSetHelper.getStringOrNull(rs, cols, "description"),
                created != null ? created : LocalDateTime.now(),
                updated != null ? updated : LocalDateTime.now()
        );
        s.setSensorCount(ResultSetHelper.getIntOrDefault(rs, cols, "sensor_count", 0));
        s.setReadingCount(ResultSetHelper.getIntOrDefault(rs, cols, "reading_count", 0));
        Integer latestAqi = ResultSetHelper.getNullableInt(rs, cols, "latest_aqi");
        if (latestAqi != null) {
            s.setLatestAqi(latestAqi);
        }
        s.setLatestCategory(ResultSetHelper.getStringOrNull(rs, cols, "latest_category"));
        return s;
    }
}
