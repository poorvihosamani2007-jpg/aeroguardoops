package com.aeroguard.model;

import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.PollutantType;

/**
 * Ranked pollution hotspot item ordered by weighted risk score using a PriorityQueue.
 */
public final class HotspotEntry implements Comparable<HotspotEntry> {

    private int rank;
    private final Station station;
    private final int latestAqi;
    private final double avgAqi;
    private final int peakAqi;
    private final int readingCount;
    private final int exceedanceCount;
    private final double riskScore;
    private final AQICategory category;
    private final PollutantType dominantPollutant;

    public HotspotEntry(Station station, int latestAqi, double avgAqi, int peakAqi,
                        int readingCount, int exceedanceCount, double riskScore,
                        AQICategory category, PollutantType dominantPollutant) {
        this.station = station;
        this.latestAqi = latestAqi;
        this.avgAqi = avgAqi;
        this.peakAqi = peakAqi;
        this.readingCount = readingCount;
        this.exceedanceCount = exceedanceCount;
        this.riskScore = riskScore;
        this.category = category;
        this.dominantPollutant = dominantPollutant;
    }

    @Override
    public int compareTo(HotspotEntry other) {
        int cmp = Double.compare(other.riskScore, this.riskScore);
        if (cmp != 0) return cmp;
        return Integer.compare(other.peakAqi, this.peakAqi);
    }

    public int getRank() { return rank; }
    public void setRank(int rank) { this.rank = rank; }
    public Station getStation() { return station; }
    public int getLatestAqi() { return latestAqi; }
    public double getAvgAqi() { return avgAqi; }
    public int getPeakAqi() { return peakAqi; }
    public int getReadingCount() { return readingCount; }
    public int getExceedanceCount() { return exceedanceCount; }
    public double getRiskScore() { return riskScore; }
    public AQICategory getCategory() { return category; }
    public PollutantType getDominantPollutant() { return dominantPollutant; }
}
