-- ============================================================================
-- AeroGuard — Bengaluru Seed Dataset (TiDB Cloud & MySQL 8.x)
-- Idempotent: safe to re-run without duplicating records.
-- Note: Default accounts and historical readings are also auto-seeded cleanly
-- by DatabaseUtil.initializeSchemaAndSeed() when tables are empty.
-- ============================================================================

INSERT IGNORE INTO app_settings (setting_key, setting_value) VALUES
  ('city_name', 'Bengaluru Metropolitan Network'),
  ('alert_aqi_threshold', '150'),
  ('hotspot_aqi_threshold', '150'),
  ('simulation_interval_sec', '6'),
  ('auto_alert_enabled', 'true');

INSERT IGNORE INTO recommendations
  (aqi_category, min_aqi, max_aqi, headline, outdoor_activity, mask_guidance, ventilation_advice, sensitive_groups_advice, environmental_action, disclaimer)
VALUES
  ('GOOD', 0, 50,
   'Clean Air — Safe for Outdoor Activities',
   'Outdoor walking, cycling, sports, and school athletics are safe across all locations.',
   'No respiratory mask needed for general outdoor travel.',
   'Keep windows open to encourage fresh cross-ventilation indoors.',
   'Minimal risk for children, elderly residents, and people with asthma.',
   'Continue green-belt upkeep, routine sensor calibration, and public transit promotion.',
   'General informational advice based on CPCB air quality guidelines; consult a healthcare professional for medical conditions.'),
  ('SATISFACTORY', 51, 100,
   'Acceptable Air Quality — Minor Sensitivity Possible',
   'Normal outdoor activity is safe for almost everyone; avoid lingering next to congested junctions.',
   'Optional lightweight mask only for highly sensitive commuters along arterial roads.',
   'Natural ventilation is suitable during morning and evening hours.',
   'Individuals with severe asthma or COPD should monitor for mild airway irritation.',
   'Encourage carpooling, electric buses, and no-idling enforcement at major signals.',
   'General informational advice based on CPCB air quality guidelines; consult a healthcare professional for medical conditions.'),
  ('MODERATE', 101, 200,
   'Moderate Pollution — Caution Near High-Traffic Corridors',
   'Limit prolonged strenuous outdoor exercise near main roads during peak rush hours.',
   'Consider wearing a fitted N95/FFP2 mask when commuting through congested corridors.',
   'Close roadside-facing windows during rush hour; ventilate during cleaner midday periods.',
   'Children, older adults, and people with heart or lung disease should reduce prolonged outdoor exertion.',
   'Deploy anti-smog water misting near construction zones and manage signal congestion.',
   'General informational advice based on CPCB air quality guidelines; consult a healthcare professional for medical conditions.'),
  ('POOR', 201, 300,
   'Poor Air Quality — Reduce Outdoor Exercise',
   'Avoid prolonged outdoor workouts; shift athletic training and outdoor events indoors.',
   'Wear a well-fitted N95 or N99 respirator when stepping outdoors.',
   'Keep doors and windows closed; operate HEPA air purifiers indoors if available.',
   'Sensitive groups should remain indoors and keep prescribed rescue medication accessible.',
   'Restrict heavy diesel goods entry, enforce construction dust covers, and inspect industrial vents.',
   'General informational advice based on CPCB air quality guidelines; consult a healthcare professional for medical conditions.'),
  ('VERY_POOR', 301, 400,
   'Very Poor Air Quality — Health Advisory Active',
   'Avoid outdoor exercise and unnecessary outdoor exposure across affected city zones.',
   'N95/N99 masks strongly recommended for all outdoor travel and outdoor workers.',
   'Seal windows and doors; use recirculated indoor air with HEPA filtration.',
   'High risk of respiratory aggravation; children, seniors, and cardiopulmonary patients must stay indoors.',
   'Issue municipal pollution alert, pause dust-generating roadwork, and restrict backup diesel generators.',
   'General informational advice based on CPCB air quality guidelines; consult a healthcare professional for medical conditions.'),
  ('SEVERE', 401, 500,
   'Severe Air Pollution Emergency — Stay Indoors',
   'Suspend all outdoor physical activity, sports, and open-air gatherings immediately.',
   'Wear certified N95/N99 respirators whenever stepping outside is unavoidable.',
   'Keep all exterior windows tightly closed and run continuous indoor air filtration.',
   'Serious health impact for healthy individuals and acute danger for vulnerable populations; seek medical care for breathing distress.',
   'Activate emergency graded response plan, halt construction and high-emission industrial operations.',
   'General informational advice based on CPCB air quality guidelines; consult a healthcare professional for medical conditions.');

