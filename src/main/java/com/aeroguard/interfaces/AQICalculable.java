package com.aeroguard.interfaces;

import com.aeroguard.enums.PollutantType;
import com.aeroguard.exceptions.InvalidReadingException;
import com.aeroguard.model.AQIResult;
import com.aeroguard.model.Reading;

import java.util.Map;

/**
 * Contract for CPCB-compliant Air Quality Index calculation engines.
 * Demonstrates method overloading across Reading objects, pollutant maps, and individual pollutant values.
 */
public interface AQICalculable {

    int calculateSubIndex(PollutantType pollutant, double concentration) throws InvalidReadingException;

    AQIResult calculateAQI(Reading reading) throws InvalidReadingException;

    AQIResult calculateAQI(Map<PollutantType, Double> concentrations) throws InvalidReadingException;

    AQIResult calculateAQI(double pm25, double pm10, double no2, double so2, double co, double o3)
            throws InvalidReadingException;
}
