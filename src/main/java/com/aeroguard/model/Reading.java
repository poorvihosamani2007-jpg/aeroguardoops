package com.aeroguard.model;

import com.aeroguard.abstractclasses.BaseEntity;
import com.aeroguard.enums.AQICategory;
import com.aeroguard.enums.DataSourceType;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.exceptions.InvalidReadingException;

import java.time.LocalDateTime;

/**
 * Domain model capturing a multi-pollutant air quality and meteorological observation.
 */
public class Reading extends BaseEntity {

    private int stationId;
    private String stationName;
    private String stationCode;
    private Integer sensorId;
    private String sensorCode;

    private double pm25;
    private double pm10;
    private double no2;
    private double so2;
    private double co;
    private double o3;
    private double temperature;
    private double humidity;

    private int aqiValue;
    private AQICategory aqiCategory;
    private PollutantType dominantPollutant;
    private DataSourceType dataSource;
    private String recordedBy;
    private LocalDateTime recordedAt;

    public Reading() {
        super();
        this.dataSource = DataSourceType.MANUAL;
        this.recordedBy = "System";
        this.recordedAt = LocalDateTime.now();
    }

    public Reading(int stationId, Integer sensorId, double pm25, double pm10, double no2,
                   double so2, double co, double o3, double temperature, double humidity,
                   DataSourceType dataSource, String recordedBy, LocalDateTime recordedAt) {
        this(0, stationId, sensorId, pm25, pm10, no2, so2, co, o3, temperature, humidity,
                0, AQICategory.GOOD, PollutantType.PM2_5, dataSource, recordedBy, recordedAt,
                LocalDateTime.now(), LocalDateTime.now());
    }

    public Reading(int id, int stationId, Integer sensorId, double pm25, double pm10, double no2,
                   double so2, double co, double o3, double temperature, double humidity,
                   int aqiValue, AQICategory aqiCategory, PollutantType dominantPollutant,
                   DataSourceType dataSource, String recordedBy, LocalDateTime recordedAt,
                   LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, createdAt, updatedAt);
        this.stationId = stationId;
        this.sensorId = sensorId;
        this.pm25 = pm25;
        this.pm10 = pm10;
        this.no2 = no2;
        this.so2 = so2;
        this.co = co;
        this.o3 = o3;
        this.temperature = temperature;
        this.humidity = humidity;
        this.aqiValue = aqiValue;
        this.aqiCategory = aqiCategory != null ? aqiCategory : AQICategory.fromAqi(aqiValue);
        this.dominantPollutant = dominantPollutant != null ? dominantPollutant : PollutantType.PM2_5;
        this.dataSource = dataSource != null ? dataSource : DataSourceType.MANUAL;
        this.recordedBy = (recordedBy == null || recordedBy.isBlank()) ? "System" : recordedBy;
        this.recordedAt = recordedAt != null ? recordedAt : LocalDateTime.now();
    }

    public double getConcentrationFor(PollutantType pollutant) {
        return switch (pollutant) {
            case PM2_5 -> pm25;
            case PM10 -> pm10;
            case NO2 -> no2;
            case SO2 -> so2;
            case CO -> co;
            case O3 -> o3;
        };
    }

    @Override
    public void validate() throws InvalidReadingException {
        if (stationId <= 0) {
            throw new InvalidReadingException("A valid monitoring station must be selected.");
        }
        validatePollutant(PollutantType.PM2_5, pm25);
        validatePollutant(PollutantType.PM10, pm10);
        validatePollutant(PollutantType.NO2, no2);
        validatePollutant(PollutantType.SO2, so2);
        validatePollutant(PollutantType.CO, co);
        validatePollutant(PollutantType.O3, o3);

        if (!Double.isFinite(temperature) || temperature < -50.0 || temperature > 70.0) {
            throw new InvalidReadingException("Temperature must be between -50 C and 70 C.");
        }
        if (!Double.isFinite(humidity) || humidity < 0.0 || humidity > 100.0) {
            throw new InvalidReadingException("Humidity must be between 0% and 100%.");
        }
        if (recordedAt != null && recordedAt.isAfter(LocalDateTime.now().plusHours(24))) {
            throw new InvalidReadingException("Reading timestamp cannot be more than 24 hours in the future.");
        }
    }

    private void validatePollutant(PollutantType type, double value) throws InvalidReadingException {
        if (!Double.isFinite(value)) {
            throw new InvalidReadingException(type.getDisplayName() + " must be a valid finite number.");
        }
        if (value < 0.0) {
            throw new InvalidReadingException(type.getDisplayName() + " cannot be negative.");
        }
        if (value > type.getMaxValidConcentration()) {
            throw new InvalidReadingException(type.getDisplayName() + " cannot exceed "
                    + type.getMaxValidConcentration() + " " + type.getUnit() + ".");
        }
    }

    public int getStationId() { return stationId; }
    public void setStationId(int stationId) { this.stationId = stationId; }

    public String getStationName() { return stationName; }
    public void setStationName(String stationName) { this.stationName = stationName; }

    public String getStationCode() { return stationCode; }
    public void setStationCode(String stationCode) { this.stationCode = stationCode; }

    public Integer getSensorId() { return sensorId; }
    public void setSensorId(Integer sensorId) { this.sensorId = sensorId; }

    public String getSensorCode() { return sensorCode; }
    public void setSensorCode(String sensorCode) { this.sensorCode = sensorCode; }

    public double getPm25() { return pm25; }
    public void setPm25(double pm25) { this.pm25 = pm25; }

    public double getPm10() { return pm10; }
    public void setPm10(double pm10) { this.pm10 = pm10; }

    public double getNo2() { return no2; }
    public void setNo2(double no2) { this.no2 = no2; }

    public double getSo2() { return so2; }
    public void setSo2(double so2) { this.so2 = so2; }

    public double getCo() { return co; }
    public void setCo(double co) { this.co = co; }

    public double getO3() { return o3; }
    public void setO3(double o3) { this.o3 = o3; }

    public double getTemperature() { return temperature; }
    public void setTemperature(double temperature) { this.temperature = temperature; }

    public double getHumidity() { return humidity; }
    public void setHumidity(double humidity) { this.humidity = humidity; }

    public int getAqiValue() { return aqiValue; }
    public void setAqiValue(int aqiValue) { this.aqiValue = aqiValue; }

    public AQICategory getAqiCategory() { return aqiCategory; }
    public void setAqiCategory(AQICategory aqiCategory) { this.aqiCategory = aqiCategory; }

    public PollutantType getDominantPollutant() { return dominantPollutant; }
    public void setDominantPollutant(PollutantType dominantPollutant) { this.dominantPollutant = dominantPollutant; }

    public DataSourceType getDataSource() { return dataSource; }
    public void setDataSource(DataSourceType dataSource) { this.dataSource = dataSource; }

    public String getRecordedBy() { return recordedBy; }
    public void setRecordedBy(String recordedBy) { this.recordedBy = recordedBy; }

    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
}
