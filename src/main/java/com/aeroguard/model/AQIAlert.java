package com.aeroguard.model;

import com.aeroguard.abstractclasses.BaseAlert;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.AlertStatus;
import com.aeroguard.enums.PollutantType;

import java.time.LocalDateTime;

/**
 * Concrete alert generated when a recorded pollution reading exceeds the configured AQI threshold.
 */
public class AQIAlert extends BaseAlert {

    public static final String TYPE_CODE = "AQI_THRESHOLD_EXCEEDANCE";

    private Integer readingId;
    private PollutantType pollutant;
    private Double observedValue;
    private int thresholdValue;
    private int aqiValue;

    public AQIAlert(int stationId, Integer readingId, PollutantType pollutant, Double observedValue,
                    int thresholdValue, int aqiValue, AlertSeverity severity,
                    String title, String description) {
        this(0, stationId, readingId, pollutant, observedValue, thresholdValue, aqiValue,
                severity, AlertStatus.OPEN, title, description, LocalDateTime.now(),
                null, null, null, null, null, LocalDateTime.now(), LocalDateTime.now());
    }

    public AQIAlert(int id, int stationId, Integer readingId, PollutantType pollutant,
                    Double observedValue, int thresholdValue, int aqiValue, AlertSeverity severity,
                    AlertStatus status, String title, String description, LocalDateTime triggeredAt,
                    String acknowledgedBy, LocalDateTime acknowledgedAt, String resolvedBy,
                    LocalDateTime resolvedAt, String resolutionNotes,
                    LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, stationId, TYPE_CODE, severity, status, title, description, triggeredAt,
                acknowledgedBy, acknowledgedAt, resolvedBy, resolvedAt, resolutionNotes,
                createdAt, updatedAt);
        this.readingId = readingId;
        this.pollutant = pollutant;
        this.observedValue = observedValue;
        this.thresholdValue = thresholdValue;
        this.aqiValue = aqiValue;
    }

    @Override
    public String getAlertCategory() {
        return "AQI Threshold Exceedance";
    }

    @Override
    public String getActionableGuidance() {
        if (aqiValue >= 301) {
            return "Issue immediate public health advisory; advise N95 masks and indoor sheltering near affected zone.";
        }
        if (aqiValue >= 201) {
            return "Restrict heavy diesel traffic, inspect nearby dust sources, and notify sensitive facilities.";
        }
        return "Monitor pollutant trend closely and verify roadside ventilation and traffic flow.";
    }

    @Override
    public String formatSummary() {
        String pol = pollutant != null ? pollutant.getDisplayName() : "AQI";
        return String.format("[AQI %d / %s] %s exceeded threshold %d (%s = %s)",
                aqiValue, getSeverity().getLabel(),
                getStationName() != null ? getStationName() : ("Station #" + getStationId()),
                thresholdValue, pol, observedValue != null ? String.format("%.1f", observedValue) : "-");
    }

    public Integer getReadingId() { return readingId; }
    public void setReadingId(Integer readingId) { this.readingId = readingId; }

    public PollutantType getPollutant() { return pollutant; }
    public void setPollutant(PollutantType pollutant) { this.pollutant = pollutant; }

    public Double getObservedValue() { return observedValue; }
    public void setObservedValue(Double observedValue) { this.observedValue = observedValue; }

    public int getThresholdValue() { return thresholdValue; }
    public void setThresholdValue(int thresholdValue) { this.thresholdValue = thresholdValue; }

    public int getAqiValue() { return aqiValue; }
    public void setAqiValue(int aqiValue) { this.aqiValue = aqiValue; }
}
