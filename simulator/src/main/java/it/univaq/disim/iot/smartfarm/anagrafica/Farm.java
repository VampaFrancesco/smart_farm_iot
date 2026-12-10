package it.univaq.disim.iot.smartfarm.anagrafica;

/** The farm */
public record Farm(String id, String name, Location location, WeatherStation weatherStation) {

    public Farm {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Farm id cannot be null or blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Farm name cannot be null or blank");
        }
        if (location == null) {
            throw new IllegalArgumentException("Farm location cannot be null");
        }
        if (weatherStation == null) {
            throw new IllegalArgumentException("Farm weatherStation cannot be null");
        }
    }
}
