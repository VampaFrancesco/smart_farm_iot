package it.univaq.disim.iot.smartfarm.mqttconfig;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttMessage;

/** Registra nei log gli eventi notificati dal client MQTT di Paho. */
@Slf4j
public class SimulatorMqttCallback implements MqttCallbackExtended {

    /**
     * Registra l'esito della connessione iniziale o di una riconnessione.
     *
     * @param reconnect indica se la connessione è stata ristabilita automaticamente
     * @param serverURI indirizzo del broker connesso
     */
    @Override
    public void connectComplete(boolean reconnect, String serverURI) {
        log.info("MQTT connection established (reconnect: {})", reconnect);
    }

    /**
     * Registra la perdita della connessione al broker.
     *
     * @param cause eccezione segnalata da Paho per la disconnessione
     */
    @Override
    public void connectionLost(Throwable cause) {
        log.warn("MQTT connection lost!!!", cause);
    }

    /**
     * Registra il topic di un messaggio ricevuto dal client MQTT.
     *
     * @param topic topic del messaggio in arrivo
     * @param message messaggio consegnato al callback
     */
    @Override
    public void messageArrived(String topic, MqttMessage message) {
        log.info("Received MQTT message on topic {}", topic);
    }

    /**
     * Registra il completamento dell'invio segnalato da Paho.
     *
     * @param iMqttDeliveryToken token associato alla pubblicazione
     */
    @Override
    public void deliveryComplete(IMqttDeliveryToken iMqttDeliveryToken) {
        log.debug("MQTT message delivered");

    }
}
