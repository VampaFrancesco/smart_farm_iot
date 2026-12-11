package it.univaq.disim.iot.smartfarm.registry;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.ObjectMapper;

/** Reads config/farm.json and checks the rules that span the whole file. */
public final class FarmConfigLoader {
    /** Ids usable in MQTT topics: lowercase letters and digits separated by single hyphens. */
    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
    private static final Pattern TYPE_PATTERN = Pattern.compile("[a-z0-9_]+");
    private static final String SOIL_MOISTURE = "soil_moisture";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private FarmConfigLoader() {
        // static methods only: not meant to be instantiated
    }

    /** Reads the file, builds the records (which validate themselves) and validates the whole. */
    public static FarmConfig load(Path path) throws IOException {
        FarmConfig config = MAPPER.readValue(path.toFile(), FarmConfig.class);
        validate(config);
        return config;
    }

    /** Whole-file rules: id format, uniqueness, probe depth. */
    static void validate(FarmConfig config) {
        checkId(config.farm().id(), "farm");

        Set<String> fieldIds = new HashSet<>();
        Set<String> sensorIds = new HashSet<>();

        for (SensorDefinition sensor : config.farm().weatherStation().sensors()){
            checkSensor(sensor, sensorIds);
        }
        for (Field field : config.fields()) {
            checkId(field.id(), "field");
            if (!fieldIds.add(field.id())) {
                throw new IllegalArgumentException("Duplicate field id: " + field.id());
            }
            for (SensorDefinition sensor : field.sensors()){
                checkSensor(sensor, sensorIds);
            }
        }
    }

    private static void checkSensor(SensorDefinition sensor, Set<String> seenIds) {
        checkId(sensor.id(), "sensor");
        if (!seenIds.add(sensor.id())) {
            throw new IllegalArgumentException("Duplicate sensor id: " + sensor.id());
        }
        if(!TYPE_PATTERN.matcher(sensor.type()).matches()) {
            throw new IllegalArgumentException("Invalid type for sensor " + sensor.id() + ": '" + sensor.type() + "' (allowed: lowercase letters, digits and _)");
        }
        if (SOIL_MOISTURE.equals(sensor.type()) && sensor.depthCm() == null) {
            throw new IllegalArgumentException("Soil moisture probe " + sensor.id() + " must define depthCm");
        }
    }

    private static void checkId(String id, String what) {
        if (!ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid " + what + " id: '" + id + "' (allowed: lowercase letters, digits and single hyphens)");
        }
    }
}