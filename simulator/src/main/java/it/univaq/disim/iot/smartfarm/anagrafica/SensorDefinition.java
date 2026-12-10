package it.univaq.disim.iot.smartfarm.anagrafica;

/** A sensor from the registry. depthCm is only valid for soil probes; otherwise, it is null */
public record SensorDefinition(String id, String type, Integer depthCm) {

    public SensorDefinition {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("SensorDefinition id cannot be null or blank");
        }
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("SensorDefinition type cannot be null or blank for sensor " + id);
        }
        if (depthCm != null && depthCm <= 0) {
            throw new IllegalArgumentException("SensorDefinition depthCm must be positive for sensor " + id);
        }
    }
    
}
