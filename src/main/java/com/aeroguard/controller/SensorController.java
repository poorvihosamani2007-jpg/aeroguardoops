package com.aeroguard.controller;

import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.enums.SensorType;
import com.aeroguard.model.SensorFactory;
import com.aeroguard.model.Station;
import com.aeroguard.service.AppContext;
import com.aeroguard.util.DateUtil;
import com.aeroguard.view.DialogHelper;
import com.aeroguard.view.SensorView;
import javafx.collections.FXCollections;
import javafx.scene.Node;

import java.time.LocalDate;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Controller for Hardware Sensor CRUD, polymorphic SensorFactory instantiation,
 * calibration, station/status filtering, and hardware inspection.
 */
public class SensorController implements ScreenController {

    private final AppContext context;
    private final SensorView view;
    private final BiConsumer<Boolean, String> statusCallback;
    private BaseSensor editingSensor;

    public SensorController(AppContext context, BiConsumer<Boolean, String> statusCallback) {
        this.context = context;
        this.view = new SensorView();
        this.statusCallback = statusCallback;

        applyRolePermissions();
        bindEvents();
    }

    private void applyRolePermissions() {
        boolean canWrite = context.getAuthService().getCurrentUser() != null
                && context.getAuthService().getCurrentUser().canWriteData();
        view.getSaveButton().setDisable(!canWrite);
        view.getCalibrateButton().setDisable(!canWrite);
        view.getDeleteButton().setDisable(!canWrite);
    }

    private void bindEvents() {
        view.getFilterButton().setOnAction(e -> loadSensors());
        view.getSearchField().setOnAction(e -> loadSensors());
        view.getResetFilterButton().setOnAction(e -> {
            view.getSearchField().clear();
            view.getFilterStationCombo().setValue(null);
            view.getFilterStatusCombo().setValue(null);
            loadSensors();
        });

        view.getPollutantCombo().setOnAction(e -> {
            String pol = view.getPollutantCombo().getValue();
            if ("CO".equals(pol)) {
                view.getUnitField().setText("mg/m3");
                view.getTypeCombo().setValue(SensorType.GAS);
            } else if ("ALL".equals(pol)) {
                view.getUnitField().setText("multi");
                view.getTypeCombo().setValue(SensorType.MULTI_POLLUTANT);
            } else if ("PM2_5".equals(pol) || "PM10".equals(pol)) {
                view.getUnitField().setText("ug/m3");
                view.getTypeCombo().setValue(SensorType.PARTICULATE);
            } else if (pol != null) {
                view.getUnitField().setText("ug/m3");
                view.getTypeCombo().setValue(SensorType.GAS);
            }
        });

        view.getSensorTable().getSelectionModel().selectedItemProperty().addListener((obs, oldV, selected) -> {
            if (selected != null) {
                populateForm(selected);
            }
        });

        view.getClearButton().setOnAction(e -> resetForm());
        view.getSaveButton().setOnAction(e -> saveSensor());
        view.getCalibrateButton().setOnAction(e -> calibrateSelected());
        view.getDetailsButton().setOnAction(e -> inspectSelectedHardware());
        view.getDeleteButton().setOnAction(e -> deleteSelected());
    }

    @Override
    public Node getViewNode() {
        return view.getRoot();
    }

    @Override
    public void refresh() {
        applyRolePermissions();
        statusCallback.accept(true, "Loading sensors and stations...");
        context.getTaskRunner().runAsync(
                () -> context.getStationService().getAllStations(),
                stations -> {
                    Station prevFilter = view.getFilterStationCombo().getValue();
                    Station prevForm = view.getStationCombo().getValue();
                    view.getFilterStationCombo().setItems(FXCollections.observableArrayList(stations));
                    view.getStationCombo().setItems(FXCollections.observableArrayList(stations));
                    if (prevFilter != null) {
                        stations.stream().filter(s -> s.getId() == prevFilter.getId()).findFirst()
                                .ifPresent(s -> view.getFilterStationCombo().setValue(s));
                    }
                    if (prevForm != null) {
                        stations.stream().filter(s -> s.getId() == prevForm.getId()).findFirst()
                                .ifPresent(s -> view.getStationCombo().setValue(s));
                    } else if (!stations.isEmpty()) {
                        view.getStationCombo().setValue(stations.get(0));
                    }
                    loadSensors();
                },
                err -> {
                    statusCallback.accept(false, "Failed to load stations.");
                    DialogHelper.showError("Sensor Module Error", err.getMessage());
                }
        );
    }

