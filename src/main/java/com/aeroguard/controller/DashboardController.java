package com.aeroguard.controller;

import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.model.DashboardSummary;
import com.aeroguard.model.Recommendation;
import com.aeroguard.service.AppContext;
import com.aeroguard.view.DashboardView;
import com.aeroguard.view.DialogHelper;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;

import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Controller for the live AeroGuard Dashboard screen. Loads all KPIs, charts,
 * station health table, recent readings, and active advisory asynchronously from TiDB/MySQL.
 */
public class DashboardController implements ScreenController {

    private final AppContext context;
    private final DashboardView view;
    private final BiConsumer<Boolean, String> statusCallback;

    public DashboardController(AppContext context, BiConsumer<Boolean, String> statusCallback) {
        this.context = context;
        this.view = new DashboardView();
        this.statusCallback = statusCallback;

        view.getRefreshButton().setOnAction(e -> refresh());
    }

    @Override
    public Node getViewNode() {
        return view.getRoot();
    }

    @Override
    public void refresh() {
        statusCallback.accept(true, "Loading live dashboard metrics from database...");
        context.getTaskRunner().runAsync(
                () -> context.getDashboardService().loadDashboardSummary(),
                summary -> {
                    populateView(summary);
                    statusCallback.accept(false, "Dashboard synced with live database (" + summary.getTotalReadings() + " total readings).");
                },
                err -> {
                    statusCallback.accept(false, "Dashboard sync failed: " + err.getMessage());
                    DialogHelper.showError("Database Error", "Could not load dashboard metrics:\n" + err.getMessage());
                }
        );
    }

    private void populateView(DashboardSummary s) {
        view.getNetworkBannerLabel().setText(s.getNetworkName() + " — Live Air Quality Overview");

        view.getStationsKpiValue().setText(s.getOnlineStations() + " / " + s.getTotalStations());
        view.getStationsKpiSub().setText("Online monitoring stations");

        view.getSensorsKpiValue().setText(s.getActiveSensors() + " / " + s.getTotalSensors());
        view.getSensorsKpiSub().setText("Active field sensors");

        view.getReadingsKpiValue().setText(String.valueOf(s.getTotalReadings()));
        view.getReadingsKpiSub().setText("Stored in pollution_readings");

        view.getAvgAqiKpiValue().setText(String.valueOf(s.getAverageAqi()));
        view.getAvgAqiKpiValue().setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: "
                + s.getAverageCategory().getHexColor() + ";");
        view.getAvgAqiKpiSub().setText("Category: " + s.getAverageCategory().getLabel());

        view.getAlertsKpiValue().setText(String.valueOf(s.getActiveAlerts()));
        view.getAlertsKpiSub().setText(s.getCriticalAlerts() + " high-severity (Very Poor / Severe)");

        view.getDominantKpiValue().setText(s.getDominantPollutant().getDisplayName());
        view.getDominantKpiSub().setText("Unit: " + s.getDominantPollutant().getUnit());

        // 1. 14-day Trend LineChart
        view.getAqiTrendChart().getData().clear();
        XYChart.Series<String, Number> trendSeries = new XYChart.Series<>();
        for (Map.Entry<String, Double> e : s.getDailyAqiTrend().entrySet()) {
            trendSeries.getData().add(new XYChart.Data<>(e.getKey(), e.getValue()));
        }
        view.getAqiTrendChart().getData().add(trendSeries);

        // 2. Average Pollutant Profile BarChart
        view.getPollutantAvgChart().getData().clear();
        XYChart.Series<String, Number> polSeries = new XYChart.Series<>();
        for (Map.Entry<PollutantType, Double> e : s.getAveragePollutants().entrySet()) {
            polSeries.getData().add(new XYChart.Data<>(e.getKey().getDisplayName(), e.getValue()));
        }
        view.getPollutantAvgChart().getData().add(polSeries);

        // 3. AQI Category Distribution PieChart
        view.getAqiDistributionPie().getData().clear();
        for (Map.Entry<AQICategory, Integer> e : s.getAqiDistribution().entrySet()) {
            if (e.getValue() != null && e.getValue() > 0) {
                view.getAqiDistributionPie().getData().add(
                        new PieChart.Data(e.getKey().getLabel() + " (" + e.getValue() + ")", e.getValue()));
            }
        }

        // Tables
        view.getStationHealthTable().setItems(FXCollections.observableArrayList(s.getStationHealthRows()));
        view.getRecentReadingsTable().setItems(FXCollections.observableArrayList(s.getRecentReadings()));

        // Active Advisory
        Recommendation rec = s.getActiveRecommendation();
        if (rec != null) {
            view.getAdvisoryHeadline().setText("[" + rec.getAqiCategory().getLabel() + "] " + rec.getHeadline());
            view.getAdvisoryReason().setText(rec.getTriggerReason() != null ? rec.getTriggerReason() : "");
            view.getAdvisoryOutdoor().setText("Outdoor Activity: " + rec.getOutdoorActivity());
            view.getAdvisoryMask().setText("Mask Guidance: " + rec.getMaskGuidance());
            view.getAdvisoryPollutant().setText("Pollutant Guidance: "
                    + (rec.getPollutantGuidance() != null ? rec.getPollutantGuidance() : rec.getEnvironmentalAction()));
        }
    }
}
