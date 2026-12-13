# Smart Farm IoT

Il progetto mira a monitorare un'azienda agricola con più appezzamenti (pomodoro, vite, mais, olivo) e una stazione meteo. L’anagrafica di aziende, campi, colture e sensori risiede in SQLite. Il simulatore la carica via HTTP da Node-RED e pubblica su MQTT le misure dei sensori configurati. Grafana consulta le serie memorizzate in InfluxDB.

Progetto del corso Software Engineering for IoT, A.A. 2026/2027 — Francesco Vampa, Matteo Cardarelli.

## Architettura

```
Simulatore Java (sul PC) ◄──HTTP── Node-RED ◄──► SQLite
Simulatore Java (sul PC) ──MQTT──► Mosquitto ──► Node-RED ──► InfluxDB ──► Grafana
```

| Componente | Dove gira | Ruolo |
|---|---|---|
| Simulatore Java 25 (Maven, Eclipse Paho) | Sul PC, da IDE o terminale | Carica l’anagrafica via HTTP e pubblica ogni sensore al proprio intervallo MQTT |
| Eclipse Mosquitto | Docker | Autentica i client e applica le ACL MQTT |
| Node-RED | Docker | Espone l’anagrafica SQLite via HTTP e scrive la telemetria MQTT in InfluxDB |
| SQLite | File montato in Node-RED | Anagrafica e configurazione dei sensori |
| InfluxDB 2 | Docker | Database time-series |
| Grafana | Docker | Consulta la telemetria in Explore tramite la datasource InfluxDB preconfigurata |

## Struttura della repository

```
docker-compose.yml        servizi Docker (Mosquitto, Node-RED, InfluxDB, Grafana)
.env.example              modello per la configurazione locale
README-SETUP.md           guida al primo avvio e alla verifica degli accessi
database/database.sql     schema SQLite e dati demo per un database vuoto
grafana/provisioning/     configurazione della datasource InfluxDB
mosquitto/config/         configurazione del broker e regole ACL
nodered/                  flow e settings di Node-RED (montati in /data)
simulator/                progetto Maven del simulatore
  config/                 configurazione del simulatore
  src/test/               test JUnit (mvn test)
.run/                     configurazione di avvio del simulatore per IntelliJ IDEA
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

## Primo avvio

Segui la [guida al primo avvio](README-SETUP.md) per preparare `.env`, creare gli utenti MQTT prima di avviare Mosquitto, inizializzare InfluxDB e collegare Node-RED. La guida include la verifica della prima misura in Grafana.

## Riavvio dei servizi (Docker Compose)

Dopo aver completato il primo avvio, esegui questi comandi dalla radice della repository.

```powershell
docker compose up -d
docker compose ps
```

Tutti e quattro i servizi devono risultare `Up`.

| Servizio | Indirizzo | Note |
|---|---|---|
| Mosquitto | `127.0.0.1:1883` | Broker MQTT |
| Node-RED | http://127.0.0.1:1880 | Editor dei flow |
| InfluxDB | http://127.0.0.1:8086 | Interfaccia web del database |
| Grafana | http://127.0.0.1:3000 | Esplorazione della telemetria |

Le porte sono pubblicate solo su `127.0.0.1`: i servizi sono raggiungibili dal proprio PC, non dalla rete locale.

## Avvio del simulatore Java

Il simulatore gira sul PC. Prima di avviarlo, accertati che Node-RED abbia inizializzato SQLite e che Mosquitto sia attivo con l’utente MQTT `simulator`.

**Da IntelliJ IDEA**, apri la radice della repository, sincronizza il progetto Maven e avvia **Smart Farm Simulator**. Questa configurazione carica il file `.env` della radice. Inserisci in `MQTT_USERNAME` e `MQTT_PASSWORD` le credenziali MQTT del simulatore.

**Da terminale**, dalla radice della repository, con `MQTT_USERNAME` e `MQTT_PASSWORD` esportate nell’ambiente.

```powershell
cd simulator
mvn compile exec:java
```

**Da VS Code**: pannello *Run and Debug* (Ctrl+Shift+D) → configurazione **"Smart Farm Simulator"** → ▶.

All’avvio, la console mostra quanti campi e sensori sono stati letti dall’endpoint di Node-RED, poi la connessione MQTT e le misure pubblicate. Usa **Ctrl+C** nel terminale o il pulsante di arresto dell’IDE per fermare il simulatore.

### Configurazione

Il file `simulator/config/simulator.properties` viene letto all'avvio:

| Chiave | Default | Significato |
|---|---|---|
| `mqtt.broker.url` | `tcp://127.0.0.1:1883` | Indirizzo del broker (porta pubblicata da Docker) |
| `mqtt.client.id` | `smartfarm-simulator` | Identificativo del client: deve essere unico sul broker |
| `nodered.base.url` | `http://127.0.0.1:1880` | URL di Node-RED raggiungibile dal PC |
| `farm.id` | `1` | ID dell’azienda in SQLite |

