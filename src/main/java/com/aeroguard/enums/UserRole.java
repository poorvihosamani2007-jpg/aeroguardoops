package com.aeroguard.enums;

/**
 * User roles governing feature access and write permissions.
 */
public enum UserRole {
    ADMIN("Administrator"),
    OPERATOR("Monitoring Operator"),
    VIEWER("Public Viewer");

    private final String displayName;

    UserRole(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean canWriteData() {
        return this == ADMIN || this == OPERATOR;
    }

    public boolean canManageSettings() {
        return this == ADMIN;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
