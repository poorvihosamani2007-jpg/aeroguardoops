package com.aeroguard.view;

import com.aeroguard.enums.UserRole;
import com.aeroguard.model.User;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Settings, Threshold Configuration, TiDB/MySQL Diagnostics, and Admin User Management screen.
 */
public class SettingsView {

    private final ScrollPane scrollRoot;

    // App Settings Form
    private final TextField cityNameField;
    private final Spinner<Integer> alertThresholdSpinner;
    private final Spinner<Integer> hotspotThresholdSpinner;
    private final Spinner<Integer> simIntervalSpinner;
    private final CheckBox autoAlertCheckBox;
    private final Button saveSettingsButton;
    private final Label settingsFeedbackLabel;

    // Database Diagnostics Card
    private final Label dbEndpointLabel;
    private final Label dbStatusLabel;
    private final Button testConnectionButton;
    private final Button configureDbButton;
    private final Button initSchemaButton;

    // Admin User Management Card
    private final VBox userManagementCard;
    private final TextField newUsernameField;
    private final TextField newFullNameField;
    private final TextField newEmailField;
    private final PasswordField newPasswordField;
    private final ComboBox<UserRole> newRoleCombo;
    private final Button createUserButton;
    private final Label userFeedbackLabel;
    private final TableView<User> userTable;

    public SettingsView() {
        VBox content = new VBox(14);
        content.setPadding(new Insets(2, 4, 14, 2));

        // Top Row: Settings + Database Diagnostics side by side
        HBox topRow = new HBox(14);

        // 1. Monitoring Threshold & App Settings Card
        VBox settingsCard = new VBox(10);
        settingsCard.getStyleClass().add("card");
        HBox.setHgrow(settingsCard, Priority.ALWAYS);

        Label sTitle = new Label("Monitoring Thresholds & Network Settings (`app_settings`)");
        sTitle.getStyleClass().add("section-title");

        GridPane sGrid = new GridPane();
        sGrid.setHgap(10);
        sGrid.setVgap(10);

        cityNameField = new TextField();
        cityNameField.setPrefWidth(260);
        alertThresholdSpinner = new Spinner<>(50, 500, 150, 10);
        alertThresholdSpinner.setEditable(true);
        hotspotThresholdSpinner = new Spinner<>(50, 500, 180, 10);
        hotspotThresholdSpinner.setEditable(true);
        simIntervalSpinner = new Spinner<>(2, 60, 6, 1);
        simIntervalSpinner.setEditable(true);
        autoAlertCheckBox = new CheckBox("Automatically generate database alerts when AQI >= alert threshold");
        autoAlertCheckBox.setSelected(true);

        sGrid.add(new Label("City / Network Name:"), 0, 0);
        sGrid.add(cityNameField, 1, 0);
        sGrid.add(new Label("Alert AQI Threshold:"), 0, 1);
        sGrid.add(alertThresholdSpinner, 1, 1);
        sGrid.add(new Label("Hotspot AQI Threshold:"), 0, 2);
        sGrid.add(hotspotThresholdSpinner, 1, 2);
        sGrid.add(new Label("Default Simulator Interval (s):"), 0, 3);
        sGrid.add(simIntervalSpinner, 1, 3);
        sGrid.add(autoAlertCheckBox, 0, 4, 2, 1);

        saveSettingsButton = new Button("Save Settings to Database");
        saveSettingsButton.getStyleClass().add("btn-primary");
        settingsFeedbackLabel = new Label();
        settingsFeedbackLabel.setWrapText(true);

        settingsCard.getChildren().addAll(sTitle, sGrid, new Separator(), saveSettingsButton, settingsFeedbackLabel);

        // 2. Database Diagnostics Card
        VBox dbCard = new VBox(10);
        dbCard.getStyleClass().add("card");
        dbCard.setPrefWidth(430);

        Label dbTitle = new Label("TiDB Cloud / MySQL JDBC Diagnostics");
        dbTitle.getStyleClass().add("section-title");

        dbEndpointLabel = new Label("Endpoint: checking...");
        dbEndpointLabel.setWrapText(true);
        dbEndpointLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #0F172A;");

        dbStatusLabel = new Label("Status: checking...");
        dbStatusLabel.setWrapText(true);

        testConnectionButton = new Button("Test Live Connection");
        testConnectionButton.getStyleClass().add("btn-primary");

        configureDbButton = new Button("Configure DB Connection...");
        configureDbButton.getStyleClass().add("btn-secondary");

        initSchemaButton = new Button("Verify Schema & Seed Baseline Data");
        initSchemaButton.getStyleClass().add("btn-warning");

        Label envTip = new Label("Tip: Store permanent TiDB Cloud credentials in `.env` (see `.env.example`). Passwords are never hardcoded in source files.");
        envTip.getStyleClass().add("muted-label");
        envTip.setWrapText(true);

        dbCard.getChildren().addAll(
                dbTitle, dbEndpointLabel, dbStatusLabel, new Separator(),
                new HBox(8, testConnectionButton, configureDbButton),
                initSchemaButton, envTip);

        topRow.getChildren().addAll(settingsCard, dbCard);

        // 3. Admin User Management Card
        userManagementCard = new VBox(10);
        userManagementCard.getStyleClass().add("card");

        Label uTitle = new Label("User Account Management (Administrator Only)");
        uTitle.getStyleClass().add("section-title");

        HBox userSplit = new HBox(14);
        userTable = buildUserTable();
        userTable.setPrefHeight(220);
        HBox.setHgrow(userTable, Priority.ALWAYS);

        VBox addUserBox = new VBox(8);
        addUserBox.setPrefWidth(340);
        GridPane uGrid = new GridPane();
        uGrid.setHgap(8);
        uGrid.setVgap(8);

        newUsernameField = new TextField();
        newUsernameField.setPromptText("e.g. operator1");
        newFullNameField = new TextField();
        newFullNameField.setPromptText("Full name");
        newEmailField = new TextField();
        newEmailField.setPromptText("optional email");
        newPasswordField = new PasswordField();
        newPasswordField.setPromptText("Min 8 characters");
        newRoleCombo = new ComboBox<>();
        newRoleCombo.getItems().addAll(UserRole.values());
        newRoleCombo.setValue(UserRole.OPERATOR);
        newRoleCombo.setMaxWidth(Double.MAX_VALUE);

        uGrid.add(new Label("Username *"), 0, 0);
        uGrid.add(newUsernameField, 1, 0);
        uGrid.add(new Label("Full Name *"), 0, 1);
        uGrid.add(newFullNameField, 1, 1);
        uGrid.add(new Label("Email"), 0, 2);
        uGrid.add(newEmailField, 1, 2);
        uGrid.add(new Label("Password *"), 0, 3);
        uGrid.add(newPasswordField, 1, 3);
        uGrid.add(new Label("Role *"), 0, 4);
        uGrid.add(newRoleCombo, 1, 4);

        createUserButton = new Button("Create User Account");
        createUserButton.getStyleClass().add("btn-primary");
        userFeedbackLabel = new Label();
        userFeedbackLabel.setWrapText(true);

        addUserBox.getChildren().addAll(uGrid, createUserButton, userFeedbackLabel);
        userSplit.getChildren().addAll(userTable, addUserBox);
        userManagementCard.getChildren().addAll(uTitle, userSplit);

        content.getChildren().addAll(topRow, userManagementCard);

        scrollRoot = new ScrollPane(content);
        scrollRoot.setFitToWidth(true);
        scrollRoot.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
    }

