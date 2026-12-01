package com.aeroguard.controller;

import com.aeroguard.config.DatabaseConfig;
import com.aeroguard.enums.UserRole;
import com.aeroguard.model.AppSettings;
import com.aeroguard.service.AppContext;
import com.aeroguard.util.DatabaseUtil;
import com.aeroguard.view.DialogHelper;
import com.aeroguard.view.SettingsView;
import javafx.collections.FXCollections;
import javafx.scene.Node;

import java.util.function.BiConsumer;

/**
 * Controller for persistent AppSettings, TiDB/MySQL JDBC Diagnostics, Schema Verification, and Admin User Management.
 */
public class SettingsController implements ScreenController {

    private final AppContext context;
    private final SettingsView view;
    private final BiConsumer<Boolean, String> statusCallback;
    private final Runnable onDbStatusChanged;

    public SettingsController(AppContext context, BiConsumer<Boolean, String> statusCallback,
                              Runnable onDbStatusChanged) {
        this.context = context;
        this.view = new SettingsView();
        this.statusCallback = statusCallback;
        this.onDbStatusChanged = onDbStatusChanged;

        bindEvents();
    }

    private void bindEvents() {
        view.getSaveSettingsButton().setOnAction(e -> saveSettings());
        view.getTestConnectionButton().setOnAction(e -> checkDbDiagnostics());
        view.getConfigureDbButton().setOnAction(e -> {
            if (DialogHelper.showDatabaseConfigDialog()) {
                checkDbDiagnostics();
                if (onDbStatusChanged != null) onDbStatusChanged.run();
            }
        });
        view.getInitSchemaButton().setOnAction(e -> verifySchemaAndSeed());
        view.getCreateUserButton().setOnAction(e -> createUser());
    }

    @Override
    public Node getViewNode() {
        return view.getRoot();
    }

    @Override
    public void refresh() {
        boolean isAdmin = context.getAuthService().getCurrentUser() != null
                && context.getAuthService().getCurrentUser().canManageSettings();
        view.getSaveSettingsButton().setDisable(!isAdmin);
        view.getInitSchemaButton().setDisable(!isAdmin);
        view.getUserManagementCard().setVisible(isAdmin);
        view.getUserManagementCard().setManaged(isAdmin);

        loadSettings();
        checkDbDiagnostics();
        if (isAdmin) {
            loadUsers();
        }
    }

    private void loadSettings() {
        statusCallback.accept(true, "Loading persistent application settings...");
        context.getTaskRunner().runAsync(
                () -> context.getSettingsService().getSettings(),
                settings -> {
                    view.getCityNameField().setText(settings.getCityName());
                    view.getAlertThresholdSpinner().getValueFactory().setValue(settings.getAlertAqiThreshold());
                    view.getHotspotThresholdSpinner().getValueFactory().setValue(settings.getHotspotAqiThreshold());
                    view.getSimIntervalSpinner().getValueFactory().setValue(settings.getSimulationIntervalSec());
                    view.getAutoAlertCheckBox().setSelected(settings.isAutoAlertEnabled());
                    statusCallback.accept(false, "Settings synchronized from database.");
                },
                err -> {
                    statusCallback.accept(false, "Could not load settings.");
                    view.getSettingsFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
                    view.getSettingsFeedbackLabel().setText(err.getMessage());
                }
        );
    }

    private void saveSettings() {
        AppSettings updated = new AppSettings(
                view.getCityNameField().getText().trim(),
                view.getAlertThresholdSpinner().getValue(),
                view.getHotspotThresholdSpinner().getValue(),
                view.getSimIntervalSpinner().getValue(),
                view.getAutoAlertCheckBox().isSelected()
        );

        statusCallback.accept(true, "Persisting settings to app_settings...");
        context.getTaskRunner().runAsync(
                () -> context.getSettingsService().updateSettings(updated),
                saved -> {
                    view.getSettingsFeedbackLabel().setStyle("-fx-text-fill: #059669;");
                    view.getSettingsFeedbackLabel().setText("Settings saved to database (Alert Threshold: "
                            + saved.getAlertAqiThreshold() + ", Hotspot Threshold: " + saved.getHotspotAqiThreshold() + ").");
                    statusCallback.accept(false, "Settings saved.");
                },
                err -> {
                    statusCallback.accept(false, "Settings save failed.");
                    view.getSettingsFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
                    view.getSettingsFeedbackLabel().setText(err.getMessage());
                }
        );
    }

