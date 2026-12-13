package it.univaq.disim.iot.smartfarm;

import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.eclipse.paho.client.mqttv3.MqttException;

import it.univaq.disim.iot.smartfarm.client.ClientNodeRed;
import it.univaq.disim.iot.smartfarm.registry.FarmConfig;
import lombok.extern.slf4j.Slf4j;

/**
 * Avvia il simulatore locale. Carica le impostazioni e ottiene da Node-RED
 * l'anagrafica da passare alla simulazione.
 */
@Slf4j
public class Runner {
    private static final Path DEFAULT_SETTINGS = Path.of("config", "simulator.properties");

    /**
     * Carica la configurazione, legge l'anagrafica via HTTP e avvia la pubblicazione.
     * Il programma usa il file di configurazione predefinito se manca il primo argomento.
     *
     * @param args argomenti da riga di comando, con il percorso facoltativo del file di configurazione
     * @throws IOException se il file di configurazione o l'anagrafica non sono leggibili,
     *         oppure se una misura non può essere serializzata
     * @throws MqttException se la connessione o la comunicazione con il broker fallisce
     * @throws InterruptedException se il thread viene interrotto durante il caricamento o la simulazione
     * @throws IllegalArgumentException se l'URL di Node-RED o l'ID dell'azienda è invalido
     */
    static void main(String[] args) throws IOException, MqttException, InterruptedException {
        Path settingsPath = args.length == 0 ? DEFAULT_SETTINGS : Path.of(args[0]);
        Properties settings = loadSettings(settingsPath);
        URI nodeRedUri = URI.create(settings.getProperty("nodered.base.url", "http://127.0.0.1:1880"));
        long farmId = Long.parseLong(settings.getProperty("farm.id", "1"));
        if (farmId <= 0) {
            throw new IllegalArgumentException("farm.id must be positive");
        }

        FarmConfig registry;
        try (ClientNodeRed client = new ClientNodeRed(nodeRedUri)) {
            registry = client.getFarm(farmId);
        }
        log.info("Farm {} loaded from Node-RED: {} fields, {} sensors",
                registry.farm().id(), registry.fields().size(), registry.sensorCount());
        Simulation.run(settings, registry);
    }

    /**
     * Legge le proprietà del simulatore e registra il percorso effettivamente aperto.
     *
     * @param path percorso del file, relativo alla directory di lavoro se non è assoluto
     * @return proprietà caricate dal file
     * @throws IOException se il file è assente o il contenuto non può essere letto
     */
    private static Properties loadSettings(Path path) throws IOException {
        Path file = path.toAbsolutePath().normalize();
        if (!Files.exists(file)) {
            throw new IOException("Simulator settings not found: " + file);
        }
        Properties settings = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            settings.load(reader);
        }
        log.info("Simulator settings loaded from {}", file);
        return settings;
    }
}
