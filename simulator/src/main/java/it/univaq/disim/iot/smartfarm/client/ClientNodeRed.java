package it.univaq.disim.iot.smartfarm.client;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import com.fasterxml.jackson.databind.ObjectMapper;

import it.univaq.disim.iot.smartfarm.registry.FarmConfig;

/** Carica l'anagrafica del simulatore dall'API HTTP di Node-RED. */
public final class ClientNodeRed implements AutoCloseable {
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final URI baseUri;
    private final HttpClient client;

    /**
     * Crea il client HTTP per il server Node-RED.
     *
     * @param baseUri indirizzo di Node-RED, per esempio {@code http://127.0.0.1:1880}
     */
    public ClientNodeRed(URI baseUri) {
        this.baseUri = baseUri;
        this.client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(TIMEOUT)
                .build();
    }

    /**
     * Richiede l'azienda, i suoi campi e i sensori tramite {@code GET /api/farm/{id}}.
     * Converte il JSON della risposta nel modello Java dopo aver verificato lo stato HTTP.
     *
     * @param id ID SQLite dell'azienda richiesta
     * @return anagrafica restituita da Node-RED per l'ID richiesto
     * @throws IOException se il server è irraggiungibile, risponde con uno stato diverso da 200
     *         o restituisce un'anagrafica invalida
     * @throws InterruptedException se il thread viene interrotto durante la richiesta
     */
    public FarmConfig getFarm(long id) throws IOException, InterruptedException {
        URI endpoint = baseUri.resolve("/api/farm/" + id);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(endpoint)
                .timeout(TIMEOUT)
                .header("Accept", "application/json")
                .GET()
                .build();

        HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IOException("Cannot reach the Node-RED registry at " + endpoint, e);
        }
        if (response.statusCode() != 200) {
            throw new IOException("Node-RED returned HTTP " + response.statusCode() + " for " + endpoint);
        }

        try {
            return decodeRegistry(response.body(), id);
        } catch (IOException e) {
            throw new IOException("Invalid farm registry from " + endpoint + ": " + e.getMessage(), e);
        }
    }

    /**
     * Deserializza la risposta con Jackson e verifica che contenga la farm richiesta.
     *
     * @param body corpo JSON della risposta HTTP
     * @param id ID dell'azienda che deve comparire nel JSON
     * @return modello Java dell'anagrafica validata
     * @throws IOException se il JSON è invalido o l'ID restituito è diverso da quello richiesto
     */
    static FarmConfig decodeRegistry(String body, long id) throws IOException {
        FarmConfig config = MAPPER.readValue(body, FarmConfig.class);
        if (config == null || config.farm().id() != id) {
            throw new IOException("Registry did not contain the requested farm " + id);
        }
        return config;
    }

    /** Chiude il client HTTP dopo il caricamento dell'anagrafica. */
    @Override
    public void close() {
        client.close();
    }
}
