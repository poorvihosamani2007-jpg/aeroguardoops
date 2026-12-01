package com.aeroguard.controller;

import com.aeroguard.abstractclasses.BaseAlert;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.AlertStatus;
import com.aeroguard.model.Station;
import com.aeroguard.service.AppContext;
import com.aeroguard.util.DateUtil;
import com.aeroguard.view.AlertView;
import com.aeroguard.view.DialogHelper;
import javafx.collections.FXCollections;
import javafx.scene.Node;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Controller for Alert filtering, polymorphic inspection (AQIAlert vs SensorAlert),
 * Acknowledge workflow, Resolve with notes, and Delete.
 */
public class AlertController implements ScreenController {

    private final AppContext context;
    private final AlertView view;
    private final BiConsumer<Boolean, String> statusCallback;
    private BaseAlert selectedAlert;

    public AlertController(AppContext context, BiConsumer<Boolean, String> statusCallback) {
        this.context = context;
        this.view = new AlertView();
        this.statusCallback = statusCallback;

        bindEvents();
    }

    private void bindEvents() {
        view.getFilterButton().setOnAction(e -> loadAlerts());
        view.getResetFilterButton().setOnAction(e -> {
            view.getStatusFilter().setValue(null);
            view.getSeverityFilter().setValue(null);
            view.getStationFilter().setValue(null);
            loadAlerts();
        });

        view.getAlertTable().getSelectionModel().selectedItemProperty().addListener((obs, oldV, sel) -> {
            selectedAlert = sel;
            displaySelectedAlert(sel);
        });

        view.getAcknowledgeButton().setOnAction(e -> acknowledgeSelected());
        view.getResolveButton().setOnAction(e -> resolveSelected());
        view.getDeleteButton().setOnAction(e -> deleteSelected());
    }

    @Override
    public Node getViewNode() {
        return view.getRoot();
    }

    @Override
    public void refresh() {
        statusCallback.accept(true, "Loading alerts...");
        context.getTaskRunner().runAsync(
                () -> context.getStationService().getAllStations(),
                stations -> {
                    List<Station> items = new ArrayList<>();
                    items.add(null);
                    items.addAll(stations);
                    Station prev = view.getStationFilter().getValue();
                    view.getStationFilter().setItems(FXCollections.observableArrayList(items));
                    if (prev != null) {
                        stations.stream().filter(s -> s.getId() == prev.getId()).findFirst()
                                .ifPresent(s -> view.getStationFilter().setValue(s));
                    }
                    loadAlerts();
                },
                err -> {
                    statusCallback.accept(false, "Failed to load alerts.");
                    DialogHelper.showError("Alerts Error", err.getMessage());
                }
        );
    }

    private void loadAlerts() {
        AlertStatus status = view.getStatusFilter().getValue();
        AlertSeverity severity = view.getSeverityFilter().getValue();
        Station station = view.getStationFilter().getValue();
        Integer stationId = station != null ? station.getId() : null;

        context.getTaskRunner().runAsync(
                () -> context.getAlertService().filterAlerts(status, severity, stationId),
                alerts -> {
                    view.getAlertTable().setItems(FXCollections.observableArrayList(alerts));
                    long open = alerts.stream().filter(a -> a.getStatus() == AlertStatus.OPEN).count();
                    long ack = alerts.stream().filter(a -> a.getStatus() == AlertStatus.ACKNOWLEDGED).count();
                    long res = alerts.stream().filter(a -> a.getStatus() == AlertStatus.RESOLVED).count();
                    view.getOpenCountLabel().setText("Open: " + open);
                    view.getAckCountLabel().setText("Ack: " + ack);
                    view.getResolvedCountLabel().setText("Resolved: " + res);
                    displaySelectedAlert(null);
                    statusCallback.accept(false, "Loaded " + alerts.size() + " alert(s).");
                },
                err -> {
                    statusCallback.accept(false, "Alert query failed.");
                    DialogHelper.showError("Alert Load Error", err.getMessage());
                }
        );
    }

