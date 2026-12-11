package it.univaq.disim.iot.smartfarm.mqttconfig;

import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import java.nio.charset.StandardCharsets;

public class MqttPublisher implements AutoCloseable  {

    private final MqttClient client;

    public MqttPublisher(String serverURI, String clientId) throws MqttException{
        this.client = new MqttClient(serverURI, clientId, new MemoryPersistence());
        this.client.setCallback(new SimulatorMqttCallback());
    }

    public void connect(String username, char[] password) throws MqttException {
        MqttConnectOptions options = new MqttConnectOptions();
        options.setCleanSession(true);
        options.setAutomaticReconnect(true);
        options.setUserName(username);
        options.setPassword(password);

        client.connect(options);
    }

    public void publish(String topic, String payload) throws MqttException{
        client.publish(topic, payload.getBytes(StandardCharsets.UTF_8),2, true);
    }

    @Override
    public void close() throws MqttException {
        try {
            if (client.isConnected()) {
                client.disconnect();
            }
        } finally {
            client.close();
        }
    }
}
