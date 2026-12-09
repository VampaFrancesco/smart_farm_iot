# Smart Farm IoT

Sistema di monitoraggio per un'azienda agricola con più appezzamenti (pomodoro, vite, mais, olivo) e una stazione meteo. I sensori sono simulati via software.

Progetto del corso Software Engineering for IoT, A.A. 2026/2027 — Francesco Vampa, Matteo Cardarelli.

## Architettura

```
Simulatore Java (sul PC) ──MQTT──► Mosquitto ──► Node-RED ──► InfluxDB ──► Grafana
                                                     └──► notifiche
```

| Componente | Dove gira | Ruolo |
|---|---|---|
| Simulatore Java 25 (Maven, Eclipse Paho) | Sul PC, da IDE o terminale | Simula sensori e meteo e comunica via MQTT |
| Eclipse Mosquitto | Docker | Broker MQTT |
| Node-RED | Docker | Validazione, elaborazione, soglie, scrittura su InfluxDB |
| InfluxDB 2 | Docker | Database time-series |
| Grafana | Docker | Dashboard |

## Struttura della repository

```
docker-compose.yml        servizi Docker (Mosquitto, Node-RED, InfluxDB, Grafana)
mosquitto/config/         configurazione del broker
nodered/                  flow e settings di Node-RED (montati in /data)
simulator/                progetto Maven del simulatore
  config/                 configurazione del simulatore
.vscode/launch.json       configurazione di avvio del simulatore per VS Code
```

## Requisiti

| Strumento | Versione | Verifica |
|---|---|---|
| Docker Desktop (con Compose) | Compose v2 o successivo | `docker compose version` |
| JDK | 25 | `java -version` e `javac -version` |
| Maven | 3.9 o successivo | `mvn -version` (la riga "Java version" deve indicare 25) |
| Git | qualsiasi recente | `git --version` |

