package com.aeroguard.service;

import com.aeroguard.dao.AuditLogDAO;
import com.aeroguard.dao.UserDAO;
import com.aeroguard.enums.UserRole;
import com.aeroguard.exceptions.AeroGuardException;
import com.aeroguard.exceptions.AuthenticationException;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.exceptions.ValidationException;
import com.aeroguard.model.User;
import com.aeroguard.util.PasswordUtil;

import java.util.List;
import java.util.Optional;

/**
 * Manages authentication, first-run administrator setup, salted PBKDF2 password verification,
 * session state, and role-based access enforcement.
 */
public class AuthService {

    private final UserDAO userDAO;
    private final AuditLogDAO auditLogDAO;
    private volatile User currentUser;

    public AuthService(UserDAO userDAO, AuditLogDAO auditLogDAO) {
        this.userDAO = userDAO;
        this.auditLogDAO = auditLogDAO;
    }

    public boolean needsInitialAdminSetup() throws DatabaseOperationException {
        return userDAO.countUsers() == 0;
    }

    public User registerFirstAdmin(String username, String fullName, String email, String rawPassword)
            throws AeroGuardException {
        if (!needsInitialAdminSetup()) {
            throw new AuthenticationException("An administrator account already exists. Please sign in normally.");
        }
        if (rawPassword == null || rawPassword.length() < 8) {
            throw new ValidationException("Administrator password must be at least 8 characters long.");
        }

        User admin = new User();
        admin.setUsername(username == null ? "" : username.trim().toLowerCase());
        admin.setFullName(fullName == null ? "" : fullName.trim());
        admin.setEmail(email == null || email.isBlank() ? null : email.trim());
        admin.setRole(UserRole.ADMIN);
        admin.setActive(true);
        admin.validate();
        admin.setPasswordHash(PasswordUtil.hashPassword(rawPassword));

        User saved = userDAO.save(admin);
        this.currentUser = saved;
        auditLogDAO.log(saved.getUsername(), saved.getRole().name(), "REGISTER_INITIAL_ADMIN",
                "USER", String.valueOf(saved.getId()), "Initial administrator account created.");
        return saved;
    }

    public User createUserAccount(String username, String fullName, String email,
                                  String rawPassword, UserRole role) throws AeroGuardException {
        requireAdmin();
        if (rawPassword == null || rawPassword.length() < 8) {
            throw new ValidationException("User password must be at least 8 characters long.");
        }
        User user = new User();
        user.setUsername(username == null ? "" : username.trim().toLowerCase());
        user.setFullName(fullName == null ? "" : fullName.trim());
        user.setEmail(email == null || email.isBlank() ? null : email.trim());
        user.setRole(role != null ? role : UserRole.OPERATOR);
        user.setActive(true);
        user.validate();
        user.setPasswordHash(PasswordUtil.hashPassword(rawPassword));

        User saved = userDAO.save(user);
        auditLogDAO.log(getActorUsername(), getActorRole(), "CREATE_USER",
                "USER", String.valueOf(saved.getId()), "Created user " + saved.getUsername() + " (" + saved.getRole() + ")");
        return saved;
    }

    public User login(String username, String rawPassword) throws AeroGuardException {
        if (username == null || username.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            throw new AuthenticationException("Username and password are required.");
        }
        Optional<User> opt = userDAO.findByUsername(username.trim().toLowerCase());
        if (opt.isEmpty()) {
            throw new AuthenticationException("Invalid username or password.");
        }
        User user = opt.get();
        if (!user.isActive()) {
            throw new AuthenticationException("This user account has been deactivated.");
        }
        if (!PasswordUtil.verifyPassword(rawPassword, user.getPasswordHash())) {
            throw new AuthenticationException("Invalid username or password.");
        }
        this.currentUser = user;
        auditLogDAO.log(user.getUsername(), user.getRole().name(), "LOGIN",
                "SESSION", String.valueOf(user.getId()), "Desktop user signed in.");
        return user;
    }

    public User enterPublicViewerSession() {
        User guest = new User();
        guest.setId(0);
        guest.setUsername("public_viewer");
        guest.setFullName("Public Dashboard Viewer");
        guest.setRole(UserRole.VIEWER);
        guest.setActive(true);
        this.currentUser = guest;
        return guest;
    }

    public void logout() {
        if (currentUser != null && currentUser.getId() > 0) {
            auditLogDAO.log(currentUser.getUsername(), currentUser.getRole().name(), "LOGOUT",
                    "SESSION", String.valueOf(currentUser.getId()), "User signed out.");
        }
        this.currentUser = null;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public void requireWriteAccess() throws AuthenticationException {
        if (currentUser == null || !currentUser.canWriteData()) {
            throw new AuthenticationException("Administrator or Operator login is required to modify data.");
        }
    }

    public void requireAdmin() throws AuthenticationException {
        if (currentUser == null || !currentUser.canManageSettings()) {
            throw new AuthenticationException("Administrator privileges are required for this action.");
        }
    }

    public String getActorUsername() {
        return currentUser != null ? currentUser.getUsername() : "system";
    }

    public String getActorFullName() {
        return currentUser != null ? currentUser.getFullName() : "System";
    }

    public String getActorRole() {
        return currentUser != null ? currentUser.getRole().name() : "SYSTEM";
    }

    public List<User> listAllUsers() throws AeroGuardException {
        requireAdmin();
        return userDAO.findAll();
    }
}
