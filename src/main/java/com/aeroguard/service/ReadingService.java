package com.aeroguard.service;

import com.aeroguard.dao.AlertDAO;
import com.aeroguard.dao.AuditLogDAO;
import com.aeroguard.dao.ReadingDAO;
import com.aeroguard.dao.SensorDAO;
import com.aeroguard.dao.StationDAO;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.DataSourceType;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.exceptions.AeroGuardException;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.exceptions.ValidationException;
import com.aeroguard.interfaces.AQICalculable;
import com.aeroguard.model.AQIAlert;
import com.aeroguard.model.AQIResult;
import com.aeroguard.model.AppSettings;
import com.aeroguard.model.Reading;
import com.aeroguard.model.Station;
import com.aeroguard.util.ValidationUtil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * Orchestrates pollution reading CRUD, CPCB AQI scoring, automatic AQIAlert generation with
 * duplicate suppression, and overloaded filtered queries.
 */
public class ReadingService {

    public static final class RecordedOutcome {
        private final Reading reading;
        private final AQIAlert triggeredAlert;

        public RecordedOutcome(Reading reading, AQIAlert triggeredAlert) {
            this.reading = reading;
            this.triggeredAlert = triggeredAlert;
        }

        public Reading getReading() { return reading; }
        public Optional<AQIAlert> getTriggeredAlert() { return Optional.ofNullable(triggeredAlert); }
    }

    private static final int DUPLICATE_ALERT_WINDOW_MINUTES = 15;

    private final ReadingDAO readingDAO;
    private final StationDAO stationDAO;
    private final SensorDAO sensorDAO;
    private final AlertDAO alertDAO;
    private final AQICalculable aqiCalculator;
    private final SettingsService settingsService;
    private final AuditLogDAO auditLogDAO;
    private final AuthService authService;

    public ReadingService(ReadingDAO readingDAO, StationDAO stationDAO, SensorDAO sensorDAO,
                          AlertDAO alertDAO, AQICalculable aqiCalculator,
                          SettingsService settingsService, AuditLogDAO auditLogDAO,
                          AuthService authService) {
        this.readingDAO = readingDAO;
        this.stationDAO = stationDAO;
        this.sensorDAO = sensorDAO;
        this.alertDAO = alertDAO;
        this.aqiCalculator = aqiCalculator;
        this.settingsService = settingsService;
        this.auditLogDAO = auditLogDAO;
        this.authService = authService;
    }

    public RecordedOutcome recordReading(Reading reading, boolean checkAuth) throws AeroGuardException {
        if (checkAuth) {
            authService.requireWriteAccess();
        }
        reading.validate();
        Station station = stationDAO.findById(reading.getStationId())
                .orElseThrow(() -> new ValidationException("Monitoring station #" + reading.getStationId() + " does not exist."));

        AQIResult result = aqiCalculator.calculateAQI(reading);
        reading.setAqiValue(result.getOverallAqi());
        reading.setAqiCategory(result.getCategory());
        reading.setDominantPollutant(result.getDominantPollutant());
        if (reading.getRecordedAt() == null) {
            reading.setRecordedAt(LocalDateTime.now());
        }
        if (reading.getRecordedBy() == null || reading.getRecordedBy().isBlank()) {
            reading.setRecordedBy(authService.getActorFullName());
        }

        Reading saved = readingDAO.save(reading);
        saved.setStationName(station.getName());
        saved.setStationCode(station.getStationCode());

        if (saved.getSensorId() != null && saved.getSensorId() > 0) {
            sensorDAO.touchLastReading(saved.getSensorId(), saved.getRecordedAt());
        }

        // Evaluate threshold-based alert generation with duplicate prevention
        AQIAlert createdAlert = evaluateAndPersistAlert(saved, station, result);

        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                saved.getDataSource() == DataSourceType.SIMULATED ? "SIMULATE_READING" : "CREATE_READING",
                "READING", String.valueOf(saved.getId()),
                String.format("Recorded %s reading for %s: AQI %d (%s, dominant %s)",
                        saved.getDataSource(), station.getStationCode(), saved.getAqiValue(),
                        saved.getAqiCategory().getLabel(), saved.getDominantPollutant().getDisplayName()));

