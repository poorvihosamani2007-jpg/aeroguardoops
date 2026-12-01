package com.aeroguard.config;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Read-only runtime inspector for the connected TiDB Cloud / MySQL database schema.
 * Queries information_schema.COLUMNS (without modifying any tables or data) so DAOs
 * adapt to the actual columns, joins, and nullability constraints present in the database.
 */
public final class DatabaseSchemaInspector {

    public static final class ColumnMeta {
        private final boolean nullable;

        public ColumnMeta(boolean nullable) {
            this.nullable = nullable;
        }

        public boolean isNullable() {
            return nullable;
        }
    }

    public static final class TableSchema {
        private final Map<String, ColumnMeta> columns;

        public TableSchema(Map<String, ColumnMeta> columns) {
            this.columns = Collections.unmodifiableMap(columns);
        }

        public boolean hasColumn(String columnName) {
            return columnName != null && columns.containsKey(columnName.toLowerCase(Locale.ROOT));
        }

        public boolean isNullable(String columnName) {
            if (columnName == null) {
                return true;
            }
            ColumnMeta meta = columns.get(columnName.toLowerCase(Locale.ROOT));
            return meta != null && meta.isNullable();
        }

        public boolean isEmpty() {
            return columns.isEmpty();
        }
    }

    public static final class SchemaSnapshot {
        private final Map<String, TableSchema> tables;

        public SchemaSnapshot(Map<String, TableSchema> tables) {
            this.tables = Collections.unmodifiableMap(tables);
        }

        public TableSchema table(String tableName) {
            if (tableName == null) {
                return new TableSchema(Map.of());
            }
            return tables.getOrDefault(tableName.toLowerCase(Locale.ROOT), new TableSchema(Map.of()));
        }

        public boolean hasColumn(String tableName, String columnName) {
            return table(tableName).hasColumn(columnName);
        }

        public boolean isNullable(String tableName, String columnName) {
            return table(tableName).isNullable(columnName);
        }
    }

    private static final Map<String, SchemaSnapshot> CACHE = new ConcurrentHashMap<>();

    private DatabaseSchemaInspector() {
    }

    public static void invalidateCache() {
        CACHE.clear();
    }

    public static SchemaSnapshot getSnapshot(Connection conn) {
        AppConfig cfg = AppConfig.getInstance();
        String cacheKey = cfg.getJdbcUrl() + "|" + cfg.getDbUser();
        SchemaSnapshot cached = CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        SchemaSnapshot loaded = inspectConnection(conn);
        if (!loaded.table("alerts").isEmpty() || !loaded.table("monitoring_stations").isEmpty()) {
            CACHE.put(cacheKey, loaded);
        }
        return loaded;
    }

    public static SchemaSnapshot inspectConnection(Connection conn) {
        Map<String, Map<String, ColumnMeta>> collected = new HashMap<>();
        String sql = "SELECT LOWER(TABLE_NAME) AS tbl, LOWER(COLUMN_NAME) AS col, UPPER(IS_NULLABLE) AS nullable_flag "
                + "FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() "
                + "AND LOWER(TABLE_NAME) IN ("
                + "'users','monitoring_stations','sensors','pollution_readings',"
                + "'alerts','recommendations','app_settings','audit_logs')";

        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String tbl = rs.getString("tbl");
                String col = rs.getString("col");
                boolean nullable = "YES".equalsIgnoreCase(rs.getString("nullable_flag"));
                if (tbl != null && col != null) {
                    collected.computeIfAbsent(tbl, k -> new HashMap<>()).put(col, new ColumnMeta(nullable));
                }
            }
        } catch (SQLException ignored) {
            // Fall back to JDBC DatabaseMetaData below
        }

        if (collected.isEmpty()) {
            inspectViaDatabaseMetaData(conn, collected);
        }

        Map<String, TableSchema> finalized = new HashMap<>();
        for (Map.Entry<String, Map<String, ColumnMeta>> entry : collected.entrySet()) {
            finalized.put(entry.getKey(), new TableSchema(entry.getValue()));
        }
        return new SchemaSnapshot(finalized);
    }

    private static void inspectViaDatabaseMetaData(Connection conn, Map<String, Map<String, ColumnMeta>> collected) {
        String[] tableNames = {
                "users", "monitoring_stations", "sensors", "pollution_readings",
                "alerts", "recommendations", "app_settings", "audit_logs"
        };
        try {
            DatabaseMetaData meta = conn.getMetaData();
            String catalog = conn.getCatalog();
            for (String table : tableNames) {
                try (ResultSet rs = meta.getColumns(catalog, null, table, null)) {
                    while (rs.next()) {
                        String col = rs.getString("COLUMN_NAME");
                        int nullableInt = rs.getInt("NULLABLE");
                        boolean nullable = nullableInt != DatabaseMetaData.columnNoNulls;
                        if (col != null) {
                            collected.computeIfAbsent(table, k -> new HashMap<>())
                                    .put(col.toLowerCase(Locale.ROOT), new ColumnMeta(nullable));
                        }
                    }
                }
            }
        } catch (SQLException ignored) {
            // Safe fallback if driver/permissions block metadata lookup
        }
    }
}

