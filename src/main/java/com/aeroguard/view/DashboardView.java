package com.aeroguard.view;

import com.aeroguard.model.DashboardSummary;
import com.aeroguard.model.Reading;
import com.aeroguard.util.DateUtil;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Live Dashboard view displaying database-computed KPIs, AQI trend line chart,
 * average pollutant bar chart, AQI distribution pie chart, station health table,
 * recent readings table, and active health recommendation.
 */
public class DashboardView {

    private final ScrollPane root;
    private final Label networkBannerLabel;
    private final Button refreshButton;

    // 6 KPI Cards
    private final Label stationsKpiValue;
    private final Label stationsKpiSub;
    private final Label sensorsKpiValue;
    private final Label sensorsKpiSub;
    private final Label readingsKpiValue;
    private final Label readingsKpiSub;
    private final Label avgAqiKpiValue;
    private final Label avgAqiKpiSub;
    private final Label alertsKpiValue;
    private final Label alertsKpiSub;
    private final Label dominantKpiValue;
    private final Label dominantKpiSub;

    // Charts
    private final LineChart<String, Number> aqiTrendChart;
    private final BarChart<String, Number> pollutantAvgChart;
    private final PieChart aqiDistributionPie;

    // Tables
    private final TableView<DashboardSummary.StationHealthRow> stationHealthTable;
    private final TableView<Reading> recentReadingsTable;

    // Active Advisory
    private final Label advisoryHeadline;
    private final Label advisoryReason;
    private final Label advisoryOutdoor;
    private final Label advisoryMask;
    private final Label advisoryPollutant;

    public DashboardView() {
        VBox container = new VBox(14);
        container.setPadding(new Insets(2, 6, 18, 2));

        // Top Banner
        HBox topRow = new HBox(12);
        topRow.setAlignment(Pos.CENTER_LEFT);
        networkBannerLabel = new Label("AeroGuard Environmental Overview");
        networkBannerLabel.getStyleClass().add("section-title");
        HBox.setHgrow(networkBannerLabel, Priority.ALWAYS);
        refreshButton = new Button("Refresh Live Data");
        refreshButton.getStyleClass().add("btn-primary");
        topRow.getChildren().addAll(networkBannerLabel, refreshButton);

        // KPI Row (2 rows of 3 for crisp layout at all desktop widths)
        stationsKpiValue = new Label("—");
        stationsKpiSub = new Label("Loading...");
        sensorsKpiValue = new Label("—");
        sensorsKpiSub = new Label("Loading...");
        readingsKpiValue = new Label("—");
        readingsKpiSub = new Label("Total persisted records");

        avgAqiKpiValue = new Label("—");
        avgAqiKpiSub = new Label("CPCB Network Average");
        alertsKpiValue = new Label("—");
        alertsKpiSub = new Label("Open / Acknowledged");
        dominantKpiValue = new Label("—");
        dominantKpiSub = new Label("Primary AQI Driver");

        HBox kpiRow1 = new HBox(12,
                kpiCard("Monitoring Stations", stationsKpiValue, stationsKpiSub),
                kpiCard("Active Sensors", sensorsKpiValue, sensorsKpiSub),
                kpiCard("Total Readings", readingsKpiValue, readingsKpiSub));
        HBox kpiRow2 = new HBox(12,
                kpiCard("Current / Average AQI", avgAqiKpiValue, avgAqiKpiSub),
                kpiCard("Active Pollution Alerts", alertsKpiValue, alertsKpiSub),
                kpiCard("Dominant Pollutant", dominantKpiValue, dominantKpiSub));
        for (Node n : kpiRow1.getChildren()) HBox.setHgrow(n, Priority.ALWAYS);
        for (Node n : kpiRow2.getChildren()) HBox.setHgrow(n, Priority.ALWAYS);

        // Charts Row
        CategoryAxis trendX = new CategoryAxis();
        NumberAxis trendY = new NumberAxis();
        trendY.setLabel("Avg AQI");
        aqiTrendChart = new LineChart<>(trendX, trendY);
        aqiTrendChart.setTitle("14-Day Pollution Trend (Avg AQI)");
        aqiTrendChart.setLegendVisible(false);
        aqiTrendChart.setAnimated(false);
        aqiTrendChart.setPrefHeight(260);

        CategoryAxis polX = new CategoryAxis();
        NumberAxis polY = new NumberAxis();
        polY.setLabel("Mean Conc.");
        pollutantAvgChart = new BarChart<>(polX, polY);
        pollutantAvgChart.setTitle("Average Pollutant Profile (Recent Readings)");
        pollutantAvgChart.setLegendVisible(false);
        pollutantAvgChart.setAnimated(false);
        pollutantAvgChart.setPrefHeight(260);

        aqiDistributionPie = new PieChart();
        aqiDistributionPie.setTitle("AQI Category Distribution");
        aqiDistributionPie.setAnimated(false);
        aqiDistributionPie.setPrefHeight(260);

        VBox c1 = wrapCard(aqiTrendChart);
        VBox c2 = wrapCard(pollutantAvgChart);
        VBox c3 = wrapCard(aqiDistributionPie);
        HBox chartsRow = new HBox(12, c1, c2, c3);
        for (Node n : chartsRow.getChildren()) HBox.setHgrow(n, Priority.ALWAYS);

        // Station Health Table
        VBox stationCard = new VBox(8);
        stationCard.getStyleClass().add("card");
        Label stTitle = new Label("Station Health & Live AQI Snapshot");
        stTitle.getStyleClass().add("section-title");
        stationHealthTable = buildStationHealthTable();
        stationCard.getChildren().addAll(stTitle, stationHealthTable);

        // Recent Readings Table
        VBox recentCard = new VBox(8);
        recentCard.getStyleClass().add("card");
        Label recTitle = new Label("Recent Pollution Readings");
        recTitle.getStyleClass().add("section-title");
        recentReadingsTable = buildRecentReadingsTable();
        recentCard.getChildren().addAll(recTitle, recentReadingsTable);

        // Health Recommendation Panel
        VBox advCard = new VBox(8);
        advCard.getStyleClass().add("card");
        Label advTitle = new Label("Active Precautionary Health & Environmental Advisory");
        advTitle.getStyleClass().add("section-title");

        advisoryHeadline = new Label("—");
        advisoryHeadline.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        advisoryReason = new Label("—");
        advisoryReason.getStyleClass().add("muted-label");
        advisoryOutdoor = new Label("—");
        advisoryMask = new Label("—");
        advisoryPollutant = new Label("—");
        for (Label l : new Label[]{advisoryHeadline, advisoryReason, advisoryOutdoor, advisoryMask, advisoryPollutant}) {
            l.setWrapText(true);
        }
        VBox advBox = new VBox(5, advisoryHeadline, advisoryReason, advisoryOutdoor, advisoryMask, advisoryPollutant);
        advBox.getStyleClass().add("advisory-box");
        advCard.getChildren().addAll(advTitle, advBox);

        container.getChildren().addAll(topRow, kpiRow1, kpiRow2, chartsRow, stationCard, recentCard, advCard);

        root = new ScrollPane(container);
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    }

