package com.aeroguard;

import com.aeroguard.abstractclasses.BaseAlert;
import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.enums.SensorType;
import com.aeroguard.enums.SimulationScenario;
import com.aeroguard.exceptions.ValidationException;
import com.aeroguard.model.AQIAlert;
import com.aeroguard.model.COSensor;
import com.aeroguard.model.MultiPollutantSensor;
import com.aeroguard.model.NO2Sensor;
import com.aeroguard.model.O3Sensor;
import com.aeroguard.model.PM10Sensor;
import com.aeroguard.model.PM25Sensor;
import com.aeroguard.model.SO2Sensor;
import com.aeroguard.model.SensorAlert;
import com.aeroguard.model.SensorFactory;
import com.aeroguard.model.Station;
import com.aeroguard.util.CSVExporter;
import com.aeroguard.util.PasswordUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests verifying OOP inheritance/polymorphism (BaseSensor & BaseAlert hierarchies),
 * PBKDF2 password hashing, input validation, and CSV file handling with formula-injection protection.
 */
class PolymorphismAndValidationTest {

    @Test
    void testPolymorphicSensorHierarchyAndSimulation() {
        List<BaseSensor> sensors = List.of(
                SensorFactory.createSensor(SensorType.PARTICULATE, "PM2_5"),
                SensorFactory.createSensor(SensorType.PARTICULATE, "PM10"),
                SensorFactory.createSensor(SensorType.GAS, "NO2"),
                SensorFactory.createSensor(SensorType.GAS, "SO2"),
                SensorFactory.createSensor(SensorType.GAS, "CO"),
                SensorFactory.createSensor(SensorType.GAS, "O3"),
                SensorFactory.createSensor(SensorType.MULTI_POLLUTANT, "ALL")
        );

        assertInstanceOf(PM25Sensor.class, sensors.get(0));
        assertInstanceOf(PM10Sensor.class, sensors.get(1));
        assertInstanceOf(NO2Sensor.class, sensors.get(2));
        assertInstanceOf(SO2Sensor.class, sensors.get(3));
        assertInstanceOf(COSensor.class, sensors.get(4));
        assertInstanceOf(O3Sensor.class, sensors.get(5));
        assertInstanceOf(MultiPollutantSensor.class, sensors.get(6));

        for (BaseSensor sensor : sensors) {
            assertNotNull(sensor.getSensingPrinciple());
            assertFalse(sensor.getSensingPrinciple().isBlank());
            double normal = sensor.simulateConcentration(SimulationScenario.NORMAL, "Traffic Corridor");
            double event = sensor.simulateConcentration(SimulationScenario.POLLUTION_EVENT, "Industrial Belt");
            assertTrue(normal >= 0.0);
            assertTrue(event >= 0.0);
        }

        // Low battery & faulty checks
        BaseSensor s = sensors.get(0);
        s.setStatus(SensorStatus.ONLINE);
        s.setBatteryLevel(90);
        assertFalse(s.needsMaintenanceAttention());

        s.setBatteryLevel(18);
        assertTrue(s.needsMaintenanceAttention());
    }

    @Test
    void testPolymorphicAlertHierarchy() {
        BaseAlert aqiAlert = new AQIAlert(1, 10, PollutantType.PM2_5, 165.0, 150, 330,
                AlertSeverity.VERY_POOR, "Very Poor AQI", "High particulate concentration");
        BaseAlert sensorAlert = new SensorAlert(1, 5, "SNS-SLK-01", 12,
                AlertSeverity.MODERATE, "Low Battery", "Battery dropped to 12%");

        assertEquals("AQI Threshold Exceedance", aqiAlert.getAlertCategory());
        assertEquals("Sensor Hardware Health", sensorAlert.getAlertCategory());
        assertNotEquals(aqiAlert.getActionableGuidance(), sensorAlert.getActionableGuidance());
        assertTrue(aqiAlert.getActionableGuidance().contains("N95"));
        assertTrue(sensorAlert.getActionableGuidance().contains("battery"));
    }

    @Test
    void testPasswordUtilPbkdf2HashingAndVerification() {
        String hash1 = PasswordUtil.hashPassword("SecurePass#2026");
        String hash2 = PasswordUtil.hashPassword("SecurePass#2026");

        assertNotEquals(hash1, hash2, "Each PBKDF2 hash must use a unique random salt");
        assertTrue(hash1.startsWith("pbkdf2$"));
        assertTrue(PasswordUtil.verifyPassword("SecurePass#2026", hash1));
        assertFalse(PasswordUtil.verifyPassword("WrongPassword", hash1));
    }

    @Test
    void testStationValidationRejectsInvalidCoordinates() {
        Station bad = new Station("BLR-TST-99", "Test", "Area", "Zone", "Bengaluru",
                95.0, 77.5, com.aeroguard.enums.StationStatus.ONLINE, LocalDate.now(), "desc");
        assertThrows(ValidationException.class, bad::validate);
    }

    @Test
    void testCsvExporterWritesValidRfc4180AndNeutralizesFormulas(@TempDir Path tempDir) throws Exception {
        Path out = tempDir.resolve("test_export.csv");
        CSVExporter.writeCsv(out,
                List.of("Station", "Note", "AQI"),
                List.of(
                        List.of("Silk Board, BLR", "=CMD|' /C calc'!A0", "245"),
                        List.of("Peenya \"North\"", "+SUM(1,2)", "310")
                ));

        List<String> lines = Files.readAllLines(out);
        assertEquals(3, lines.size());
        assertEquals("\"Station\",\"Note\",\"AQI\"", lines.get(0));
        assertTrue(lines.get(1).contains("\"Silk Board, BLR\""));
        assertTrue(lines.get(1).contains("'=CMD"), "Formula payload must be neutralized with leading quote");
        assertTrue(lines.get(2).contains("\"Peenya \"\"North\"\"\""));
        assertTrue(lines.get(2).contains("'+SUM(1,2)"));
    }
}
