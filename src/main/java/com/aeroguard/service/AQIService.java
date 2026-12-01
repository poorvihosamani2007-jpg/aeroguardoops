package com.aeroguard.service;

import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.exceptions.InvalidReadingException;
import com.aeroguard.interfaces.AQICalculable;
import com.aeroguard.model.AQIResult;
import com.aeroguard.model.Reading;

import java.util.EnumMap;
import java.util.Map;

/**
 * Indian National Air Quality Index (CPCB) calculation engine.
 * Implements piecewise linear sub-index interpolation across all 6 criteria pollutants:
 *   I_p = ((I_hi - I_lo) / (C_hi - C_lo)) * (C_p - C_lo) + I_lo
 * Overall AQI = max(sub-indices), with Dominant Pollutant = pollutant yielding the maximum sub-index.
 * Demonstrates interface implementation (AQICalculable) and method overloading.
 */
public class AQIService implements AQICalculable {

    // Each row: { C_low, C_high, I_low, I_high } per CPCB National AQI breakpoints
    private static final Map<PollutantType, double[][]> BREAKPOINTS = new EnumMap<>(PollutantType.class);

    static {
        BREAKPOINTS.put(PollutantType.PM2_5, new double[][]{
                {0.0, 30.0, 0, 50},
                {30.0, 60.0, 51, 100},
                {60.0, 90.0, 101, 200},
                {90.0, 120.0, 201, 300},
                {120.0, 250.0, 301, 400},
                {250.0, 500.0, 401, 500}
        });
        BREAKPOINTS.put(PollutantType.PM10, new double[][]{
                {0.0, 50.0, 0, 50},
                {50.0, 100.0, 51, 100},
                {100.0, 250.0, 101, 200},
                {250.0, 350.0, 201, 300},
                {350.0, 430.0, 301, 400},
                {430.0, 600.0, 401, 500}
        });
        BREAKPOINTS.put(PollutantType.NO2, new double[][]{
                {0.0, 40.0, 0, 50},
                {40.0, 80.0, 51, 100},
                {80.0, 180.0, 101, 200},
                {180.0, 280.0, 201, 300},
                {280.0, 400.0, 301, 400},
                {400.0, 600.0, 401, 500}
        });
        BREAKPOINTS.put(PollutantType.SO2, new double[][]{
                {0.0, 40.0, 0, 50},
                {40.0, 80.0, 51, 100},
                {80.0, 380.0, 101, 200},
                {380.0, 800.0, 201, 300},
                {800.0, 1600.0, 301, 400},
                {1600.0, 2400.0, 401, 500}
        });
        BREAKPOINTS.put(PollutantType.CO, new double[][]{
                {0.0, 1.0, 0, 50},
                {1.0, 2.0, 51, 100},
                {2.0, 10.0, 101, 200},
                {10.0, 17.0, 201, 300},
                {17.0, 34.0, 301, 400},
                {34.0, 50.0, 401, 500}
        });
        BREAKPOINTS.put(PollutantType.O3, new double[][]{
                {0.0, 50.0, 0, 50},
                {50.0, 100.0, 51, 100},
                {100.0, 168.0, 101, 200},
                {168.0, 208.0, 201, 300},
                {208.0, 748.0, 301, 400},
                {748.0, 1000.0, 401, 500}
        });
    }

    @Override
    public int calculateSubIndex(PollutantType pollutant, double concentration) throws InvalidReadingException {
        if (pollutant == null) {
            throw new InvalidReadingException("Pollutant type cannot be null.");
        }
        if (!Double.isFinite(concentration)) {
            throw new InvalidReadingException(pollutant.getDisplayName() + " concentration must be a valid number.");
        }
        if (concentration < 0.0) {
            throw new InvalidReadingException(pollutant.getDisplayName() + " concentration cannot be negative.");
        }
        if (concentration > pollutant.getMaxValidConcentration()) {
            throw new InvalidReadingException(pollutant.getDisplayName() + " exceeds maximum valid bound ("
                    + pollutant.getMaxValidConcentration() + " " + pollutant.getUnit() + ").");
        }
        if (concentration == 0.0) {
            return 0;
        }
        double[][] table = BREAKPOINTS.get(pollutant);
        for (double[] row : table) {
            double cLow = row[0];
            double cHigh = row[1];
            double iLow = row[2];
            double iHigh = row[3];
            if (concentration >= cLow && concentration <= cHigh) {
                double interpolated = ((iHigh - iLow) / (cHigh - cLow)) * (concentration - cLow) + iLow;
                return (int) Math.round(interpolated);
            }
        }
        return 500;
    }

    @Override
    public AQIResult calculateAQI(Reading reading) throws InvalidReadingException {
        if (reading == null) {
            throw new InvalidReadingException("Reading cannot be null.");
        }
        return calculateAQI(
                reading.getPm25(),
                reading.getPm10(),
                reading.getNo2(),
                reading.getSo2(),
                reading.getCo(),
                reading.getO3()
        );
    }

    @Override
    public AQIResult calculateAQI(double pm25, double pm10, double no2, double so2, double co, double o3)
            throws InvalidReadingException {
        Map<PollutantType, Double> map = new EnumMap<>(PollutantType.class);
        map.put(PollutantType.PM2_5, pm25);
        map.put(PollutantType.PM10, pm10);
        map.put(PollutantType.NO2, no2);
        map.put(PollutantType.SO2, so2);
        map.put(PollutantType.CO, co);
        map.put(PollutantType.O3, o3);
        return calculateAQI(map);
    }

    @Override
    public AQIResult calculateAQI(Map<PollutantType, Double> concentrations) throws InvalidReadingException {
        if (concentrations == null || concentrations.isEmpty()) {
            throw new InvalidReadingException("At least one pollutant measurement is required to compute AQI.");
        }
        Map<PollutantType, Integer> subIndices = new EnumMap<>(PollutantType.class);
        int maxAqi = 0;
        PollutantType dominant = PollutantType.PM2_5;

        for (PollutantType type : PollutantType.values()) {
            Double raw = concentrations.get(type);
            double value = raw == null ? 0.0 : raw;
            int sub = calculateSubIndex(type, value);
            subIndices.put(type, sub);
            if (sub >= maxAqi) {
                maxAqi = sub;
                dominant = type;
            }
        }
        AQICategory category = AQICategory.fromAqi(maxAqi);
        return new AQIResult(maxAqi, category, dominant, subIndices);
    }
}
