package com.aeroguard.model;

import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.PollutantType;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Immutable value object encapsulating computed CPCB AQI score, category, dominant pollutant, and sub-indices.
 */
public final class AQIResult {

    private final int overallAqi;
    private final AQICategory category;
    private final PollutantType dominantPollutant;
    private final Map<PollutantType, Integer> subIndices;

    public AQIResult(int overallAqi, AQICategory category, PollutantType dominantPollutant,
                     Map<PollutantType, Integer> subIndices) {
        this.overallAqi = overallAqi;
        this.category = category;
        this.dominantPollutant = dominantPollutant;
        this.subIndices = Collections.unmodifiableMap(new EnumMap<>(subIndices));
    }

    public int getOverallAqi() {
        return overallAqi;
    }

    public AQICategory getCategory() {
        return category;
    }

    public PollutantType getDominantPollutant() {
        return dominantPollutant;
    }

    public Map<PollutantType, Integer> getSubIndices() {
        return subIndices;
    }

    public AlertSeverity evaluateSeverity(int alertThreshold) {
        return AlertSeverity.fromAqi(overallAqi, alertThreshold);
    }
}
