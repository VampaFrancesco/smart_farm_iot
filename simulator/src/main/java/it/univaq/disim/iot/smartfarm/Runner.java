package it.univaq.disim.iot.smartfarm;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.eclipse.paho.client.mqttv3.MqttException;

import it.univaq.disim.iot.smartfarm.mqttconfig.MqttPublisher;
import it.univaq.disim.iot.smartfarm.registry.FarmConfig;
import it.univaq.disim.iot.smartfarm.registry.FarmConfigLoader;
import it.univaq.disim.iot.smartfarm.registry.Field;
import it.univaq.disim.iot.smartfarm.sensors.Sensor;
import it.univaq.disim.iot.smartfarm.sensors.TemperatureSensorImpl;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class Runner {

    /** Relative paths start from the simulator folder, the working directory of every launch mode. */
    private static final Path DEFAULT_SETTINGS = Path.of("config", "simulator.properties");
    private static final String DEFAULT_FARM_CONFIG = "../config/farm.json";

    public static void main(String[] args) throws IOException, MqttException, InterruptedException {
        Path settingsPath = args.length == 0 ? DEFAULT_SETTINGS : Path.of(args[0]);
        Properties settings = loadSettings(settingsPath);
        // The registry is loaded and validated before connecting: a wrong file stops the simulator at once.
        // US-04 will use it to create one simulated sensor per SensorDefinition.
        FarmConfig farm = loadFarm(settings);
        Sensor sensor = new TemperatureSensorImpl();
        runSimulation(settings, sensor);
    }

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

    private static FarmConfig loadFarm(Properties settings) throws IOException {
        Path file = Path.of(settings.getProperty("farm.config.path", DEFAULT_FARM_CONFIG))
                .toAbsolutePath().normalize();
        if (!Files.exists(file)) {
            throw new IOException("Farm registry not found: " + file
                    + " (check farm.config.path in simulator.properties)");
        }
        FarmConfig farm = FarmConfigLoader.load(file);
        log.info("Farm registry loaded from {}: farm '{}', {} fields, {} sensors",
                file, farm.farm().id(), farm.fields().size(), farm.sensorCount());
        for (Field field : farm.fields()) {
            log.info("  field {} ({}, {} ha): {} sensors",
                    field.id(), field.crop(), field.areaHa(), field.sensors().size());
        }
        return farm;
    }

    private static void runSimulation(Properties settings, Sensor sensor)
            throws MqttException, InterruptedException {
        String username = System.getenv("MQTT_USERNAME");
        String password = System.getenv("MQTT_PASSWORD");
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IllegalStateException("Set MQTT_USERNAME and MQTT_PASSWORD");
        }

        String brokerUrl = settings.getProperty("mqtt.broker.url", "tcp://127.0.0.1:1883");
        String clientId = settings.getProperty("mqtt.client.id", "smartfarm-simulator");
        CountDownLatch stop = new CountDownLatch(1);
        CountDownLatch closed = new CountDownLatch(1);

        try (MqttPublisher publisher = new MqttPublisher(brokerUrl, clientId)) {
            publisher.connect(username, password.toCharArray());
            registerShutdownHook(stop, closed);
            publishReadings(sensor, publisher, stop);
        } finally {
            closed.countDown();
        }
    }

    private static void publishReadings(Sensor sensor, MqttPublisher publisher, CountDownLatch stop)
            throws MqttException, InterruptedException {
        while (stop.getCount() > 0) {
            String payload = "{\"sensorId\":\"temp-01\",\"temperature\":" + sensor.read() + "}";
            try {
                publisher.publish("smartfarm/telemetry/test", payload);
                log.info("Published {}", payload);
            } catch (MqttException e) {
                int reason = e.getReasonCode();
                if (reason != MqttException.REASON_CODE_CLIENT_NOT_CONNECTED
                        && reason != MqttException.REASON_CODE_CONNECTION_LOST) {
                    throw e;
                }
                log.warn("MQTT disconnected. Reading skipped, waiting for reconnection.");
            }
            stop.await(5, TimeUnit.SECONDS);
        }
    }

    private static void registerShutdownHook(CountDownLatch stop, CountDownLatch closed) {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            stop.countDown();
            try {
                closed.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
    }
}