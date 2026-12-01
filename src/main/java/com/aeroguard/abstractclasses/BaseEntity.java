package com.aeroguard.abstractclasses;

import com.aeroguard.interfaces.Validatable;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Abstract superclass for all persistent domain entities in AeroGuard.
 * Demonstrates encapsulation, constructor chaining, static instance tracking, and the Validatable contract.
 */
public abstract class BaseEntity implements Validatable {

    private static final AtomicLong TOTAL_ENTITIES_INSTANTIATED = new AtomicLong(0);

    private int id;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    protected BaseEntity() {
        this(0, LocalDateTime.now(), LocalDateTime.now());
    }

    protected BaseEntity(int id, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.createdAt = createdAt != null ? createdAt : LocalDateTime.now();
        this.updatedAt = updatedAt != null ? updatedAt : this.createdAt;
        TOTAL_ENTITIES_INSTANTIATED.incrementAndGet();
    }

    public static long getTotalEntitiesInstantiated() {
        return TOTAL_ENTITIES_INSTANTIATED.get();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
