package com.aeroguard.view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Separator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persistent AeroGuard desktop shell with left navigation sidebar, top status bar
 * (database connectivity badge, simulator status, active user & role, logout),
 * loading indicator, and dynamic module content viewport.
 */
public class MainLayoutView {

    private final BorderPane root;
    private final VBox navContainer;
    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private final Label pageTitleLabel;
    private final Label dbStatusBadge;
    private final Button retryDbButton;
    private final Label simulatorBadge;
    private final Label userInfoLabel;
    private final Label roleBadge;
    private final Button logoutButton;
    private final ProgressIndicator loadingIndicator;
    private final Label statusFooterLabel;
    private final StackPane contentPane;

    public MainLayoutView() {
        root = new BorderPane();

        // Sidebar
        VBox sidebar = new VBox(6);
        sidebar.getStyleClass().add("sidebar");

        Label logo = new Label("AeroGuard");
        logo.getStyleClass().add("sidebar-logo");
        Label logoSub = new Label("Air Quality Intelligence");
        logoSub.getStyleClass().add("sidebar-sub");
        VBox brandBox = new VBox(2, logo, logoSub);
        brandBox.setPadding(new Insets(4, 8, 10, 8));

        navContainer = new VBox(4);
        VBox.setVgrow(navContainer, Priority.ALWAYS);

        registerNav("DASHBOARD", "Dashboard");
        registerNav("STATIONS", "Monitoring Stations");
        registerNav("SENSORS", "Sensors");
        registerNav("READINGS", "Pollution Readings");
        registerNav("ALERTS", "Alerts");
        registerNav("ANALYTICS", "Analytics");
        registerNav("HOTSPOTS", "Hotspot Analysis");
        registerNav("RECOMMENDATIONS", "Recommendations");
        registerNav("SIMULATION", "Sensor Simulation");
        registerNav("REPORTS", "Reports & Exports");
        registerNav("SETTINGS", "Settings & Database");

        Label sdgFooter = new Label("UN SDG 3 • SDG 11 • SDG 13\nJavaFX + JDBC (TiDB / MySQL)");
        sdgFooter.getStyleClass().add("muted-label");
        sdgFooter.setPadding(new Insets(10, 8, 4, 8));

        sidebar.getChildren().addAll(brandBox, new Separator(), navContainer, new Separator(), sdgFooter);
        root.setLeft(sidebar);

        // Right Workspace
        BorderPane rightPane = new BorderPane();

        HBox topHeader = new HBox(10);
        topHeader.getStyleClass().add("top-header");
        topHeader.setAlignment(Pos.CENTER_LEFT);

        pageTitleLabel = new Label("Dashboard");
        pageTitleLabel.getStyleClass().add("page-title");

        loadingIndicator = new ProgressIndicator();
        loadingIndicator.setPrefSize(18, 18);
        loadingIndicator.setVisible(false);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        dbStatusBadge = new Label("DB: CHECKING");
        dbStatusBadge.getStyleClass().addAll("badge", "badge-sim-idle");

        retryDbButton = new Button("Retry DB");
        retryDbButton.getStyleClass().add("btn-secondary");
        retryDbButton.setVisible(false);
        retryDbButton.setManaged(false);

        simulatorBadge = new Label("Simulator: Idle");
        simulatorBadge.getStyleClass().addAll("badge", "badge-sim-idle");

        userInfoLabel = new Label();
        userInfoLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #0F172A;");

        roleBadge = new Label();
        roleBadge.getStyleClass().addAll("badge", "badge-role");

        logoutButton = new Button("Logout");
        logoutButton.getStyleClass().add("btn-secondary");

        topHeader.getChildren().addAll(
                pageTitleLabel, loadingIndicator, spacer,
                dbStatusBadge, retryDbButton, simulatorBadge,
                userInfoLabel, roleBadge, logoutButton
        );

        contentPane = new StackPane();
        contentPane.setPadding(new Insets(16, 20, 14, 20));

        statusFooterLabel = new Label("Ready");
        statusFooterLabel.getStyleClass().add("muted-label");
        HBox footerBar = new HBox(statusFooterLabel);
        footerBar.setPadding(new Insets(6, 20, 8, 20));
        footerBar.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #E2E8F0 transparent transparent transparent;");

        rightPane.setTop(topHeader);
        rightPane.setCenter(contentPane);
        rightPane.setBottom(footerBar);
        root.setCenter(rightPane);
    }

    private void registerNav(String key, String label) {
        Button btn = new Button(label);
        btn.getStyleClass().add("nav-button");
        navButtons.put(key, btn);
        navContainer.getChildren().add(btn);
    }

    public void setActiveNav(String key, String title) {
        pageTitleLabel.setText(title);
        for (Map.Entry<String, Button> e : navButtons.entrySet()) {
            e.getValue().getStyleClass().remove("nav-button-active");
            if (e.getKey().equals(key)) {
                e.getValue().getStyleClass().add("nav-button-active");
            }
        }
    }

    public void setContent(Node node) {
        contentPane.getChildren().setAll(node);
    }

    public void setLoading(boolean loading, String statusText) {
        loadingIndicator.setVisible(loading);
        if (statusText != null) {
            statusFooterLabel.setText(statusText);
        }
    }

    public void setUserHeader(String fullName, String roleLabel) {
        userInfoLabel.setText(fullName);
        roleBadge.setText(roleLabel);
    }

    public void setDatabaseBadge(boolean connected, String endpoint) {
        dbStatusBadge.getStyleClass().removeAll("badge-db-ok", "badge-db-err", "badge-sim-idle");
        if (connected) {
            dbStatusBadge.setText("DB Connected: " + endpoint);
            dbStatusBadge.getStyleClass().add("badge-db-ok");
            retryDbButton.setVisible(false);
            retryDbButton.setManaged(false);
        } else {
            dbStatusBadge.setText("DB Disconnected");
            dbStatusBadge.getStyleClass().add("badge-db-err");
            retryDbButton.setVisible(true);
            retryDbButton.setManaged(true);
        }
    }

    public void setSimulatorBadge(boolean running, String scenarioName) {
        simulatorBadge.getStyleClass().removeAll("badge-sim-running", "badge-sim-idle");
        if (running) {
            simulatorBadge.setText("Simulator: LIVE (" + scenarioName + ")");
            simulatorBadge.getStyleClass().add("badge-sim-running");
        } else {
            simulatorBadge.setText("Simulator: Idle");
            simulatorBadge.getStyleClass().add("badge-sim-idle");
        }
    }

    public BorderPane getRoot() { return root; }
    public Map<String, Button> getNavButtons() { return navButtons; }
    public Button getRetryDbButton() { return retryDbButton; }
    public Button getLogoutButton() { return logoutButton; }
}