        return new RecordedOutcome(saved, createdAlert);
    }

    public Reading updateReading(Reading reading) throws AeroGuardException {
        authService.requireWriteAccess();
        if (reading.getId() <= 0) {
            throw new ValidationException("Valid reading ID is required for update.");
        }
        reading.validate();
        Station station = stationDAO.findById(reading.getStationId())
                .orElseThrow(() -> new ValidationException("Monitoring station #" + reading.getStationId() + " does not exist."));

        AQIResult result = aqiCalculator.calculateAQI(reading);
        reading.setAqiValue(result.getOverallAqi());
        reading.setAqiCategory(result.getCategory());
        reading.setDominantPollutant(result.getDominantPollutant());

        boolean ok = readingDAO.update(reading);
        if (!ok) {
            throw new ValidationException("Reading #" + reading.getId() + " was not found.");
        }
        evaluateAndPersistAlert(reading, station, result);

        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "UPDATE_READING", "READING", String.valueOf(reading.getId()),
                String.format("Updated reading #%d -> AQI %d (%s)", reading.getId(),
                        reading.getAqiValue(), reading.getAqiCategory().getLabel()));
        return readingDAO.findById(reading.getId()).orElse(reading);
    }

    public void deleteReading(int readingId) throws AeroGuardException {
        authService.requireWriteAccess();
        if (!readingDAO.deleteById(readingId)) {
            throw new ValidationException("Reading #" + readingId + " was not found.");
        }
        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "DELETE_READING", "READING", String.valueOf(readingId),
                "Deleted pollution reading #" + readingId);
    }

    public AQIResult previewAqi(Reading draft) throws AeroGuardException {
        draft.validate();
        return aqiCalculator.calculateAQI(draft);
    }

    // Overloaded query #1: all recent readings
    public List<Reading> getReadings() throws DatabaseOperationException {
        return readingDAO.findAll();
    }

    // Overloaded query #2: readings for a single station
    public List<Reading> getReadings(int stationId) throws DatabaseOperationException {
        return readingDAO.findFiltered(stationId, null, null, null, null, 500);
    }

    // Overloaded query #3: readings by station and date range
    public List<Reading> getReadings(Integer stationId, LocalDate from, LocalDate to) throws AeroGuardException {
        ValidationUtil.validateDateRange(from, to);
        LocalDateTime fromDt = from != null ? from.atStartOfDay() : null;
        LocalDateTime toDt = to != null ? to.atTime(LocalTime.of(23, 59, 59)) : null;
        return readingDAO.findFiltered(stationId, null, null, fromDt, toDt, 1000);
    }

    // Overloaded query #4: readings by station, dominant pollutant, data source, date range, and limit
    public List<Reading> getReadings(Integer stationId, PollutantType dominantPollutant,
                                     DataSourceType source, LocalDate from, LocalDate to, int limit)
            throws AeroGuardException {
        ValidationUtil.validateDateRange(from, to);
        LocalDateTime fromDt = from != null ? from.atStartOfDay() : null;
        LocalDateTime toDt = to != null ? to.atTime(LocalTime.of(23, 59, 59)) : null;
        return readingDAO.findFiltered(stationId, dominantPollutant, source, fromDt, toDt, limit);
    }

    public Optional<Reading> getLatestForStation(int stationId) throws DatabaseOperationException {
        return readingDAO.findLatestByStationId(stationId);
    }

    public int countAllReadings() throws DatabaseOperationException {
        return readingDAO.countAll();
    }

    private AQIAlert evaluateAndPersistAlert(Reading reading, Station station, AQIResult result)
            throws DatabaseOperationException {
        AppSettings settings = settingsService.getSettings();
        if (!settings.isAutoAlertEnabled()) {
            return null;
        }
        int threshold = settings.getAlertAqiThreshold();
        AlertSeverity severity = result.evaluateSeverity(threshold);
        if (severity == null) {
            return null;
        }
        // Prevent duplicate open alerts for the same station + severity within cooldown window
        if (alertDAO.existsRecentOpenAqiAlert(station.getId(), severity, DUPLICATE_ALERT_WINDOW_MINUTES)) {
            return null;
        }

        PollutantType dominant = result.getDominantPollutant();
        double observed = reading.getConcentrationFor(dominant);
        String title = severity.getLabel() + " AQI Alert — " + station.getName();
        String description = String.format(
                "Station %s (%s) recorded AQI %d (%s), exceeding configured alert threshold %d. "
                        + "Dominant pollutant: %s at %.1f %s [Source: %s].",
                station.getName(), station.getStationCode(), result.getOverallAqi(),
                result.getCategory().getLabel(), threshold, dominant.getDisplayName(),
                observed, dominant.getUnit(), reading.getDataSource().getLabel());

        AQIAlert alert = new AQIAlert(
                station.getId(), reading.getId(), dominant, observed,
                threshold, result.getOverallAqi(), severity, title, description);
        alert.setStationName(station.getName());
        alert.setStationCode(station.getStationCode());
        return (AQIAlert) alertDAO.save(alert);
    }
}
