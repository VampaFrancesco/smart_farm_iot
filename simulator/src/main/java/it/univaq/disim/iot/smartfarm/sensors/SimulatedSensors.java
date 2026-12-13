package it.univaq.disim.iot.smartfarm.sensors;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

import it.univaq.disim.iot.smartfarm.registry.SensorDefinition;

/** Costruisce i generatori di misura usati dai sensori simulati. */
public final class SimulatedSensors {
    /** Riserva l'accesso ai metodi statici della classe. */
    private SimulatedSensors() {}

    /**
     * Seleziona un generatore basato sul tipo configurato nell'anagrafica.
     * Il generatore della neve consulta la temperatura dell'aria a ogni lettura.
     *
     * @param definition configurazione che specifica il tipo di sensore
     * @param airTemperatureC fonte dell'ultima temperatura dell'aria in gradi Celsius, usata per la neve
     * @return sensore il cui metodo {@code read()} genera una misura del tipo richiesto
     * @throws IllegalArgumentException se il tipo non è supportato dal simulatore
     */
    public static Sensor create(SensorDefinition definition, DoubleSupplier airTemperatureC) {
        return switch (definition.type()) {
            case "air_temperature", "soil_temperature" -> randomBetween(-0.5, 45.0);
            case "soil_moisture" -> randomBetween(15.0, 45.0);
            case "air_humidity" -> randomBetween(35.0, 95.0);
            case "soil_ph" -> randomBetween(5.5, 8.0);
            case "soil_salinity" -> randomBetween(0.2, 4.0);
            case "light_intensity" -> randomBetween(1000.0, 100000.0);
            case "air_quality" -> randomBetween(3.0, 45.0);
            case "rain" -> () -> ThreadLocalRandom.current().nextDouble() < 0.1
                    ? ThreadLocalRandom.current().nextDouble(0.1, 5.0) : 0.0;
            case "snow" -> () ->
                    (airTemperatureC.getAsDouble() <= 0.0 && ThreadLocalRandom.current().nextDouble() < 0.1)
                            ? ThreadLocalRandom.current().nextDouble(0.1, 5.0)
                            : 0.0;
            case "solar_radiation" -> randomBetween(0.0, 1000.0);
            case "wind_speed" -> randomBetween(0.0, 15.0);
            default -> throw new IllegalArgumentException(
                    "Unsupported type " + definition.type() + " for sensor " + definition.id());
        };
    }

    /**
     * Crea un sensore che estrae un valore uniforme a ogni lettura e lo arrotonda
     * a due decimali con la modalità {@link RoundingMode#HALF_UP}.
     *
     * @param min estremo inferiore incluso prima dell'arrotondamento
     * @param max estremo superiore escluso prima dell'arrotondamento
     * @return sensore che estrae e arrotonda il valore quando viene letto
     */
    private static Sensor randomBetween(double min, double max) {
        return () -> BigDecimal.valueOf(ThreadLocalRandom.current().nextDouble(min, max))
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
