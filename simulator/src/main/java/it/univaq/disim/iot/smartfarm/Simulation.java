package it.univaq.disim.iot.smartfarm;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.eclipse.paho.client.mqttv3.MqttException;

import com.fasterxml.jackson.databind.ObjectMapper;

import it.univaq.disim.iot.smartfarm.mqttconfig.MqttPublisher;
import it.univaq.disim.iot.smartfarm.registry.FarmConfig;
import it.univaq.disim.iot.smartfarm.registry.Field;
import it.univaq.disim.iot.smartfarm.registry.SensorDefinition;
import it.univaq.disim.iot.smartfarm.sensors.Sensor;
import it.univaq.disim.iot.smartfarm.sensors.SimulatedSensors;
import lombok.extern.slf4j.Slf4j;

/**
 * Pianifica le letture dei sensori configurati e pubblica su MQTT le misure
 * con l'identità del sensore e il timestamp UTC.
 */
@Slf4j
final class Simulation {
    private static final String WEATHER = "weather";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * Crea i sensori attivi, apre la connessione MQTT e avvia il ciclo delle letture.
     * Lo shutdown hook segnala l'arresto e attende la chiusura del client.
     *
     * @param settings proprietà del broker e identificativo del client
     * @param registry anagrafica dell'azienda da simulare
     * @throws IOException se una misura non può essere serializzata in JSON
     * @throws MqttException se il client MQTT non può essere aperto, usato o chiuso
     * @throws InterruptedException se il thread viene interrotto durante l'attesa
     * @throws IllegalArgumentException se l'anagrafica non contiene sensori o include un tipo sconosciuto
     * @throws IllegalStateException se mancano le credenziali MQTT nell'ambiente
     */
    static void run(Properties settings, FarmConfig registry)
            throws IOException, MqttException, InterruptedException {
        PriorityQueue<Sampling> schedule = createSchedule(registry);
        String username = System.getenv("MQTT_USERNAME");
        String password = System.getenv("MQTT_PASSWORD");
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IllegalStateException("Set MQTT_USERNAME and MQTT_PASSWORD");
        }

        String brokerUrl = settings.getProperty("mqtt.broker.url", "tcp://127.0.0.1:1883");
        String clientId = settings.getProperty("mqtt.client.id", "smartfarm-simulator");
        CountDownLatch stop = new CountDownLatch(1);
        CountDownLatch closed = new CountDownLatch(1);
        Thread shutdownHook = new Thread(() -> stopAndWait(stop, closed), "simulator-shutdown");

