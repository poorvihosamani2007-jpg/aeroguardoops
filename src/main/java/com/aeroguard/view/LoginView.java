package com.aeroguard.view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Split-screen login & first-run administrator setup view with live TiDB/MySQL connectivity diagnostics.
 */
public class LoginView {

    private final HBox root;
    private final Label dbStatusBadge;
    private final Label dbDetailLabel;
    private final Button retryDbButton;
    private final Button configureDbButton;
    private final Button initSchemaButton;

    // Login Form
    private final VBox loginFormBox;
    private final TextField usernameField;
    private final PasswordField passwordField;
    private final Button loginButton;
    private final Button publicViewerButton;

    // First-Run Admin Registration Form
    private final VBox setupFormBox;
    private final TextField setupUsernameField;
    private final TextField setupFullNameField;
    private final TextField setupEmailField;
    private final PasswordField setupPasswordField;
    private final Button setupAdminButton;

    private final Label feedbackLabel;

    public LoginView() {
        root = new HBox();
        root.getStyleClass().add("login-root");

        // Left Branding Pane
        VBox brandPane = new VBox(16);
        brandPane.getStyleClass().add("login-brand-pane");
        brandPane.setPrefWidth(430);
        brandPane.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("AeroGuard");
        title.getStyleClass().add("login-brand-title");
        Label subtitle = new Label("Air Quality Monitoring, Analytics & Pollution Alert System");
        subtitle.getStyleClass().add("login-brand-subtitle");
        subtitle.setWrapText(true);

        VBox bullets = new VBox(10,
                bullet("• CPCB 6-Pollutant AQI Engine (PM2.5, PM10, NO2, SO2, CO, O3)"),
                bullet("• Persistent TiDB Cloud / MySQL 8.x JDBC Storage"),
                bullet("• Polymorphic Sensor & Alert OOP Architecture"),
                bullet("• Multithreaded Sensor Simulator & PriorityQueue Hotspots"),
                bullet("• Interactive JavaFX Charts & Multi-Dataset CSV Exports"),
                bullet("• UN SDG 3 • SDG 11 • SDG 13 Alignment")
        );
        bullets.setPadding(new Insets(12, 0, 12, 0));

        Label courseNote = new Label("Java 17 + JavaFX Desktop OOP Application (26CS3PCOOP)");
        courseNote.setStyle("-fx-text-fill: #A7F3D0; -fx-font-size: 12px; -fx-font-weight: bold;");

        brandPane.getChildren().addAll(title, subtitle, bullets, courseNote);

        // Right Auth & DB Card
        StackPane rightArea = new StackPane();
        HBox.setHgrow(rightArea, Priority.ALWAYS);
        rightArea.setPadding(new Insets(28));

        VBox card = new VBox(14);
        card.getStyleClass().add("login-card");
        card.setMaxWidth(470);

        // DB Status Section
        HBox dbHeader = new HBox(10);
        dbHeader.setAlignment(Pos.CENTER_LEFT);
        dbStatusBadge = new Label("CHECKING DATABASE...");
        dbStatusBadge.getStyleClass().addAll("badge", "badge-sim-idle");
        retryDbButton = new Button("Retry");
        retryDbButton.getStyleClass().add("btn-secondary");
        configureDbButton = new Button("Configure DB");
        configureDbButton.getStyleClass().add("btn-secondary");
        initSchemaButton = new Button("Initialize Schema");
        initSchemaButton.getStyleClass().add("btn-warning");
        initSchemaButton.setVisible(false);
        initSchemaButton.setManaged(false);
        dbHeader.getChildren().addAll(dbStatusBadge, retryDbButton, configureDbButton, initSchemaButton);

        dbDetailLabel = new Label("Verifying TiDB Cloud / MySQL JDBC connection...");
        dbDetailLabel.getStyleClass().add("muted-label");
        dbDetailLabel.setWrapText(true);

        // Standard Sign-In Form
        loginFormBox = new VBox(10);
        Label loginHeading = new Label("Sign In to AeroGuard");
        loginHeading.getStyleClass().add("login-heading");

        usernameField = new TextField();
        usernameField.setPromptText("Username (e.g., admin)");
        passwordField = new PasswordField();
        passwordField.setPromptText("Password");

        loginButton = new Button("Sign In");
        loginButton.getStyleClass().add("btn-primary");
        loginButton.setMaxWidth(Double.MAX_VALUE);

        publicViewerButton = new Button("Continue as Read-Only Public Viewer");
        publicViewerButton.getStyleClass().add("btn-secondary");
        publicViewerButton.setMaxWidth(Double.MAX_VALUE);

        loginFormBox.getChildren().addAll(
                loginHeading,
                new Label("Username"), usernameField,
                new Label("Password"), passwordField,
                loginButton, publicViewerButton
        );

        // First-Run Admin Setup Form (shown only when `users` table is empty)
        setupFormBox = new VBox(9);
        Label setupHeading = new Label("First-Run Administrator Setup");
        setupHeading.getStyleClass().add("login-heading");
        Label setupDesc = new Label("No user accounts exist yet in your database. Create your Administrator account to unlock full CRUD and settings.");
        setupDesc.getStyleClass().add("muted-label");
        setupDesc.setWrapText(true);

        setupUsernameField = new TextField("admin");
        setupFullNameField = new TextField("AeroGuard Administrator");
        setupEmailField = new TextField();
        setupEmailField.setPromptText("admin@aeroguard.org (optional)");
        setupPasswordField = new PasswordField();
        setupPasswordField.setPromptText("Minimum 8 characters");

        setupAdminButton = new Button("Create Administrator Account & Enter");
        setupAdminButton.getStyleClass().add("btn-primary");
        setupAdminButton.setMaxWidth(Double.MAX_VALUE);

        setupFormBox.getChildren().addAll(
                setupHeading, setupDesc,
                new Label("Admin Username"), setupUsernameField,
                new Label("Full Name"), setupFullNameField,
                new Label("Email (Optional)"), setupEmailField,
                new Label("Password (min 8 chars)"), setupPasswordField,
                setupAdminButton
        );
        setupFormBox.setVisible(false);
        setupFormBox.setManaged(false);

        feedbackLabel = new Label();
        feedbackLabel.setWrapText(true);

        card.getChildren().addAll(dbHeader, dbDetailLabel, new Separator(), loginFormBox, setupFormBox, feedbackLabel);
        rightArea.getChildren().add(card);

        root.getChildren().addAll(brandPane, rightArea);
    }

