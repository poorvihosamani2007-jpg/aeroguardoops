package com.aeroguard.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies `.env` persistence, project-root discovery across launch directories,
 * restart simulation, special-character password handling, and `.gitignore` exclusions.
 */
class AppConfigPersistenceTest {

    @AfterEach
    void restoreConfigState() {
        AppConfig cfg = AppConfig.getInstance();
        cfg.clearRuntimeOverrides();
        cfg.reloadEnvFiles();
    }

    @Test
    void savesAndReloadsTiDbCloudConfigAcrossSimulatedRestart(@TempDir Path projectRoot) throws Exception {
        AppConfig cfg = AppConfig.getInstance();
        Path envFile = projectRoot.resolve(".env");

        cfg.saveDbConfigToDotEnv(
                envFile,
                "gateway01.ap-southeast-1.prod.aws.tidbcloud.com",
                4000,
                "aeroguard_db",
                "demoPrefix.root",
                "P@ss#word \"quoted\" \\123=",
                true
        );

        assertTrue(Files.exists(envFile));
        String written = Files.readString(envFile, StandardCharsets.UTF_8);
        assertTrue(written.contains("DB_HOST=gateway01.ap-southeast-1.prod.aws.tidbcloud.com"));
        assertTrue(written.contains("DB_PORT=4000"));
        assertTrue(written.contains("DB_NAME=aeroguard_db"));
        assertTrue(written.contains("DB_USER=demoPrefix.root"));
        assertTrue(written.contains("DB_SSL=true"));

        // Simulate closing and reopening the app: clear in-memory overrides and reload from disk
        cfg.clearRuntimeOverrides();
        cfg.reloadEnvFiles(projectRoot);

        assertTrue(cfg.isDotEnvPresent());
        assertTrue(cfg.hasCredentialsConfigured());
        assertEquals("gateway01.ap-southeast-1.prod.aws.tidbcloud.com", cfg.getDbHost());
        assertEquals(4000, cfg.getDbPort());
        assertEquals("aeroguard_db", cfg.getDbName());
        assertEquals("demoPrefix.root", cfg.getDbUser());
        assertEquals("P@ss#word \"quoted\" \\123=", cfg.getDbPassword());
        assertTrue(cfg.isDbSslEnabled());
        assertTrue(cfg.getJdbcUrl().contains("sslMode=VERIFY_IDENTITY"));
    }

    @Test
    void discoversDotEnvFromRootOrSubmoduleDirectory(@TempDir Path repoRoot) throws Exception {
        Path submoduleDir = repoRoot.resolve("aeroguard");
        Files.createDirectories(submoduleDir);

        // Case 1: .env at repo root, launched from aeroguard/ submodule directory
        Path rootEnv = repoRoot.resolve(".env");
        Files.writeString(rootEnv,
                "\uFEFFDB_HOST=gateway01.us-east-1.prod.aws.tidbcloud.com\n"
                        + "DB_PORT=4000\n"
                        + "DB_NAME=aeroguard_db\n"
                        + "DB_USER=rootUser.1\n"
                        + "DB_PASSWORD=secret\n"
                        + "DB_SSL=true\n",
                StandardCharsets.UTF_8);

        AppConfig cfg = AppConfig.getInstance();
        cfg.clearRuntimeOverrides();
        cfg.reloadEnvFiles(submoduleDir);

        assertTrue(cfg.isDotEnvPresent());
        assertEquals(rootEnv.toAbsolutePath().normalize(), cfg.getLoadedDotEnvPath().orElseThrow());
        assertEquals("gateway01.us-east-1.prod.aws.tidbcloud.com", cfg.getDbHost());
        assertEquals("rootUser.1", cfg.getDbUser());

        // Case 2: .env inside aeroguard/, launched from repoRoot
        Files.delete(rootEnv);
        Path subEnv = submoduleDir.resolve(".env");
        Files.writeString(subEnv,
                "DB_HOST=127.0.0.1\nDB_PORT=3306\nDB_NAME=aeroguard_db\nDB_USER=local_u\nDB_PASSWORD=pw\nDB_SSL=false\n",
                StandardCharsets.UTF_8);

        cfg.reloadEnvFiles(repoRoot);
        assertTrue(cfg.isDotEnvPresent());
        assertEquals(subEnv.toAbsolutePath().normalize(), cfg.getLoadedDotEnvPath().orElseThrow());
        assertEquals("127.0.0.1", cfg.getDbHost());
        assertEquals("local_u", cfg.getDbUser());
    }

    @Test
    void detectsMissingOrPlaceholderDotEnvAsUnconfigured(@TempDir Path emptyDir) throws Exception {
        AppConfig cfg = AppConfig.getInstance();
        cfg.clearRuntimeOverrides();
        cfg.reloadEnvFiles(emptyDir);

        assertFalse(cfg.isDotEnvPresent());
        assertFalse(cfg.hasCredentialsConfigured());

        Files.writeString(emptyDir.resolve(".env"),
                "DB_HOST=localhost\nDB_PORT=3306\nDB_NAME=aeroguard_db\nDB_USER=your_prefix.root\nDB_PASSWORD=\nDB_SSL=false\n",
                StandardCharsets.UTF_8);
        cfg.reloadEnvFiles(emptyDir);

        assertTrue(cfg.isDotEnvPresent());
        assertFalse(cfg.hasCredentialsConfigured());
    }

    @Test
    void gitignoreFilesExcludeDotEnv() throws Exception {
        Path moduleGitignore = Paths.get(".gitignore");
        if (Files.exists(moduleGitignore)) {
            String content = Files.readString(moduleGitignore, StandardCharsets.UTF_8);
            assertTrue(content.lines().anyMatch(l -> l.trim().equals(".env")),
                    "aeroguard/.gitignore must exclude .env");
        }
        Path rootGitignore = Paths.get("..", ".gitignore");
        if (Files.exists(rootGitignore)) {
            String content = Files.readString(rootGitignore, StandardCharsets.UTF_8);
            assertTrue(content.lines().anyMatch(l -> l.trim().equals(".env")),
                    "Root .gitignore must exclude .env");
        }
    }
}

