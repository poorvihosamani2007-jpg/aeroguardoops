# AeroGuard Database Setup Guide (TiDB Cloud Serverless & Local MySQL 8)

AeroGuard uses **JDBC (`mysql-connector-j` 8.4.0)** with fully parameterized `PreparedStatement` queries and supports both **TiDB Cloud Serverless (MySQL-compatible with TLS/SSL)** and **local MySQL 8.x / MariaDB 10.11+**.

> **Security Note:** Never hardcode database credentials inside Java source files or commit `.env` to Git. Always keep secrets in `.env` (git-ignored) or OS environment variables.

---

## Option 1: TiDB Cloud Serverless (Free Tier — Recommended)

### Step 1: Create a Free TiDB Cloud Serverless Cluster
1. Sign in to [TiDB Cloud Console](https://tidbcloud.com/).
2. Click **Create Cluster** → select **Serverless** (Free Tier) → choose your nearest region → click **Create**.
3. Wait ~30 seconds for the cluster status to show **Available**.

### Step 2: Get Connection Parameters & Password
1. Open your cluster → click **Connect** → choose **Connect With: Java (JDBC)** or **General**.
2. Click **Generate Password** (copy and store it safely).
3. Note your exact connection details:
   - **Host:** `gateway01.<region>.prod.aws.tidbcloud.com`
   - **Port:** `4000`
   - **Username:** `<prefix>.root`
   - **Password:** `<your-generated-password>`
   - **Database:** `aeroguard_db` (create it in SQL Editor below, or use `test`)
   - **SSL/TLS:** Required (`DB_SSL=true`)

### Step 3: Create Database & Tables (Two Easy Ways)

**Way A — Automatic inside AeroGuard (Easiest):**
1. In TiDB Cloud **SQL Editor**, run:
   ```sql
   CREATE DATABASE IF NOT EXISTS aeroguard_db;
   ```
2. Configure `aeroguard/.env` (see Step 4 below).
3. Launch AeroGuard and click **Initialize Schema** on the Login screen! AeroGuard automatically creates all 8 tables and seeds the 6 Bengaluru stations, 10 sensors, 27 historical readings, alerts, settings, and 6 CPCB recommendations.

**Way B — Manual via TiDB Cloud SQL Editor:**
1. Run `CREATE DATABASE IF NOT EXISTS aeroguard_db; USE aeroguard_db;`.
2. Paste and run `database/schema.sql`.
3. Paste and run `database/seed.sql`.

### Step 4: Configure `aeroguard/.env`
Copy `.env.example` to `.env` inside `aeroguard/` and fill in your TiDB Cloud details:
```properties
DB_HOST=gateway01.ap-southeast-1.prod.aws.tidbcloud.com
DB_PORT=4000
DB_NAME=aeroguard_db
DB_USER=your_prefix.root
DB_PASSWORD=your_tidb_password
DB_SSL=true
```

---

## Option 2: Local MySQL 8.x or MariaDB 10.11+

1. Ensure MySQL/MariaDB is running locally on port `3306`.
2. Create the database and a dedicated user:
   ```sql
   CREATE DATABASE IF NOT EXISTS aeroguard_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   CREATE USER IF NOT EXISTS 'aeroguard_user'@'localhost' IDENTIFIED BY 'ChangeThisStrongPass#1';
   GRANT ALL PRIVILEGES ON aeroguard_db.* TO 'aeroguard_user'@'localhost';
   FLUSH PRIVILEGES;
   ```
3. Copy `.env.example` to `.env` inside `aeroguard/`:
   ```properties
   DB_HOST=127.0.0.1
   DB_PORT=3306
   DB_NAME=aeroguard_db
   DB_USER=aeroguard_user
   DB_PASSWORD=ChangeThisStrongPass#1
   DB_SSL=false
   ```
4. Launch AeroGuard and click **Initialize Schema** on the Login screen (or import `database/schema.sql` and `database/seed.sql` manually).

---

## Database Schema Overview (8 Relational Tables)

| Table | Purpose |
| :--- | :--- |
| `users` | Application user accounts (`ADMIN`, `OPERATOR`, `VIEWER`) with salted PBKDF2 password hashes |
| `monitoring_stations` | Bengaluru monitoring network sites with coordinates, zone type, and operational status |
| `sensors` | Hardware sensors mapped to concrete `BaseSensor` subclasses (`PM25Sensor`..`O3Sensor`, `MultiPollutantSensor`) |
| `pollution_readings` | 6-pollutant telemetry (`pm25`, `pm10`, `no2`, `so2`, `co`, `o3`), weather, CPCB AQI, category, dominant pollutant, data source (`MANUAL`/`SIMULATED`/`SEEDED`) |
| `alerts` | Polymorphic `AQIAlert` and `SensorAlert` records with `OPEN` → `ACKNOWLEDGED` → `RESOLVED` lifecycle |
| `recommendations` | Persistent 6-tier CPCB precautionary health & mitigation advisory templates |
| `app_settings` | Persistent key-value network settings (`city_name`, `alert_aqi_threshold`, `hotspot_aqi_threshold`, `simulation_interval_sec`, `auto_alert_enabled`) |
| `audit_logs` | Timestamped audit trail of CRUD actions, exports, login events, and threshold updates |
