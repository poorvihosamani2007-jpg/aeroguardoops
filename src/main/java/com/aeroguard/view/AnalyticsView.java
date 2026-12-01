package com.aeroguard.view;

import com.aeroguard.enums.PollutantType;
import com.aeroguard.model.Station;
import com.aeroguard.model.StationAnalytics;
import com.aeroguard.service.AnalyticsService;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Historical Analytics & Visualizations screen with Daily/Weekly/Monthly trend selectors,
 * highest/lowest pollution summary cards, 4 live JavaFX charts, and station comparison table.
 */
public class AnalyticsView {

    private final ScrollPane scrollRoot;

    private final ComboBox<AnalyticsService.TrendPeriod> periodCombo;
    private final ComboBox<Station> stationCombo;
    private final ComboBox<PollutantType> pollutantCombo;
    private final DatePicker fromDatePicker;
    private final DatePicker toDatePicker;
    private final Button applyButton;

    private final Label highestStationLabel;
    private final Label highestStationSubLabel;
    private final Label lowestStationLabel;
    private final Label lowestStationSubLabel;
    private final Label networkMeanLabel;
    private final Label networkMeanSubLabel;

    private final LineChart<String, Number> aqiTrendChart;
    private final LineChart<String, Number> pollutantTrendChart;
    private final BarChart<String, Number> stationComparisonChart;
    private final PieChart categoryPieChart;
    private final TableView<StationAnalytics> analyticsTable;

    public AnalyticsView() {
        VBox content = new VBox(14);
        content.setPadding(new Insets(2, 4, 12, 2));

        // Filter Bar
        HBox filterBar = new HBox(10);
        filterBar.getStyleClass().add("card");
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.setPadding(new Insets(10, 14, 10, 14));

        periodCombo = new ComboBox<>();
        periodCombo.getItems().addAll(AnalyticsService.TrendPeriod.values());
        periodCombo.setValue(AnalyticsService.TrendPeriod.DAILY);
        periodCombo.setPrefWidth(120);

        stationCombo = new ComboBox<>();
        stationCombo.setPromptText("All Stations");
        stationCombo.setPrefWidth(200);

        pollutantCombo = new ComboBox<>();
        pollutantCombo.getItems().addAll(PollutantType.values());
        pollutantCombo.setValue(PollutantType.PM2_5);
        pollutantCombo.setPrefWidth(135);

        fromDatePicker = new DatePicker();
        fromDatePicker.setPromptText("From date");
        fromDatePicker.setPrefWidth(130);

        toDatePicker = new DatePicker();
        toDatePicker.setPromptText("To date");
        toDatePicker.setPrefWidth(130);

        applyButton = new Button("Run Analytics");
        applyButton.getStyleClass().add("btn-primary");

        filterBar.getChildren().addAll(
                new Label("Period:"), periodCombo,
                new Label("Station:"), stationCombo,
                new Label("Pollutant:"), pollutantCombo,
                fromDatePicker, toDatePicker, applyButton);

        // Summary KPI Row (Highest, Lowest, Mean)
        highestStationLabel = new Label("—");
        highestStationSubLabel = new Label("No readings in selected window");
        lowestStationLabel = new Label("—");
        lowestStationSubLabel = new Label("No readings in selected window");
        networkMeanLabel = new Label("—");
        networkMeanSubLabel = new Label("Across filtered stations");

        HBox kpiRow = new HBox(12,
                metricCard("HIGHEST POLLUTION STATION", highestStationLabel, highestStationSubLabel, "#DC2626"),
                metricCard("CLEANEST / LOWEST STATION", lowestStationLabel, lowestStationSubLabel, "#059669"),
                metricCard("ANALYZED NETWORK MEAN AQI", networkMeanLabel, networkMeanSubLabel, "#2563EB"));

        // Charts Row 1: AQI Trend & Pollutant Trend
        aqiTrendChart = createLineChart("AQI Trend Over Time", "Period", "Avg AQI");
        pollutantTrendChart = createLineChart("Selected Pollutant Trend", "Period", "Concentration");

        VBox aqiChartCard = wrapChart("AQI Trend (Daily / Weekly / Monthly)", aqiTrendChart);
        VBox polChartCard = wrapChart("Pollutant Concentration Trend", pollutantTrendChart);
        HBox.setHgrow(aqiChartCard, Priority.ALWAYS);
        HBox.setHgrow(polChartCard, Priority.ALWAYS);
        HBox chartsRow1 = new HBox(12, aqiChartCard, polChartCard);

        // Charts Row 2: Station Comparison BarChart & Category Distribution PieChart
        CategoryAxis barX = new CategoryAxis();
        NumberAxis barY = new NumberAxis();
        barY.setLabel("Average AQI");
        stationComparisonChart = new BarChart<>(barX, barY);
        stationComparisonChart.setAnimated(false);
        stationComparisonChart.setLegendVisible(false);
        stationComparisonChart.setPrefHeight(270);

        categoryPieChart = new PieChart();
        categoryPieChart.setAnimated(false);
        categoryPieChart.setPrefHeight(270);

        VBox barCard = wrapChart("Station-Wise Average AQI Comparison", stationComparisonChart);
        VBox pieCard = wrapChart("CPCB AQI Category Distribution", categoryPieChart);
        HBox.setHgrow(barCard, Priority.ALWAYS);
        pieCard.setPrefWidth(360);
        HBox chartsRow2 = new HBox(12, barCard, pieCard);

        // Statistical Summary Table
        VBox tableCard = new VBox(8);
        tableCard.getStyleClass().add("card");
        Label tTitle = new Label("Station-Wise Statistical Pollution Summary (Computed Live from Database)");
        tTitle.getStyleClass().add("section-title");
        analyticsTable = buildTable();
        analyticsTable.setPrefHeight(250);
        tableCard.getChildren().addAll(tTitle, analyticsTable);

        content.getChildren().addAll(filterBar, kpiRow, chartsRow1, chartsRow2, tableCard);

        scrollRoot = new ScrollPane(content);
        scrollRoot.setFitToWidth(true);
        scrollRoot.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
    }

