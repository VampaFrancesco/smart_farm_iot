package it.univaq.disim.iot.smartfarm.registry;

import java.util.List;

public record Field(String id, String name, String crop, Double areaHa, Location location, List<SensorDefinition> sensors) {
    public Field {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Field id cannot be null or blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Field name cannot be null or blank for field " + id);
        }
        if (crop == null || crop.isBlank()) {
            throw new IllegalArgumentException("Field crop cannot be null or blank for field " + id);
        }
        if (areaHa == null || areaHa <= 0) {
            throw new IllegalArgumentException("Field areaHa missing or not positive for field " + id);
        }
        if (location == null) {
            throw new IllegalArgumentException("Field location cannot be null for field " + id);
        }
        if (sensors == null || sensors.isEmpty()) {
            throw new IllegalArgumentException("Field sensors cannot be null or empty for field " + id);
        }
        sensors = List.copyOf(sensors);
    }
}
