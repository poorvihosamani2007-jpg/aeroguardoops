# AeroGuard — Air Quality Monitoring, Analytics & Pollution Alert System

**Course:** 26CS3PCOOP — Object Oriented Java Programming (College AAT Project)  
**Technology Stack:** Java 17 • JavaFX 21 • Maven • JDBC (MySQL Connector/J 8.4) • TiDB Cloud / MySQL 8.x • JUnit 5

AeroGuard is a full-featured, production-grade **JavaFX Desktop Application** backed by persistent **TiDB Cloud Serverless / MySQL 8.x** relational storage over **JDBC**. It preserves the Bengaluru monitoring network, 6-pollutant CPCB AQI engine, interactive analytics, hotspot ranking, precautionary health advisories, multithreaded sensor simulator, and CSV/executive reporting inside a clean layered Object-Oriented Java architecture.

---

## 1. Key Modules & Features

1. **Authentication & First-Run Admin Setup (`LoginView` / `LoginController` / `AuthService`)**
   - Salted `PBKDF2WithHmacSHA256` (120,000 iterations) password hashing with constant-time verification.
   - Automatic first-run Administrator account setup when the `users` table is empty.
   - Read-only Public Viewer mode and role-based access control (`ADMIN`, `OPERATOR`, `VIEWER`).
   - Live TiDB/MySQL JDBC connectivity diagnostics with **Retry**, **Configure DB**, and **Initialize Schema** buttons (never silently falls back to fake/mock data).
2. **Live Environmental Dashboard (`DashboardView` / `DashboardController` / `DashboardService`)**
   - 6 live KPI cards (Online Stations, Active Sensors, Total Readings, Network Average AQI, Active Alerts, Dominant Pollutant) computed directly from the database.
   - 3 JavaFX charts: 14-Day AQI Trend `LineChart`, Average Pollutant Profile `BarChart`, AQI Category Distribution `PieChart`.
   - Station Health Snapshot table, Recent Pollution Readings table, and Active Precautionary Health Advisory card.
3. **Monitoring Stations Management (`StationView` / `StationController` / `StationService`)**
   - Full CRUD (Add, Edit, Delete with confirmation), keyword & status search, and Station Details dialog listing linked sensors and latest reading.
4. **Polymorphic Sensor Inventory (`SensorView` / `SensorController` / `SensorService`)**
   - Full CRUD backed by `SensorFactory` instantiating concrete `BaseSensor` subclasses (`PM25Sensor`, `PM10Sensor`, `NO2Sensor`, `SO2Sensor`, `COSensor`, `O3Sensor`, `MultiPollutantSensor`).
   - One-click **Calibrate** action, **Inspect Hardware** dialog displaying polymorphic `getSensingPrinciple()`, and automatic `SensorAlert` creation for faulty or low-battery (<= 25%) sensors.
5. **Pollution Readings & Live CPCB AQI Engine (`ReadingView` / `ReadingController` / `ReadingService` / `AQIService`)**
   - Record, Edit (with automatic AQI recalculation), and Delete readings with cascading Station → Sensor dropdowns.
   - Live **Preview AQI** using exact Indian CPCB 6-pollutant linear breakpoint interpolation (`PM2.5`, `PM10`, `NO2`, `SO2`, `CO`, `O3`).
   - Multi-criteria filtering (station, dominant pollutant, data source, date range).
6. **Alerts & Incident Workflow (`AlertView` / `AlertController` / `AlertService`)**
   - Supports both `AQIAlert` (air quality threshold breaches with 15-minute duplicate suppression) and `SensorAlert` (hardware maintenance alerts).
   - Filter by status/severity/station, inspect polymorphic `getAlertCategory()` and `getActionableGuidance()`, **Acknowledge**, **Resolve** (with mandatory notes), and **Delete**.
7. **Historical Analytics (`AnalyticsView` / `AnalyticsController` / `AnalyticsService`)**
   - Daily, Weekly, and Monthly trend aggregation; station/pollutant/date filters; Highest/Lowest pollution summary cards; 4 JavaFX charts + statistical summary table.
8. **Pollution Hotspot Analysis (`HotspotView` / `HotspotController`)**
   - Uses Java `PriorityQueue<HotspotEntry>` with composite risk scoring (`40% Latest AQI + 35% Mean AQI + 25% Peak AQI + Exceedance Bonus`) and risk comparison `BarChart`.