    private VBox metricCard(String title, Label valueLbl, Label subLbl, String accentHex) {
        VBox card = new VBox(4);
        card.getStyleClass().add("kpi-card");
        card.setStyle("-fx-border-color: " + accentHex + " #E2E8F0 #E2E8F0 #E2E8F0; -fx-border-width: 3 1 1 1;");
        HBox.setHgrow(card, Priority.ALWAYS);
        Label t = new Label(title);
        t.getStyleClass().add("kpi-label");
        valueLbl.setStyle("-fx-font-size: 19px; -fx-font-weight: bold; -fx-text-fill: " + accentHex + ";");
        subLbl.getStyleClass().add("kpi-sub");
        subLbl.setWrapText(true);
        card.getChildren().addAll(t, valueLbl, subLbl);
        return card;
    }

    private LineChart<String, Number> createLineChart(String title, String xLabel, String yLabel) {
        CategoryAxis x = new CategoryAxis();
        x.setLabel(xLabel);
        NumberAxis y = new NumberAxis();
        y.setLabel(yLabel);
        LineChart<String, Number> chart = new LineChart<>(x, y);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setPrefHeight(260);
        return chart;
    }

    private VBox wrapChart(String heading, javafx.scene.Node chart) {
        VBox box = new VBox(8);
        box.getStyleClass().add("card");
        Label lbl = new Label(heading);
        lbl.getStyleClass().add("section-title");
        box.getChildren().addAll(lbl, chart);
        return box;
    }

    @SuppressWarnings("unchecked")
    private TableView<StationAnalytics> buildTable() {
        TableView<StationAnalytics> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<StationAnalytics, String> stCol = new TableColumn<>("Station");
        stCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStationCode() + " - " + c.getValue().getStationName()));

        TableColumn<StationAnalytics, String> zoneCol = new TableColumn<>("Zone");
        zoneCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getZone()));

        TableColumn<StationAnalytics, String> cntCol = new TableColumn<>("Readings");
        cntCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getTotalReadings())));

        TableColumn<StationAnalytics, String> avgCol = new TableColumn<>("Avg AQI");
        avgCol.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f", c.getValue().getAvgAqi())));

        TableColumn<StationAnalytics, String> rangeCol = new TableColumn<>("Min / Max AQI");
        rangeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMinAqi() + " / " + c.getValue().getMaxAqi()));

        TableColumn<StationAnalytics, String> pm25Col = new TableColumn<>("Avg PM2.5");
        pm25Col.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f", c.getValue().getAvgPm25())));

        TableColumn<StationAnalytics, String> pm10Col = new TableColumn<>("Avg PM10");
        pm10Col.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f", c.getValue().getAvgPm10())));

        TableColumn<StationAnalytics, String> no2Col = new TableColumn<>("Avg NO2");
        no2Col.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f", c.getValue().getAvgNo2())));

        TableColumn<StationAnalytics, String> domCol = new TableColumn<>("Dominant");
        domCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDominantPollutant().getDisplayName()));

        TableColumn<StationAnalytics, String> excCol = new TableColumn<>("Exceedances");
        excCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getExceedanceCount())));

        table.getColumns().addAll(stCol, zoneCol, cntCol, avgCol, rangeCol, pm25Col, pm10Col, no2Col, domCol, excCol);
        return table;
    }

    public ScrollPane getRoot() { return scrollRoot; }
    public ComboBox<AnalyticsService.TrendPeriod> getPeriodCombo() { return periodCombo; }
    public ComboBox<Station> getStationCombo() { return stationCombo; }
    public ComboBox<PollutantType> getPollutantCombo() { return pollutantCombo; }
    public DatePicker getFromDatePicker() { return fromDatePicker; }
    public DatePicker getToDatePicker() { return toDatePicker; }
    public Button getApplyButton() { return applyButton; }
    public Label getHighestStationLabel() { return highestStationLabel; }
    public Label getHighestStationSubLabel() { return highestStationSubLabel; }
    public Label getLowestStationLabel() { return lowestStationLabel; }
    public Label getLowestStationSubLabel() { return lowestStationSubLabel; }
    public Label getNetworkMeanLabel() { return networkMeanLabel; }
    public Label getNetworkMeanSubLabel() { return networkMeanSubLabel; }
    public LineChart<String, Number> getAqiTrendChart() { return aqiTrendChart; }
    public LineChart<String, Number> getPollutantTrendChart() { return pollutantTrendChart; }
    public BarChart<String, Number> getStationComparisonChart() { return stationComparisonChart; }
    public PieChart getCategoryPieChart() { return categoryPieChart; }
    public TableView<StationAnalytics> getAnalyticsTable() { return analyticsTable; }
}
