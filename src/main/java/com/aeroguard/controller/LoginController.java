package com.aeroguard.controller;

import com.aeroguard.config.AppConfig;
import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.model.User;
import com.aeroguard.service.AppContext;
import com.aeroguard.util.DatabaseUtil;
import com.aeroguard.view.DialogHelper;
import com.aeroguard.view.LoginView;
import javafx.scene.Parent;

import java.util.function.Consumer;

/**
 * Controller for the Login & First-Run Administrator Setup screen.
 * Automatically loads `.env` credentials on startup, connects to TiDB Cloud / MySQL,
 * and prompts with the Configure DB dialog only if `.env` is missing or connection fails.
 */
public class LoginController {

    private final AppContext context;
    private final LoginView view;
    private final Consumer<User> onAuthenticated;

    public LoginController(AppContext context, Consumer<User> onAuthenticated) {
        this.context = context;
        this.view = new LoginView();
        this.onAuthenticated = onAuthenticated;
        bindEvents();
        checkDatabaseAsync(true);
    }

    public Parent getRoot() {
        return view.getRoot();
    }

    private void bindEvents() {
        view.getRetryDbButton().setOnAction(e -> checkDatabaseAsync(false));
        view.getConfigureDbButton().setOnAction(e -> {
            if (DialogHelper.showDatabaseConfigDialog()) {
                checkDatabaseAsync(false);
            }
        });
        view.getInitSchemaButton().setOnAction(e -> initializeSchemaAsync());
        view.getLoginButton().setOnAction(e -> performLogin());
        view.getPasswordField().setOnAction(e -> performLogin());
        view.getPublicViewerButton().setOnAction(e -> {
            User guest = context.getAuthService().enterPublicViewerSession();
            onAuthenticated.accept(guest);
        });
        view.getSetupAdminButton().setOnAction(e -> performFirstAdminSetup());
    }

    private void checkDatabaseAsync(boolean promptOnInitialFailure) {
        view.setDatabaseStatus(false, false, "Loading `.env` and connecting to TiDB Cloud / MySQL via JDBC...");
        view.getFeedbackLabel().setText("");

        context.getTaskRunner().runAsync(
                () -> {
                    AppConfig.getInstance().reloadEnvFiles();
                    DatabaseConfig.ConnectionStatus status = DatabaseConfig.getInstance().checkConnectionStatus();
                    boolean needsSetup = false;
                    if (status.isConnected() && status.isTablesReady()) {
                        needsSetup = context.getAuthService().needsInitialAdminSetup();
                    }
                    return new Object[]{status, needsSetup};
                },
                arr -> {
                    DatabaseConfig.ConnectionStatus status = (DatabaseConfig.ConnectionStatus) arr[0];
                    boolean needsSetup = (Boolean) arr[1];
                    if (status.isConnected() && status.isTablesReady()) {
                        view.setDatabaseStatus(true, true,
                                "Connected to " + status.getEndpoint() + " (" + status.getServerVersion() + ")");
                        view.showSetupMode(needsSetup);
                    } else if (status.isConnected()) {
                        view.setDatabaseStatus(true, false,
                                "Connected to " + status.getEndpoint()
                                        + " — click 'Initialize Schema' to create the 8 AeroGuard tables and seed Bengaluru baseline data.");
                    } else {
                        view.setDatabaseStatus(false, false,
                                "Cannot connect to database (" + status.getEndpoint() + "): "
                                        + status.getErrorMessage());
                        if (promptOnInitialFailure) {
                            promptForMissingOrInvalidConfig(status);
                        }
                    }
                },
                err -> view.setDatabaseStatus(false, false, "Database check failed: " + err.getMessage())
        );
    }

    private void promptForMissingOrInvalidConfig(DatabaseConfig.ConnectionStatus status) {
        AppConfig cfg = AppConfig.getInstance();
        String reason;
        if (!cfg.isDotEnvPresent() && !cfg.hasCredentialsConfigured()) {
            reason = "No `.env` database configuration file was found.\n"
                    + "Enter your TiDB Cloud (or MySQL 8.x) credentials below to connect and save them to `.env`.";
        } else if (!cfg.hasCredentialsConfigured()) {
            reason = "Your `.env` database configuration is incomplete or invalid.\n"
                    + "Update your TiDB Cloud (or MySQL 8.x) credentials below and save them to `.env`.";
        } else {
            reason = "Could not connect using the saved `.env` configuration:\n"
                    + status.getErrorMessage() + "\n\n"
                    + "Verify or update your TiDB Cloud / MySQL credentials below.";
        }
        if (DialogHelper.showDatabaseConfigDialog(reason)) {
            checkDatabaseAsync(false);
        }
    }

    private void initializeSchemaAsync() {
        view.getInitSchemaButton().setDisable(true);
        view.getFeedbackLabel().setStyle("-fx-text-fill: #0F766E;");
        view.getFeedbackLabel().setText("Initializing AeroGuard schema and seeding Bengaluru monitoring baseline...");

        context.getTaskRunner().runAsync(
                DatabaseUtil::initializeSchemaAndSeed,
                summary -> {
                    view.getInitSchemaButton().setDisable(false);
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #059669;");
                    view.getFeedbackLabel().setText(summary);
                    checkDatabaseAsync(false);
                },
                err -> {
                    view.getInitSchemaButton().setDisable(false);
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
                    view.getFeedbackLabel().setText("Schema initialization failed: " + err.getMessage());
                }
        );
    }

    private void performLogin() {
        String username = view.getUsernameField().getText();
        String password = view.getPasswordField().getText();
        view.getLoginButton().setDisable(true);
        view.getFeedbackLabel().setStyle("-fx-text-fill: #475569;");
        view.getFeedbackLabel().setText("Verifying credentials against database...");

        context.getTaskRunner().runAsync(
                () -> context.getAuthService().login(username, password),
                user -> {
                    view.getLoginButton().setDisable(false);
                    onAuthenticated.accept(user);
                },
                err -> {
                    view.getLoginButton().setDisable(false);
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
                    view.getFeedbackLabel().setText(err.getMessage());
                }
        );
    }

    private void performFirstAdminSetup() {
        String username = view.getSetupUsernameField().getText();
        String fullName = view.getSetupFullNameField().getText();
        String email = view.getSetupEmailField().getText();
        String password = view.getSetupPasswordField().getText();

        view.getSetupAdminButton().setDisable(true);
        view.getFeedbackLabel().setStyle("-fx-text-fill: #475569;");
        view.getFeedbackLabel().setText("Creating Administrator account with PBKDF2 password hashing...");

        context.getTaskRunner().runAsync(
                () -> context.getAuthService().registerFirstAdmin(username, fullName, email, password),
                admin -> {
                    view.getSetupAdminButton().setDisable(false);
                    onAuthenticated.accept(admin);
                },
                err -> {
                    view.getSetupAdminButton().setDisable(false);
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
                    view.getFeedbackLabel().setText(err.getMessage());
                }
        );
    }
}
