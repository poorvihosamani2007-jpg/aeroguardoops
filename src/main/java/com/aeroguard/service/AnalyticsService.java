package com.aeroguard.service;

import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.exceptions.AeroGuardException;
import com.aeroguard.model.AppSettings;
import com.aeroguard.model.HotspotEntry;
import com.aeroguard.model.Reading;
import com.aeroguard.model.Station;
import com.aeroguard.model.StationAnalytics;

import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Computes real-time historical analytics (daily/weekly/monthly trends, pollutant trends,
 * station comparisons, highest/lowest pollution stations) and PriorityQueue-ranked hotspots
 * strictly from persistent database readings.
 */
public class AnalyticsService {

    public enum TrendPeriod {
        DAILY("Daily"),
        WEEKLY("Weekly"),
        MONTHLY("Monthly");

        private final String label;

        TrendPeriod(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ReadingService readingService;
    private final StationService stationService;
    private final SettingsService settingsService;

    public AnalyticsService(ReadingService readingService, StationService stationService,
                            SettingsService settingsService) {
        this.readingService = readingService;
        this.stationService = stationService;
        this.settingsService = settingsService;
    }

    public Map<String, Double> computeAqiTrend(Integer stationId, TrendPeriod period,
                                               PollutantType dominantFilter, LocalDate from, LocalDate to)
            throws AeroGuardException {
        List<Reading> readings = readingService.getReadings(stationId, dominantFilter, null, from, to, 1500);
        TreeMap<String, List<Integer>> buckets = new TreeMap<>();

        for (Reading r : readings) {
            String key = bucketKey(r.getRecordedAt().toLocalDate(), period);
            buckets.computeIfAbsent(key, k -> new ArrayList<>()).add(r.getAqiValue());
        }

        Map<String, Double> result = new LinkedHashMap<>();
        for (Map.Entry<String, List<Integer>> e : buckets.entrySet()) {
            double avg = e.getValue().stream().mapToInt(Integer::intValue).average().orElse(0.0);
            result.put(e.getKey(), Math.round(avg * 10.0) / 10.0);
        }
        return result;
    }

    public Map<String, Double> computePollutantTrend(Integer stationId, TrendPeriod period,
                                                     PollutantType pollutant, LocalDate from, LocalDate to)
            throws AeroGuardException {
        PollutantType target = pollutant != null ? pollutant : PollutantType.PM2_5;
        List<Reading> readings = readingService.getReadings(stationId, null, null, from, to, 1500);
        TreeMap<String, List<Double>> buckets = new TreeMap<>();

        for (Reading r : readings) {
            String key = bucketKey(r.getRecordedAt().toLocalDate(), period);
            buckets.computeIfAbsent(key, k -> new ArrayList<>()).add(r.getConcentrationFor(target));
        }

        Map<String, Double> result = new LinkedHashMap<>();
        for (Map.Entry<String, List<Double>> e : buckets.entrySet()) {
            double avg = e.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            result.put(e.getKey(), Math.round(avg * 10.0) / 10.0);
        }
        return result;
    }

    public List<StationAnalytics> computeStationComparisons(LocalDate from, LocalDate to)
            throws AeroGuardException {
        List<Station> stations = stationService.getAllStations();
        List<Reading> readings = readingService.getReadings(null, from, to);
        AppSettings settings = settingsService.getSettings();
        int threshold = settings.getHotspotAqiThreshold();

        Map<Integer, List<Reading>> grouped = readings.stream()
                .collect(Collectors.groupingBy(Reading::getStationId));

        List<StationAnalytics> list = new ArrayList<>();
        for (Station st : stations) {
            List<Reading> stReadings = grouped.getOrDefault(st.getId(), List.of());
            if (stReadings.isEmpty()) {
                continue;
            }
            int count = stReadings.size();
            double avgAqi = round1(stReadings.stream().mapToInt(Reading::getAqiValue).average().orElse(0.0));
            int minAqi = stReadings.stream().mapToInt(Reading::getAqiValue).min().orElse(0);
            int maxAqi = stReadings.stream().mapToInt(Reading::getAqiValue).max().orElse(0);
            double avgPm25 = round1(stReadings.stream().mapToDouble(Reading::getPm25).average().orElse(0.0));
            double avgPm10 = round1(stReadings.stream().mapToDouble(Reading::getPm10).average().orElse(0.0));
            double avgNo2 = round1(stReadings.stream().mapToDouble(Reading::getNo2).average().orElse(0.0));
            double avgSo2 = round1(stReadings.stream().mapToDouble(Reading::getSo2).average().orElse(0.0));
            double avgCo = round2(stReadings.stream().mapToDouble(Reading::getCo).average().orElse(0.0));
            double avgO3 = round1(stReadings.stream().mapToDouble(Reading::getO3).average().orElse(0.0));
            double avgTemp = round1(stReadings.stream().mapToDouble(Reading::getTemperature).average().orElse(0.0));
            double avgHum = round1(stReadings.stream().mapToDouble(Reading::getHumidity).average().orElse(0.0));
            int exceedances = (int) stReadings.stream().filter(r -> r.getAqiValue() >= threshold).count();

            PollutantType frequentDominant = mostFrequentPollutant(stReadings);

            list.add(new StationAnalytics(
                    st.getId(), st.getStationCode(), st.getName(), st.getZone(),
                    count, avgAqi, minAqi, maxAqi,
                    avgPm25, avgPm10, avgNo2, avgSo2, avgCo, avgO3,
                    avgTemp, avgHum, frequentDominant, exceedances));
        }

        list.sort(Comparator.comparingDouble(StationAnalytics::getAvgAqi).reversed());
        return list;
    }

    public Map<AQICategory, Integer> computeCategoryDistribution(Integer stationId, LocalDate from, LocalDate to)
            throws AeroGuardException {
        List<Reading> readings = readingService.getReadings(stationId, from, to);
        Map<AQICategory, Integer> dist = new EnumMap<>(AQICategory.class);
        for (AQICategory cat : AQICategory.values()) {
            dist.put(cat, 0);
        }
        for (Reading r : readings) {
            dist.merge(r.getAqiCategory(), 1, Integer::sum);
        }
        return dist;
    }

    public Map<PollutantType, Integer> computeDominantPollutantDistribution(Integer stationId, LocalDate from, LocalDate to)
            throws AeroGuardException {
        List<Reading> readings = readingService.getReadings(stationId, from, to);
        Map<PollutantType, Integer> dist = new EnumMap<>(PollutantType.class);
        for (Reading r : readings) {
            dist.merge(r.getDominantPollutant(), 1, Integer::sum);
        }
        return dist;
    }

    /**
     * Identifies and ranks pollution hotspots using a PriorityQueue weighted by latest AQI (40%),
     * average AQI (35%), peak AQI (25%), plus exceedance frequency bonus.
     */
    public List<HotspotEntry> rankHotspots(LocalDate from, LocalDate to) throws AeroGuardException {
        List<Station> stations = stationService.getAllStations();
        List<Reading> readings = readingService.getReadings(null, from, to);
        AppSettings settings = settingsService.getSettings();
        int threshold = settings.getHotspotAqiThreshold();

        Map<Integer, List<Reading>> byStation = new HashMap<>();
        for (Reading r : readings) {
            byStation.computeIfAbsent(r.getStationId(), k -> new ArrayList<>()).add(r);
        }

        PriorityQueue<HotspotEntry> queue = new PriorityQueue<>();
        for (Station st : stations) {
            List<Reading> stReadings = byStation.get(st.getId());
            if (stReadings == null || stReadings.isEmpty()) {
                continue;
            }
            stReadings.sort(Comparator.comparing(Reading::getRecordedAt).reversed());
            Reading latest = stReadings.get(0);

            double avgAqi = stReadings.stream().mapToInt(Reading::getAqiValue).average().orElse(0.0);
            int peakAqi = stReadings.stream().mapToInt(Reading::getAqiValue).max().orElse(0);
            int exceedances = (int) stReadings.stream().filter(r -> r.getAqiValue() >= threshold).count();
            double riskScore = round1(latest.getAqiValue() * 0.40 + avgAqi * 0.35 + peakAqi * 0.25
                    + Math.min(40.0, exceedances * 4.0));

            PollutantType dom = mostFrequentPollutant(stReadings);
            queue.offer(new HotspotEntry(
                    st, latest.getAqiValue(), round1(avgAqi), peakAqi,
                    stReadings.size(), exceedances, riskScore,
                    AQICategory.fromAqi(latest.getAqiValue()), dom));
        }

        List<HotspotEntry> ranked = new ArrayList<>();
        int rank = 1;
        while (!queue.isEmpty()) {
            HotspotEntry entry = queue.poll();
            entry.setRank(rank++);
            ranked.add(entry);
        }
        return ranked;
    }

    private PollutantType mostFrequentPollutant(List<Reading> readings) {
        Map<PollutantType, Integer> freq = new EnumMap<>(PollutantType.class);
        for (Reading r : readings) {
            freq.merge(r.getDominantPollutant(), 1, Integer::sum);
        }
        return freq.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(PollutantType.PM2_5);
    }

    private String bucketKey(LocalDate date, TrendPeriod period) {
        if (period == TrendPeriod.MONTHLY) {
            return String.format("%04d-%02d", date.getYear(), date.getMonthValue());
        }
        if (period == TrendPeriod.WEEKLY) {
            int week = date.get(WeekFields.of(Locale.UK).weekOfWeekBasedYear());
            int year = date.get(WeekFields.of(Locale.UK).weekBasedYear());
            return String.format("%04d-W%02d", year, week);
        }
        return date.toString();
    }

    private double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
