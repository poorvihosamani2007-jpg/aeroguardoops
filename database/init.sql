-- ============================================================================
-- AeroGuard — Combined Database Initialization Script
-- Run via MySQL CLI:  mysql -u root -p < database/init.sql
-- Or on TiDB Cloud:   run schema.sql and seed.sql in your TiDB Cloud SQL Editor
-- ============================================================================
CREATE DATABASE IF NOT EXISTS aeroguard_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE aeroguard_db;

SOURCE database/schema.sql;
SOURCE database/seed.sql;
