package com.aeroguard.model;

import com.aeroguard.abstractclasses.BaseEntity;
import com.aeroguard.enums.UserRole;
import com.aeroguard.exceptions.ValidationException;

import java.time.LocalDateTime;

/**
 * Domain model representing an authenticated AeroGuard user account.
 */
public class User extends BaseEntity {

    private String username;
    private String fullName;
    private String email;
    private String passwordHash;
    private UserRole role;
    private boolean active;

    public User() {
        super();
        this.role = UserRole.OPERATOR;
        this.active = true;
    }

    public User(int id, String username, String fullName, String email, String passwordHash,
                UserRole role, boolean active, LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, createdAt, updatedAt);
        this.username = username;
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role != null ? role : UserRole.VIEWER;
        this.active = active;
    }

    public boolean canWriteData() {
        return active && role != null && role.canWriteData();
    }

    public boolean canManageSettings() {
        return active && role != null && role.canManageSettings();
    }

    @Override
    public void validate() throws ValidationException {
        if (username == null || !username.matches("^[a-zA-Z0-9._-]{3,60}$")) {
            throw new ValidationException("Username must be 3-60 alphanumeric characters (dots, hyphens, underscores allowed).");
        }
        if (fullName == null || fullName.isBlank() || fullName.length() > 120) {
            throw new ValidationException("Full name is required (max 120 characters).");
        }
        if (role == null) {
            throw new ValidationException("User role is required.");
        }
    }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
