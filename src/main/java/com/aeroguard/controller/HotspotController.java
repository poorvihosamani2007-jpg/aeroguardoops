package com.aeroguard.controller;

import com.aeroguard.model.HotspotEntry;
import com.aeroguard.service.AppContext;
import com.aeroguard.view.DialogHelper;
import com.aeroguard.view.HotspotView;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.chart.XYChart;

import java.time.LocalDate;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Controller for PriorityQueue-based Pollution Hotspot Detection & Ranking.
 */
public class HotspotController implements ScreenController {

    private final AppContext context;
    private final HotspotView view;
    private final BiConsumer<Boolean, String> statusCallback;

    public HotspotController(AppContext context, BiConsumer<Boolean, String> statusCallback) {
        this.context = context;
        this.view = new HotspotView();
        this.statusCallback = statusCallback;

        view.getAnalyzeButton().setOnAction(e -> refresh());
    }

    @Override
    public Node getViewNode() {
        return view.getRoot();
    }

    @Override
    public void refresh() {
        LocalDate from = view.getFromDatePicker().getValue();
        LocalDate to = view.getToDatePicker().getValue();
        statusCallback.accept(true, "Ranking pollution hotspots via PriorityQueue...");

        context.getTaskRunner().runAsync(
                () -> context.getAnalyticsService().rankHotspots(from, to),
                ranked -> {
                    populate(ranked);
                    statusCallback.accept(false, "Ranked " + ranked.size() + " monitoring station(s) by composite risk score.");
                },
                err -> {
                    statusCallback.accept(false, "Hotspot analysis failed.");
                    DialogHelper.showError("Hotspot Error", err.getMessage());
                }
        );
    }

    private void populate(List<HotspotEntry> ranked) {
        view.getHotspotTable().setItems(FXCollections.observableArrayList(ranked));

        view.getRiskChart().getData().clear();
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (HotspotEntry h : ranked) {
            series.getData().add(new XYChart.Data<>(h.getStation().getStationCode(), h.getRiskScore()));
        }
        view.getRiskChart().getData().add(series);

        if (!ranked.isEmpty()) {
            HotspotEntry top = ranked.get(0);
            view.getTopHotspotTitleLabel().setText(String.format(
                    "#1 %s (%s) — Risk Score %.1f | Latest AQI %d (%s)",
                    top.getStation().getName(), top.getStation().getStationCode(),
                    top.getRiskScore(), top.getLatestAqi(), top.getCategory().getLabel()));
            view.getTopHotspotDetailLabel().setText(String.format(
                    "Zone: %s | Area: %s | Average AQI: %.1f | Peak AQI: %d | Threshold Exceedances: %d across %d reading(s) | Dominant Pollutant: %s",
                    top.getStation().getZone(), top.getStation().getArea(),
                    top.getAvgAqi(), top.getPeakAqi(), top.getExceedanceCount(),
                    top.getReadingCount(), top.getDominantPollutant().getDisplayName()));
        } else {
            view.getTopHotspotTitleLabel().setText("No hotspot readings available in selected window.");
            view.getTopHotspotDetailLabel().setText("Record or simulate readings to evaluate station risk scores.");
        }
    }
}
