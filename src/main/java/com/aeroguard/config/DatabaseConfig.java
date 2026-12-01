package com.aeroguard.config;

import com.aeroguard.exceptions.DatabaseOperationException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Central JDBC connection manager for TiDB Cloud and MySQL 8.x databases.
 * Never silently falls back to mock or in-memory storage; reports clear connection diagnostics.
 */
public final class DatabaseConfig {

    public static final class ConnectionStatus {
        private final boolean connected;
        private final boolean tablesReady;
        private final String serverVersion;
        private final String endpoint;
        private final String errorMessage;

        public ConnectionStatus(boolean connected, boolean tablesReady, String serverVersion,
                                String endpoint, String errorMessage) {
            this.connected = connected;
            this.tablesReady = tablesReady;
            this.serverVersion = serverVersion;
            this.endpoint = endpoint;
            this.errorMessage = errorMessage;
        }

        public boolean isConnected() { return connected; }
        public boolean isTablesReady() { return tablesReady; }
        public String getServerVersion() { return serverVersion; }
        public String getEndpoint() { return endpoint; }
        public String getErrorMessage() { return errorMessage; }
    }

    private static final DatabaseConfig INSTANCE = new DatabaseConfig();
    private final AtomicReference<ConnectionStatus> lastStatus = new AtomicReference<>(
            new ConnectionStatus(false, false, null, AppConfig.getInstance().getMaskedConnectionSummary(),
                    "Connection not yet verified."));

    private DatabaseConfig() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("MySQL Connector/J JDBC driver not found on classpath.", e);
        }
    }

    public static DatabaseConfig getInstance() {
        return INSTANCE;
    }

    public Connection getConnection() throws DatabaseOperationException {
        AppConfig config = AppConfig.getInstance();
        if (!config.hasCredentialsConfigured()) {
            throw new DatabaseOperationException(
                    "Database credentials are not configured. Set DB_HOST, DB_PORT, DB_NAME, DB_USER, and DB_PASSWORD in `.env` or environment variables.");
        }
        String url = config.getJdbcUrl();
        try {
            return DriverManager.getConnection(url, config.getDbUser(), config.getDbPassword());
        } catch (SQLException e) {
            throw new DatabaseOperationException(
                    "Failed to connect to database (" + config.getMaskedConnectionSummary() + "): "
                            + sanitizeSqlMessage(e), e);
        }
    }

    public ConnectionStatus checkConnectionStatus() {
        AppConfig config = AppConfig.getInstance();
        String endpoint = config.getMaskedConnectionSummary();
        if (!config.hasCredentialsConfigured()) {
            ConnectionStatus status = new ConnectionStatus(false, false, null, endpoint,
                    "Database credentials missing. Configure `.env` (see `.env.example`) or click Configure DB.");
            lastStatus.set(status);
            return status;
        }

        try (Connection conn = getConnection();
             PreparedStatement verPs = conn.prepareStatement("SELECT VERSION()");
             ResultSet verRs = verPs.executeQuery()) {

            String version = verRs.next() ? verRs.getString(1) : "MySQL-Compatible";
            boolean tablesReady = verifyCoreTablesExist(conn);
            String msg = tablesReady ? null : "Connected, but AeroGuard schema tables are not initialized yet.";
            ConnectionStatus status = new ConnectionStatus(true, tablesReady, version, endpoint, msg);
            lastStatus.set(status);
            return status;
        } catch (Exception e) {
            ConnectionStatus status = new ConnectionStatus(false, false, null, endpoint, e.getMessage());
            lastStatus.set(status);
            return status;
        }
    }

    private boolean verifyCoreTablesExist(Connection conn) {
        String sql = "SELECT COUNT(*) FROM information_schema.tables "
                + "WHERE table_schema = DATABASE() AND table_name IN "
                + "('users','monitoring_stations','sensors','pollution_readings','alerts','recommendations','app_settings','audit_logs')";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) >= 8;
        } catch (SQLException e) {
            return false;
        }
    }

    public ConnectionStatus getLastStatus() {
        return lastStatus.get();
    }

    public static String sanitizeSqlMessage(SQLException e) {
        if (e == null || e.getMessage() == null) {
            return "Unknown SQL error.";
        }
        // Strip potential password leaks if any driver echoes URL parameters
        return e.getMessage().replaceAll("(?i)password=[^&\\s]+", "password=***");
    }
}
