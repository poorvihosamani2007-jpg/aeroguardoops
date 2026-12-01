package com.aeroguard;

import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.AlertSeverity;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.exceptions.InvalidReadingException;
import com.aeroguard.model.AQIResult;
import com.aeroguard.model.Reading;
import com.aeroguard.service.AQIService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests verifying CPCB 6-pollutant AQI breakpoints, overloaded calculateAQI methods,
 * dominant pollutant detection, alert severity evaluation, and InvalidReadingException guards.
 */
class AQIServiceTest {

    private AQIService aqiService;

    @BeforeEach
    void setUp() {
        aqiService = new AQIService();
    }

    @Test
    void testGoodCategoryAndSubIndex() throws Exception {
        AQIResult result = aqiService.calculateAQI(20.0, 35.0, 22.0, 10.0, 0.5, 30.0);
        assertTrue(result.getOverallAqi() >= 0 && result.getOverallAqi() <= 50);
        assertEquals(AQICategory.GOOD, result.getCategory());
        assertNull(result.evaluateSeverity(150));
    }

    @Test
    void testSatisfactoryModeratePoorVeryPoorSevereCategories() throws Exception {
        assertEquals(AQICategory.SATISFACTORY,
                aqiService.calculateAQI(45.0, 80.0, 40.0, 20.0, 1.0, 50.0).getCategory());
        assertEquals(AQICategory.MODERATE,
                aqiService.calculateAQI(75.0, 150.0, 90.0, 50.0, 2.5, 110.0).getCategory());
        assertEquals(AQICategory.POOR,
                aqiService.calculateAQI(105.0, 260.0, 190.0, 100.0, 11.0, 170.0).getCategory());
        assertEquals(AQICategory.VERY_POOR,
                aqiService.calculateAQI(190.0, 380.0, 310.0, 450.0, 20.0, 300.0).getCategory());
        AQIResult severe = aqiService.calculateAQI(320.0, 480.0, 450.0, 900.0, 38.0, 800.0);
        assertEquals(AQICategory.SEVERE, severe.getCategory());
        assertEquals(AlertSeverity.SEVERE, severe.evaluateSeverity(150));
    }

    @Test
    void testDominantPollutantIdentification() throws Exception {
        // SO2 spike should clearly dominate
        AQIResult so2Spike = aqiService.calculateAQI(15.0, 25.0, 20.0, 900.0, 0.4, 25.0);
        assertEquals(PollutantType.SO2, so2Spike.getDominantPollutant());
        assertTrue(so2Spike.getOverallAqi() >= 300);

        // CO spike should clearly dominate
        AQIResult coSpike = aqiService.calculateAQI(15.0, 25.0, 20.0, 10.0, 35.0, 25.0);
        assertEquals(PollutantType.CO, coSpike.getDominantPollutant());
        assertTrue(coSpike.getOverallAqi() >= 400);
    }

    @Test
    void testOverloadedCalculateAqiWithReadingObject() throws Exception {
        Reading reading = new Reading();
        reading.setStationId(1);
        reading.setPm25(118.0);
        reading.setPm10(246.0);
        reading.setNo2(158.0);
        reading.setSo2(34.0);
        reading.setCo(4.9);
        reading.setO3(76.0);
        reading.setTemperature(30.5);
        reading.setHumidity(52.0);

        AQIResult viaReading = aqiService.calculateAQI(reading);
        AQIResult viaPrimitives = aqiService.calculateAQI(118.0, 246.0, 158.0, 34.0, 4.9, 76.0);
        assertEquals(viaPrimitives.getOverallAqi(), viaReading.getOverallAqi());
        assertEquals(viaPrimitives.getDominantPollutant(), viaReading.getDominantPollutant());
    }

    @Test
    void testNegativeAndOutOfRangePollutantThrowsInvalidReadingException() {
        assertThrows(InvalidReadingException.class,
                () -> aqiService.calculateAQI(-5.0, 50.0, 40.0, 20.0, 1.0, 30.0));
        assertThrows(InvalidReadingException.class,
                () -> aqiService.calculateAQI(25.0, 5000.0, 40.0, 20.0, 1.0, 30.0));
        assertThrows(InvalidReadingException.class,
                () -> aqiService.calculateSubIndex(PollutantType.CO, -0.1));
    }
}
