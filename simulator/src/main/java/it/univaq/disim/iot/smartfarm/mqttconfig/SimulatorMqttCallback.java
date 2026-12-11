package it.univaq.disim.iot.smartfarm.mqttconfig;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttMessage;

@Slf4j
public class SimulatorMqttCallback implements MqttCallbackExtended {

    @Override
    public void connectComplete(boolean reconnect, String serverURI) {
        log.info("MQTT connection established (reconnect: {})", reconnect);
    }

    @Override
    public void connectionLost(Throwable cause) {
        log.warn("MQTT connection lost!!!", cause);
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        log.info("Received MQTT message on topic {}", topic);
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken iMqttDeliveryToken) {
        log.debug("MQTT message delivered");

    }
}
