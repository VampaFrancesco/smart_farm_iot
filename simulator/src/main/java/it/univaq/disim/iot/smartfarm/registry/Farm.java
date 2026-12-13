package it.univaq.disim.iot.smartfarm.registry;

/**
 * Azienda agricola selezionata per la simulazione.
 *
 * @param id identificativo numerico dell'azienda in SQLite
 * @param name nome dell'azienda
 * @param weatherStation stazione meteo condivisa dai campi dell'azienda
 */
public record Farm(long id, String name, WeatherStation weatherStation) {

    /**
     * Crea l'azienda e verifica che abbia un'identità e una stazione meteo.
     *
     * @param id identificativo positivo
     * @param name nome non vuoto
     * @param weatherStation configurazione meteo dell'azienda
     * @throws IllegalArgumentException se l'ID non è positivo, il nome è vuoto o la stazione è assente
     */
    public Farm {
        if (id <= 0) {
            throw new IllegalArgumentException("Farm id must be positive");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Farm name cannot be null or blank");
        }
        if (weatherStation == null) {
            throw new IllegalArgumentException("Farm weatherStation cannot be null");
        }
    }
}