        Runtime.getRuntime().addShutdownHook(shutdownHook);
        try (MqttPublisher publisher = new MqttPublisher(brokerUrl, clientId)) {
            publisher.connect(username, password.toCharArray());
            publishReadings(registry.farm().id(), schedule, publisher, stop);
        } finally {
            closed.countDown();
            try {
                Runtime.getRuntime().removeShutdownHook(shutdownHook);
            } catch (IllegalStateException ignored) {
                // The JVM has already started shutting down.
            }
        }
    }

    /**
     * Prepara una prima lettura immediata per ogni sensore. A parità di orario
     * usa l'ID del sensore per ordinare la coda. La neve preferisce come
     * riferimento un sensore di temperatura dell'aria della stazione meteo e,
     * in sua assenza, usa il primo disponibile nei campi.
     *
     * @param registry campi e stazione meteo da simulare
     * @return coda ordinata per istante della prossima lettura
     * @throws IllegalArgumentException se mancano sensori o un tipo non è supportato
     */
    private static PriorityQueue<Sampling> createSchedule(FarmConfig registry) {
        PriorityQueue<Sampling> schedule = new PriorityQueue<>(
                Comparator.comparingLong(Sampling::dueAtNanos).thenComparing(entry -> entry.definition().id()));
        WeatherState weather = new WeatherState();
        String temperatureSensorId = Stream.concat(
                        registry.farm().weatherStation().sensors().stream(),
                        registry.fields().stream().flatMap(field -> field.sensors().stream()))
                .filter(definition -> "air_temperature".equals(definition.type()))
                .map(SensorDefinition::id)
                .findFirst()
                .orElse(null);
        for (Field field : registry.fields()) {
            for (SensorDefinition definition : field.sensors()) {
                schedule.add(createSampling(field.id(), definition, temperatureSensorId, weather));
            }
        }
        for (SensorDefinition definition : registry.farm().weatherStation().sensors()) {
            schedule.add(createSampling(WEATHER, definition, temperatureSensorId, weather));
        }
        if (schedule.isEmpty()) {
            throw new IllegalArgumentException("No sensors configured for farm " + registry.farm().id());
        }
        return schedule;
    }

    /**
     * Crea un sensore simulato e la sua pianificazione iniziale. Il sensore
     * di temperatura di riferimento aggiorna lo stato meteo ogni volta che
     * legge un valore, poi restituisce quel valore per la pubblicazione.
     *
     * @param fieldId ID del campo oppure {@code weather} per la stazione meteo
     * @param definition configurazione del sensore
     * @param temperatureSensorId ID del sensore di riferimento, oppure {@code null} se assente
     * @param weather stato meteo condiviso nell'azienda simulata
     * @return prima lettura pianificata per il sensore
     * @throws IllegalArgumentException se il tipo di sensore non è supportato
     */
    private static Sampling createSampling(String fieldId, SensorDefinition definition, String temperatureSensorId, WeatherState weather) {
        Sensor sensor = SimulatedSensors.create(definition, () -> weather.temperatureC);
        if (!definition.id().equals(temperatureSensorId)) {
            return new Sampling(fieldId, definition, sensor, 0);
        }
        Sensor temperatureSensor = () -> {
            double value = sensor.read();
            weather.temperatureC = value;
            return value;
        };
        return new Sampling(fieldId, definition, temperatureSensor, 0);
    }

    /**
     * Attende la lettura più vicina e poi rimette il sensore in coda alla sua
     * cadenza. Calcola le scadenze con il tempo monotono per mantenerle indipendenti
     * dalle correzioni dell'orologio di sistema.
     *
     * @param farmId ID dell'azienda da riportare nei messaggi
     * @param schedule coda mutabile delle prossime letture
     * @param publisher client MQTT già connesso
     * @param stop segnale di arresto che può interrompere l'attesa della prossima lettura
     * @throws IOException se una misura non può essere serializzata
     * @throws MqttException se la pubblicazione fallisce con un errore diverso dalla perdita di connessione
     * @throws InterruptedException se il thread viene interrotto mentre attende
     */
    private static void publishReadings(long farmId, PriorityQueue<Sampling> schedule,
            MqttPublisher publisher, CountDownLatch stop)
            throws IOException, MqttException, InterruptedException {
        long startedAt = System.nanoTime();
        while (stop.getCount() > 0) {
            Sampling sampling = schedule.remove();
            long remaining = sampling.dueAtNanos() - (System.nanoTime() - startedAt);
            if (stop.await(Math.max(0, remaining), TimeUnit.NANOSECONDS)) {
                return;
            }
            long sampledAt = System.nanoTime() - startedAt;
            publish(farmId, sampling, publisher);
            long interval = TimeUnit.SECONDS.toNanos(sampling.definition().samplingIntervalSeconds());
            schedule.add(new Sampling(sampling.fieldId(), sampling.definition(), sampling.sensor(), sampledAt + interval));
        }
    }

    /**
     * Esegue una lettura, costruisce il topic e serializza la misura con
     * unità e timestamp UTC. Salta l'invio se la connessione MQTT risulta persa.
     *
     * @param farmId ID dell'azienda che possiede il sensore
     * @param sampling definizione e istanza del sensore da leggere
     * @param publisher client MQTT usato per inviare il JSON
     * @throws IOException se la serializzazione JSON fallisce
     * @throws MqttException se si verifica un errore MQTT diverso dalla perdita di connessione
     */
    private static void publish(long farmId, Sampling sampling, MqttPublisher publisher)
            throws IOException, MqttException {
        SensorDefinition definition = sampling.definition();
        String topic = "agriculture/%d/%s/sensor/%s/%s".formatted(farmId, sampling.fieldId(), definition.type(), definition.id());
        Reading reading = new Reading(farmId, sampling.fieldId(), definition.id(), definition.type(),
                sampling.sensor().read(), definition.unit(), Instant.now().truncatedTo(ChronoUnit.MILLIS).toString());
        try {
            publisher.publish(topic, MAPPER.writeValueAsString(reading));
            log.info("Published {} = {} {}", topic, reading.value(), reading.unit());
        } catch (MqttException e) {
            int reason = e.getReasonCode();
            if (reason != MqttException.REASON_CODE_CLIENT_NOT_CONNECTED
                    && reason != MqttException.REASON_CODE_CONNECTION_LOST) {
                throw e;
            }
            log.debug("Reading skipped while MQTT reconnects: {}", topic);
        }
    }

    /**
     * Segnala l'arresto al ciclo di lettura e dà al client MQTT fino a cinque
     * secondi per chiudersi. Ripristina il flag di interruzione se l'attesa viene interrotta.
     *
     * @param stop segnale letto dal ciclo di simulazione
     * @param closed segnale emesso quando termina la chiusura del client
     */
    private static void stopAndWait(CountDownLatch stop, CountDownLatch closed) {
        stop.countDown();
        try {
            closed.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Ultima temperatura dell'aria letta dal sensore di riferimento.
     * La neve resta a zero finché non arriva la prima temperatura.
     */
    private static final class WeatherState {
        private double temperatureC = Double.NaN;
    }

    /**
     * Voce della coda che associa un sensore alla prossima lettura.
     *
     * @param fieldId ID del campo o segmento {@code weather}
     * @param definition configurazione del sensore
     * @param sensor istanza che genera il valore al momento della lettura
     * @param dueAtNanos tempo trascorso dall'inizio del ciclo, in nanosecondi, alla prossima lettura
     */
    private record Sampling(String fieldId, SensorDefinition definition, Sensor sensor, long dueAtNanos) {}

    /**
     * Misura serializzata da Jackson nel payload JSON della pubblicazione MQTT.
     *
     * @param farmId ID dell'azienda
     * @param fieldId ID del campo o segmento {@code weather}
     * @param sensorId ID univoco del sensore
     * @param type tipo del sensore
     * @param value valore generato dalla lettura
     * @param unit unità di misura del valore
     * @param timestamp istante di rilevazione in formato ISO 8601 UTC
     */
    private record Reading(long farmId, String fieldId, String sensorId, String type, double value,
            String unit, String timestamp) {}
}