    private TableView<DashboardSummary.StationHealthRow> buildStationHealthTable() {
        TableView<DashboardSummary.StationHealthRow> table = new TableView<>();
        table.setPrefHeight(200);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No monitoring stations found in database."));

        TableColumn<DashboardSummary.StationHealthRow, String> colCode = new TableColumn<>("Code");
        colCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStationCode()));
        TableColumn<DashboardSummary.StationHealthRow, String> colName = new TableColumn<>("Station");
        colName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStationName()));
        TableColumn<DashboardSummary.StationHealthRow, String> colZone = new TableColumn<>("Zone");
        colZone.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getZone()));
        TableColumn<DashboardSummary.StationHealthRow, String> colStatus = new TableColumn<>("Status");
        colStatus.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus()));
        TableColumn<DashboardSummary.StationHealthRow, Number> colAqi = new TableColumn<>("Latest AQI");
        colAqi.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getLatestAqi()));
        TableColumn<DashboardSummary.StationHealthRow, String> colCat = new TableColumn<>("Category");
        colCat.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getCategory().getLabel()));
        colCat.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    DashboardSummary.StationHealthRow row = getTableView().getItems().get(getIndex());
                    setText(item);
                    setStyle("-fx-font-weight: bold; -fx-text-fill: " + row.getCategory().getHexColor() + ";");
                }
            }
        });
        TableColumn<DashboardSummary.StationHealthRow, String> colDom = new TableColumn<>("Dominant");
        colDom.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDominantPollutant().getDisplayName()));
        TableColumn<DashboardSummary.StationHealthRow, String> colWeather = new TableColumn<>("Temp / Humidity");
        colWeather.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getWeatherSummary()));
        TableColumn<DashboardSummary.StationHealthRow, String> colUpdated = new TableColumn<>("Last Updated");
        colUpdated.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getLastUpdated()));

        table.getColumns().addAll(colCode, colName, colZone, colStatus, colAqi, colCat, colDom, colWeather, colUpdated);
        return table;
    }

    private TableView<Reading> buildRecentReadingsTable() {
        TableView<Reading> table = new TableView<>();
        table.setPrefHeight(200);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No pollution readings recorded yet."));

        TableColumn<Reading, String> colTime = new TableColumn<>("Timestamp");
        colTime.setCellValueFactory(d -> new SimpleStringProperty(DateUtil.formatShort(d.getValue().getRecordedAt())));
        TableColumn<Reading, String> colSt = new TableColumn<>("Station");
        colSt.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStationName()));
        TableColumn<Reading, String> colPm25 = new TableColumn<>("PM2.5");
        colPm25.setCellValueFactory(d -> new SimpleStringProperty(String.format("%.1f", d.getValue().getPm25())));
        TableColumn<Reading, String> colPm10 = new TableColumn<>("PM10");
        colPm10.setCellValueFactory(d -> new SimpleStringProperty(String.format("%.1f", d.getValue().getPm10())));
        TableColumn<Reading, String> colNo2 = new TableColumn<>("NO2");
        colNo2.setCellValueFactory(d -> new SimpleStringProperty(String.format("%.1f", d.getValue().getNo2())));
        TableColumn<Reading, Number> colAqi = new TableColumn<>("AQI");
        colAqi.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getAqiValue()));
        TableColumn<Reading, String> colCat = new TableColumn<>("Category");
        colCat.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAqiCategory().getLabel()));
        TableColumn<Reading, String> colDom = new TableColumn<>("Dominant");
        colDom.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDominantPollutant().getDisplayName()));
        TableColumn<Reading, String> colSrc = new TableColumn<>("Source");
        colSrc.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDataSource().getLabel()));

        table.getColumns().addAll(colTime, colSt, colPm25, colPm10, colNo2, colAqi, colCat, colDom, colSrc);
        return table;
    }

    private VBox kpiCard(String title, Label value, Label sub) {
        Label titleLbl = new Label(title);
        titleLbl.getStyleClass().add("kpi-label");
        value.getStyleClass().add("kpi-value");
        sub.getStyleClass().add("kpi-sub");
        sub.setWrapText(true);
        VBox box = new VBox(3, titleLbl, value, sub);
        box.getStyleClass().add("kpi-card");
        box.setMinWidth(190);
        return box;
    }

    private VBox wrapCard(Node chart) {
        VBox box = new VBox(chart);
        box.getStyleClass().add("card");
        box.setMinWidth(260);
        return box;
    }

    public ScrollPane getRoot() { return root; }
    public Label getNetworkBannerLabel() { return networkBannerLabel; }
    public Button getRefreshButton() { return refreshButton; }
    public Label getStationsKpiValue() { return stationsKpiValue; }
    public Label getStationsKpiSub() { return stationsKpiSub; }
    public Label getSensorsKpiValue() { return sensorsKpiValue; }
    public Label getSensorsKpiSub() { return sensorsKpiSub; }
    public Label getReadingsKpiValue() { return readingsKpiValue; }
    public Label getReadingsKpiSub() { return readingsKpiSub; }
    public Label getAvgAqiKpiValue() { return avgAqiKpiValue; }
    public Label getAvgAqiKpiSub() { return avgAqiKpiSub; }
    public Label getAlertsKpiValue() { return alertsKpiValue; }
    public Label getAlertsKpiSub() { return alertsKpiSub; }
    public Label getDominantKpiValue() { return dominantKpiValue; }
    public Label getDominantKpiSub() { return dominantKpiSub; }
    public LineChart<String, Number> getAqiTrendChart() { return aqiTrendChart; }
    public BarChart<String, Number> getPollutantAvgChart() { return pollutantAvgChart; }
    public PieChart getAqiDistributionPie() { return aqiDistributionPie; }
    public TableView<DashboardSummary.StationHealthRow> getStationHealthTable() { return stationHealthTable; }
    public TableView<Reading> getRecentReadingsTable() { return recentReadingsTable; }
    public Label getAdvisoryHeadline() { return advisoryHeadline; }
    public Label getAdvisoryReason() { return advisoryReason; }
    public Label getAdvisoryOutdoor() { return advisoryOutdoor; }
    public Label getAdvisoryMask() { return advisoryMask; }
    public Label getAdvisoryPollutant() { return advisoryPollutant; }
}
