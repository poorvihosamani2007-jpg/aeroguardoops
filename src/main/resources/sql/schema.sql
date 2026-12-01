-- ============================================================================
-- AeroGuard — Air Quality Monitoring, Analytics & Pollution Alert System
-- TiDB Cloud Serverless & MySQL 8.x Compatible Relational Schema
-- ============================================================================
-- Tables:
--   1. users
--   2. monitoring_stations
--   3. sensors
--   4. pollution_readings
--   5. alerts
--   6. recommendations
--   7. app_settings
--   8. audit_logs
-- ============================================================================

CREATE TABLE IF NOT EXISTS users (
  id INT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(60) NOT NULL UNIQUE,
  full_name VARCHAR(120) NOT NULL,
  email VARCHAR(160) NULL,
  password_hash VARCHAR(255) NOT NULL,
  role ENUM('ADMIN', 'OPERATOR', 'VIEWER') NOT NULL DEFAULT 'OPERATOR',
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_users_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS monitoring_stations (
  id INT AUTO_INCREMENT PRIMARY KEY,
  station_code VARCHAR(32) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL,
  area VARCHAR(120) NOT NULL,
  zone VARCHAR(80) NOT NULL,
  city VARCHAR(80) NOT NULL DEFAULT 'Bengaluru',
  latitude DECIMAL(9, 6) NOT NULL,
  longitude DECIMAL(9, 6) NOT NULL,
  status ENUM('ONLINE', 'MAINTENANCE', 'OFFLINE') NOT NULL DEFAULT 'ONLINE',
  installation_date DATE NOT NULL,
  description TEXT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_stations_status (status),
  INDEX idx_stations_zone (zone),
  CONSTRAINT chk_lat CHECK (latitude BETWEEN -90 AND 90),
  CONSTRAINT chk_lng CHECK (longitude BETWEEN -180 AND 180)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sensors (
  id INT AUTO_INCREMENT PRIMARY KEY,
  station_id INT NOT NULL,
  sensor_code VARCHAR(40) NOT NULL UNIQUE,
  serial_number VARCHAR(64) NOT NULL UNIQUE,
  model_name VARCHAR(120) NOT NULL,
  sensor_type ENUM('PARTICULATE', 'GAS', 'MULTI_POLLUTANT') NOT NULL,
  measured_pollutant ENUM('PM2_5', 'PM10', 'NO2', 'SO2', 'CO', 'O3', 'ALL') NOT NULL,
  unit VARCHAR(24) NOT NULL DEFAULT 'ug/m3',
  status ENUM('ONLINE', 'OFFLINE', 'CALIBRATING', 'FAULTY') NOT NULL DEFAULT 'ONLINE',
  battery_level TINYINT UNSIGNED NOT NULL DEFAULT 100,
  installation_date DATE NOT NULL,
  last_calibrated_at DATETIME NULL,
  last_reading_at DATETIME NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_sensors_station (station_id),
  INDEX idx_sensors_status (status),
  CONSTRAINT fk_sensors_station
    FOREIGN KEY (station_id) REFERENCES monitoring_stations(id)
    ON DELETE CASCADE,
  CONSTRAINT chk_sensor_battery CHECK (battery_level BETWEEN 0 AND 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS pollution_readings (
  id INT AUTO_INCREMENT PRIMARY KEY,
  station_id INT NOT NULL,
  sensor_id INT NULL,
  pm25 DECIMAL(8, 2) NOT NULL,
  pm10 DECIMAL(8, 2) NOT NULL,
  no2 DECIMAL(8, 2) NOT NULL,
  so2 DECIMAL(8, 2) NOT NULL,
  co DECIMAL(8, 2) NOT NULL,
  o3 DECIMAL(8, 2) NOT NULL,
  temperature DECIMAL(5, 2) NOT NULL,
  humidity DECIMAL(5, 2) NOT NULL,
  aqi_value INT NOT NULL,
  aqi_category ENUM('GOOD', 'SATISFACTORY', 'MODERATE', 'POOR', 'VERY_POOR', 'SEVERE') NOT NULL,
  dominant_pollutant ENUM('PM2_5', 'PM10', 'NO2', 'SO2', 'CO', 'O3') NOT NULL,
  data_source ENUM('MANUAL', 'SEEDED', 'SIMULATED') NOT NULL DEFAULT 'MANUAL',
  recorded_by VARCHAR(100) NOT NULL DEFAULT 'System',
  recorded_at DATETIME NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_readings_station_time (station_id, recorded_at DESC),
  INDEX idx_readings_time (recorded_at DESC),
  INDEX idx_readings_category (aqi_category),
  INDEX idx_readings_pollutant (dominant_pollutant),
  CONSTRAINT fk_readings_station
    FOREIGN KEY (station_id) REFERENCES monitoring_stations(id)
    ON DELETE CASCADE,
  CONSTRAINT fk_readings_sensor
    FOREIGN KEY (sensor_id) REFERENCES sensors(id)
    ON DELETE SET NULL,
  CONSTRAINT chk_aqi CHECK (aqi_value BETWEEN 0 AND 500),
  CONSTRAINT chk_humidity CHECK (humidity BETWEEN 0 AND 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS alerts (
  id INT AUTO_INCREMENT PRIMARY KEY,
  station_id INT NOT NULL,
  reading_id INT NULL,
  sensor_id INT NULL,
  alert_type VARCHAR(48) NOT NULL DEFAULT 'AQI_THRESHOLD_EXCEEDANCE',
  pollutant ENUM('PM2_5', 'PM10', 'NO2', 'SO2', 'CO', 'O3') NULL,
  observed_value DECIMAL(8, 2) NULL,
  threshold_value INT NOT NULL DEFAULT 150,
  aqi_value INT NOT NULL DEFAULT 0,
  severity ENUM('MODERATE', 'POOR', 'VERY_POOR', 'SEVERE') NOT NULL,
  status ENUM('OPEN', 'ACKNOWLEDGED', 'RESOLVED') NOT NULL DEFAULT 'OPEN',
  title VARCHAR(180) NOT NULL,
  description TEXT NOT NULL,
  triggered_at DATETIME NOT NULL,
  acknowledged_by VARCHAR(100) NULL,
  acknowledged_at DATETIME NULL,
  resolved_by VARCHAR(100) NULL,
  resolved_at DATETIME NULL,
  resolution_notes TEXT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_alerts_status_time (status, triggered_at DESC),
  INDEX idx_alerts_station (station_id),
  INDEX idx_alerts_severity (severity),
  CONSTRAINT fk_alerts_station
    FOREIGN KEY (station_id) REFERENCES monitoring_stations(id)
    ON DELETE CASCADE,
  CONSTRAINT fk_alerts_reading
    FOREIGN KEY (reading_id) REFERENCES pollution_readings(id)
    ON DELETE CASCADE,
  CONSTRAINT fk_alerts_sensor
    FOREIGN KEY (sensor_id) REFERENCES sensors(id)
    ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS recommendations (
  id INT AUTO_INCREMENT PRIMARY KEY,
  aqi_category ENUM('GOOD', 'SATISFACTORY', 'MODERATE', 'POOR', 'VERY_POOR', 'SEVERE') NOT NULL UNIQUE,
  min_aqi INT NOT NULL,
  max_aqi INT NOT NULL,
  headline VARCHAR(180) NOT NULL,
  outdoor_activity TEXT NOT NULL,
  mask_guidance TEXT NOT NULL,
  ventilation_advice TEXT NOT NULL,
  sensitive_groups_advice TEXT NOT NULL,
  environmental_action TEXT NOT NULL,
  disclaimer VARCHAR(255) NOT NULL DEFAULT 'General informational advice based on CPCB air quality guidelines; consult a healthcare professional for medical conditions.',
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS app_settings (
  setting_key VARCHAR(64) PRIMARY KEY,
  setting_value VARCHAR(255) NOT NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS audit_logs (
  id INT AUTO_INCREMENT PRIMARY KEY,
  actor_username VARCHAR(60) NOT NULL,
  actor_role VARCHAR(30) NOT NULL,
  action VARCHAR(64) NOT NULL,
  entity_type VARCHAR(48) NOT NULL,
  entity_id VARCHAR(48) NULL,
  details TEXT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_audit_time (created_at DESC),
  INDEX idx_audit_entity (entity_type, entity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
