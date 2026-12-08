package it.univaq.disim.iot.smartfarm;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;

import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import lombok.extern.slf4j.Slf4j;

/**
 * Punto di avvio del simulatore (US-01): legge la configurazione,
 * si collega al broker MQTT e resta connesso finché non viene fermato.
 * La pubblicazione delle letture spetta alla US-04.
 */
@Slf4j
public class SimulatorApp {

    private static final Path DEFAULT_CONFIG = Path.of("config", "simulator.properties");

    public static void main(String[] args) throws InterruptedException {
        Path configPath = args.length > 0 ? Path.of(args[0]) : DEFAULT_CONFIG;

        Properties config;
        try {
            config = loadConfig(configPath);
        } catch (IOException e) {
            log.error("Impossibile leggere la configurazione {}", configPath.toAbsolutePath(), e);
            System.exit(1);
            return;
        }

        String brokerUrl = config.getProperty("mqtt.broker.url", "tcp://127.0.0.1:1883");
        String clientId = config.getProperty("mqtt.client.id", "smartfarm-simulator");

        MqttClient client;
        try {
            client = new MqttClient(brokerUrl, clientId, new MemoryPersistence());
            MqttConnectOptions options = new MqttConnectOptions();
            options.setCleanSession(true);
            options.setAutomaticReconnect(true);

            log.info("Connessione al broker {} con client id {}", brokerUrl, clientId);
            client.connect(options);
            log.info("Connesso al broker MQTT");
        } catch (MqttException e) {
            log.error("Connessione a {} non riuscita: Docker e Mosquitto sono avviati?", brokerUrl, e);
            System.exit(1);
            return;
        }

        CountDownLatch stopped = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Arresto del simulatore");
            try {
                if (client.isConnected()) {
                    client.disconnect();
                }
                client.close();
                log.info("Disconnesso dal broker");
            } catch (MqttException e) {
                log.warn("Errore durante la disconnessione", e);
            }
            stopped.countDown();
        }));

        log.info("Simulatore in esecuzione, premi Ctrl+C per fermarlo");
        stopped.await();
    }

    private static Properties loadConfig(Path path) throws IOException {
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            props.load(in);
        }
        log.info("Configurazione letta da {}", path.toAbsolutePath());
        return props;
    }
}