    private void checkDbDiagnostics() {
        view.getDbStatusLabel().setText("Testing JDBC connection...");
        context.getTaskRunner().runAsync(
                () -> DatabaseConfig.getInstance().checkConnectionStatus(),
                status -> {
                    view.getDbEndpointLabel().setText("Endpoint: " + status.getEndpoint());
                    if (status.isConnected() && status.isTablesReady()) {
                        view.getDbStatusLabel().setStyle("-fx-text-fill: #059669; -fx-font-weight: 600;");
                        view.getDbStatusLabel().setText("CONNECTED — Server: " + status.getServerVersion()
                                + " | All 8 relational tables verified.");
                    } else if (status.isConnected()) {
                        view.getDbStatusLabel().setStyle("-fx-text-fill: #D97706; -fx-font-weight: 600;");
                        view.getDbStatusLabel().setText("CONNECTED (Schema Incomplete) — " + status.getErrorMessage());
                    } else {
                        view.getDbStatusLabel().setStyle("-fx-text-fill: #DC2626; -fx-font-weight: 600;");
                        view.getDbStatusLabel().setText("DISCONNECTED — " + status.getErrorMessage());
                    }
                    if (onDbStatusChanged != null) onDbStatusChanged.run();
                },
                err -> {
                    view.getDbStatusLabel().setStyle("-fx-text-fill: #DC2626;");
                    view.getDbStatusLabel().setText("Error: " + err.getMessage());
                }
        );
    }

    private void verifySchemaAndSeed() {
        statusCallback.accept(true, "Verifying schema and seeding missing baseline records...");
        context.getTaskRunner().runAsync(
                DatabaseUtil::initializeSchemaAndSeed,
                msg -> {
                    statusCallback.accept(false, msg);
                    DialogHelper.showInfo("Database Schema Verification", msg);
                    checkDbDiagnostics();
                    loadSettings();
                },
                err -> {
                    statusCallback.accept(false, "Schema verification failed.");
                    DialogHelper.showError("Schema Error", err.getMessage());
                }
        );
    }

    private void loadUsers() {
        context.getTaskRunner().runAsync(
                () -> context.getAuthService().listAllUsers(),
                users -> view.getUserTable().setItems(FXCollections.observableArrayList(users)),
                err -> {
                }
        );
    }

    private void createUser() {
        String username = view.getNewUsernameField().getText();
        String fullName = view.getNewFullNameField().getText();
        String email = view.getNewEmailField().getText();
        String password = view.getNewPasswordField().getText();
        UserRole role = view.getNewRoleCombo().getValue();

        statusCallback.accept(true, "Creating user account...");
        context.getTaskRunner().runAsync(
                () -> context.getAuthService().createUserAccount(username, fullName, email, password, role),
                created -> {
                    view.getNewUsernameField().clear();
                    view.getNewFullNameField().clear();
                    view.getNewEmailField().clear();
                    view.getNewPasswordField().clear();
                    view.getUserFeedbackLabel().setStyle("-fx-text-fill: #059669;");
                    view.getUserFeedbackLabel().setText("Created user '" + created.getUsername()
                            + "' with role " + created.getRole().getDisplayName() + ".");
                    statusCallback.accept(false, "User account created.");
                    loadUsers();
                },
                err -> {
                    statusCallback.accept(false, "User creation failed.");
                    view.getUserFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
                    view.getUserFeedbackLabel().setText(err.getMessage());
                }
        );
    }
}
