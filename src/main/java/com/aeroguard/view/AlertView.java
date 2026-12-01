package com.aeroguard.view;

import com.aeroguard.abstractclasses.BaseAlert;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.AlertStatus;
import com.aeroguard.model.AQIAlert;
import com.aeroguard.model.SensorAlert;
import com.aeroguard.model.Station;
import com.aeroguard.util.DateUtil;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Alerts & Incident Management screen displaying both polymorphic AQIAlert and SensorAlert records.
 */
public class AlertView {

    private final VBox root;

    private final ComboBox<AlertStatus> statusFilter;
    private final ComboBox<AlertSeverity> severityFilter;
    private final ComboBox<Station> stationFilter;
    private final Button filterButton;
    private final Button resetFilterButton;

    private final Label openCountLabel;
    private final Label ackCountLabel;
    private final Label resolvedCountLabel;

    private final TableView<BaseAlert> alertTable;

    // Detail & Action Pane
    private final Label detailTitleLabel;
    private final Label detailMetaLabel;
    private final Label detailPolymorphicCategoryLabel;
    private final TextArea detailDescriptionArea;
    private final TextArea detailGuidanceArea;
    private final TextArea resolutionNotesArea;

    private final Button acknowledgeButton;
    private final Button resolveButton;
    private final Button deleteButton;
    private final Label feedbackLabel;

    public AlertView() {
        root = new VBox(12);
        root.setFillWidth(true);

        // Top Filter + Counters Bar
        HBox topBar = new HBox(10);
        topBar.getStyleClass().add("card");
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(10, 14, 10, 14));

        statusFilter = new ComboBox<>();
        statusFilter.setPromptText("All Statuses");
        statusFilter.getItems().add(null);
        statusFilter.getItems().addAll(AlertStatus.values());
        statusFilter.setPrefWidth(140);

        severityFilter = new ComboBox<>();
        severityFilter.setPromptText("All Severities");
        severityFilter.getItems().add(null);
        severityFilter.getItems().addAll(AlertSeverity.values());
        severityFilter.setPrefWidth(145);

        stationFilter = new ComboBox<>();
        stationFilter.setPromptText("All Stations");
        stationFilter.setPrefWidth(190);

        filterButton = new Button("Apply Filter");
        filterButton.getStyleClass().add("btn-primary");
        resetFilterButton = new Button("Reset");
        resetFilterButton.getStyleClass().add("btn-secondary");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        openCountLabel = new Label("Open: 0");
        openCountLabel.getStyleClass().addAll("badge", "badge-db-err");
        ackCountLabel = new Label("Ack: 0");
        ackCountLabel.getStyleClass().addAll("badge", "badge-role");
        resolvedCountLabel = new Label("Resolved: 0");
        resolvedCountLabel.getStyleClass().addAll("badge", "badge-db-ok");

        topBar.getChildren().addAll(
                statusFilter, severityFilter, stationFilter,
                filterButton, resetFilterButton, spacer,
                openCountLabel, ackCountLabel, resolvedCountLabel);

        // Split Pane
        SplitPane split = new SplitPane();
        split.setDividerPositions(0.64);
        VBox.setVgrow(split, Priority.ALWAYS);

        VBox tableCard = new VBox(8);
        tableCard.getStyleClass().add("card");
        Label tTitle = new Label("Active & Historical Pollution / Sensor Alerts");
        tTitle.getStyleClass().add("section-title");
        alertTable = buildTable();
        VBox.setVgrow(alertTable, Priority.ALWAYS);
        tableCard.getChildren().addAll(tTitle, alertTable);

        VBox detailCard = new VBox(10);
        detailCard.getStyleClass().add("card");
        detailCard.setMinWidth(340);

        Label dHeading = new Label("Selected Alert Inspection & Workflow");
        dHeading.getStyleClass().add("section-title");

        detailTitleLabel = new Label("Select an alert from the table");
        detailTitleLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #0F172A;");
        detailTitleLabel.setWrapText(true);

        detailPolymorphicCategoryLabel = new Label("OOP Alert Subtype: —");
        detailPolymorphicCategoryLabel.getStyleClass().addAll("badge", "badge-role");

        detailMetaLabel = new Label("—");
        detailMetaLabel.getStyleClass().add("muted-label");
        detailMetaLabel.setWrapText(true);

        detailDescriptionArea = new TextArea();
        detailDescriptionArea.setEditable(false);
        detailDescriptionArea.setWrapText(true);
        detailDescriptionArea.setPrefRowCount(3);

        detailGuidanceArea = new TextArea();
        detailGuidanceArea.setEditable(false);
        detailGuidanceArea.setWrapText(true);
        detailGuidanceArea.setPrefRowCount(3);

