package it.univaq.disim.iot.smartfarm.anagrafica;

/** Geographic coordinates in decimal degrees */
public record Location(Double lat, Double lon) {

    public Location {
        if (lat == null || lat > 90 || lat < -90) {
            throw new IllegalArgumentException("Lat  missing or out of range [-90, 90]" + lat);
        }
        if (lon == null || lon > 180 || lon < -180) {
            throw new IllegalArgumentException("Lon  missing or out of range [-180, 180]" + lon);
        }
    }
}