    private void loadSensors() {
        Station st = view.getFilterStationCombo().getValue();
        Integer stationId = st != null ? st.getId() : null;
        SensorStatus status = view.getFilterStatusCombo().getValue();
        String search = view.getSearchField().getText();

        context.getTaskRunner().runAsync(
                () -> context.getSensorService().filterSensors(stationId, status, search),
                list -> {
                    view.getSensorTable().setItems(FXCollections.observableArrayList(list));
                    statusCallback.accept(false, "Loaded " + list.size() + " hardware sensor(s).");
                },
                err -> {
                    statusCallback.accept(false, "Failed to load sensors.");
                    DialogHelper.showError("Sensor Error", err.getMessage());
                }
        );
    }

    private void populateForm(BaseSensor s) {
        editingSensor = s;
        view.getFormHeading().setText("Edit " + s.getClass().getSimpleName() + " #" + s.getId());
        view.getStationCombo().getItems().stream()
                .filter(st -> st.getId() == s.getStationId())
                .findFirst()
                .ifPresent(st -> view.getStationCombo().setValue(st));
        view.getCodeField().setText(s.getSensorCode());
        view.getSerialField().setText(s.getSerialNumber());
        view.getModelField().setText(s.getModelName());
        view.getTypeCombo().setValue(s.getSensorType());
        view.getPollutantCombo().setValue(s.getMeasuredPollutantCode());
        view.getUnitField().setText(s.getUnit());
        view.getStatusCombo().setValue(s.getStatus());
        view.getBatterySpinner().getValueFactory().setValue(s.getBatteryLevel());
        view.getInstallDatePicker().setValue(s.getInstallationDate() != null ? s.getInstallationDate() : LocalDate.now());
        view.getFeedbackLabel().setText("");
    }

    private void resetForm() {
        editingSensor = null;
        view.getSensorTable().getSelectionModel().clearSelection();
        view.getFormHeading().setText("Register New Sensor");
        view.getCodeField().clear();
        view.getSerialField().clear();
        view.getModelField().clear();
        view.getTypeCombo().setValue(SensorType.PARTICULATE);
        view.getPollutantCombo().setValue("PM2_5");
        view.getUnitField().setText("ug/m3");
        view.getStatusCombo().setValue(SensorStatus.ONLINE);
        view.getBatterySpinner().getValueFactory().setValue(95);
        view.getInstallDatePicker().setValue(LocalDate.now());
        view.getFeedbackLabel().setText("");
    }

    private void saveSensor() {
        Station selectedStation = view.getStationCombo().getValue();
        if (selectedStation == null) {
            view.getFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
            view.getFeedbackLabel().setText("Please select a monitoring station.");
            return;
        }

        SensorType type = view.getTypeCombo().getValue();
        String pol = view.getPollutantCombo().getValue();
        BaseSensor sensor = SensorFactory.createSensor(type, pol);
        if (editingSensor != null) {
            sensor.setId(editingSensor.getId());
            sensor.setLastCalibratedAt(editingSensor.getLastCalibratedAt());
            sensor.setLastReadingAt(editingSensor.getLastReadingAt());
        }
        sensor.setStationId(selectedStation.getId());
        sensor.setSensorCode(view.getCodeField().getText().trim().toUpperCase());
        sensor.setSerialNumber(view.getSerialField().getText().trim());
        sensor.setModelName(view.getModelField().getText().trim());
        sensor.setUnit(view.getUnitField().getText().trim());
        sensor.setStatus(view.getStatusCombo().getValue());
        sensor.setBatteryLevel(view.getBatterySpinner().getValue());
        sensor.setInstallationDate(view.getInstallDatePicker().getValue());

        boolean isUpdate = editingSensor != null;
        statusCallback.accept(true, isUpdate ? "Updating sensor..." : "Registering sensor...");
        context.getTaskRunner().runAsync(
                () -> isUpdate
                        ? context.getSensorService().updateSensor(sensor)
                        : context.getSensorService().createSensor(sensor),
                saved -> {
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #059669;");
                    view.getFeedbackLabel().setText((isUpdate ? "Updated " : "Registered ")
                            + saved.getClass().getSimpleName() + " (" + saved.getSensorCode() + ").");
                    resetForm();
                    loadSensors();
                },
                err -> {
                    statusCallback.accept(false, "Sensor save failed.");
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
                    view.getFeedbackLabel().setText(err.getMessage());
                }
        );
    }

