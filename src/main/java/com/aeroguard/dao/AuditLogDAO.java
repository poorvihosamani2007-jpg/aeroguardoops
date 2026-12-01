package com.aeroguard.dao;

import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.model.AuditLog;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC DAO for `audit_logs` recording user actions and system events.
 */
public class AuditLogDAO {

    private final DatabaseConfig db = DatabaseConfig.getInstance();

    public void log(String actorUsername, String actorRole, String action,
                    String entityType, String entityId, String details) {
        String sql = "INSERT INTO audit_logs (actor_username, actor_role, action, entity_type, entity_id, details) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, actorUsername != null ? actorUsername : "system");
            ps.setString(2, actorRole != null ? actorRole : "SYSTEM");
            ps.setString(3, action);
            ps.setString(4, entityType);
            ps.setString(5, entityId);
            ps.setString(6, details);
            ps.executeUpdate();
        } catch (Exception ignored) {
            // Non-blocking audit logging should not crash primary workflows
        }
    }

    public List<AuditLog> findRecent(int limit) throws DatabaseOperationException {
        String sql = "SELECT * FROM audit_logs ORDER BY created_at DESC, id DESC LIMIT ?";
        List<AuditLog> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, Math.min(200, limit)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp created = rs.getTimestamp("created_at");
                    list.add(new AuditLog(
                            rs.getInt("id"),
                            rs.getString("actor_username"),
                            rs.getString("actor_role"),
                            rs.getString("action"),
                            rs.getString("entity_type"),
                            rs.getString("entity_id"),
                            rs.getString("details"),
                            created != null ? created.toLocalDateTime() : LocalDateTime.now()
                    ));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch audit logs: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }
}
