package com.aeroguard.model;

import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.PollutantType;

/**
 * Aggregated statistical metrics for a single monitoring station over an analytical period.
 */
public final class StationAnalytics {

    private final int stationId;
    private final String stationCode;
    private final String stationName;
    private final String zone;
    private final int totalReadings;
    private final double avgAqi;
    private final int minAqi;
    private final int maxAqi;
    private final double avgPm25;
    private final double avgPm10;
    private final double avgNo2;
    private final double avgSo2;
    private final double avgCo;
    private final double avgO3;
    private final double avgTemperature;
    private final double avgHumidity;
    private final PollutantType dominantPollutant;
    private final int exceedanceCount;

    public StationAnalytics(int stationId, String stationCode, String stationName, String zone,
                            int totalReadings, double avgAqi, int minAqi, int maxAqi,
                            double avgPm25, double avgPm10, double avgNo2, double avgSo2,
                            double avgCo, double avgO3, double avgTemperature, double avgHumidity,
                            PollutantType dominantPollutant, int exceedanceCount) {
        this.stationId = stationId;
        this.stationCode = stationCode;
        this.stationName = stationName;
        this.zone = zone;
        this.totalReadings = totalReadings;
        this.avgAqi = avgAqi;
        this.minAqi = minAqi;
        this.maxAqi = maxAqi;
        this.avgPm25 = avgPm25;
        this.avgPm10 = avgPm10;
        this.avgNo2 = avgNo2;
        this.avgSo2 = avgSo2;
        this.avgCo = avgCo;
        this.avgO3 = avgO3;
        this.avgTemperature = avgTemperature;
        this.avgHumidity = avgHumidity;
        this.dominantPollutant = dominantPollutant;
        this.exceedanceCount = exceedanceCount;
    }

    public int getStationId() { return stationId; }
    public String getStationCode() { return stationCode; }
    public String getStationName() { return stationName; }
    public String getZone() { return zone; }
    public int getTotalReadings() { return totalReadings; }
    public double getAvgAqi() { return avgAqi; }
    public int getMinAqi() { return minAqi; }
    public int getMaxAqi() { return maxAqi; }
    public double getAvgPm25() { return avgPm25; }
    public double getAvgPm10() { return avgPm10; }
    public double getAvgNo2() { return avgNo2; }
    public double getAvgSo2() { return avgSo2; }
    public double getAvgCo() { return avgCo; }
    public double getAvgO3() { return avgO3; }
    public double getAvgTemperature() { return avgTemperature; }
    public double getAvgHumidity() { return avgHumidity; }
    public PollutantType getDominantPollutant() { return dominantPollutant; }
    public int getExceedanceCount() { return exceedanceCount; }
    public AQICategory getAvgCategory() { return AQICategory.fromAqi((int) Math.round(avgAqi)); }
}
