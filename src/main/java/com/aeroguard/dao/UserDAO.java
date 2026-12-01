package com.aeroguard.dao;

import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.enums.UserRole;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for `users` supporting account creation, authentication lookups, and RBAC listing.
 */
public class UserDAO implements BaseDAO<User, Integer> {

    private final DatabaseConfig db = DatabaseConfig.getInstance();

    @Override
    public User save(User user) throws DatabaseOperationException {
        String sql = "INSERT INTO users (username, full_name, email, password_hash, role, is_active) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername().trim().toLowerCase());
            ps.setString(2, user.getFullName().trim());
            ps.setString(3, user.getEmail());
            ps.setString(4, user.getPasswordHash());
            ps.setString(5, user.getRole().name());
            ps.setBoolean(6, user.isActive());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    user.setId(keys.getInt(1));
                }
            }
            return user;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to create user account: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public Optional<User> findById(Integer id) throws DatabaseOperationException {
        String sql = "SELECT * FROM users WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to query user #" + id + ": "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public Optional<User> findByUsername(String username) throws DatabaseOperationException {
        String sql = "SELECT * FROM users WHERE username = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to query user by username: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    public int countUsers() throws DatabaseOperationException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM users");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to count users: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public List<User> findAll() throws DatabaseOperationException {
        String sql = "SELECT * FROM users ORDER BY id ASC";
        List<User> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to list users: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public boolean update(User user) throws DatabaseOperationException {
        String sql = "UPDATE users SET full_name = ?, email = ?, role = ?, is_active = ? WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, user.getFullName().trim());
            ps.setString(2, user.getEmail());
            ps.setString(3, user.getRole().name());
            ps.setBoolean(4, user.isActive());
            ps.setInt(5, user.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update user: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    @Override
    public boolean deleteById(Integer id) throws DatabaseOperationException {
        String sql = "DELETE FROM users WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to delete user: "
                    + DatabaseConfig.sanitizeSqlMessage(e), e);
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        Timestamp created = rs.getTimestamp("created_at");
        Timestamp updated = rs.getTimestamp("updated_at");
        return new User(
                rs.getInt("id"),
                rs.getString("username"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("password_hash"),
                ResultSetHelper.parseEnum(UserRole.class, rs.getString("role"), UserRole.OPERATOR),
                rs.getBoolean("is_active"),
                created != null ? created.toLocalDateTime() : LocalDateTime.now(),
                updated != null ? updated.toLocalDateTime() : LocalDateTime.now()
        );
    }
}