        resolutionNotesArea = new TextArea();
        resolutionNotesArea.setPromptText("Enter mitigation / verification notes before resolving...");
        resolutionNotesArea.setWrapText(true);
        resolutionNotesArea.setPrefRowCount(3);

        acknowledgeButton = new Button("Acknowledge");
        acknowledgeButton.getStyleClass().add("btn-warning");
        acknowledgeButton.setDisable(true);

        resolveButton = new Button("Mark Resolved");
        resolveButton.getStyleClass().add("btn-primary");
        resolveButton.setDisable(true);

        deleteButton = new Button("Delete");
        deleteButton.getStyleClass().add("btn-danger");
        deleteButton.setDisable(true);

        HBox actionRow = new HBox(8, acknowledgeButton, resolveButton, new Region(), deleteButton);
        HBox.setHgrow(actionRow.getChildren().get(2), Priority.ALWAYS);

        feedbackLabel = new Label();
        feedbackLabel.setWrapText(true);

        detailCard.getChildren().addAll(
                dHeading, detailTitleLabel, detailPolymorphicCategoryLabel, detailMetaLabel,
                new Label("Incident Details"), detailDescriptionArea,
                new Label("Polymorphic Actionable Guidance (BaseAlert.getActionableGuidance)"), detailGuidanceArea,
                new Separator(),
                new Label("Resolution Notes (Required to Resolve)"), resolutionNotesArea,
                actionRow, feedbackLabel);

        split.getItems().addAll(tableCard, detailCard);
        root.getChildren().addAll(topBar, split);
    }

    @SuppressWarnings("unchecked")
    private TableView<BaseAlert> buildTable() {
        TableView<BaseAlert> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<BaseAlert, String> timeCol = new TableColumn<>("Triggered");
        timeCol.setCellValueFactory(c -> new SimpleStringProperty(DateUtil.formatShort(c.getValue().getTriggeredAt())));

        TableColumn<BaseAlert, String> typeCol = new TableColumn<>("Category");
        typeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAlertCategory()));

        TableColumn<BaseAlert, String> stCol = new TableColumn<>("Station");
        stCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getStationName() != null ? c.getValue().getStationName() : ("#" + c.getValue().getStationId())));

        TableColumn<BaseAlert, String> sevCol = new TableColumn<>("Severity");
        sevCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSeverity().getLabel()));

        TableColumn<BaseAlert, String> metricCol = new TableColumn<>("Metric");
        metricCol.setCellValueFactory(c -> {
            BaseAlert a = c.getValue();
            if (a instanceof AQIAlert aq) {
                return new SimpleStringProperty("AQI " + aq.getAqiValue()
                        + (aq.getPollutant() != null ? " (" + aq.getPollutant().getDisplayName() + ")" : ""));
            } else if (a instanceof SensorAlert sa) {
                String label = (sa.getSensorCode() != null && !sa.getSensorCode().isBlank())
                        ? sa.getSensorCode()
                        : (sa.getSensorId() != null ? "Sensor #" + sa.getSensorId() : "Sensor");
                return new SimpleStringProperty(label + " (" + sa.getBatteryLevel() + "%)");
            }
            return new SimpleStringProperty("—");
        });

        TableColumn<BaseAlert, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().getLabel()));

        TableColumn<BaseAlert, String> titleCol = new TableColumn<>("Title");
        titleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTitle()));

        table.getColumns().addAll(timeCol, typeCol, stCol, sevCol, metricCol, statusCol, titleCol);
        return table;
    }

    public VBox getRoot() { return root; }
    public ComboBox<AlertStatus> getStatusFilter() { return statusFilter; }
    public ComboBox<AlertSeverity> getSeverityFilter() { return severityFilter; }
    public ComboBox<Station> getStationFilter() { return stationFilter; }
    public Button getFilterButton() { return filterButton; }
    public Button getResetFilterButton() { return resetFilterButton; }
    public Label getOpenCountLabel() { return openCountLabel; }
    public Label getAckCountLabel() { return ackCountLabel; }
    public Label getResolvedCountLabel() { return resolvedCountLabel; }
    public TableView<BaseAlert> getAlertTable() { return alertTable; }
    public Label getDetailTitleLabel() { return detailTitleLabel; }
    public Label getDetailMetaLabel() { return detailMetaLabel; }
    public Label getDetailPolymorphicCategoryLabel() { return detailPolymorphicCategoryLabel; }
    public TextArea getDetailDescriptionArea() { return detailDescriptionArea; }
    public TextArea getDetailGuidanceArea() { return detailGuidanceArea; }
    public TextArea getResolutionNotesArea() { return resolutionNotesArea; }
    public Button getAcknowledgeButton() { return acknowledgeButton; }
    public Button getResolveButton() { return resolveButton; }
    public Button getDeleteButton() { return deleteButton; }
    public Label getFeedbackLabel() { return feedbackLabel; }
}
