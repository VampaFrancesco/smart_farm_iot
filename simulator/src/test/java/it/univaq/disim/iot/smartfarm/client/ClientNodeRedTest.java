package it.univaq.disim.iot.smartfarm.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import it.univaq.disim.iot.smartfarm.registry.FarmConfig;
import it.univaq.disim.iot.smartfarm.registry.SensorDefinition;

/** Verifica la conversione e la validazione delle risposte dell'API di anagrafica. */
class ClientNodeRedTest {
    private static final String REGISTRY = """
            {
              "farm": {
                "id": 1,
                "name": "Smart Farm Demo",
                "weatherStation": {
                  "sensors": [
                    {"id":"weather-rain","type":"rain","unit":"mm","depthCm":null,"samplingIntervalSeconds":10}
                  ]
                }
              },
              "fields": [{
                "id":"field-tomato","name":"Campo di pomodori","crop":"tomato","areaHa":1.2,
                "location":{"lat":42.3512,"lon":13.4021},
                "sensors":[
                  {"id":"tomato-soil-moisture-20","type":"soil_moisture","unit":"%","depthCm":20.5,
                   "samplingIntervalSeconds":5}
                ]
              }]
            }
            """;

    /**
     * Controlla che la risposta conservi i dati dei sensori di campo e meteo.
     *
     * @throws IOException se la risposta valida non può essere deserializzata
     */
    @Test
    void loadsFieldAndWeatherSensorsFromTheRegistryResponse() throws IOException {
        FarmConfig registry = ClientNodeRed.decodeRegistry(REGISTRY, 1);
        assertEquals(2, registry.sensorCount());
        assertEquals("tomato", registry.fields().getFirst().crop());
        SensorDefinition probe = registry.fields().getFirst().sensors().getFirst();
        assertEquals("%", probe.unit());
        assertEquals(20.5, probe.depthCm());
        assertEquals(5, probe.samplingIntervalSeconds());
        SensorDefinition weather = registry.farm().weatherStation().sensors().getFirst();
        assertNull(weather.depthCm());
        assertEquals(10, weather.samplingIntervalSeconds());
    }

    /** Verifica che il client rifiuti una risposta relativa a un'altra azienda. */
    @Test
    void rejectsAResponseForAnotherFarm() {
        assertThrows(IOException.class, () -> ClientNodeRed.decodeRegistry(REGISTRY, 42));
    }

    /**
     * Verifica che il client rifiuti gli identificativi incompatibili con i topic.
     *
     * @param invalidId identificativo di prova che deve essere rifiutato
     */
    @ParameterizedTest
    @ValueSource(strings = {"tomato soil probe", "tomato/soil/probe", "Tomato", "tomato--soil"})
    void rejectsAnIdThatCannotBeUsedInATopic(String invalidId) {
        assertInvalid(REGISTRY.replace("tomato-soil-moisture-20", invalidId), "Invalid sensor id");
    }

    /** Verifica l'unicità degli ID tra sensori di campo e sensori meteo. */
    @Test
    void rejectsDuplicateSensorIdsAcrossWeatherAndFields() {
        assertInvalid(REGISTRY.replace("tomato-soil-moisture-20", "weather-rain"), "Duplicate sensor id");
    }

    /** Verifica i controlli sulla profondità della sonda e sull'intervallo di campionamento. */
    @Test
    void rejectsMissingDepthAndInvalidPeriod() {
        assertInvalid(REGISTRY.replace("20.5", "null"), "must define depthCm");
        assertInvalid(REGISTRY.replace("\"samplingIntervalSeconds\":5", "\"samplingIntervalSeconds\":0"),
                "Sampling interval");
    }

    /** Verifica che una latitudine fuori intervallo renda invalida la risposta. */
    @Test
    void rejectsAnInvalidLocation() {
        assertInvalid(REGISTRY.replace("42.3512", "95.0"), "out of range");
    }

    /**
     * Verifica che il client possa caricare l'anagrafica di un'azienda appena creata.
     *
     * @throws IOException se la risposta valida non può essere deserializzata
     */
    @Test
    void acceptsAnExistingFarmWithoutSensorsForTheCallerToHandle() throws IOException {
        String response = """
                {"farm":{"id":1,"name":"New farm","weatherStation":{"sensors":[]}},"fields":[]}
                """;
        assertEquals(List.of(), ClientNodeRed.decodeRegistry(response, 1).fields());
        assertEquals(0, ClientNodeRed.decodeRegistry(response, 1).sensorCount());
    }

    /**
     * Controlla sia il rifiuto della risposta sia il motivo dell'errore.
     *
     * @param response risposta JSON invalida
     * @param detail frammento atteso nel messaggio di errore
     */
    private static void assertInvalid(String response, String detail) {
        IOException error = assertThrows(IOException.class, () -> ClientNodeRed.decodeRegistry(response, 1));
        assertTrue(error.getMessage().contains(detail), error.getMessage());
    }
}
