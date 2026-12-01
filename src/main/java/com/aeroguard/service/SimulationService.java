package com.aeroguard.service;

import com.aeroguard.abstractclasses.BaseSensor;
import com.aeroguard.enums.DataSourceType;
import com.aeroguard.enums.PollutantType;
import com.aeroguard.enums.SensorStatus;
import com.aeroguard.enums.SimulationScenario;
import com.aeroguard.enums.StationStatus;
import com.aeroguard.model.AQIAlert;
import com.aeroguard.model.Reading;
import com.aeroguard.model.SensorFactory;
import com.aeroguard.model.Station;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Multithreaded background sensor simulator using ScheduledExecutorService.
 * Demonstrates runtime polymorphism by invoking BaseSensor.simulateConcentration(scenario, zone)
 * across concrete PM25Sensor, PM10Sensor, NO2Sensor, SO2Sensor, COSensor, and O3Sensor instances.
 * Persists readings to the database tagged as DataSourceType.SIMULATED and triggers AQI + Alert evaluation.
 */
public class SimulationService {

    public interface SimulationListener {
        void onReadingGenerated(Station station, Reading reading, AQIAlert alert, int sessionCount);

        void onSimulationStopped(String reason);

        void onSimulationError(String errorMessage);
    }

    private static final AtomicInteger TOTAL_SIMULATED_GLOBAL = new AtomicInteger(0);

    private final StationService stationService;
    private final SensorService sensorService;
    private final ReadingService readingService;

    private final ScheduledExecutorService scheduler;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger sessionGeneratedCount = new AtomicInteger(0);
    private final CopyOnWriteArrayList<SimulationListener> listeners = new CopyOnWriteArrayList<>();

    private volatile ScheduledFuture<?> activeTask;
    private volatile SimulationScenario currentScenario = SimulationScenario.NORMAL;
    private volatile Integer targetStationId = null;
    private volatile int intervalSec = 6;
    private volatile int maxTicks = 0; // 0 = continuous until stopped
    private final AtomicInteger currentRunTicks = new AtomicInteger(0);

