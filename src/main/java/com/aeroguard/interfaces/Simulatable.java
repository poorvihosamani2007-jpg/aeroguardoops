package com.aeroguard.interfaces;

import com.aeroguard.enums.SimulationScenario;

/**
 * Contract for hardware sensor models capable of producing realistic simulated measurements.
 */
public interface Simulatable {

    double simulateConcentration(SimulationScenario scenario, String stationZone);
}
