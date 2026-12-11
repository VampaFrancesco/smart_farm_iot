package it.univaq.disim.iot.smartfarm.registry;

import java.util.List;

/** Full content of config/farm.json. */
public record FarmConfig(Farm farm, List<Field> fields) {

    public FarmConfig {
        if (farm == null) {
            throw new IllegalArgumentException("farm section missing");
        }
        if (fields == null || fields.isEmpty()) {
            throw new IllegalArgumentException("no fields defined in fields");
        }
        fields = List.copyOf(fields);
    }

    /** Total number of sensors: weather station plus every field. */
    public int sensorCount() {
        int count = farm.weatherStation().sensors().size();
        for (Field field : fields) {
            count += field.sensors().size();
        }
        return count;
    }
}