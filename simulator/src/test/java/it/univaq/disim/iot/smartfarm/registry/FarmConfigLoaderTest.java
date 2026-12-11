package it.univaq.disim.iot.smartfarm.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FarmConfigLoaderTest {

    /** The real demo registry; tests run from the simulator folder, like the simulator itself. */
    private static final Path DEMO_FILE = Path.of("..", "config", "farm.json");

    /** Smallest valid registry: each test breaks one thing and expects the matching error. */
    private static final String VALID = """
            {
              "farm": {
                "id": "test-farm",
                "name": "Test farm",
                "location": { "lat": 42.0, "lon": 13.0 },
                "weatherStation": { "sensors": [ { "id": "weather-rain", "type": "rain" } ] }
              },
              "fields": [
                {
                  "id": "field-a",
                  "name": "Field A",
                  "crop": "tomato",
                  "areaHa": 1.0,
                  "location": { "lat": 42.1, "lon": 13.1 },
                  "sensors": [
                    { "id": "a-soil-moisture-20", "type": "soil_moisture", "depthCm": 20 },
                    { "id": "a-soil-ph", "type": "soil_ph" }
                  ]
                }
              ]
            }
            """;

    @TempDir
    Path tempDir;

    /** Writes the JSON to a temporary file and loads it through the real loader. */
    private FarmConfig loadJson(String json) throws IOException {
        Path file = tempDir.resolve("farm.json");
        Files.writeString(file, json);
        return FarmConfigLoader.load(file);
    }

    // ---------- the demo registry (US-03 acceptance criteria) ----------

    @Test
    void demoRegistryHasTheFourCropsAndAllSensors() throws IOException {
        FarmConfig config = FarmConfigLoader.load(DEMO_FILE);

        Set<String> crops = config.fields().stream().map(Field::crop).collect(Collectors.toSet());
        assertEquals(Set.of("tomato", "grapevine", "maize", "olive"), crops);
        assertEquals(4, config.fields().size());
        assertEquals(3, config.farm().weatherStation().sensors().size());
        assertEquals(31, config.sensorCount());
    }

    @Test
    void everyDemoFieldHasTwoSoilMoistureProbesAtDifferentDepths() throws IOException {
        FarmConfig config = FarmConfigLoader.load(DEMO_FILE);

        for (Field field : config.fields()) {
            List<Integer> depths = field.sensors().stream()
                    .filter(sensor -> sensor.type().equals("soil_moisture"))
                    .map(SensorDefinition::depthCm)
                    .toList();
            assertEquals(2, depths.size(), "probes in " + field.id());
            assertEquals(2, Set.copyOf(depths).size(), "distinct depths in " + field.id());
        }
    }

    // ---------- the minimal file is valid ----------

    @Test
    void minimalRegistryIsValid() throws IOException {
        FarmConfig config = loadJson(VALID);

        assertEquals("test-farm", config.farm().id());
        assertEquals(3, config.sensorCount());
    }

    // ---------- whole-file rules (FarmConfigLoader.validate) ----------

    @Test
    void duplicateSensorIdIsRejected() {
        String json = VALID.replace("\"a-soil-ph\"", "\"weather-rain\"");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> loadJson(json));
        assertTrue(e.getMessage().contains("Duplicate sensor id: weather-rain"), e.getMessage());
    }

    @Test
    void duplicateFieldIdIsRejected() throws IOException {
        FarmConfig valid = loadJson(VALID);
        Field field = valid.fields().get(0);
        FarmConfig twice = new FarmConfig(valid.farm(), List.of(field, field));

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> FarmConfigLoader.validate(twice));
        assertTrue(e.getMessage().contains("Duplicate field id: field-a"), e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = { "Tomato-ph", "tomato ph", "tomato/ph", "-tomato", "tomato-", "tomato--ph" })
    void idNotUsableInMqttTopicsIsRejected(String badId) {
        String json = VALID.replace("\"a-soil-ph\"", "\"" + badId + "\"");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> loadJson(json));
        assertTrue(e.getMessage().contains("Invalid sensor id"), e.getMessage());
    }

    @Test
    void soilMoistureProbeWithoutDepthIsRejected() {
        String json = VALID.replace(", \"depthCm\": 20", "");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> loadJson(json));
        assertTrue(e.getMessage().contains("must define depthCm"), e.getMessage());
    }

    // ---------- single-object rules (records and Jackson) ----------

    @Test
    void unknownKeyIsRejected() {
        String json = VALID.replace("\"areaHa\": 1.0,", "\"areaHa\": 1.0, \"colour\": \"red\",");

        IOException e = assertThrows(IOException.class, () -> loadJson(json));
        assertTrue(e.getMessage().contains("Unrecognized field \"colour\""), e.getMessage());
    }

    @Test
    void misspelledRequiredKeyIsRejected() {
        // The record is built before Jackson reports the unknown key, so the missing value is reported first.
        String json = VALID.replace("\"areaHa\"", "\"aeraHa\"");

        IOException e = assertThrows(IOException.class, () -> loadJson(json));
        assertTrue(e.getMessage().contains("areaHa missing or not positive"), e.getMessage());
    }

    @Test
    void latitudeOutOfRangeIsRejected() {
        String json = VALID.replace("\"lat\": 42.1", "\"lat\": 95.0");

        IOException e = assertThrows(IOException.class, () -> loadJson(json));
        assertTrue(e.getMessage().contains("out of range"), e.getMessage());
    }
}
