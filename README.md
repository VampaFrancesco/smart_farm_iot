# Smart Farm IoT

Il progetto mira a monitorare un'azienda agricola con più appezzamenti (pomodoro, vite, mais, olivo) e una stazione meteo. La versione attuale simula una sonda di temperatura e consente di consultare le misure in Grafana.

Progetto del corso Software Engineering for IoT, A.A. 2026/2027 — Francesco Vampa, Matteo Cardarelli.

## Architettura

```
Simulatore Java (sul PC) ──MQTT──► Mosquitto ──► Node-RED ──► InfluxDB ──► Grafana
```

| Componente | Dove gira | Ruolo |
|---|---|---|
| Simulatore Java 25 (Maven, Eclipse Paho) | Sul PC, da IDE o terminale | Pubblica una misura di temperatura ogni 5 secondi su `smartfarm/telemetry/test` |
| Eclipse Mosquitto | Docker | Autentica i client e applica le ACL MQTT |
| Node-RED | Docker | Riceve la telemetria MQTT e la scrive in InfluxDB |
| InfluxDB 2 | Docker | Database time-series |
| Grafana | Docker | Consulta la telemetria in Explore tramite la datasource InfluxDB preconfigurata |

## Struttura della repository

```
docker-compose.yml        servizi Docker (Mosquitto, Node-RED, InfluxDB, Grafana)
.env.example              modello per la configurazione locale
README-SETUP.md           guida al primo avvio e alla verifica degli accessi
grafana/provisioning/     configurazione della datasource InfluxDB
mosquitto/config/         configurazione del broker e regole ACL
nodered/                  flow e settings di Node-RED (montati in /data)
simulator/                progetto Maven del simulatore
  config/                 configurazione del simulatore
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

Il simulatore gira sul PC. Prima di avviarlo, verifica che Mosquitto sia in esecuzione e che l'utente MQTT `simulator` sia configurato.

**Da IntelliJ IDEA**, apri la radice della repository, sincronizza il progetto Maven e avvia **Simulatore Smart Farm**. Questa configurazione carica il file `.env` della radice. Inserisci in `MQTT_USERNAME` e `MQTT_PASSWORD` le credenziali MQTT del simulatore.

**Da terminale**, dalla radice della repository, con `MQTT_USERNAME` e `MQTT_PASSWORD` esportate nell’ambiente.

```powershell
cd simulator
mvn compile exec:java
```

**Da VS Code**: pannello *Run and Debug* (Ctrl+Shift+D) → configurazione **"Simulatore Smart Farm"** → ▶.

All'avvio, la console mostra `Connessione MQTT attiva` e le misure pubblicate. Usa **Ctrl+C** nel terminale o il pulsante di arresto dell'IDE per fermare il simulatore.

### Configurazione

Il file `simulator/config/simulator.properties` viene letto all'avvio:

| Chiave | Default | Significato |
|---|---|---|
| `mqtt.broker.url` | `tcp://127.0.0.1:1883` | Indirizzo del broker (porta pubblicata da Docker) |
| `mqtt.client.id` | `smartfarm-simulator` | Identificativo del client: deve essere unico sul broker |

Maven include questo file tra le risorse del simulatore. L’avvio standard usa la copia compilata. Si può passare un altro file come primo argomento.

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

**Il simulatore non si connette a Mosquitto.** Controlla `docker compose ps`, `docker compose logs mosquitto` e le credenziali MQTT del simulatore.

**Il simulatore scrive `Risorsa simulator.properties mancante`.** Verifica che `simulator/config/simulator.properties` esista, poi sincronizza Maven e ricompila il modulo.

**Un container resta in `Restarting`.** Di solito c'è un errore nel file di configurazione: `docker compose logs <servizio>` indica file e riga.

## Stato delle funzionalità

- **US-01** comprende lo stack Docker Compose e l'avvio del simulatore sul PC.
- **US-02** comprende autenticazione e ACL MQTT, token InfluxDB separati per scrittura e lettura e una chiave per cifrare le credenziali di Node-RED. La [guida al primo avvio](README-SETUP.md) descrive i controlli di accesso.
- **US-03** prevede l'anagrafica dei campi e dei sensori, ancora da implementare.
- **US-04** comprende la telemetria della sonda simulata `temp-01`, consultabile in Grafana. Riavviare Node-RED può registrare di nuovo l'ultima misura con un nuovo orario.
