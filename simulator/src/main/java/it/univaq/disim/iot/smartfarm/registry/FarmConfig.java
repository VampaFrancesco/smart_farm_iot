package it.univaq.disim.iot.smartfarm.registry;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Anagrafica restituita da Node-RED per una singola azienda.
 *
 * @param farm azienda con la sua stazione meteo
 * @param fields lista immutabile degli appezzamenti e dei loro sensori
 */
public record FarmConfig(Farm farm, List<Field> fields) {

    /**
     * Crea una copia dell'elenco dei campi e controlla l'unicità degli ID.
     * Gli ID dei sensori sono univoci anche tra i campi e la stazione meteo.
     *
     * @param farm azienda da simulare
     * @param fields appezzamenti appartenenti all'azienda
     * @throws IllegalArgumentException se manca l'azienda o la lista dei campi, oppure se un ID è duplicato
     * @throws NullPointerException se la lista contiene un campo nullo
     */
    public FarmConfig {
        if (farm == null) {
            throw new IllegalArgumentException("farm section missing");
        }
        if (fields == null) {
            throw new IllegalArgumentException("Fields are missing");
        }
        fields = List.copyOf(fields);
        Set<String> fieldIds = new HashSet<>();
        Set<String> sensorIds = new HashSet<>();
        checkSensorIds(farm.weatherStation().sensors(), sensorIds);
        for (Field field : fields) {
            if (!fieldIds.add(field.id())) {
                throw new IllegalArgumentException("Duplicate field id: " + field.id());
            }
            checkSensorIds(field.sensors(), sensorIds);
        }
    }

    /**
     * Registra gli ID dei sensori di un campo o della stazione nell'insieme condiviso.
     *
     * @param sensors sensori da verificare
     * @param sensorIds insieme mutabile degli ID già incontrati nell'anagrafica
     * @throws IllegalArgumentException se un ID compare più di una volta
     */
    private static void checkSensorIds(List<SensorDefinition> sensors, Set<String> sensorIds) {
        for (SensorDefinition sensor : sensors) {
            if (!sensorIds.add(sensor.id())) {
                throw new IllegalArgumentException("Duplicate sensor id: " + sensor.id());
            }
        }
    }

    /**
     * Conta insieme i sensori dei campi e quelli della stazione meteo.
     *
     * @return numero totale di sensori configurati per l'azienda
     */
    public int sensorCount() {
        int count = farm.weatherStation().sensors().size();
        for (Field field : fields) {
            count += field.sensors().size();
        }
        return count;
    }
}
