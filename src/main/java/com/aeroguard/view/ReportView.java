package com.aeroguard.view;

import com.aeroguard.interfaces.ReportExportable;
import com.aeroguard.model.AuditLog;
import com.aeroguard.model.Station;
import com.aeroguard.util.DateUtil;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Reports, CSV File Exports (ReportExportable), Executive Summary Text Export, and Audit Log screen.
 */
public class ReportView {

    private final VBox root;

    private final ComboBox<ReportExportable.ReportType> reportTypeCombo;
    private final ComboBox<Station> stationCombo;
    private final DatePicker fromDatePicker;
    private final DatePicker toDatePicker;
    private final Button previewButton;
    private final Button exportCsvButton;
    private final Button exportTextButton;
    private final Label statusLabel;

    private final TextArea previewArea;
    private final TableView<AuditLog> auditLogTable;

    public ReportView() {
        root = new VBox(12);
        root.setFillWidth(true);

        // Controls Bar
        VBox controlCard = new VBox(10);
        controlCard.getStyleClass().add("card");

        Label title = new Label("Reports & File Handling Exports (CSV & Executive Text Summary)");
        title.getStyleClass().add("section-title");

        HBox row1 = new HBox(10);
        row1.setAlignment(Pos.CENTER_LEFT);

        reportTypeCombo = new ComboBox<>();
        reportTypeCombo.getItems().addAll(ReportExportable.ReportType.values());
        reportTypeCombo.setValue(ReportExportable.ReportType.READINGS);
        reportTypeCombo.setPrefWidth(220);

        stationCombo = new ComboBox<>();
        stationCombo.setPromptText("All Stations");
        stationCombo.setPrefWidth(210);

        fromDatePicker = new DatePicker();
        fromDatePicker.setPromptText("From date");
        fromDatePicker.setPrefWidth(130);

        toDatePicker = new DatePicker();
        toDatePicker.setPromptText("To date");
        toDatePicker.setPrefWidth(130);

        previewButton = new Button("Generate Preview");
        previewButton.getStyleClass().add("btn-secondary");

        exportCsvButton = new Button("Export CSV...");
        exportCsvButton.getStyleClass().add("btn-primary");

        exportTextButton = new Button("Export Executive Summary (.txt)...");
        exportTextButton.getStyleClass().add("btn-secondary");

        row1.getChildren().addAll(
                new Label("Dataset:"), reportTypeCombo,
                stationCombo, fromDatePicker, toDatePicker,
                previewButton, exportCsvButton, exportTextButton);

        statusLabel = new Label("Select a report dataset and click Generate Preview or Export CSV.");
        statusLabel.getStyleClass().add("muted-label");

        controlCard.getChildren().addAll(title, row1, statusLabel);

        // Split: Preview Area + Audit Log Table
        SplitPane split = new SplitPane();
        split.setDividerPositions(0.62);
        VBox.setVgrow(split, Priority.ALWAYS);

        VBox previewCard = new VBox(8);
        previewCard.getStyleClass().add("card");
        Label pTitle = new Label("Report Data Preview");
        pTitle.getStyleClass().add("section-title");
        previewArea = new TextArea();
        previewArea.setEditable(false);
        previewArea.setStyle("-fx-font-family: 'Monospaced'; -fx-font-size: 12px;");
        VBox.setVgrow(previewArea, Priority.ALWAYS);
        previewCard.getChildren().addAll(pTitle, previewArea);

        VBox auditCard = new VBox(8);
        auditCard.getStyleClass().add("card");
        Label aTitle = new Label("Recent System Audit Logs (`audit_logs`)");
        aTitle.getStyleClass().add("section-title");
        auditLogTable = buildAuditTable();
        VBox.setVgrow(auditLogTable, Priority.ALWAYS);
        auditCard.getChildren().addAll(aTitle, auditLogTable);

        split.getItems().addAll(previewCard, auditCard);
        root.getChildren().addAll(controlCard, split);
    }

    @SuppressWarnings("unchecked")
    private TableView<AuditLog> buildAuditTable() {
        TableView<AuditLog> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<AuditLog, String> timeCol = new TableColumn<>("Time");
        timeCol.setCellValueFactory(c -> new SimpleStringProperty(DateUtil.formatShort(c.getValue().getCreatedAt())));

        TableColumn<AuditLog, String> actorCol = new TableColumn<>("Actor");
        actorCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getActorUsername()));

        TableColumn<AuditLog, String> actionCol = new TableColumn<>("Action");
        actionCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAction()));

        TableColumn<AuditLog, String> detailsCol = new TableColumn<>("Details");
        detailsCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDetails()));

        table.getColumns().addAll(timeCol, actorCol, actionCol, detailsCol);
        return table;
    }

    public VBox getRoot() { return root; }
    public ComboBox<ReportExportable.ReportType> getReportTypeCombo() { return reportTypeCombo; }
    public ComboBox<Station> getStationCombo() { return stationCombo; }
    public DatePicker getFromDatePicker() { return fromDatePicker; }
    public DatePicker getToDatePicker() { return toDatePicker; }
    public Button getPreviewButton() { return previewButton; }
    public Button getExportCsvButton() { return exportCsvButton; }
    public Button getExportTextButton() { return exportTextButton; }
    public Label getStatusLabel() { return statusLabel; }
    public TextArea getPreviewArea() { return previewArea; }
    public TableView<AuditLog> getAuditLogTable() { return auditLogTable; }
}
