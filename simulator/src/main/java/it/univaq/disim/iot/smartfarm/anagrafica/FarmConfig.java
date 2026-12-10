package it.univaq.disim.iot.smartfarm.anagrafica;

import java.util.List;

/** Contenuto completo di config/farm.json. */
public record FarmConfig(Farm farm, List<Field> fields) {

    public FarmConfig {
        if (farm == null) {
            throw new IllegalArgumentException("farm section missing");
        }
        if (fields == null || fields.isEmpty()) {
            throw new IllegalArgumentException("no fields defined in fields");
        }
        fields = List.copyOf(fields);
    }
}