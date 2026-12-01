package com.aeroguard.view;

import com.aeroguard.config.AppConfig;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.GridPane;

import java.io.IOException;
import java.util.Optional;

/**
 * Reusable JavaFX dialogs for confirmations, errors, info notices, and live DB connection settings.
 */
public final class DialogHelper {

    private DialogHelper() {
    }

    public static void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message != null ? message : "An unexpected error occurred.");
        alert.showAndWait();
    }

    public static void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static boolean showConfirmation(String title, String header, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(message);
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    public static Optional<String> showTextPrompt(String title, String header, String label, String initialValue) {
        TextInputDialog dialog = new TextInputDialog(initialValue == null ? "" : initialValue);
        dialog.setTitle(title);
        dialog.setHeaderText(header);
        dialog.setContentText(label);
        return dialog.showAndWait().map(String::trim).filter(s -> !s.isBlank());
    }

    public static boolean showDatabaseConfigDialog() {
        return showDatabaseConfigDialog(null);
    }

    /**
     * Opens a Database Configuration dialog so users can connect to TiDB Cloud or local MySQL
     * and persist credentials to the local `.env` file (excluded from Git via `.gitignore`).
     */
    public static boolean showDatabaseConfigDialog(String diagnosticHeader) {
        AppConfig cfg = AppConfig.getInstance();
        Dialog<Boolean> dialog = new Dialog<>();
        dialog.setTitle("Configure TiDB Cloud / MySQL Connection");
        String defaultHeader = "Enter your TiDB Cloud Serverless or local MySQL 8.x JDBC connection details.\n"
                + "Saved credentials are written to your local `.env` file so they persist across restarts.";
        dialog.setHeaderText((diagnosticHeader != null && !diagnosticHeader.isBlank())
                ? diagnosticHeader
                : defaultHeader);

        ButtonType applyBtn = new ButtonType("Save & Connect", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(applyBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField hostField = new TextField(cfg.getDbHost());
        hostField.setPrefWidth(340);
        TextField portField = new TextField(String.valueOf(cfg.getDbPort()));
        TextField dbField = new TextField(cfg.getDbName());
        TextField userField = new TextField(cfg.getDbUser());
        PasswordField passField = new PasswordField();
        passField.setText(cfg.getDbPassword());
        CheckBox sslCheck = new CheckBox("Enable TLS/SSL (Required for TiDB Cloud)");
        sslCheck.setSelected(cfg.isDbSslEnabled());

        hostField.textProperty().addListener((obs, oldV, newV) -> {
            if (newV != null && newV.toLowerCase().contains("tidbcloud.com")) {
                sslCheck.setSelected(true);
            }
        });

        CheckBox persistEnvCheck = new CheckBox("Save credentials to local `.env` (persist across restarts)");
        persistEnvCheck.setSelected(true);

        Label envPathLabel = new Label("Target file: " + cfg.getTargetDotEnvSavePath().toAbsolutePath());
        envPathLabel.setStyle("-fx-text-fill: #64748B; -fx-font-size: 11px;");
        envPathLabel.setWrapText(true);
        envPathLabel.setMaxWidth(340);

        Label validationLabel = new Label();
        validationLabel.setStyle("-fx-text-fill: #DC2626; -fx-font-size: 12px;");
        validationLabel.setWrapText(true);
        validationLabel.setMaxWidth(340);

        grid.add(new Label("Host:"), 0, 0);
        grid.add(hostField, 1, 0);
        grid.add(new Label("Port (4000 TiDB / 3306 MySQL):"), 0, 1);
        grid.add(portField, 1, 1);
        grid.add(new Label("Database Name:"), 0, 2);
        grid.add(dbField, 1, 2);
        grid.add(new Label("Username:"), 0, 3);
        grid.add(userField, 1, 3);
        grid.add(new Label("Password:"), 0, 4);
        grid.add(passField, 1, 4);
        grid.add(sslCheck, 1, 5);
        grid.add(persistEnvCheck, 1, 6);
        grid.add(envPathLabel, 1, 7);
        grid.add(validationLabel, 1, 8);

        dialog.getDialogPane().setContent(grid);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(applyBtn);
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            String host = hostField.getText() == null ? "" : hostField.getText().trim();
            String dbName = dbField.getText() == null ? "" : dbField.getText().trim();
            String user = userField.getText() == null ? "" : userField.getText().trim();
            String password = passField.getText() == null ? "" : passField.getText();
            int port;
            try {
                port = Integer.parseInt(portField.getText().trim());
                if (port <= 0 || port > 65535) {
                    throw new NumberFormatException("Port out of range");
                }
            } catch (Exception ex) {
                validationLabel.setText("Port must be a valid number between 1 and 65535.");
                event.consume();
                return;
            }

            if (host.isBlank() || dbName.isBlank() || user.isBlank()) {
                validationLabel.setText("Host, Database Name, and Username are required.");
                event.consume();
                return;
            }

            boolean ssl = sslCheck.isSelected() || host.toLowerCase().contains("tidbcloud.com");
            if (persistEnvCheck.isSelected()) {
                try {
                    cfg.saveDbConfigToDotEnv(host, port, dbName, user, password, ssl);
                } catch (IOException ioEx) {
                    validationLabel.setText("Could not write `.env`: " + ioEx.getMessage());
                    event.consume();
                }
            } else {
                cfg.setRuntimeDbOverrides(host, port, dbName, user, password, ssl);
            }
        });

        dialog.setResultConverter(btn -> btn == applyBtn);

        return dialog.showAndWait().orElse(false);
    }
}
