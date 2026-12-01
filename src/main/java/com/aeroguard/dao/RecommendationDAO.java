package com.aeroguard.dao;

import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.enums.AQICategory;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.model.Recommendation;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for the `recommendations` table storing CPCB category advisories.
 */
public class RecommendationDAO {

    private final DatabaseConfig db = DatabaseConfig.getInstance();

    public List<Recommendation> findAll() throws DatabaseOperationException {
        String sql = "SELECT * FROM recommendations ORDER BY min_aqi ASC";
        List<Recommendation> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch recommendations: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public Optional<Recommendation> findByCategory(AQICategory category) throws DatabaseOperationException {
        String sql = "SELECT * FROM recommendations WHERE aqi_category = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, category.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch recommendation for " + category + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public boolean update(Recommendation rec) throws DatabaseOperationException {
        String sql = "UPDATE recommendations SET headline = ?, outdoor_activity = ?, mask_guidance = ?, "
                + "ventilation_advice = ?, sensitive_groups_advice = ?, environmental_action = ?, disclaimer = ? "
                + "WHERE aqi_category = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, rec.getHeadline());
            ps.setString(2, rec.getOutdoorActivity());
            ps.setString(3, rec.getMaskGuidance());
            ps.setString(4, rec.getVentilationAdvice());
            ps.setString(5, rec.getSensitiveGroupsAdvice());
            ps.setString(6, rec.getEnvironmentalAction());
            ps.setString(7, rec.getDisclaimer());
            ps.setString(8, rec.getAqiCategory().name());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update recommendation: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    private Recommendation mapRow(ResultSet rs) throws SQLException {
        Timestamp updated = rs.getTimestamp("updated_at");
        return new Recommendation(
                rs.getInt("id"),
                ResultSetHelper.parseEnum(AQICategory.class, rs.getString("aqi_category"), AQICategory.GOOD),
                rs.getInt("min_aqi"),
                rs.getInt("max_aqi"),
                rs.getString("headline"),
                rs.getString("outdoor_activity"),
                rs.getString("mask_guidance"),
                rs.getString("ventilation_advice"),
                rs.getString("sensitive_groups_advice"),
                rs.getString("environmental_action"),
                rs.getString("disclaimer"),
                updated != null ? updated.toLocalDateTime() : LocalDateTime.now()
        );
    }
}