    private void displaySelectedAlert(BaseAlert alert) {
        boolean canWrite = context.getAuthService().getCurrentUser() != null
                && context.getAuthService().getCurrentUser().canWriteData();

        if (alert == null) {
            view.getDetailTitleLabel().setText("Select an alert from the table");
            view.getDetailPolymorphicCategoryLabel().setText("OOP Alert Subtype: —");
            view.getDetailMetaLabel().setText("—");
            view.getDetailDescriptionArea().clear();
            view.getDetailGuidanceArea().clear();
            view.getResolutionNotesArea().clear();
            view.getAcknowledgeButton().setDisable(true);
            view.getResolveButton().setDisable(true);
            view.getDeleteButton().setDisable(true);
            return;
        }

        view.getDetailTitleLabel().setText(alert.getTitle());
        view.getDetailPolymorphicCategoryLabel().setText(
                alert.getClass().getSimpleName() + " — " + alert.getAlertCategory());
        String meta = "Station: " + (alert.getStationName() != null ? alert.getStationName() : ("#" + alert.getStationId()))
                + " | Severity: " + alert.getSeverity().getLabel()
                + " | Status: " + alert.getStatus().getLabel()
                + "\nTriggered: " + DateUtil.formatDateTime(alert.getTriggeredAt());
        if (alert.getAcknowledgedBy() != null) {
            meta += "\nAcknowledged by " + alert.getAcknowledgedBy() + " at " + DateUtil.formatShort(alert.getAcknowledgedAt());
        }
        if (alert.getResolvedBy() != null) {
            meta += "\nResolved by " + alert.getResolvedBy() + " at " + DateUtil.formatShort(alert.getResolvedAt());
        }
        view.getDetailMetaLabel().setText(meta);
        view.getDetailDescriptionArea().setText(alert.getDescription());
        view.getDetailGuidanceArea().setText(alert.getActionableGuidance());
        view.getResolutionNotesArea().setText(alert.getResolutionNotes() != null ? alert.getResolutionNotes() : "");

        view.getAcknowledgeButton().setDisable(!canWrite || alert.getStatus() != AlertStatus.OPEN);
        view.getResolveButton().setDisable(!canWrite || alert.getStatus() == AlertStatus.RESOLVED);
        view.getDeleteButton().setDisable(!canWrite);
        view.getFeedbackLabel().setText("");
    }

    private void acknowledgeSelected() {
        if (selectedAlert == null) return;
        int id = selectedAlert.getId();
        statusCallback.accept(true, "Acknowledging alert #" + id + "...");
        context.getTaskRunner().runAsync(
                () -> {
                    context.getAlertService().acknowledgeAlert(id);
                    return true;
                },
                ok -> {
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #059669;");
                    view.getFeedbackLabel().setText("Alert #" + id + " acknowledged.");
                    loadAlerts();
                },
                err -> {
                    statusCallback.accept(false, "Acknowledge failed.");
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
                    view.getFeedbackLabel().setText(err.getMessage());
                }
        );
    }

    private void resolveSelected() {
        if (selectedAlert == null) return;
        int id = selectedAlert.getId();
        String notes = view.getResolutionNotesArea().getText();
        statusCallback.accept(true, "Resolving alert #" + id + "...");
        context.getTaskRunner().runAsync(
                () -> {
                    context.getAlertService().resolveAlert(id, notes);
                    return true;
                },
                ok -> {
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #059669;");
                    view.getFeedbackLabel().setText("Alert #" + id + " resolved and logged.");
                    loadAlerts();
                },
                err -> {
                    statusCallback.accept(false, "Resolve failed.");
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
                    view.getFeedbackLabel().setText(err.getMessage());
                }
        );
    }

    private void deleteSelected() {
        if (selectedAlert == null) return;
        int id = selectedAlert.getId();
        if (!DialogHelper.showConfirmation("Confirm Delete Alert",
                "Delete Alert #" + id + "?",
                "This permanently deletes the alert record from the database.")) {
            return;
        }
        statusCallback.accept(true, "Deleting alert #" + id + "...");
        context.getTaskRunner().runAsync(
                () -> {
                    context.getAlertService().deleteAlert(id);
                    return true;
                },
                ok -> loadAlerts(),
                err -> {
                    statusCallback.accept(false, "Delete alert failed.");
                    DialogHelper.showError("Delete Alert Error", err.getMessage());
                }
        );
    }
}
