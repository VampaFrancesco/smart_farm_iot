package it.univaq.disim.iot.smartfarm.registry;

/**
 * Configurazione di un sensore letta dall'anagrafica prima della simulazione.
 *
 * @param id ID univoco del sensore usato nei topic MQTT
 * @param type tipo di misura che determina il generatore da usare
 * @param unit unità di misura pubblicata con le letture
 * @param depthCm profondità della sonda in centimetri, oppure {@code null} se non applicabile
 * @param samplingIntervalSeconds intervallo fra due letture, in secondi
 */
public record SensorDefinition(String id, String type, String unit, Double depthCm,
        int samplingIntervalSeconds) {

    /**
     * Verifica i dati necessari per costruire il topic e pianificare le letture.
     * Le sonde di umidità del terreno richiedono una profondità.
     *
     * @param id identificativo utilizzabile in un topic MQTT
     * @param type tipo della misura
     * @param unit unità di misura non vuota
     * @param depthCm profondità positiva, quando specificata
     * @param samplingIntervalSeconds intervallo positivo, in secondi
     * @throws IllegalArgumentException se un valore è mancante, malformato o fuori dai limiti previsti
     */
    public SensorDefinition {
        if (id == null || !id.matches("[a-z0-9]+(-[a-z0-9]+)*")) {
            throw new IllegalArgumentException("Invalid sensor id: " + id);
        }
        if (type == null || !type.matches("[a-z0-9_]+")) {
            throw new IllegalArgumentException("Invalid type for sensor " + id + ": " + type);
        }
        if (unit == null || unit.isBlank()) {
            throw new IllegalArgumentException("Unit is missing for sensor " + id);
        }
        if (depthCm != null && (!Double.isFinite(depthCm) || depthCm <= 0)) {
            throw new IllegalArgumentException("Depth must be positive for sensor " + id);
        }
        if ("soil_moisture".equals(type) && depthCm == null) {
            throw new IllegalArgumentException("Soil moisture probe " + id + " must define depthCm");
        }
        if (samplingIntervalSeconds <= 0) {
            throw new IllegalArgumentException("Sampling interval must be positive for sensor " + id);
        }
    }
}