INSERT IGNORE INTO monitoring_stations
  (station_code, name, area, zone, city, latitude, longitude, status, installation_date, description)
VALUES
  ('BLR-SLK-01', 'Silk Board Junction CAAQMS', 'HSR / BTM Flyover', 'Traffic Corridor', 'Bengaluru', 12.917657, 77.623322, 'ONLINE', '2024-02-14', 'High-density Outer Ring Road and Hosur Road junction monitoring vehicular PM2.5 and NO2 peaks.'),
  ('BLR-PNY-02', 'Peenya Industrial Estate', 'Peenya 2nd Stage', 'Industrial Zone', 'Bengaluru', 13.028513, 77.519676, 'ONLINE', '2024-03-05', 'Industrial cluster station tracking particulate dust, SO2, and combustion emissions.'),
  ('BLR-WFD-03', 'Whitefield ITPL Main Road', 'Whitefield', 'IT & Commercial', 'Bengaluru', 12.985492, 77.736211, 'ONLINE', '2024-04-18', 'Eastern tech corridor station capturing commuter traffic and construction dust.'),
  ('BLR-HBL-04', 'Hebbal Outer Ring Road', 'Hebbal Flyover', 'Transit Hub', 'Bengaluru', 13.035869, 77.597022, 'ONLINE', '2024-05-22', 'Northern airport expressway gateway measuring roadside NO2, CO, and coarse PM10.'),
  ('BLR-JYN-05', 'Jayanagar 4th Block', 'Jayanagar', 'Residential Zone', 'Bengaluru', 12.929869, 77.583828, 'ONLINE', '2024-06-10', 'Established residential neighborhood benchmark station with moderate urban canopy.'),
  ('BLR-CBP-06', 'Cubbon Park Ecological Zone', 'Kasturba Road', 'Green Belt', 'Bengaluru', 12.976347, 77.592928, 'MAINTENANCE', '2024-01-20', 'Central urban forest baseline monitoring station for clean-air reference comparisons.');

INSERT IGNORE INTO sensors
  (station_id, sensor_code, serial_number, model_name, sensor_type, measured_pollutant, unit, status, battery_level, installation_date, last_calibrated_at, last_reading_at)
SELECT id, 'SNS-SLK-PM', 'SN-BAM1020-8812', 'Met One BAM-1020 PM', 'PARTICULATE', 'PM2_5', 'ug/m3', 'ONLINE', 94, '2024-02-14', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 6 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 1 HOUR)
FROM monitoring_stations WHERE station_code = 'BLR-SLK-01';

INSERT IGNORE INTO sensors
  (station_id, sensor_code, serial_number, model_name, sensor_type, measured_pollutant, unit, status, battery_level, installation_date, last_calibrated_at, last_reading_at)
SELECT id, 'SNS-SLK-GAS', 'SN-ALPHA-9021', 'Alphasense NO2-B43F', 'GAS', 'NO2', 'ug/m3', 'ONLINE', 88, '2024-02-14', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 6 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 1 HOUR)
FROM monitoring_stations WHERE station_code = 'BLR-SLK-01';

INSERT IGNORE INTO sensors
  (station_id, sensor_code, serial_number, model_name, sensor_type, measured_pollutant, unit, status, battery_level, installation_date, last_calibrated_at, last_reading_at)
