package it.univaq.disim.iot.smartfarm.registry;

/**
 * Coordinate geografiche di un appezzamento in gradi decimali.
 *
 * @param lat latitudine da −90 a 90
 * @param lon longitudine da −180 a 180
 */
public record Location(Double lat, Double lon) {

    /**
     * Crea la posizione dopo aver verificato gli intervalli delle coordinate.
     *
     * @param lat latitudine in gradi decimali
     * @param lon longitudine in gradi decimali
     * @throws IllegalArgumentException se una coordinata è assente, non finita o fuori intervallo
     */
    public Location {
        if (lat == null || !Double.isFinite(lat) || lat > 90 || lat < -90) {
            throw new IllegalArgumentException("Lat missing or out of range [-90, 90]: " + lat);
        }
        if (lon == null || !Double.isFinite(lon) || lon > 180 || lon < -180) {
            throw new IllegalArgumentException("Lon missing or out of range [-180, 180]: " + lon);
        }
    }
}
