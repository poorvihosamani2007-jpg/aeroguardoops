package com.aeroguard.model;

import com.aeroguard.abstractclasses.BaseEntity;
import com.aeroguard.enums.StationStatus;
import com.aeroguard.exceptions.ValidationException;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Domain model representing a physical Air Quality Monitoring Station (CAAQMS).
 */
public class Station extends BaseEntity {

    private String stationCode;
    private String name;
    private String area;
    private String zone;
    private String city;
    private double latitude;
    private double longitude;
    private StationStatus status;
    private LocalDate installationDate;
    private String description;

    // Derived live metadata (populated by queries)
    private int sensorCount;
    private int readingCount;
    private Integer latestAqi;
    private String latestCategory;

    public Station() {
        super();
        this.city = "Bengaluru";
        this.status = StationStatus.ONLINE;
        this.installationDate = LocalDate.now();
    }

    public Station(String stationCode, String name, String area, String zone, String city,
                   double latitude, double longitude, StationStatus status,
                   LocalDate installationDate, String description) {
        this(0, stationCode, name, area, zone, city, latitude, longitude, status,
                installationDate, description, LocalDateTime.now(), LocalDateTime.now());
    }

    public Station(int id, String stationCode, String name, String area, String zone, String city,
                   double latitude, double longitude, StationStatus status,
                   LocalDate installationDate, String description,
                   LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, createdAt, updatedAt);
        this.stationCode = stationCode;
        this.name = name;
        this.area = area;
        this.zone = zone;
        this.city = (city == null || city.isBlank()) ? "Bengaluru" : city;
        this.latitude = latitude;
        this.longitude = longitude;
        this.status = status != null ? status : StationStatus.ONLINE;
        this.installationDate = installationDate != null ? installationDate : LocalDate.now();
        this.description = description;
    }

    @Override
    public void validate() throws ValidationException {
        if (stationCode == null || stationCode.isBlank() || stationCode.length() > 32) {
            throw new ValidationException("Station code is required (max 32 characters).");
        }
        if (name == null || name.isBlank() || name.length() > 120) {
            throw new ValidationException("Station name is required (max 120 characters).");
        }
        if (area == null || area.isBlank() || area.length() > 120) {
            throw new ValidationException("Station area/locality is required.");
        }
        if (zone == null || zone.isBlank() || zone.length() > 80) {
            throw new ValidationException("Station zone/classification is required.");
        }
        if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new ValidationException("Latitude must be between -90.0 and 90.0.");
        }
        if (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new ValidationException("Longitude must be between -180.0 and 180.0.");
        }
        if (status == null) {
            throw new ValidationException("Station operational status is required.");
        }
        if (installationDate == null) {
            throw new ValidationException("Installation date is required.");
        }
    }

    public String getStationCode() { return stationCode; }
    public void setStationCode(String stationCode) { this.stationCode = stationCode; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getArea() { return area; }
    public void setArea(String area) { this.area = area; }

    public String getZone() { return zone; }
    public void setZone(String zone) { this.zone = zone; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public StationStatus getStatus() { return status; }
    public void setStatus(StationStatus status) { this.status = status; }

    public LocalDate getInstallationDate() { return installationDate; }
    public void setInstallationDate(LocalDate installationDate) { this.installationDate = installationDate; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public int getSensorCount() { return sensorCount; }
    public void setSensorCount(int sensorCount) { this.sensorCount = sensorCount; }

    public int getReadingCount() { return readingCount; }
    public void setReadingCount(int readingCount) { this.readingCount = readingCount; }

    public Integer getLatestAqi() { return latestAqi; }
    public void setLatestAqi(Integer latestAqi) { this.latestAqi = latestAqi; }

    public String getLatestCategory() { return latestCategory; }
    public void setLatestCategory(String latestCategory) { this.latestCategory = latestCategory; }

    @Override
    public String toString() {
        return stationCode + " — " + name;
    }
}