SELECT id, 'SNS-PNY-PM', 'SN-SPS30-4410', 'Sensirion SPS30 Industrial', 'PARTICULATE', 'PM10', 'ug/m3', 'ONLINE', 91, '2024-03-05', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 6 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 HOUR)
FROM monitoring_stations WHERE station_code = 'BLR-PNY-02';

INSERT IGNORE INTO sensors
  (station_id, sensor_code, serial_number, model_name, sensor_type, measured_pollutant, unit, status, battery_level, installation_date, last_calibrated_at, last_reading_at)
SELECT id, 'SNS-PNY-SO2', 'SN-SO2B4-5521', 'Alphasense SO2-B4', 'GAS', 'SO2', 'ug/m3', 'ONLINE', 82, '2024-03-05', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 6 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 HOUR)
FROM monitoring_stations WHERE station_code = 'BLR-PNY-02';

INSERT IGNORE INTO sensors
  (station_id, sensor_code, serial_number, model_name, sensor_type, measured_pollutant, unit, status, battery_level, installation_date, last_calibrated_at, last_reading_at)
SELECT id, 'SNS-WFD-MULTI', 'SN-AQM65-3319', 'Aeroqual AQM-65 Pod', 'MULTI_POLLUTANT', 'ALL', 'ug/m3', 'ONLINE', 97, '2024-04-18', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 5 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 HOUR)
FROM monitoring_stations WHERE station_code = 'BLR-WFD-03';

INSERT IGNORE INTO sensors
  (station_id, sensor_code, serial_number, model_name, sensor_type, measured_pollutant, unit, status, battery_level, installation_date, last_calibrated_at, last_reading_at)
SELECT id, 'SNS-WFD-O3', 'SN-O3HEAD-7102', 'Aeroqual O3-Head', 'GAS', 'O3', 'ug/m3', 'ONLINE', 79, '2024-04-18', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 5 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 HOUR)
FROM monitoring_stations WHERE station_code = 'BLR-WFD-03';

INSERT IGNORE INTO sensors
  (station_id, sensor_code, serial_number, model_name, sensor_type, measured_pollutant, unit, status, battery_level, installation_date, last_calibrated_at, last_reading_at)
SELECT id, 'SNS-HBL-PM', 'SN-PMS50-6190', 'Plantower PMS5003 Pro', 'PARTICULATE', 'PM2_5', 'ug/m3', 'ONLINE', 86, '2024-05-22', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 5 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 HOUR)
FROM monitoring_stations WHERE station_code = 'BLR-HBL-04';

INSERT IGNORE INTO sensors
  (station_id, sensor_code, serial_number, model_name, sensor_type, measured_pollutant, unit, status, battery_level, installation_date, last_calibrated_at, last_reading_at)
SELECT id, 'SNS-HBL-CO', 'SN-TGS50-2204', 'Figaro TGS5042 CO', 'GAS', 'CO', 'mg/m3', 'ONLINE', 90, '2024-05-22', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 5 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 HOUR)
FROM monitoring_stations WHERE station_code = 'BLR-HBL-04';

INSERT IGNORE INTO sensors
  (station_id, sensor_code, serial_number, model_name, sensor_type, measured_pollutant, unit, status, battery_level, installation_date, last_calibrated_at, last_reading_at)
SELECT id, 'SNS-JYN-MULTI', 'SN-CLIM-1042', 'Clarity Node-S', 'MULTI_POLLUTANT', 'ALL', 'ug/m3', 'ONLINE', 95, '2024-06-10', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 HOUR)
FROM monitoring_stations WHERE station_code = 'BLR-JYN-05';

INSERT IGNORE INTO sensors
  (station_id, sensor_code, serial_number, model_name, sensor_type, measured_pollutant, unit, status, battery_level, installation_date, last_calibrated_at, last_reading_at)
SELECT id, 'SNS-CBP-PM', 'SN-SDS01-1180', 'Nova SDS011 Laser PM', 'PARTICULATE', 'PM2_5', 'ug/m3', 'CALIBRATING', 64, '2024-01-20', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 10 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 1 HOUR)
FROM monitoring_stations WHERE station_code = 'BLR-CBP-06';