9. **Health & Mitigation Recommendations (`RecommendationView` / `RecommendationController` / `RecommendationService`)**
   - Dynamic active network advisories showing trigger reasons, dominant-pollutant guidance, and hardware maintenance alerts, paired with an Admin-editable 6-tier CPCB advisory matrix persisted in `recommendations`.
10. **Multithreaded Sensor Simulator (`SimulationView` / `SimulationController` / `SimulationService`)**
    - Runs on a dedicated `ScheduledExecutorService` thread pool (`NORMAL`, `RUSH_HOUR`, `POLLUTION_EVENT` scenarios), invokes `BaseSensor.simulateConcentration()` polymorphically, persists readings tagged `SIMULATED`, triggers real alerts, and streams updates safely via `Platform.runLater()`.
11. **Reports, CSV Exports & Audit Logs (`ReportView` / `ReportController` / `ReportService`)**
    - Real Java NIO file exports (`CSVExporter`) across all 6 datasets (`Stations`, `Sensors`, `Readings`, `AQI Trends`, `Alerts`, `Analytics`) with RFC-4180 escaping and spreadsheet formula-injection neutralization, plus Executive Summary `.txt` export and persistent `audit_logs` ledger.
12. **Settings, User Management & Database Diagnostics (`SettingsView` / `SettingsController` / `SettingsService`)**
    - Persists network name, alert/hotspot AQI thresholds, simulator interval, and auto-alert toggle to `app_settings`; Admin user account creation; live JDBC connection diagnostics and schema verification.

---

## 2. Java OOP Concepts → Exact Class Mapping

| OOP Concept | Where Implemented in AeroGuard |
| :--- | :--- |
| **Encapsulation** | Private fields with validated getters/setters across `Station`, `Reading`, `User`, `AppSettings`, `Recommendation`, `AQIResult`, `BaseSensor`, `BaseAlert`. |
| **Constructors & Overloading** | Default & parameterized constructors in `Station`, `Reading`, `AQIAlert`, `SensorAlert`, `Recommendation`, `BaseSensor`, `BaseAlert`. |
| **Inheritance** | `BaseEntity` → `Station`, `Reading`, `User`, `Recommendation`, `BaseSensor`, `BaseAlert`; `BaseSensor` → `PM25Sensor`, `PM10Sensor`, `NO2Sensor`, `SO2Sensor`, `COSensor`, `O3Sensor`, `MultiPollutantSensor`; `BaseAlert` → `AQIAlert`, `SensorAlert`. |
| **Abstract Classes** | `BaseEntity`, `BaseSensor` (abstract `getMaxPhysicalLimit()`, `getDefaultUnit()`, `getSensingPrinciple()`, `getPrimaryPollutant()`), `BaseAlert` (abstract `getAlertCategory()`, `getActionableGuidance()`, `getAlertTypeCode()`). |
| **Interfaces** | `Validatable`, `AQICalculable`, `ReportExportable`, `RecommendationProvider`, `Simulatable`, `BaseDAO<T>`, `ScreenController`, `SimulationService.SimulationListener`. |
| **Runtime Polymorphism** | `SimulationService` invokes `BaseSensor.simulateConcentration()` on concrete sensor subclasses; `AlertView`/`AlertController` invoke `BaseAlert.getAlertCategory()` and `getActionableGuidance()` on `AQIAlert` & `SensorAlert`; `MainLayoutController` routes uniformly through `ScreenController`. |
| **Method Overloading** | `AQIService.calculateAQI(Reading)` vs `calculateAQI(double...)`; `ReadingService.getReadings()` (4 overloads); `ReportService.exportToCsv(...)` (2 overloads); `SensorFactory.create(...)` / `createSensor(...)` / `createVirtual(...)`; `AsyncTaskRunner.runAsync(...)` (2 overloads). |
| **Method Overriding** | Concrete overrides across all 7 `BaseSensor` subclasses, `AQIAlert`/`SensorAlert`, `validate()` across entities, `compareTo()` in `HotspotEntry`, and `toString()` on models/enums. |
| **`static` & `final`** | Singleton `AppConfig.getInstance()`, `DatabaseConfig.getInstance()`, immutable `AQIResult`, `DashboardSummary`, `HotspotEntry`, `StationAnalytics`, `SimulationService.TOTAL_SIMULATED_GLOBAL`, `BaseSensor.LOW_BATTERY_THRESHOLD`, `CSVExporter`, `PasswordUtil`, `ValidationUtil`, `DateUtil`. |
| **Java Collections** | `ArrayList`, `HashMap`, `LinkedHashMap`, `TreeMap`, `EnumMap`, `PriorityQueue<HotspotEntry>`, `CopyOnWriteArrayList`, JavaFX `ObservableList` (`FXCollections`). |
| **Custom Exceptions** | `AeroGuardException` (checked base) → `ValidationException`, `InvalidReadingException`, `DatabaseOperationException`, `AuthenticationException`. |
| **Multithreading** | `AsyncTaskRunner` (`ExecutorService` fixed thread pool + `Platform.runLater`), `SimulationService` (`ScheduledExecutorService` background daemon + `AtomicBoolean`/`AtomicInteger`). |
| **JDBC & SQL Security** | `DatabaseConfig`, `DatabaseUtil`, and 8 DAOs (`StationDAO`, `SensorDAO`, `ReadingDAO`, `AlertDAO`, `RecommendationDAO`, `SettingsDAO`, `UserDAO`, `AuditLogDAO`) using parameterized `PreparedStatement` and `try-with-resources`. |
| **File Handling** | `CSVExporter` (`Files.newBufferedWriter` UTF-8) + JavaFX `FileChooser` in `ReportController`. |