Le porte **1883, 1880, 8086 e 3000** del PC devono essere libere: vedi [Problemi comuni](#problemi-comuni).

## 1. Avvio dei servizi (Docker Compose)

Dalla radice della repository:

```powershell
docker compose up -d
docker compose ps
```

Tutti e quattro i servizi devono risultare `Up`.

| Servizio | Indirizzo | Note |
|---|---|---|
| Mosquitto | `127.0.0.1:1883` | Broker MQTT |
| Node-RED | http://localhost:1880 | Editor dei flow |
| InfluxDB | http://localhost:8086 | Interfaccia web del database |
| Grafana | http://localhost:3000 | Dashboard |

Le porte sono pubblicate solo su `127.0.0.1`: i servizi sono raggiungibili dal proprio PC, non dalla rete locale.

### Primo avvio: configurazione iniziale

Va fatta una sola volta: dati e utenti restano nei volumi Docker.

- **InfluxDB**: aprire http://localhost:8086 → *Get Started* e compilare con username `admin`, una password personale, organization `smartfarm` e bucket `smartfarm`. Salvare password e *operator token* in un luogo sicuro, **mai nella repository**.
- **Grafana**: accedere a http://localhost:3000 con `admin` / `admin` e scegliere una nuova password quando viene richiesta.

## 2. Avvio del simulatore Java

Il simulatore **non** gira in Docker: si compila e si avvia sul PC. Richiede che Mosquitto sia già avviato (passo 1).

**Da terminale**, dalla cartella `simulator/`:

```powershell
cd simulator
mvn compile exec:java
```

**Da VS Code**: pannello *Run and Debug* (Ctrl+Shift+D) → configurazione **"Simulatore Smart Farm"** → ▶.

In entrambi i casi la console deve mostrare `Connesso al broker MQTT`. Per fermarlo: **Ctrl+C** nel terminale, oppure il pulsante ⏹ in VS Code. Il simulatore si disconnette in modo pulito.

### Configurazione

Il file `simulator/config/simulator.properties` viene letto all'avvio:

| Chiave | Default | Significato |
|---|---|---|
| `mqtt.broker.url` | `tcp://127.0.0.1:1883` | Indirizzo del broker (porta pubblicata da Docker) |
| `mqtt.client.id` | `smartfarm-simulator` | Identificativo del client: deve essere unico sul broker |

Il percorso è relativo alla cartella `simulator/`. Si può passare un file diverso come primo argomento del programma.

## Arresto

| Comando | Effetto |
|---|---|
| `docker compose stop` | Ferma i container senza cancellarli |
| `docker compose down` | Cancella container e rete; **dati e log restano** nei volumi |
| `docker compose down -v` | ⚠️ Cancella **anche i volumi**: si perdono dati, utenti e log. Usare solo per ripartire da zero |

## Persistenza e log

| Cosa | Dove | Sopravvive a `down` |
|---|---|---|
| Messaggi retained e sessioni di Mosquitto | volume `smart-farm_mosquitto-data` | ✅ |
| Log di Mosquitto | volume `smart-farm_mosquitto-log` → `/mosquitto/log/mosquitto.log` | ✅ |
| Flow e settings di Node-RED | cartella `nodered/` della repo | ✅ |
| Log di Node-RED | `nodered/logs/node-red.log` (ignorato da Git) | ✅ |
| Dati di InfluxDB | volumi `smart-farm_influxdb-data` e `smart-farm_influxdb-config` | ✅ |
| Log di InfluxDB | solo console (`docker compose logs influxdb`) | ❌ vedi sotto |
| Utenti e dashboard di Grafana | volume `smart-farm_grafana-data` | ✅ |
| Log di Grafana | volume `smart-farm_grafana-log` → `/var/log/grafana/grafana.log` | ✅ |
| Configurazione del simulatore | `simulator/config/` | ✅ |
| Log del simulatore | `simulator/logs/simulator.log` (ignorato da Git) | ✅ |

**Limite noto: log di InfluxDB.** InfluxDB 2 non permette di scrivere i log su file. Le soluzioni alternative, come reindirizzare l'output del processo, impediscono a Docker di arrestare il database in modo pulito, quindi non sono state adottate. Lo storico dei dati è comunque persistente.

Per leggere un log dentro un container:

```powershell
docker compose exec mosquitto tail -n 20 /mosquitto/log/mosquitto.log
docker compose exec grafana tail -n 20 /var/log/grafana/grafana.log
```

## Problemi comuni

**`ports are not available ... bind: Only one usage of each socket address`.** La porta è occupata da un altro programma, spesso un altro broker MQTT (container dei laboratori, servizio Windows `mosquitto`). Per trovare chi la usa:

```powershell
Get-NetTCPConnection -LocalPort 1883 -State Listen
docker ps
```

Fermare il programma o container che la occupa, poi rilanciare `docker compose up -d`.

**`no configuration file provided: not found`.** Il comando `docker compose` è stato lanciato fuori dalla radice della repository, dove si trova `docker-compose.yml`.

**Il simulatore scrive `Connessione a ... non riuscita`.** Mosquitto non è avviato o non risponde: controllare `docker compose ps` e `docker compose logs mosquitto`.

**Il simulatore scrive `Impossibile leggere la configurazione`.** Il programma è stato avviato da una cartella diversa da `simulator/`. Da terminale, spostarsi in `simulator/`; da VS Code, usare la configurazione "Simulatore Smart Farm", che imposta la cartella corretta.

**Un container resta in `Restarting`.** Di solito c'è un errore nel file di configurazione: `docker compose logs <servizio>` indica file e riga.

## Note per le storie successive

Lo stato attuale corrisponde alla US-01 (avvio del sistema). Restano aperti, a cura delle rispettive storie:

- **US-02**:
  - Mosquitto accetta connessioni anonime (`allow_anonymous true`);
  - il setup di InfluxDB è manuale e senza `.env`;
  - Grafana non ha ancora un data source;
  - Node-RED segnala che le credenziali dei flow sono cifrate con una chiave generata automaticamente (opzione `credentialSecret`).
- **US-03**: anagrafica di campi e sensori.
- **US-04**: pubblicazione della telemetria. Il simulatore per ora si collega al broker senza pubblicare.