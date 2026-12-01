package com.aeroguard.model;

import java.time.LocalDateTime;

/**
 * Immutable audit trail entry persisted in the `audit_logs` table.
 */
public final class AuditLog {

    private final int id;
    private final String actorUsername;
    private final String actorRole;
    private final String action;
    private final String entityType;
    private final String entityId;
    private final String details;
    private final LocalDateTime createdAt;

    public AuditLog(int id, String actorUsername, String actorRole, String action,
                    String entityType, String entityId, String details, LocalDateTime createdAt) {
        this.id = id;
        this.actorUsername = actorUsername;
        this.actorRole = actorRole;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.details = details;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public String getActorUsername() { return actorUsername; }
    public String getActorRole() { return actorRole; }
    public String getAction() { return action; }
    public String getEntityType() { return entityType; }
    public String getEntityId() { return entityId; }
    public String getDetails() { return details; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