---

## 3. Prerequisites

- **Java 17 (LTS)** or newer (OpenJDK 17 / Temurin 17 / Oracle JDK 17)
- **Apache Maven 3.8+**
- **TiDB Cloud Serverless** (recommended free cloud database) **OR** **MySQL 8.x / MariaDB 10.11+**

---

## 4. Database Setup (TiDB Cloud Serverless or Local MySQL)

See **[DATABASE_SETUP.md](./DATABASE_SETUP.md)** for complete step-by-step instructions.

Quick start:
1. Copy `.env.example` to `.env` inside the `aeroguard/` project directory:
   ```bash
   cp .env.example .env
   ```
2. Fill in your TiDB Cloud (port `4000`, `DB_SSL=true`) or local MySQL (`127.0.0.1`, port `3306`, `DB_SSL=false`) credentials in `.env`.
3. Optionally run `database/schema.sql` and `database/seed.sql` in TiDB Cloud SQL Editor — **or** simply launch AeroGuard and click **"Initialize Schema"** on the Login screen!

---

## 5. How to Run

### Option A: Run from IntelliJ IDEA (Recommended for College Demo)
1. Open IntelliJ IDEA → **File → Open** → select the `aeroguard/pom.xml` file → **Open as Project**.
2. Ensure **Project SDK** is set to **Java 17**.
3. Create `.env` in `aeroguard/` from `.env.example` with your TiDB Cloud / MySQL credentials (or configure them at runtime via the **Configure DB** button on the Login screen).
4. Run `com.aeroguard.Main` (right-click `src/main/java/com/aeroguard/Main.java` → **Run 'Main.main()'**).

### Option B: Run via Maven CLI
```bash
cd aeroguard
mvn clean javafx:run
```

### Option C: Run JUnit 5 Unit & Integration Tests
```bash
cd aeroguard
# Unit tests only (no DB required):
mvn test

# Full unit + live JDBC end-to-end integration tests (with TiDB/MySQL env vars):
DB_HOST=127.0.0.1 DB_PORT=3306 DB_NAME=aeroguard_db DB_USER=your_user DB_PASSWORD=your_pass DB_SSL=false mvn test
```

### Option D: Package Executable Fat JAR
```bash
cd aeroguard
mvn clean package -DskipTests
java -jar target/aeroguard-desktop.jar
```

---

## 6. First-Run Walkthrough

1. Launch AeroGuard → verify the green **DATABASE CONNECTED** badge.
2. If your database is empty, click **Initialize Schema** to create all 8 relational tables and seed the 6 Bengaluru monitoring stations, 10 sensors, 27 historical readings, alerts, and 6 CPCB health advisory tiers.
3. On first launch, create your **Administrator** account right on the Login screen (username, full name, password of 8+ chars) — or click **Continue as Read-Only Public Viewer** to explore without write permissions.
4. Explore Dashboard → Stations → Sensors → Readings → Alerts → Analytics → Hotspots → Recommendations → Sensor Simulation → Reports → Settings.
