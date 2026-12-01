package com.aeroguard.controller;

import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.enums.DataSourceType;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.model.AQIResult;
import com.aeroguard.model.Reading;
import com.aeroguard.model.Station;
import com.aeroguard.service.AppContext;
import com.aeroguard.service.ReadingService;
import com.aeroguard.util.DateUtil;
import com.aeroguard.view.DialogHelper;
import com.aeroguard.view.ReadingView;
import javafx.collections.FXCollections;
import javafx.scene.Node;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Controller for Pollution Readings CRUD, live CPCB AQI preview, cascading Station->Sensor dropdowns,
 * and multi-criteria database filtering.
 */
public class ReadingController implements ScreenController {

    private final AppContext context;
    private final ReadingView view;
    private final BiConsumer<Boolean, String> statusCallback;
    private Reading editingReading;

    public ReadingController(AppContext context, BiConsumer<Boolean, String> statusCallback) {
        this.context = context;
        this.view = new ReadingView();
        this.statusCallback = statusCallback;

        applyRolePermissions();
        bindEvents();
    }

    private void applyRolePermissions() {
        boolean canWrite = context.getAuthService().getCurrentUser() != null
                && context.getAuthService().getCurrentUser().canWriteData();
        view.getSaveButton().setDisable(!canWrite);
        view.getDeleteButton().setDisable(!canWrite || editingReading == null);
    }

    private void bindEvents() {
        view.getApplyFilterButton().setOnAction(e -> loadReadings());
        view.getClearFilterButton().setOnAction(e -> {
            view.getFilterStationCombo().setValue(null);
            view.getFilterPollutantCombo().setValue(null);
            view.getFilterSourceCombo().setValue(null);
            view.getFilterFromDate().setValue(null);
            view.getFilterToDate().setValue(null);
            loadReadings();
        });

        view.getStationCombo().setOnAction(e -> {
            Station st = view.getStationCombo().getValue();
            if (st != null) {
                loadSensorsForStation(st.getId(), null);
            }
        });

        view.getReadingTable().getSelectionModel().selectedItemProperty().addListener((obs, oldV, selected) -> {
            if (selected != null) {
                populateForm(selected);
            }
        });

        view.getPreviewAqiButton().setOnAction(e -> previewAqi());
        view.getSaveButton().setOnAction(e -> saveReading());
        view.getNewButton().setOnAction(e -> resetForm());
        view.getDeleteButton().setOnAction(e -> deleteSelected());
    }

    @Override
    public Node getViewNode() {
        return view.getRoot();
    }

