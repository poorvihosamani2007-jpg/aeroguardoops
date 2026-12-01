package com.aeroguard.config;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/**
 * Loads and persists AeroGuard database configuration securely without hardcoding credentials.
 * Resolution order:
 * 1. Runtime overrides (optional, set via Configure DB dialog during the active session)
 * 2. System environment variables (DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD, DB_SSL or AEROGUARD_DB_*)
 * 3. Local `.env` file in the project root (or `aeroguard/.env` / `../.env`)
 * 4. Bundled `/config/db.properties` non-sensitive defaults
 */
public final class AppConfig {

    private static final AppConfig INSTANCE = new AppConfig();

    private final Properties defaults = new Properties();
    private final Map<String, String> dotEnvValues = new HashMap<>();
    private final Map<String, String> runtimeOverrides = new HashMap<>();
    private Path loadedDotEnvPath;

    private AppConfig() {
        loadBundledProperties();
        reloadEnvFiles();
    }

    public static AppConfig getInstance() {
        return INSTANCE;
    }

    private void loadBundledProperties() {
        try (InputStream is = getClass().getResourceAsStream("/config/db.properties")) {
            if (is != null) {
                defaults.load(is);
            }
        } catch (IOException ignored) {
            // Built-in safe defaults apply
        }
    }

    public synchronized void reloadEnvFiles() {
        reloadEnvFiles(Paths.get("").toAbsolutePath().normalize());
    }

    synchronized void reloadEnvFiles(Path baseDir) {
        dotEnvValues.clear();
        loadedDotEnvPath = null;
        DatabaseSchemaInspector.invalidateCache();

        Path found = findExistingDotEnv(baseDir);
        if (found != null) {
            parseDotEnv(found);
            loadedDotEnvPath = found;
        }
    }

    static Path findExistingDotEnv(Path baseDir) {
        Path normalized = (baseDir == null ? Paths.get("") : baseDir).toAbsolutePath().normalize();
        List<Path> candidates = candidateDotEnvPaths(normalized);
        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    static List<Path> candidateDotEnvPaths(Path normalizedBaseDir) {
        Path inBase = normalizedBaseDir.resolve(".env");
        Path inAeroguard = normalizedBaseDir.resolve("aeroguard").resolve(".env");
        Path parent = normalizedBaseDir.getParent();
        if (parent != null) {
            return List.of(inBase, inAeroguard, parent.resolve(".env"));
        }
        return List.of(inBase, inAeroguard);
    }

    public synchronized Path getTargetDotEnvSavePath() {
        return getTargetDotEnvSavePath(Paths.get("").toAbsolutePath().normalize());
    }

    synchronized Path getTargetDotEnvSavePath(Path baseDir) {
        if (loadedDotEnvPath != null) {
            return loadedDotEnvPath;
        }
        Path normalized = (baseDir == null ? Paths.get("") : baseDir).toAbsolutePath().normalize();
        Path existing = findExistingDotEnv(normalized);
        if (existing != null) {
            return existing;
        }
        return normalized.resolve(".env");
    }

    public synchronized boolean isDotEnvPresent() {
        return loadedDotEnvPath != null && Files.isRegularFile(loadedDotEnvPath);
    }

    public synchronized Optional<Path> getLoadedDotEnvPath() {
        return Optional.ofNullable(loadedDotEnvPath);
    }

    private void parseDotEnv(Path envPath) {
        try (BufferedReader reader = Files.newBufferedReader(envPath, StandardCharsets.UTF_8)) {
            String line;
            boolean firstLine = true;
            while ((line = reader.readLine()) != null) {
                if (firstLine) {
                    firstLine = false;
                    if (!line.isEmpty() && line.charAt(0) == '\uFEFF') {
                        line = line.substring(1);
                    }
                }
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.contains("=")) {
                    continue;
                }
                int idx = trimmed.indexOf('=');
                String key = trimmed.substring(0, idx).trim();
                String value = trimmed.substring(idx + 1).trim();
                value = unquoteDotEnvValue(value);
                if (!key.isEmpty()) {
                    dotEnvValues.put(key, value);
                }
            }
        } catch (IOException ignored) {
            // Optional file
        }
    }