    @SuppressWarnings("unchecked")
    private TableView<User> buildUserTable() {
        TableView<User> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<User, String> userCol = new TableColumn<>("Username");
        userCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getUsername()));

        TableColumn<User, String> nameCol = new TableColumn<>("Full Name");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFullName()));

        TableColumn<User, String> roleCol = new TableColumn<>("Role");
        roleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRole().getDisplayName()));

        TableColumn<User, String> activeCol = new TableColumn<>("Active");
        activeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().isActive() ? "Active" : "Disabled"));

        table.getColumns().addAll(userCol, nameCol, roleCol, activeCol);
        return table;
    }

    public ScrollPane getRoot() { return scrollRoot; }
    public TextField getCityNameField() { return cityNameField; }
    public Spinner<Integer> getAlertThresholdSpinner() { return alertThresholdSpinner; }
    public Spinner<Integer> getHotspotThresholdSpinner() { return hotspotThresholdSpinner; }
    public Spinner<Integer> getSimIntervalSpinner() { return simIntervalSpinner; }
    public CheckBox getAutoAlertCheckBox() { return autoAlertCheckBox; }
    public Button getSaveSettingsButton() { return saveSettingsButton; }
    public Label getSettingsFeedbackLabel() { return settingsFeedbackLabel; }
    public Label getDbEndpointLabel() { return dbEndpointLabel; }
    public Label getDbStatusLabel() { return dbStatusLabel; }
    public Button getTestConnectionButton() { return testConnectionButton; }
    public Button getConfigureDbButton() { return configureDbButton; }
    public Button getInitSchemaButton() { return initSchemaButton; }
    public VBox getUserManagementCard() { return userManagementCard; }
    public TextField getNewUsernameField() { return newUsernameField; }
    public TextField getNewFullNameField() { return newFullNameField; }
    public TextField getNewEmailField() { return newEmailField; }
    public PasswordField getNewPasswordField() { return newPasswordField; }
    public ComboBox<UserRole> getNewRoleCombo() { return newRoleCombo; }
    public Button getCreateUserButton() { return createUserButton; }
    public Label getUserFeedbackLabel() { return userFeedbackLabel; }
    public TableView<User> getUserTable() { return userTable; }
}