Il file viene letto dal disco a ogni avvio: dopo una modifica basta riavviare il simulatore, senza ricompilare. Si può passare un altro file di impostazioni come primo argomento.

### Test

Dalla cartella `simulator`:

```powershell
mvn test
```

I test JUnit verificano la lettura del contratto HTTP, la distinzione tra sensori di campo e meteo e la validazione di ID, coordinate, profondità e intervalli.

## Anagrafica SQLite

Node-RED inizializza `database/smartfarm.db` a partire da `database/database.sql`. Su un database senza aziende, lo script crea **Smart Farm Demo** con quattro appezzamenti e 34 sensori. La US4 ne richiede 31: sette per campo più pioggia, radiazione solare e vento. La demo include anche luce, qualità dell’aria e neve. Ogni sensore ha un’unità e un `sampling_interval` in secondi. `sensor.field_id IS NULL` identifica i sensori della stazione meteo.

L’endpoint `GET /api/farm/:id` restituisce l’azienda con i campi e i sensori. Per cambiare l’anagrafica, modifica le righe in SQLite e riavvia il simulatore, che rilegge l’endpoint all’avvio.

## Telemetria MQTT

Il simulatore pubblica su `agriculture/<farm>/<field>/sensor/<type>/<id_sensor>`. `<farm>` è l’ID SQLite e `<field>` vale `weather` per i sensori meteo. Ogni messaggio JSON contiene `farmId`, `fieldId`, `sensorId`, `type`, `value`, `unit` e `timestamp` ISO 8601 UTC. Node-RED salva in InfluxDB il valore e il timestamp della misura.

I topic riservati per stato, configurazione e allarmi sono `agriculture/<farm>/status/<field>/<type>/<id_sensor>`, `agriculture/<farm>/config/<field>/<type>/<id_sensor>` e `agriculture/<farm>/alarm/<field>/<type>/<id_sensor>`.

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
| Anagrafica di azienda, campi e sensori | `database/smartfarm.db` | ✅ |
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

**Il simulatore non si connette a Mosquitto.** Controlla `docker compose ps`, `docker compose logs mosquitto` e le credenziali MQTT del simulatore.

**Il simulatore scrive `Simulator settings not found`.** Avvialo dalla cartella `simulator` oppure passagli il percorso del file di impostazioni.

**Il simulatore si ferma con un errore sull’anagrafica.** Verifica `nodered.base.url`, `farm.id` e la risposta di `GET /api/farm/:id`. Per HTTP 404 controlla l’ID in SQLite. Per HTTP 503 controlla che **SQLite initialization** sia terminato.

**Un container resta in `Restarting`.** Di solito c'è un errore nel file di configurazione: `docker compose logs <servizio>` indica file e riga.

## Stato delle funzionalità

- **US-01** comprende lo stack Docker Compose e l'avvio del simulatore sul PC.
- **US-02** comprende autenticazione e ACL MQTT, token InfluxDB separati per scrittura e lettura e una chiave per cifrare le credenziali di Node-RED. La [guida al primo avvio](README-SETUP.md) descrive i controlli di accesso.
- **US-03** comprende l’anagrafica SQLite di azienda, campi e sensori. Node-RED la espone al simulatore tramite `GET /api/farm/:id`.
- **US-04** comprende i 31 sensori richiesti, intervalli individuali in SQLite, telemetria identificabile su MQTT e salvataggio delle misure in InfluxDB.