    private static String unquoteDotEnvValue(String value) {
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            String inner = value.substring(1, value.length() - 1);
            return inner.replace("\\\"", "\"").replace("\\\\", "\\");
        }
        if (value.length() >= 2 && value.startsWith("'") && value.endsWith("'")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static String formatDotEnvValue(String value) {
        String safe = value == null ? "" : value;
        boolean needsQuotes = safe.contains(" ")
                || safe.contains("\t")
                || safe.contains("#")
                || safe.contains("\"")
                || safe.contains("'")
                || safe.contains("\\");
        if (!needsQuotes) {
            return safe;
        }
        return "\"" + safe.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    public synchronized Path saveDbConfigToDotEnv(String host, int port, String dbName,
                                                   String user, String password, boolean ssl) throws IOException {
        Path target = getTargetDotEnvSavePath();
        return saveDbConfigToDotEnv(target, host, port, dbName, user, password, ssl);
    }

    synchronized Path saveDbConfigToDotEnv(Path targetPath, String host, int port, String dbName,
                                           String user, String password, boolean ssl) throws IOException {
        Path normalizedTarget = targetPath.toAbsolutePath().normalize();
        Path parent = normalizedTarget.getParent();
        if (parent != null && !Files.exists(parent)) {
            Files.createDirectories(parent);
        }

        String cleanHost = host == null ? "" : host.trim();
        int cleanPort = (port > 0 && port <= 65535) ? port : 3306;
        String cleanDb = dbName == null ? "" : dbName.trim();
        String cleanUser = user == null ? "" : user.trim();
        String cleanPass = password == null ? "" : password;
        boolean effectiveSsl = ssl || cleanHost.toLowerCase().contains("tidbcloud.com");

        StringBuilder content = new StringBuilder();
        content.append("# ============================================================================\n");
        content.append("# AeroGuard — Local Database Configuration (TiDB Cloud & MySQL 8.x)\n");
        content.append("# Excluded from Git via .gitignore — NEVER commit real credentials.\n");
        content.append("# ============================================================================\n");
        content.append("DB_HOST=").append(formatDotEnvValue(cleanHost)).append('\n');
        content.append("DB_PORT=").append(cleanPort).append('\n');
        content.append("DB_NAME=").append(formatDotEnvValue(cleanDb)).append('\n');
        content.append("DB_USER=").append(formatDotEnvValue(cleanUser)).append('\n');
        content.append("DB_PASSWORD=").append(formatDotEnvValue(cleanPass)).append('\n');
        content.append("DB_SSL=").append(effectiveSsl).append('\n');

        Files.writeString(normalizedTarget, content.toString(), StandardCharsets.UTF_8);

        setRuntimeDbOverrides(cleanHost, cleanPort, cleanDb, cleanUser, cleanPass, effectiveSsl);
        dotEnvValues.put("DB_HOST", cleanHost);
        dotEnvValues.put("DB_PORT", String.valueOf(cleanPort));
        dotEnvValues.put("DB_NAME", cleanDb);
        dotEnvValues.put("DB_USER", cleanUser);
        dotEnvValues.put("DB_PASSWORD", cleanPass);
        dotEnvValues.put("DB_SSL", String.valueOf(effectiveSsl));
        loadedDotEnvPath = normalizedTarget;
        return normalizedTarget;
    }

    public synchronized void setRuntimeDbOverrides(String host, int port, String dbName,
                                                   String user, String password, boolean ssl) {
        runtimeOverrides.clear();
        runtimeOverrides.put("DB_HOST", host == null ? "" : host.trim());
        runtimeOverrides.put("DB_PORT", String.valueOf(port));
        runtimeOverrides.put("DB_NAME", dbName == null ? "" : dbName.trim());
        runtimeOverrides.put("DB_USER", user == null ? "" : user.trim());
        runtimeOverrides.put("DB_PASSWORD", password == null ? "" : password);
        runtimeOverrides.put("DB_SSL", String.valueOf(ssl));
        DatabaseSchemaInspector.invalidateCache();
    }

    public synchronized void clearRuntimeOverrides() {
        runtimeOverrides.clear();
        DatabaseSchemaInspector.invalidateCache();
    }

    private String resolve(String primaryEnv, String secondaryEnv, String propKey, String fallback) {
        if (runtimeOverrides.containsKey(primaryEnv)) {
            return runtimeOverrides.get(primaryEnv);
        }
        String env1 = System.getenv(primaryEnv);
        if (env1 != null && !env1.isBlank()) {
            return env1.trim();
        }
        if (secondaryEnv != null) {
            String env2 = System.getenv(secondaryEnv);
            if (env2 != null && !env2.isBlank()) {
                return env2.trim();
            }
        }
        String dot1 = dotEnvValues.get(primaryEnv);
        if (dot1 != null && !dot1.isBlank()) {
            return dot1.trim();
        }
        if (secondaryEnv != null) {
            String dot2 = dotEnvValues.get(secondaryEnv);
            if (dot2 != null && !dot2.isBlank()) {
                return dot2.trim();
            }
        }
        if (propKey != null) {
            String prop = defaults.getProperty(propKey);
            if (prop != null && !prop.isBlank()) {
                return prop.trim();
            }
        }
        return fallback;
    }

    public String getDbHost() {
        return resolve("DB_HOST", "MYSQL_HOST", "db.host", "localhost");
    }

    public int getDbPort() {
        String raw = resolve("DB_PORT", "MYSQL_PORT", "db.port", "3306");
        try {
            int parsed = Integer.parseInt(raw);
            return (parsed > 0 && parsed <= 65535) ? parsed : 3306;
        } catch (NumberFormatException e) {
            return 3306;
        }
    }

    public String getDbName() {
        return resolve("DB_NAME", "MYSQL_DATABASE", "db.name", "aeroguard_db");
    }

    public String getDbUser() {
        return resolve("DB_USER", "AEROGUARD_DB_USER", "db.user", "");
    }

    public String getDbPassword() {
        if (runtimeOverrides.containsKey("DB_PASSWORD")) {
            return runtimeOverrides.get("DB_PASSWORD");
        }
        String env1 = System.getenv("DB_PASSWORD");
        if (env1 != null) return env1;
        String env2 = System.getenv("AEROGUARD_DB_PASSWORD");
        if (env2 != null) return env2;
        if (dotEnvValues.containsKey("DB_PASSWORD")) return dotEnvValues.get("DB_PASSWORD");
        if (dotEnvValues.containsKey("AEROGUARD_DB_PASSWORD")) return dotEnvValues.get("AEROGUARD_DB_PASSWORD");
        return defaults.getProperty("db.password", "");
    }

    public boolean isDbSslEnabled() {
        String raw = resolve("DB_SSL", "MYSQL_SSL", "db.ssl", "false").toLowerCase();
        if ("true".equals(raw) || "1".equals(raw) || "require".equals(raw)) {
            return true;
        }
        // TiDB Cloud endpoints always require TLS
        return getDbHost().toLowerCase().contains("tidbcloud.com");
    }

    /**
     * Builds a TiDB Cloud / MySQL 8.x compatible JDBC URL.
     * Supports an explicit AEROGUARD_DB_URL override when provided.
     */
    public String getJdbcUrl() {
        if (!runtimeOverrides.containsKey("DB_HOST")) {
            String explicitUrl = resolve("AEROGUARD_DB_URL", null, null, "");
            if (!explicitUrl.isBlank()) {
                return explicitUrl;
            }
        }
        String host = getDbHost();
        int port = getDbPort();
        String db = getDbName();
        boolean ssl = isDbSslEnabled();

        StringBuilder sb = new StringBuilder();
        sb.append("jdbc:mysql://").append(host).append(':').append(port).append('/').append(db);
        sb.append("?serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8&connectTimeout=8000&socketTimeout=20000");
        if (ssl) {
            sb.append("&sslMode=VERIFY_IDENTITY&enabledTLSProtocols=TLSv1.2,TLSv1.3");
        } else {
            sb.append("&useSSL=false&allowPublicKeyRetrieval=true");
        }
        return sb.toString();
    }

    public boolean hasCredentialsConfigured() {
        String host = getDbHost();
        String db = getDbName();
        String user = getDbUser();
        return user != null && !user.isBlank()
                && !isTemplatePlaceholder(user)
                && host != null && !host.isBlank()
                && !isTemplatePlaceholder(host)
                && db != null && !db.isBlank();
    }

    private static boolean isTemplatePlaceholder(String val) {
        String lower = val.trim().toLowerCase();
        return "your_mysql_username".equals(lower)
                || "your_prefix.root".equals(lower)
                || (lower.startsWith("<") && lower.endsWith(">"))
                || lower.contains("<region>");
    }

    public String getMaskedConnectionSummary() {
        return getDbHost() + ":" + getDbPort() + "/" + getDbName()
                + (isDbSslEnabled() ? " (TLS/SSL)" : " (Local TCP)");
    }
}
