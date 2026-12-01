package com.aeroguard.service;

import com.aeroguard.dao.AuditLogDAO;
import com.aeroguard.dao.StationDAO;
import com.aeroguard.enums.StationStatus;
import com.aeroguard.exceptions.AeroGuardException;
import com.aeroguard.exceptions.DatabaseOperationException;
import com.aeroguard.exceptions.ValidationException;
import com.aeroguard.model.Station;

import java.util.List;
import java.util.Optional;

/**
 * Business logic service for Monitoring Stations CRUD, search/filtering, and validation.
 */
public class StationService {

    private final StationDAO stationDAO;
    private final AuditLogDAO auditLogDAO;
    private final AuthService authService;

    public StationService(StationDAO stationDAO, AuditLogDAO auditLogDAO, AuthService authService) {
        this.stationDAO = stationDAO;
        this.auditLogDAO = auditLogDAO;
        this.authService = authService;
    }

    public List<Station> getAllStations() throws DatabaseOperationException {
        return stationDAO.findAll();
    }

    public List<Station> searchStations(String keyword, StationStatus status) throws DatabaseOperationException {
        return stationDAO.findFiltered(keyword, status);
    }

    public Optional<Station> getStationById(int id) throws DatabaseOperationException {
        return stationDAO.findById(id);
    }

    public Station createStation(Station station) throws AeroGuardException {
        authService.requireWriteAccess();
        station.validate();
        station.setStationCode(station.getStationCode().trim().toUpperCase());

        if (stationDAO.findByCode(station.getStationCode()).isPresent()) {
            throw new ValidationException("A station with code '" + station.getStationCode() + "' already exists.");
        }

        Station saved = stationDAO.save(station);
        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "CREATE_STATION", "STATION", String.valueOf(saved.getId()),
                "Created station " + saved.getStationCode() + " (" + saved.getName() + ")");
        return saved;
    }

    public Station updateStation(Station station) throws AeroGuardException {
        authService.requireWriteAccess();
        if (station.getId() <= 0) {
            throw new ValidationException("Valid station ID is required for update.");
        }
        station.validate();
        station.setStationCode(station.getStationCode().trim().toUpperCase());

        Optional<Station> existing = stationDAO.findByCode(station.getStationCode());
        if (existing.isPresent() && existing.get().getId() != station.getId()) {
            throw new ValidationException("Station code '" + station.getStationCode() + "' is already used by another station.");
        }

        boolean ok = stationDAO.update(station);
        if (!ok) {
            throw new ValidationException("Station #" + station.getId() + " no longer exists.");
        }
        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "UPDATE_STATION", "STATION", String.valueOf(station.getId()),
                "Updated station " + station.getStationCode() + " (" + station.getStatus() + ")");
        return stationDAO.findById(station.getId()).orElse(station);
    }

    public void deleteStation(int stationId) throws AeroGuardException {
        authService.requireWriteAccess();
        Optional<Station> existing = stationDAO.findById(stationId);
        if (existing.isEmpty()) {
            throw new ValidationException("Station #" + stationId + " was not found.");
        }
        stationDAO.deleteById(stationId);
        auditLogDAO.log(authService.getActorUsername(), authService.getActorRole(),
                "DELETE_STATION", "STATION", String.valueOf(stationId),
                "Deleted station " + existing.get().getStationCode() + " (" + existing.get().getName() + ")");
    }
}
