package it.univaq.disim.iot.smartfarm.registry;

import java.util.List;

/**
 * Stazione meteo associata all'azienda e condivisa dai suoi appezzamenti.
 *
 * @param sensors lista immutabile dei sensori meteo
 */
public record WeatherStation(List<SensorDefinition> sensors) {
    /**
     * Fa una copia della lista dei sensori della stazione.
     *
     * @param sensors elenco dei sensori, anche se vuoto
     * @throws IllegalArgumentException se manca l'elenco
     * @throws NullPointerException se l'elenco contiene un sensore nullo
     */
    public WeatherStation {
        if (sensors == null) {
            throw new IllegalArgumentException("Weather station sensors are missing");
        }
        sensors = List.copyOf(sensors);
    }
}
