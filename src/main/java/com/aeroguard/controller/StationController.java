package com.aeroguard.controller;

import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.enums.StationStatus;
import com.aeroguard.model.Reading;
import com.aeroguard.model.Station;
import com.aeroguard.service.AppContext;
import com.aeroguard.util.DateUtil;
import com.aeroguard.view.DialogHelper;
import com.aeroguard.view.StationView;
import javafx.collections.FXCollections;
import javafx.scene.Node;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * Controller for Monitoring Stations CRUD, search/status filtering, and station details inspection.
 */
public class StationController implements ScreenController {

    private final AppContext context;
    private final StationView view;
    private final BiConsumer<Boolean, String> statusCallback;
    private Station editingStation;

    public StationController(AppContext context, BiConsumer<Boolean, String> statusCallback) {
        this.context = context;
        this.view = new StationView();
        this.statusCallback = statusCallback;

        applyRolePermissions();
        bindEvents();
    }

    private void applyRolePermissions() {
        boolean canWrite = context.getAuthService().getCurrentUser() != null
                && context.getAuthService().getCurrentUser().canWriteData();
        view.getSaveButton().setDisable(!canWrite);
        view.getDeleteButton().setDisable(!canWrite);
    }

    private void bindEvents() {
        view.getSearchButton().setOnAction(e -> loadStations());
        view.getSearchField().setOnAction(e -> loadStations());
        view.getResetFilterButton().setOnAction(e -> {
            view.getSearchField().clear();
            view.getStatusFilterCombo().setValue(null);
            loadStations();
        });

        view.getStationTable().getSelectionModel().selectedItemProperty().addListener((obs, oldV, selected) -> {
            if (selected != null) {
                populateForm(selected);
            }
        });

        view.getClearButton().setOnAction(e -> resetForm());
        view.getSaveButton().setOnAction(e -> saveStation());
        view.getDeleteButton().setOnAction(e -> deleteSelectedStation());
        view.getDetailsButton().setOnAction(e -> showSelectedDetails());
    }

    @Override
    public Node getViewNode() {
        return view.getRoot();
    }

    @Override
    public void refresh() {
        applyRolePermissions();
        loadStations();
    }

    private void loadStations() {
        String keyword = view.getSearchField().getText();
        StationStatus status = view.getStatusFilterCombo().getValue();
        statusCallback.accept(true, "Loading monitoring stations...");

        context.getTaskRunner().runAsync(
                () -> context.getStationService().searchStations(keyword, status),
                list -> {
                    view.getStationTable().setItems(FXCollections.observableArrayList(list));
                    statusCallback.accept(false, "Loaded " + list.size() + " monitoring station(s).");
                },
                err -> {
                    statusCallback.accept(false, "Failed to load stations.");
                    DialogHelper.showError("Stations Error", err.getMessage());
                }
        );
    }

    private void populateForm(Station st) {
        editingStation = st;
        view.getFormHeading().setText("Edit Station #" + st.getId() + " (" + st.getStationCode() + ")");
        view.getCodeField().setText(st.getStationCode());
        view.getNameField().setText(st.getName());
        view.getAreaField().setText(st.getArea());
        view.getZoneField().setText(st.getZone());
        view.getCityField().setText(st.getCity());
        view.getLatField().setText(String.valueOf(st.getLatitude()));
        view.getLngField().setText(String.valueOf(st.getLongitude()));
        view.getStatusCombo().setValue(st.getStatus());
        view.getInstallDatePicker().setValue(st.getInstallationDate());
        view.getDescriptionArea().setText(st.getDescription() != null ? st.getDescription() : "");
        view.getFeedbackLabel().setText("");
    }

    private void resetForm() {
        editingStation = null;
        view.getStationTable().getSelectionModel().clearSelection();
        view.getFormHeading().setText("Add New Monitoring Station");
        view.getCodeField().clear();
        view.getNameField().clear();
        view.getAreaField().clear();
        view.getZoneField().clear();
        view.getCityField().setText("Bengaluru");
        view.getLatField().clear();
        view.getLngField().clear();
        view.getStatusCombo().setValue(StationStatus.ONLINE);
        view.getInstallDatePicker().setValue(LocalDate.now());
        view.getDescriptionArea().clear();
        view.getFeedbackLabel().setText("");
    }

