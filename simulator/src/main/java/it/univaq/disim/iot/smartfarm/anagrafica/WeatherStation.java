package it.univaq.disim.iot.smartfarm.anagrafica;

import java.util.List;

/** Farm weather station: its sensors do not belong to any field. */
public record WeatherStation(List<SensorDefinition> sensors) {
    public WeatherStation {
        if (sensors == null || sensors.isEmpty()) {
            throw new IllegalArgumentException("WeatherStation sensors cannot be null or empty");
        }
        sensors = List.copyOf(sensors);
    }
}