    public SimulationService(StationService stationService, SensorService sensorService,
                             ReadingService readingService) {
        this.stationService = stationService;
        this.sensorService = sensorService;
        this.readingService = readingService;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "AeroGuard-Sensor-Simulator");
            t.setDaemon(true);
            return t;
        });
    }

    public static int getTotalSimulatedGlobal() {
        return TOTAL_SIMULATED_GLOBAL.get();
    }

    public void addListener(SimulationListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(SimulationListener listener) {
        listeners.remove(listener);
    }

    public synchronized void start(SimulationScenario scenario, Integer stationId,
                                   int intervalSeconds, int maxReadingsToGenerate) {
        if (running.get()) {
            stop();
        }
        this.currentScenario = scenario != null ? scenario : SimulationScenario.NORMAL;
        this.targetStationId = (stationId != null && stationId > 0) ? stationId : null;
        this.intervalSec = Math.max(2, Math.min(60, intervalSeconds));
        this.maxTicks = Math.max(0, maxReadingsToGenerate);
        this.currentRunTicks.set(0);
        this.running.set(true);

        this.activeTask = scheduler.scheduleAtFixedRate(
                this::executeTickSafely,
                0,
                this.intervalSec,
                TimeUnit.SECONDS
        );
    }

    public synchronized void stop() {
        boolean wasRunning = running.getAndSet(false);
        if (activeTask != null) {
            activeTask.cancel(false);
            activeTask = null;
        }
        if (wasRunning) {
            for (SimulationListener l : listeners) {
                l.onSimulationStopped("Simulation stopped.");
            }
        }
    }

    public ReadingService.RecordedOutcome generateSingleReadingNow(SimulationScenario scenario, Integer stationId)
            throws Exception {
        SimulationScenario effScenario = scenario != null ? scenario : SimulationScenario.NORMAL;
        return performSimulationStep(effScenario, stationId);
    }

    public void triggerSingleAsync(SimulationScenario scenario, Integer stationId) {
        scheduler.execute(() -> {
            try {
                performSimulationStep(scenario != null ? scenario : SimulationScenario.NORMAL, stationId);
            } catch (Exception e) {
                for (SimulationListener l : listeners) {
                    l.onSimulationError("Manual simulation burst failed: " + e.getMessage());
                }
            }
        });
    }

    public void shutdown() {
        stop();
        scheduler.shutdownNow();
    }

    public boolean isRunning() { return running.get(); }
    public SimulationScenario getCurrentScenario() { return currentScenario; }
    public int getIntervalSec() { return intervalSec; }
    public int getSessionGeneratedCount() { return sessionGeneratedCount.get(); }

    private void executeTickSafely() {
        if (!running.get()) return;
        try {
            performSimulationStep(currentScenario, targetStationId);
            int ticks = currentRunTicks.incrementAndGet();
            if (maxTicks > 0 && ticks >= maxTicks) {
                running.set(false);
                if (activeTask != null) {
                    activeTask.cancel(false);
                    activeTask = null;
                }
                for (SimulationListener l : listeners) {
                    l.onSimulationStopped("Completed configured batch of " + maxTicks + " simulated reading(s).");
                }
            }
        } catch (Exception e) {
            for (SimulationListener l : listeners) {
                l.onSimulationError("Simulation tick failed: " + e.getMessage());
            }
        }
    }

    private ReadingService.RecordedOutcome performSimulationStep(SimulationScenario scenario, Integer stationId)
            throws Exception {
        List<Station> allStations = stationService.getAllStations();
        if (allStations.isEmpty()) {
            throw new IllegalStateException("No monitoring stations found in database to simulate.");
        }

        Station selectedStation;
        if (stationId != null && stationId > 0) {
            selectedStation = allStations.stream()
                    .filter(s -> s.getId() == stationId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Selected station #" + stationId + " not found."));
        } else {
            List<Station> online = allStations.stream()
                    .filter(s -> s.getStatus() == StationStatus.ONLINE)
                    .toList();
            List<Station> pool = online.isEmpty() ? allStations : online;
            selectedStation = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        }

        List<BaseSensor> stationSensors = sensorService.getSensorsByStation(selectedStation.getId());
        Map<PollutantType, Double> values = new EnumMap<>(PollutantType.class);
        Integer primarySensorId = null;

        // Runtime polymorphism: invoke concrete BaseSensor subclass simulateConcentration()
        for (BaseSensor sensor : stationSensors) {
            if (sensor.getStatus() == SensorStatus.ONLINE || sensor.getStatus() == SensorStatus.CALIBRATING) {
                if (primarySensorId == null) {
                    primarySensorId = sensor.getId();
                }
                PollutantType primary = sensor.getPrimaryPollutant();
                if (primary != null) {
                    values.put(primary, sensor.simulateConcentration(scenario, selectedStation.getZone()));
                }
            }
        }

        // Fill remaining criteria pollutants polymorphically via SensorFactory virtual subclasses
        for (PollutantType pollutant : PollutantType.values()) {
            if (!values.containsKey(pollutant)) {
                BaseSensor virtualSensor = SensorFactory.createVirtual(selectedStation.getId(), pollutant);
                values.put(pollutant, virtualSensor.simulateConcentration(scenario, selectedStation.getZone()));
            }
        }

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double temp = Math.round(rng.nextDouble(21.5, 33.8) * 10.0) / 10.0;
        double humidity = Math.round(rng.nextDouble(42.0, 78.0) * 10.0) / 10.0;

        Reading reading = new Reading(
                selectedStation.getId(),
                primarySensorId,
                values.get(PollutantType.PM2_5),
                values.get(PollutantType.PM10),
                values.get(PollutantType.NO2),
                values.get(PollutantType.SO2),
                values.get(PollutantType.CO),
                values.get(PollutantType.O3),
                temp,
                humidity,
                DataSourceType.SIMULATED,
                "Sensor Simulator (" + scenario.name() + ")",
                LocalDateTime.now()
        );

        ReadingService.RecordedOutcome outcome = readingService.recordReading(reading, false);
        int count = sessionGeneratedCount.incrementAndGet();
        TOTAL_SIMULATED_GLOBAL.incrementAndGet();

        AQIAlert alert = outcome.getTriggeredAlert().orElse(null);
        for (SimulationListener listener : listeners) {
            listener.onReadingGenerated(selectedStation, outcome.getReading(), alert, count);
        }
        return outcome;
    }
}
