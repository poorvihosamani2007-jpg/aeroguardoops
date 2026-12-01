package com.aeroguard.model;

import com.aeroguard.abstractclasses.BaseEntity;
import com.aeroguard.enums.AQICategory;
import com.aeroguard.exceptions.ValidationException;

import java.time.LocalDateTime;

/**
 * Persisted and dynamically contextualized health and environmental advisory record.
 */
public class Recommendation extends BaseEntity {

    private AQICategory aqiCategory;
    private int minAqi;
    private int maxAqi;
    private String headline;
    private String outdoorActivity;
    private String maskGuidance;
    private String ventilationAdvice;
    private String sensitiveGroupsAdvice;
    private String environmentalAction;
    private String disclaimer;

    // Runtime contextual fields populated by RecommendationService
    private String triggerReason;
    private String pollutantGuidance;

    public Recommendation() {
        super();
    }

    public Recommendation(int id, AQICategory aqiCategory, int minAqi, int maxAqi, String headline,
                          String outdoorActivity, String maskGuidance, String ventilationAdvice,
                          String sensitiveGroupsAdvice, String environmentalAction, String disclaimer,
                          LocalDateTime updatedAt) {
        super(id, updatedAt, updatedAt);
        this.aqiCategory = aqiCategory;
        this.minAqi = minAqi;
        this.maxAqi = maxAqi;
        this.headline = headline;
        this.outdoorActivity = outdoorActivity;
        this.maskGuidance = maskGuidance;
        this.ventilationAdvice = ventilationAdvice;
        this.sensitiveGroupsAdvice = sensitiveGroupsAdvice;
        this.environmentalAction = environmentalAction;
        this.disclaimer = disclaimer;
    }

    @Override
    public void validate() throws ValidationException {
        if (aqiCategory == null) {
            throw new ValidationException("AQI category is required for recommendation.");
        }
        if (headline == null || headline.isBlank()) {
            throw new ValidationException("Recommendation headline cannot be empty.");
        }
        if (outdoorActivity == null || outdoorActivity.isBlank()) {
            throw new ValidationException("Outdoor activity guidance cannot be empty.");
        }
    }

    public AQICategory getAqiCategory() { return aqiCategory; }
    public void setAqiCategory(AQICategory aqiCategory) { this.aqiCategory = aqiCategory; }

    public int getMinAqi() { return minAqi; }
    public void setMinAqi(int minAqi) { this.minAqi = minAqi; }

    public int getMaxAqi() { return maxAqi; }
    public void setMaxAqi(int maxAqi) { this.maxAqi = maxAqi; }

    public String getHeadline() { return headline; }
    public void setHeadline(String headline) { this.headline = headline; }

    public String getOutdoorActivity() { return outdoorActivity; }
    public void setOutdoorActivity(String outdoorActivity) { this.outdoorActivity = outdoorActivity; }

    public String getMaskGuidance() { return maskGuidance; }
    public void setMaskGuidance(String maskGuidance) { this.maskGuidance = maskGuidance; }

    public String getVentilationAdvice() { return ventilationAdvice; }
    public void setVentilationAdvice(String ventilationAdvice) { this.ventilationAdvice = ventilationAdvice; }

    public String getSensitiveGroupsAdvice() { return sensitiveGroupsAdvice; }
    public void setSensitiveGroupsAdvice(String sensitiveGroupsAdvice) { this.sensitiveGroupsAdvice = sensitiveGroupsAdvice; }

    public String getEnvironmentalAction() { return environmentalAction; }
    public void setEnvironmentalAction(String environmentalAction) { this.environmentalAction = environmentalAction; }

    public String getDisclaimer() { return disclaimer; }
    public void setDisclaimer(String disclaimer) { this.disclaimer = disclaimer; }

    public String getTriggerReason() { return triggerReason; }
    public void setTriggerReason(String triggerReason) { this.triggerReason = triggerReason; }

    public String getPollutantGuidance() { return pollutantGuidance; }
    public void setPollutantGuidance(String pollutantGuidance) { this.pollutantGuidance = pollutantGuidance; }
}
