package com.aeroguard.controller;

import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.model.Station;
import com.aeroguard.model.StationAnalytics;
import com.aeroguard.service.AnalyticsService;
import com.aeroguard.service.AppContext;
import com.aeroguard.view.AnalyticsView;
import com.aeroguard.view.DialogHelper;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Controller for the Historical Analytics & Visualizations module.
 */
public class AnalyticsController implements ScreenController {

    private final AppContext context;
    private final AnalyticsView view;
    private final BiConsumer<Boolean, String> statusCallback;

    public AnalyticsController(AppContext context, BiConsumer<Boolean, String> statusCallback) {
        this.context = context;
        this.view = new AnalyticsView();
        this.statusCallback = statusCallback;

        view.getApplyButton().setOnAction(e -> runAnalytics());
    }

    @Override
    public Node getViewNode() {
        return view.getRoot();
    }

    @Override
    public void refresh() {
        context.getTaskRunner().runAsync(
                () -> context.getStationService().getAllStations(),
                stations -> {
                    List<Station> items = new ArrayList<>();
                    items.add(null);
                    items.addAll(stations);
                    Station prev = view.getStationCombo().getValue();
                    view.getStationCombo().setItems(FXCollections.observableArrayList(items));
                    if (prev != null) {
                        stations.stream().filter(s -> s.getId() == prev.getId()).findFirst()
                                .ifPresent(s -> view.getStationCombo().setValue(s));
                    }
                    runAnalytics();
                },
                err -> DialogHelper.showError("Analytics Error", err.getMessage())
        );
    }

    private void runAnalytics() {
        AnalyticsService.TrendPeriod period = view.getPeriodCombo().getValue();
        Station station = view.getStationCombo().getValue();
        Integer stationId = station != null ? station.getId() : null;
        PollutantType pollutant = view.getPollutantCombo().getValue();
        LocalDate from = view.getFromDatePicker().getValue();
        LocalDate to = view.getToDatePicker().getValue();

        statusCallback.accept(true, "Computing analytics from live readings...");
        context.getTaskRunner().runAsync(
                () -> {
                    Map<String, Double> aqiTrend = context.getAnalyticsService()
                            .computeAqiTrend(stationId, period, null, from, to);
                    Map<String, Double> polTrend = context.getAnalyticsService()
                            .computePollutantTrend(stationId, period, pollutant, from, to);
                    List<StationAnalytics> comparisons = context.getAnalyticsService()
                            .computeStationComparisons(from, to);
                    Map<AQICategory, Integer> catDist = context.getAnalyticsService()
                            .computeCategoryDistribution(stationId, from, to);
                    return new Object[]{aqiTrend, polTrend, comparisons, catDist};
                },
                arr -> {
                    @SuppressWarnings("unchecked")
                    Map<String, Double> aqiTrend = (Map<String, Double>) arr[0];
                    @SuppressWarnings("unchecked")
                    Map<String, Double> polTrend = (Map<String, Double>) arr[1];
                    @SuppressWarnings("unchecked")
                    List<StationAnalytics> comparisons = (List<StationAnalytics>) arr[2];
                    @SuppressWarnings("unchecked")
                    Map<AQICategory, Integer> catDist = (Map<AQICategory, Integer>) arr[3];

                    populateCharts(aqiTrend, polTrend, comparisons, catDist, pollutant);
                    statusCallback.accept(false, "Analytics computed across " + comparisons.size() + " active station(s).");
                },
                err -> {
                    statusCallback.accept(false, "Analytics failed.");
                    DialogHelper.showError("Analytics Computation Error", err.getMessage());
                }
        );
    }

    private void populateCharts(Map<String, Double> aqiTrend, Map<String, Double> polTrend,
                                List<StationAnalytics> comparisons, Map<AQICategory, Integer> catDist,
                                PollutantType pollutant) {
        // KPI Cards
        if (!comparisons.isEmpty()) {
            StationAnalytics highest = comparisons.get(0);
            StationAnalytics lowest = comparisons.get(comparisons.size() - 1);
            double mean = comparisons.stream().mapToDouble(StationAnalytics::getAvgAqi).average().orElse(0.0);

            view.getHighestStationLabel().setText(highest.getStationName() + " (" + String.format("%.1f", highest.getAvgAqi()) + ")");
            view.getHighestStationSubLabel().setText(
                    highest.getStationCode() + " • Peak AQI: " + highest.getMaxAqi()
                            + " • Dominant: " + highest.getDominantPollutant().getDisplayName());

            view.getLowestStationLabel().setText(lowest.getStationName() + " (" + String.format("%.1f", lowest.getAvgAqi()) + ")");
            view.getLowestStationSubLabel().setText(
                    lowest.getStationCode() + " • Min AQI: " + lowest.getMinAqi()
                            + " • Readings: " + lowest.getTotalReadings());

            view.getNetworkMeanLabel().setText(String.format("%.1f AQI", mean));
            view.getNetworkMeanSubLabel().setText("Across " + comparisons.size() + " station(s) in window");
        } else {
            view.getHighestStationLabel().setText("No Data");
            view.getHighestStationSubLabel().setText("Adjust date range or add readings");
            view.getLowestStationLabel().setText("No Data");
            view.getLowestStationSubLabel().setText("Adjust date range or add readings");
            view.getNetworkMeanLabel().setText("0.0");
            view.getNetworkMeanSubLabel().setText("No matching readings");
        }

        // AQI Trend LineChart
        view.getAqiTrendChart().getData().clear();
        XYChart.Series<String, Number> aqiSeries = new XYChart.Series<>();
        aqiTrend.forEach((k, v) -> aqiSeries.getData().add(new XYChart.Data<>(k, v)));
        view.getAqiTrendChart().getData().add(aqiSeries);

        // Pollutant Trend LineChart
        view.getPollutantTrendChart().getYAxis().setLabel(
                pollutant.getDisplayName() + " (" + pollutant.getUnit() + ")");
        view.getPollutantTrendChart().getData().clear();
        XYChart.Series<String, Number> polSeries = new XYChart.Series<>();
        polTrend.forEach((k, v) -> polSeries.getData().add(new XYChart.Data<>(k, v)));
        view.getPollutantTrendChart().getData().add(polSeries);

        // Station Comparison BarChart
        view.getStationComparisonChart().getData().clear();
        XYChart.Series<String, Number> barSeries = new XYChart.Series<>();
        for (StationAnalytics sa : comparisons) {
            barSeries.getData().add(new XYChart.Data<>(sa.getStationCode(), sa.getAvgAqi()));
        }
        view.getStationComparisonChart().getData().add(barSeries);

        // Category Distribution PieChart
        view.getCategoryPieChart().getData().clear();
        for (Map.Entry<AQICategory, Integer> e : catDist.entrySet()) {
            if (e.getValue() != null && e.getValue() > 0) {
                view.getCategoryPieChart().getData().add(
                        new PieChart.Data(e.getKey().getLabel() + " (" + e.getValue() + ")", e.getValue()));
            }
        }

        // Table
        view.getAnalyticsTable().setItems(FXCollections.observableArrayList(comparisons));
    }
}