    @Override
    public void refresh() {
        applyRolePermissions();
        statusCallback.accept(true, "Loading stations and readings...");
        context.getTaskRunner().runAsync(
                () -> context.getStationService().getAllStations(),
                stations -> {
                    List<Station> filterItems = new ArrayList<>();
                    filterItems.add(null);
                    filterItems.addAll(stations);
                    Station prevFilter = view.getFilterStationCombo().getValue();
                    Station prevForm = view.getStationCombo().getValue();

                    view.getFilterStationCombo().setItems(FXCollections.observableArrayList(filterItems));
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
                        loadSensorsForStation(stations.get(0).getId(), null);
                    }
                    loadReadings();
                },
                err -> {
                    statusCallback.accept(false, "Failed to load stations.");
                    DialogHelper.showError("Readings Module Error", err.getMessage());
                }
        );
    }

    private void loadSensorsForStation(int stationId, Integer preselectSensorId) {
        context.getTaskRunner().runAsync(
                () -> context.getSensorService().getSensorsByStation(stationId),
                sensors -> {
                    List<BaseSensor> items = new ArrayList<>();
                    items.add(null);
                    items.addAll(sensors);
                    view.getSensorCombo().setItems(FXCollections.observableArrayList(items));
                    if (preselectSensorId != null) {
                        sensors.stream().filter(s -> s.getId() == preselectSensorId).findFirst()
                                .ifPresent(s -> view.getSensorCombo().setValue(s));
                    } else if (!sensors.isEmpty()) {
                        view.getSensorCombo().setValue(sensors.get(0));
                    } else {
                        view.getSensorCombo().setValue(null);
                    }
                },
                err -> {
                }
        );
    }

    private void loadReadings() {
        Station st = view.getFilterStationCombo().getValue();
        Integer stationId = st != null ? st.getId() : null;
        PollutantType pol = view.getFilterPollutantCombo().getValue();
        DataSourceType src = view.getFilterSourceCombo().getValue();
        LocalDate from = view.getFilterFromDate().getValue();
        LocalDate to = view.getFilterToDate().getValue();

        statusCallback.accept(true, "Querying pollution readings from database...");
        context.getTaskRunner().runAsync(
                () -> context.getReadingService().getReadings(stationId, pol, src, from, to, 500),
                list -> {
                    view.getReadingTable().setItems(FXCollections.observableArrayList(list));
                    statusCallback.accept(false, "Loaded " + list.size() + " pollution reading(s).");
                },
                err -> {
                    statusCallback.accept(false, "Reading query failed.");
                    DialogHelper.showError("Readings Query Error", err.getMessage());
                }
        );
    }

    private void populateForm(Reading r) {
        editingReading = r;
        view.getFormTitleLabel().setText("Edit Reading #" + r.getId() + " (" + r.getDataSource().getLabel() + ")");
        view.getStationCombo().getItems().stream()
                .filter(s -> s.getId() == r.getStationId())
                .findFirst()
                .ifPresent(s -> {
                    view.getStationCombo().setValue(s);
                    loadSensorsForStation(s.getId(), r.getSensorId());
                });
        view.getPm25Field().setText(String.valueOf(r.getPm25()));
        view.getPm10Field().setText(String.valueOf(r.getPm10()));
        view.getNo2Field().setText(String.valueOf(r.getNo2()));
        view.getSo2Field().setText(String.valueOf(r.getSo2()));
        view.getCoField().setText(String.valueOf(r.getCo()));
        view.getO3Field().setText(String.valueOf(r.getO3()));
        view.getTempField().setText(String.valueOf(r.getTemperature()));
        view.getHumidityField().setText(String.valueOf(r.getHumidity()));
        view.getRecordedAtField().setText(DateUtil.formatDateTime(r.getRecordedAt()));
        view.getAqiPreviewLabel().setText(String.format("Stored AQI: %d (%s) | Dominant: %s",
                r.getAqiValue(), r.getAqiCategory().getLabel(), r.getDominantPollutant().getDisplayName()));
        view.getAqiPreviewLabel().setStyle("-fx-background-color: #F1F5F9; -fx-padding: 8 10; -fx-background-radius: 8; "
                + "-fx-font-weight: bold; -fx-text-fill: " + r.getAqiCategory().getHexColor() + ";");
        applyRolePermissions();
    }

    private void resetForm() {
        editingReading = null;
        view.getReadingTable().getSelectionModel().clearSelection();
        view.getFormTitleLabel().setText("Record New Pollution Reading");
        view.getPm25Field().clear();
        view.getPm10Field().clear();
        view.getNo2Field().clear();
        view.getSo2Field().clear();
        view.getCoField().clear();
        view.getO3Field().clear();
        view.getTempField().setText("26.5");
        view.getHumidityField().setText("58.0");
        view.getRecordedAtField().clear();
        view.getAqiPreviewLabel().setText("Enter pollutant values and click Preview AQI or Save.");
        view.getAqiPreviewLabel().setStyle("-fx-background-color: #F1F5F9; -fx-padding: 8 10; -fx-background-radius: 8; -fx-font-weight: 600;");
        view.getFormFeedbackLabel().setText("");
        applyRolePermissions();
    }

    private Reading buildReadingFromForm() {
        Station st = view.getStationCombo().getValue();
        if (st == null) {
            throw new IllegalArgumentException("Please select a monitoring station.");
        }
        BaseSensor sensor = view.getSensorCombo().getValue();

        double pm25 = parseNum(view.getPm25Field().getText(), "PM2.5");
        double pm10 = parseNum(view.getPm10Field().getText(), "PM10");
        double no2 = parseNum(view.getNo2Field().getText(), "NO2");
        double so2 = parseNum(view.getSo2Field().getText(), "SO2");
        double co = parseNum(view.getCoField().getText(), "CO");
        double o3 = parseNum(view.getO3Field().getText(), "O3");
        double temp = parseNum(view.getTempField().getText(), "Temperature");
        double hum = parseNum(view.getHumidityField().getText(), "Humidity");

        LocalDateTime recordedAt = DateUtil.parseDateTimeFlexible(view.getRecordedAtField().getText());
        if (recordedAt == null) {
            recordedAt = LocalDateTime.now();
        }

        Reading r = editingReading != null ? editingReading : new Reading();
        r.setStationId(st.getId());
        r.setSensorId(sensor != null ? sensor.getId() : null);
        r.setPm25(pm25);
        r.setPm10(pm10);
        r.setNo2(no2);
        r.setSo2(so2);
        r.setCo(co);
        r.setO3(o3);
        r.setTemperature(temp);
        r.setHumidity(hum);
        r.setRecordedAt(recordedAt);
        if (editingReading == null) {
            r.setDataSource(DataSourceType.MANUAL);
        }
        return r;
    }

    private void previewAqi() {
        try {
            Reading draft = buildReadingFromForm();
            AQIResult result = context.getReadingService().previewAqi(draft);
            view.getAqiPreviewLabel().setText(String.format(
                    "Live CPCB Preview: AQI %d — %s | Dominant Pollutant: %s",
                    result.getOverallAqi(), result.getCategory().getLabel(), result.getDominantPollutant().getDisplayName()));
            view.getAqiPreviewLabel().setStyle("-fx-background-color: #F1F5F9; -fx-padding: 8 10; -fx-background-radius: 8; "
                    + "-fx-font-weight: bold; -fx-text-fill: " + result.getCategory().getHexColor() + ";");
            view.getFormFeedbackLabel().setText("");
        } catch (Exception ex) {
            view.getFormFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
            view.getFormFeedbackLabel().setText(ex.getMessage());
        }
    }

    private void saveReading() {
        try {
            Reading target = buildReadingFromForm();
            boolean isUpdate = editingReading != null;
            statusCallback.accept(true, isUpdate ? "Updating reading & recalculating AQI..." : "Saving reading & evaluating alerts...");

            context.getTaskRunner().runAsync(
                    () -> {
                        if (isUpdate) {
                            Reading updated = context.getReadingService().updateReading(target);
                            return "Updated Reading #" + updated.getId() + " — Recalculated AQI: "
                                    + updated.getAqiValue() + " (" + updated.getAqiCategory().getLabel() + ").";
                        } else {
                            ReadingService.RecordedOutcome outcome = context.getReadingService().recordReading(target, true);
                            String msg = "Saved Reading #" + outcome.getReading().getId()
                                    + " — AQI " + outcome.getReading().getAqiValue()
                                    + " (" + outcome.getReading().getAqiCategory().getLabel() + ").";
                            if (outcome.getTriggeredAlert().isPresent()) {
                                msg += " Alert triggered (" + outcome.getTriggeredAlert().get().getSeverity().getLabel() + ")!";
                            }
                            return msg;
                        }
                    },
                    msg -> {
                        view.getFormFeedbackLabel().setStyle("-fx-text-fill: #059669;");
                        view.getFormFeedbackLabel().setText(msg);
                        resetForm();
                        loadReadings();
                    },
                    err -> {
                        statusCallback.accept(false, "Save reading failed.");
                        view.getFormFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
                        view.getFormFeedbackLabel().setText(err.getMessage());
                    }
            );
        } catch (IllegalArgumentException ex) {
            view.getFormFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
            view.getFormFeedbackLabel().setText(ex.getMessage());
        }
    }

    private void deleteSelected() {
        if (editingReading == null) return;
        int id = editingReading.getId();
        if (!DialogHelper.showConfirmation("Confirm Delete Reading",
                "Delete Pollution Reading #" + id + "?",
                "This reading will be permanently removed from `pollution_readings`.")) {
            return;
        }
        statusCallback.accept(true, "Deleting reading #" + id + "...");
        context.getTaskRunner().runAsync(
                () -> {
                    context.getReadingService().deleteReading(id);
                    return true;
                },
                ok -> {
                    resetForm();
                    loadReadings();
                },
                err -> {
                    statusCallback.accept(false, "Delete failed.");
                    DialogHelper.showError("Delete Reading Error", err.getMessage());
                }
        );
    }

    private double parseNum(String raw, String name) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(name + " is required.");
        }
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " must be a valid number.");
        }
    }
}