    private void saveStation() {
        try {
            double lat = parseDouble(view.getLatField().getText(), "Latitude");
            double lng = parseDouble(view.getLngField().getText(), "Longitude");

            Station target = editingStation != null ? editingStation : new Station();
            target.setStationCode(view.getCodeField().getText().trim());
            target.setName(view.getNameField().getText().trim());
            target.setArea(view.getAreaField().getText().trim());
            target.setZone(view.getZoneField().getText().trim());
            target.setCity(view.getCityField().getText().trim());
            target.setLatitude(lat);
            target.setLongitude(lng);
            target.setStatus(view.getStatusCombo().getValue());
            target.setInstallationDate(view.getInstallDatePicker().getValue());
            target.setDescription(view.getDescriptionArea().getText().trim());

            boolean isUpdate = editingStation != null;
            statusCallback.accept(true, isUpdate ? "Updating station..." : "Creating station...");

            context.getTaskRunner().runAsync(
                    () -> isUpdate
                            ? context.getStationService().updateStation(target)
                            : context.getStationService().createStation(target),
                    saved -> {
                        view.getFeedbackLabel().setStyle("-fx-text-fill: #059669;");
                        view.getFeedbackLabel().setText((isUpdate ? "Updated " : "Created ") + saved.getStationCode() + " successfully.");
                        resetForm();
                        loadStations();
                    },
                    err -> {
                        statusCallback.accept(false, "Station save failed.");
                        view.getFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
                        view.getFeedbackLabel().setText(err.getMessage());
                    }
            );
        } catch (IllegalArgumentException ex) {
            view.getFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
            view.getFeedbackLabel().setText(ex.getMessage());
        }
    }

    private void deleteSelectedStation() {
        Station selected = view.getStationTable().getSelectionModel().getSelectedItem();
        if (selected == null) {
            DialogHelper.showInfo("Select Station", "Please select a monitoring station to delete.");
            return;
        }
        boolean confirmed = DialogHelper.showConfirmation(
                "Confirm Delete Station",
                "Delete station " + selected.getStationCode() + " (" + selected.getName() + ")?",
                "Deleting this station will also cascade-remove its linked sensors, readings, and alerts from the database.");
        if (!confirmed) return;

        statusCallback.accept(true, "Deleting station " + selected.getStationCode() + "...");
        context.getTaskRunner().runAsync(
                () -> {
                    context.getStationService().deleteStation(selected.getId());
                    return true;
                },
                ok -> {
                    resetForm();
                    loadStations();
                },
                err -> {
                    statusCallback.accept(false, "Delete failed.");
                    DialogHelper.showError("Delete Station Failed", err.getMessage());
                }
        );
    }

    private void showSelectedDetails() {
        Station selected = view.getStationTable().getSelectionModel().getSelectedItem();
        if (selected == null) {
            DialogHelper.showInfo("Select Station", "Select a station from the table first.");
            return;
        }
        context.getTaskRunner().runAsync(
                () -> {
                    List<BaseSensor> sensors = context.getSensorService().getSensorsByStation(selected.getId());
                    Optional<Reading> latest = context.getReadingService().getLatestForStation(selected.getId());
                    StringBuilder sb = new StringBuilder();
                    sb.append("Station: ").append(selected.getStationCode()).append(" — ").append(selected.getName()).append('\n');
                    sb.append("Area / Zone: ").append(selected.getArea()).append(" | ").append(selected.getZone()).append('\n');
                    sb.append("Coordinates: ").append(selected.getLatitude()).append(", ").append(selected.getLongitude()).append('\n');
                    sb.append("Status: ").append(selected.getStatus().getDisplayName())
                            .append(" | Installed: ").append(DateUtil.formatDate(selected.getInstallationDate())).append("\n\n");
                    sb.append("Attached Sensors (").append(sensors.size()).append("):\n");
                    for (BaseSensor s : sensors) {
                        sb.append(" • ").append(s.getSensorCode()).append(" [").append(s.getClass().getSimpleName())
                                .append("] — ").append(s.getStatus().getDisplayName())
                                .append(" (Battery ").append(s.getBatteryLevel()).append("%)\n");
                    }
                    sb.append('\n');
                    if (latest.isPresent()) {
                        Reading r = latest.get();
                        sb.append("Latest Reading (").append(DateUtil.formatDateTime(r.getRecordedAt())).append("):\n");
                        sb.append(" • AQI: ").append(r.getAqiValue()).append(" (").append(r.getAqiCategory().getLabel()).append(")\n");
                        sb.append(" • Dominant Pollutant: ").append(r.getDominantPollutant().getDisplayName()).append('\n');
                        sb.append(String.format(" • PM2.5: %.1f | PM10: %.1f | NO2: %.1f | SO2: %.1f | CO: %.2f | O3: %.1f",
                                r.getPm25(), r.getPm10(), r.getNo2(), r.getSo2(), r.getCo(), r.getO3()));
                    } else {
                        sb.append("No pollution readings recorded yet for this station.");
                    }
                    return sb.toString();
                },
                details -> DialogHelper.showInfo("Station Details — " + selected.getStationCode(), details),
                err -> DialogHelper.showError("Station Details Error", err.getMessage())
        );
    }

    private double parseDouble(String raw, String field) {
        try {
            return Double.parseDouble(raw.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException(field + " must be a valid decimal number.");
        }
    }
}
