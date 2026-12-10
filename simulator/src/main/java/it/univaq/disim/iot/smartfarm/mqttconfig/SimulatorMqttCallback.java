package it.univaq.disim.iot.smartfarm.mqttconfig;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttMessage;

@Slf4j
public class SimulatorMqttCallback implements MqttCallbackExtended {

    public void connectComplete(boolean reconnect, String serverURI){
        log.info("Connessione MQTT attiva, Riconnessione: {}", reconnect);
    }

    @Override
    public void connectionLost(Throwable cause) {
        log.warn("Connessione MQTT persa!!!", cause);
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        log.info("Ricevuto messaggio MQTT sul topic {}", topic);
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken iMqttDeliveryToken) {
        log.debug("Messaggio MQTT consegnato");

    }
}
