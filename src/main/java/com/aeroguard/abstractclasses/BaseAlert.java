package com.aeroguard.abstractclasses;

import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.AlertStatus;
import com.aeroguard.exceptions.ValidationException;

import java.time.LocalDateTime;

/**
 * Abstract superclass for all system alerts (pollution threshold exceedances and sensor health warnings).
 * Subclasses (AQIAlert, SensorAlert) override classification, formatted summaries, and actionable guidance.
 */
public abstract class BaseAlert extends BaseEntity {

    private int stationId;
    private String stationName;
    private String stationCode;
    private String alertType;
    private AlertSeverity severity;
    private AlertStatus status;
    private String title;
    private String description;
    private LocalDateTime triggeredAt;
    private String acknowledgedBy;
    private LocalDateTime acknowledgedAt;
    private String resolvedBy;
    private LocalDateTime resolvedAt;
    private String resolutionNotes;

    protected BaseAlert() {
        super();
        this.status = AlertStatus.OPEN;
        this.triggeredAt = LocalDateTime.now();
    }

    protected BaseAlert(int id, int stationId, String alertType, AlertSeverity severity,
                        AlertStatus status, String title, String description,
                        LocalDateTime triggeredAt, String acknowledgedBy, LocalDateTime acknowledgedAt,
                        String resolvedBy, LocalDateTime resolvedAt, String resolutionNotes,
                        LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, createdAt, updatedAt);
        this.stationId = stationId;
        this.alertType = alertType;
        this.severity = severity;
        this.status = status != null ? status : AlertStatus.OPEN;
        this.title = title;
        this.description = description;
        this.triggeredAt = triggeredAt != null ? triggeredAt : LocalDateTime.now();
        this.acknowledgedBy = acknowledgedBy;
        this.acknowledgedAt = acknowledgedAt;
        this.resolvedBy = resolvedBy;
        this.resolvedAt = resolvedAt;
        this.resolutionNotes = resolutionNotes;
    }

    /** Human-readable alert category implemented polymorphically by subclasses. */
    public abstract String getAlertCategory();

    /** Tailored response guidance implemented polymorphically by subclasses. */
    public abstract String getActionableGuidance();

    /** Concise single-line telemetry summary for logs and UI tooltips. */
    public abstract String formatSummary();

    public void acknowledge(String actorName) {
        this.status = AlertStatus.ACKNOWLEDGED;
        this.acknowledgedBy = actorName;
        this.acknowledgedAt = LocalDateTime.now();
    }

    public void resolve(String actorName, String notes) {
        this.status = AlertStatus.RESOLVED;
        this.resolvedBy = actorName;
        this.resolvedAt = LocalDateTime.now();
        this.resolutionNotes = notes;
    }

    @Override
    public void validate() throws ValidationException {
        if (stationId <= 0) {
            throw new ValidationException("Alert must reference a valid monitoring station.");
        }
        if (severity == null) {
            throw new ValidationException("Alert severity is required.");
        }
        if (title == null || title.isBlank()) {
            throw new ValidationException("Alert title cannot be empty.");
        }
        if (description == null || description.isBlank()) {
            throw new ValidationException("Alert description cannot be empty.");
        }
    }

    public int getStationId() { return stationId; }
    public void setStationId(int stationId) { this.stationId = stationId; }

    public String getStationName() { return stationName; }
    public void setStationName(String stationName) { this.stationName = stationName; }

    public String getStationCode() { return stationCode; }
    public void setStationCode(String stationCode) { this.stationCode = stationCode; }

    public String getAlertType() { return alertType; }
    public void setAlertType(String alertType) { this.alertType = alertType; }

    public AlertSeverity getSeverity() { return severity; }
    public void setSeverity(AlertSeverity severity) { this.severity = severity; }

    public AlertStatus getStatus() { return status; }
    public void setStatus(AlertStatus status) { this.status = status; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public LocalDateTime getTriggeredAt() { return triggeredAt; }
    public void setTriggeredAt(LocalDateTime triggeredAt) { this.triggeredAt = triggeredAt; }

    public String getAcknowledgedBy() { return acknowledgedBy; }
    public void setAcknowledgedBy(String acknowledgedBy) { this.acknowledgedBy = acknowledgedBy; }

    public LocalDateTime getAcknowledgedAt() { return acknowledgedAt; }
    public void setAcknowledgedAt(LocalDateTime acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }

    public String getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(String resolvedBy) { this.resolvedBy = resolvedBy; }

    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }

    public String getResolutionNotes() { return resolutionNotes; }
    public void setResolutionNotes(String resolutionNotes) { this.resolutionNotes = resolutionNotes; }
}