    private Label bullet(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("login-brand-bullet");
        l.setWrapText(true);
        return l;
    }

    public void showSetupMode(boolean setupMode) {
        setupFormBox.setVisible(setupMode);
        setupFormBox.setManaged(setupMode);
        loginFormBox.setVisible(!setupMode);
        loginFormBox.setManaged(!setupMode);
    }

    public void setDatabaseStatus(boolean connected, boolean tablesReady, String summary) {
        dbStatusBadge.getStyleClass().removeAll("badge-db-ok", "badge-db-err", "badge-sim-idle");
        if (connected && tablesReady) {
            dbStatusBadge.setText("DATABASE CONNECTED");
            dbStatusBadge.getStyleClass().add("badge-db-ok");
            initSchemaButton.setVisible(false);
            initSchemaButton.setManaged(false);
        } else if (connected) {
            dbStatusBadge.setText("SCHEMA NOT INITIALIZED");
            dbStatusBadge.getStyleClass().add("badge-sim-idle");
            initSchemaButton.setVisible(true);
            initSchemaButton.setManaged(true);
        } else {
            dbStatusBadge.setText("DATABASE OFFLINE");
            dbStatusBadge.getStyleClass().add("badge-db-err");
            initSchemaButton.setVisible(false);
            initSchemaButton.setManaged(false);
        }
        dbDetailLabel.setText(summary);
        loginButton.setDisable(!(connected && tablesReady));
        publicViewerButton.setDisable(!(connected && tablesReady));
        setupAdminButton.setDisable(!(connected && tablesReady));
    }

    public HBox getRoot() { return root; }
    public Button getRetryDbButton() { return retryDbButton; }
    public Button getConfigureDbButton() { return configureDbButton; }
    public Button getInitSchemaButton() { return initSchemaButton; }
    public TextField getUsernameField() { return usernameField; }
    public PasswordField getPasswordField() { return passwordField; }
    public Button getLoginButton() { return loginButton; }
    public Button getPublicViewerButton() { return publicViewerButton; }
    public TextField getSetupUsernameField() { return setupUsernameField; }
    public TextField getSetupFullNameField() { return setupFullNameField; }
    public TextField getSetupEmailField() { return setupEmailField; }
    public PasswordField getSetupPasswordField() { return setupPasswordField; }
    public Button getSetupAdminButton() { return setupAdminButton; }
    public Label getFeedbackLabel() { return feedbackLabel; }
}
