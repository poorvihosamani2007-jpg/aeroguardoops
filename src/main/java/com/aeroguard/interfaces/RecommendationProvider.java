package com.aeroguard.interfaces;

import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.exceptions.AeroGuardException;
import com.aeroguard.model.Recommendation;

import java.util.List;

/**
 * Contract for generating contextual health, operational, and environmental advisories.
 */
public interface RecommendationProvider {

    Recommendation getAdvisoryForCondition(AQICategory category, PollutantType dominantPollutant, String contextReason)
            throws AeroGuardException;

    List<Recommendation> generateActiveNetworkRecommendations() throws AeroGuardException;
}