    private void calibrateSelected() {
        BaseSensor selected = view.getSensorTable().getSelectionModel().getSelectedItem();
        if (selected == null) {
            DialogHelper.showInfo("Select Sensor", "Please select a sensor to calibrate.");
            return;
        }
        statusCallback.accept(true, "Calibrating " + selected.getSensorCode() + "...");
        context.getTaskRunner().runAsync(
                () -> context.getSensorService().calibrateSensor(selected.getId()),
                calibrated -> {
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #059669;");
                    view.getFeedbackLabel().setText("Calibrated " + calibrated.getSensorCode()
                            + " — status restored to ONLINE.");
                    loadSensors();
                },
                err -> {
                    statusCallback.accept(false, "Calibration failed.");
                    DialogHelper.showError("Calibration Error", err.getMessage());
                }
        );
    }

    private void inspectSelectedHardware() {
        BaseSensor s = view.getSensorTable().getSelectionModel().getSelectedItem();
        if (s == null) {
            DialogHelper.showInfo("Select Sensor", "Please select a sensor to inspect.");
            return;
        }
        String info = "Concrete OOP Class: " + s.getClass().getSimpleName() + " (extends BaseSensor)\n"
                + "Sensor Code: " + s.getSensorCode() + "\n"
                + "Serial Number: " + s.getSerialNumber() + "\n"
                + "Model: " + s.getModelName() + "\n"
                + "Assigned Station: " + (s.getStationName() != null ? s.getStationName() : ("#" + s.getStationId())) + "\n"
                + "Measured Pollutant: " + s.getMeasuredPollutantCode() + " (" + s.getUnit() + ")\n"
                + "Status: " + s.getStatus().getDisplayName() + " | Battery: " + s.getBatteryLevel() + "%\n"
                + "Last Calibrated: " + DateUtil.formatDateTime(s.getLastCalibratedAt()) + "\n"
                + "Last Reading: " + DateUtil.formatDateTime(s.getLastReadingAt()) + "\n\n"
                + "Sensing Principle (Polymorphic Override):\n" + s.getSensingPrinciple() + "\n\n"
                + "Health Diagnostic:\n" + s.getHealthSummary();
        DialogHelper.showInfo("Hardware Inspection — " + s.getSensorCode(), info);
    }

    private void deleteSelected() {
        BaseSensor selected = view.getSensorTable().getSelectionModel().getSelectedItem();
        if (selected == null) {
            DialogHelper.showInfo("Select Sensor", "Please select a sensor to delete.");
            return;
        }
        if (!DialogHelper.showConfirmation("Confirm Delete Sensor",
                "Delete sensor " + selected.getSensorCode() + "?",
                "This permanently removes the sensor record from the database.")) {
            return;
        }
        statusCallback.accept(true, "Deleting sensor " + selected.getSensorCode() + "...");
        context.getTaskRunner().runAsync(
                () -> {
                    context.getSensorService().deleteSensor(selected.getId());
                    return true;
                },
                ok -> {
                    resetForm();
                    loadSensors();
                },
                err -> {
                    statusCallback.accept(false, "Sensor delete failed.");
                    DialogHelper.showError("Delete Error", err.getMessage());
                }
        );
    }
}
