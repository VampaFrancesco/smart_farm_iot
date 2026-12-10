package it.univaq.disim.iot.smartfarm;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.eclipse.paho.client.mqttv3.MqttException;

import it.univaq.disim.iot.smartfarm.mqttconfig.MqttPublisher;
import it.univaq.disim.iot.smartfarm.sensori.Sensor;
import it.univaq.disim.iot.smartfarm.sensori.TemperatureSensorImpl;

public class Runner {

    public static void main(String[] args) throws IOException, MqttException, InterruptedException {
        Properties config = loadConfig(args);
        Sensor sensor = new TemperatureSensorImpl();
        runSimulation(config, sensor);
    }

    private static Properties loadConfig(String[] args) throws IOException {
        Properties config = new Properties();
        try (InputStream input = args.length == 0
                ? Runner.class.getResourceAsStream("/simulator.properties")
                : Files.newInputStream(Path.of(args[0]))) {
            if (input == null) {
                throw new IOException("Risorsa simulator.properties mancante");
            }
            config.load(input);
        }
        return config;
    }

    private static void runSimulation(Properties config, Sensor sensor)
            throws MqttException, InterruptedException {
        String username = System.getenv("MQTT_USERNAME");
        String password = System.getenv("MQTT_PASSWORD");
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IllegalStateException("Imposta MQTT_USERNAME e MQTT_PASSWORD");
        }

        String brokerUrl = config.getProperty("mqtt.broker.url", "tcp://127.0.0.1:1883");
        String clientId = config.getProperty("mqtt.client.id", "smartfarm-simulator");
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
                System.out.println("\t" + payload);
            } catch (MqttException e) {
                int reason = e.getReasonCode();
                if (reason != MqttException.REASON_CODE_CLIENT_NOT_CONNECTED
                        && reason != MqttException.REASON_CODE_CONNECTION_LOST) {
                    throw e;
                }
                System.err.println("MQTT disconnesso. Lettura saltata, in attesa della riconnessione.");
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
