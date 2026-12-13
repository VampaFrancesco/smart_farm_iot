package it.univaq.disim.iot.smartfarm.registry;

import java.util.List;

/**
 * Appezzamento dell'azienda con i sensori associati.
 *
 * @param id ID del campo usato nei topic MQTT
 * @param name nome leggibile del campo
 * @param crop nome della coltura
 * @param areaHa superficie in ettari, oppure {@code null} se assente
 * @param location coordinate del campo, oppure {@code null} se assenti
 * @param sensors lista immutabile dei sensori del campo
 */
public record Field(String id, String name, String crop, Double areaHa, Location location, List<SensorDefinition> sensors) {
    /**
     * Verifica i dati del campo e copia la lista dei sensori.
     *
     * @param id identificativo utilizzabile in un topic MQTT
     * @param name nome non vuoto del campo
     * @param crop coltura non vuota
     * @param areaHa superficie positiva, se specificata
     * @param location coordinate facoltative
     * @param sensors sensori associati al campo, anche se la lista è vuota
     * @throws IllegalArgumentException se l'ID, il nome, la coltura o la superficie sono invalidi,
     *         oppure se manca la lista dei sensori
     * @throws NullPointerException se la lista contiene un sensore nullo
     */
    public Field {
        if (id == null || !id.matches("[a-z0-9]+(-[a-z0-9]+)*") || id.equals("weather")) {
            throw new IllegalArgumentException("Invalid field id: " + id);
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Field name cannot be null or blank for field " + id);
        }
        if (crop == null || crop.isBlank()) {
            throw new IllegalArgumentException("Field crop cannot be null or blank for field " + id);
        }
        if (areaHa != null && (!Double.isFinite(areaHa) || areaHa <= 0)) {
            throw new IllegalArgumentException("Field areaHa must be positive for field " + id);
        }
        if (sensors == null) {
            throw new IllegalArgumentException("Field sensors are missing for field " + id);
        }
        sensors = List.copyOf(sensors);
    }
}
