package it.univaq.disim.iot.smartfarm.mqttconfig;

import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import java.nio.charset.StandardCharsets;

/** Gestisce il client MQTT usato dal simulatore per inviare la telemetria. */
public class MqttPublisher implements AutoCloseable  {

    private final MqttClient client;

    /**
     * Crea il client Paho con persistenza in memoria e registra il callback degli eventi MQTT.
     *
     * @param serverURI indirizzo del broker MQTT
     * @param clientId identificativo del client sul broker
     * @throws MqttException se il client non può essere inizializzato
     */
    public MqttPublisher(String serverURI, String clientId) throws MqttException{
        this.client = new MqttClient(serverURI, clientId, new MemoryPersistence());
        this.client.setCallback(new SimulatorMqttCallback());
    }

    /**
     * Apre una sessione MQTT pulita con autenticazione e riconnessione automatica.
     *
     * @param username nome utente MQTT
     * @param password password dell'utente MQTT
     * @throws MqttException se la connessione o l'autenticazione fallisce
     */
    public void connect(String username, char[] password) throws MqttException {
        MqttConnectOptions options = new MqttConnectOptions();
        options.setCleanSession(true);
        options.setAutomaticReconnect(true);
        options.setUserName(username);
        options.setPassword(password);

        client.connect(options);
    }

    /**
     * Invia il payload UTF-8 sul topic indicato con QoS 0 e flag retained disattivato.
     *
     * @param topic destinazione MQTT della misura
     * @param payload corpo del messaggio già serializzato
     * @throws MqttException se il client non riesce a inviare il messaggio
     */
    public void publish(String topic, String payload) throws MqttException{
        client.publish(topic, payload.getBytes(StandardCharsets.UTF_8), 0, false);
    }

    /**
     * Disconnette il client se è connesso e rilascia le risorse Paho anche se la disconnessione fallisce.
     *
     * @throws MqttException se la disconnessione o la chiusura del client fallisce
     */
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
