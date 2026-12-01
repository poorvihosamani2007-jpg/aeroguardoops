package com.aeroguard.controller;

import com.aeroguard.interfaces.ReportExportable;
import com.aeroguard.model.Station;
import com.aeroguard.service.AppContext;
import com.aeroguard.view.DialogHelper;
import com.aeroguard.view.ReportView;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Controller for Reports, CSV File Exports (ReportExportable), Executive Text Summary Exports, and Audit Logs.
 */
public class ReportController implements ScreenController {

    private final AppContext context;
    private final ReportView view;
    private final BiConsumer<Boolean, String> statusCallback;

    public ReportController(AppContext context, BiConsumer<Boolean, String> statusCallback) {
        this.context = context;
        this.view = new ReportView();
        this.statusCallback = statusCallback;

        bindEvents();
    }

    private void bindEvents() {
        view.getPreviewButton().setOnAction(e -> generatePreview());
        view.getExportCsvButton().setOnAction(e -> exportCsv());
        view.getExportTextButton().setOnAction(e -> exportExecutiveText());
    }

    @Override
    public Node getViewNode() {
        return view.getRoot();
    }

    @Override
    public void refresh() {
        statusCallback.accept(true, "Loading report filters and audit logs...");
        context.getTaskRunner().runAsync(
                () -> {
                    List<Station> stations = context.getStationService().getAllStations();
                    var logs = context.getReportService().getRecentAuditLogs(80);
                    return new Object[]{stations, logs};
                },
                arr -> {
                    @SuppressWarnings("unchecked")
                    List<Station> stations = (List<Station>) arr[0];
                    @SuppressWarnings("unchecked")
                    var logs = (List<com.aeroguard.model.AuditLog>) arr[1];

                    List<Station> items = new ArrayList<>();
                    items.add(null);
                    items.addAll(stations);
                    Station prev = view.getStationCombo().getValue();
                    view.getStationCombo().setItems(FXCollections.observableArrayList(items));
                    if (prev != null) {
                        stations.stream().filter(s -> s.getId() == prev.getId()).findFirst()
                                .ifPresent(s -> view.getStationCombo().setValue(s));
                    }
                    view.getAuditLogTable().setItems(FXCollections.observableArrayList(logs));
                    generatePreview();
                },
                err -> {
                    statusCallback.accept(false, "Failed to load report metadata.");
                    DialogHelper.showError("Reports Error", err.getMessage());
                }
        );
    }

    private void generatePreview() {
        ReportExportable.ReportType type = view.getReportTypeCombo().getValue();
        Station st = view.getStationCombo().getValue();
        Integer stationId = st != null ? st.getId() : null;
        LocalDate from = view.getFromDatePicker().getValue();
        LocalDate to = view.getToDatePicker().getValue();

        statusCallback.accept(true, "Generating " + type.getDisplayName() + " preview...");
        context.getTaskRunner().runAsync(
                () -> context.getReportService().buildTextPreview(type, stationId, from, to),
                text -> {
                    view.getPreviewArea().setText(text);
                    view.getStatusLabel().setText("Preview ready for " + type.getDisplayName() + ".");
                    statusCallback.accept(false, "Report preview generated.");
                },
                err -> {
                    statusCallback.accept(false, "Preview failed.");
                    DialogHelper.showError("Preview Error", err.getMessage());
                }
        );
    }

    private void exportCsv() {
        ReportExportable.ReportType type = view.getReportTypeCombo().getValue();
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export AeroGuard CSV Report");
        chooser.setInitialFileName("aeroguard_" + type.name().toLowerCase() + "_" + LocalDate.now() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));

        File chosen = chooser.showSaveDialog(view.getRoot().getScene().getWindow());
        if (chosen == null) return;

        Station st = view.getStationCombo().getValue();
        Integer stationId = st != null ? st.getId() : null;
        LocalDate from = view.getFromDatePicker().getValue();
        LocalDate to = view.getToDatePicker().getValue();

        statusCallback.accept(true, "Exporting CSV to " + chosen.getName() + "...");
        context.getTaskRunner().runAsync(
                () -> context.getReportService().exportToCsv(type, chosen.toPath(), stationId, from, to),
                savedPath -> {
                    view.getStatusLabel().setText("Exported CSV successfully to: " + savedPath.toAbsolutePath());
                    statusCallback.accept(false, "CSV exported: " + savedPath.getFileName());
                    DialogHelper.showInfo("CSV Export Complete",
                            "Exported " + type.getDisplayName() + " to:\n" + savedPath.toAbsolutePath());
                    reloadAuditLogs();
                },
                err -> {
                    statusCallback.accept(false, "CSV export failed.");
                    DialogHelper.showError("CSV Export Error", err.getMessage());
                }
        );
    }

    private void exportExecutiveText() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export AeroGuard Executive Summary Report");
        chooser.setInitialFileName("aeroguard_executive_summary_" + LocalDate.now() + ".txt");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text Files (*.txt)", "*.txt"));

        File chosen = chooser.showSaveDialog(view.getRoot().getScene().getWindow());
        if (chosen == null) return;

        Station st = view.getStationCombo().getValue();
        Integer stationId = st != null ? st.getId() : null;
        LocalDate from = view.getFromDatePicker().getValue();
        LocalDate to = view.getToDatePicker().getValue();

        statusCallback.accept(true, "Exporting Executive Summary...");
        context.getTaskRunner().runAsync(
                () -> {
                    Path saved = context.getReportService().exportExecutiveTextReport(chosen.toPath(), stationId, from, to);
                    String content = context.getReportService().buildExecutiveSummary(stationId, from, to);
                    return new Object[]{saved, content};
                },
                arr -> {
                    Path saved = (Path) arr[0];
                    String content = (String) arr[1];
                    view.getPreviewArea().setText(content);
                    view.getStatusLabel().setText("Exported Executive Summary to: " + saved.toAbsolutePath());
                    statusCallback.accept(false, "Executive text summary exported.");
                    DialogHelper.showInfo("Text Report Exported",
                            "Executive summary saved to:\n" + saved.toAbsolutePath());
                    reloadAuditLogs();
                },
                err -> {
                    statusCallback.accept(false, "Text export failed.");
                    DialogHelper.showError("Export Error", err.getMessage());
                }
        );
    }

    private void reloadAuditLogs() {
        context.getTaskRunner().runAsync(
                () -> context.getReportService().getRecentAuditLogs(80),
                logs -> view.getAuditLogTable().setItems(FXCollections.observableArrayList(logs)),
                err -> {
                }
        );
    }
}
