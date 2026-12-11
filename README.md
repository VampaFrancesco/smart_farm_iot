# Smart Farm IoT

Il progetto mira a monitorare un'azienda agricola con più appezzamenti (pomodoro, vite, mais, olivo) e una stazione meteo. L'anagrafica dell'azienda (campi, colture e sensori) è descritta in un unico file, `config/farm.json`, letto sia dal simulatore sia da Node-RED. La versione attuale simula una sonda di temperatura e consente di consultare le misure in Grafana.

Progetto del corso Software Engineering for IoT, A.A. 2026/2027 — Francesco Vampa, Matteo Cardarelli.

## Architettura

```
Simulatore Java (sul PC) ──MQTT──► Mosquitto ──► Node-RED ──► InfluxDB ──► Grafana
```

| Componente | Dove gira | Ruolo |
|---|---|---|
| Simulatore Java 25 (Maven, Eclipse Paho) | Sul PC, da IDE o terminale | Pubblica una misura di temperatura ogni 5 secondi su `smartfarm/telemetry/test` |
| Eclipse Mosquitto | Docker | Autentica i client e applica le ACL MQTT |
| Node-RED | Docker | Legge l'anagrafica, riceve la telemetria MQTT e la scrive in InfluxDB |
| InfluxDB 2 | Docker | Database time-series |
| Grafana | Docker | Consulta la telemetria in Explore tramite la datasource InfluxDB preconfigurata |

## Struttura della repository

```
docker-compose.yml        servizi Docker (Mosquitto, Node-RED, InfluxDB, Grafana)
.env.example              modello per la configurazione locale
README-SETUP.md           guida al primo avvio e alla verifica degli accessi
config/farm.json          anagrafica di azienda, campi e sensori (condivisa da simulatore e Node-RED)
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

Il simulatore gira sul PC. Prima di avviarlo, verifica che Mosquitto sia in esecuzione e che l'utente MQTT `simulator` sia configurato.

**Da IntelliJ IDEA**, apri la radice della repository, sincronizza il progetto Maven e avvia **Smart Farm Simulator**. Questa configurazione carica il file `.env` della radice. Inserisci in `MQTT_USERNAME` e `MQTT_PASSWORD` le credenziali MQTT del simulatore.

**Da terminale**, dalla radice della repository, con `MQTT_USERNAME` e `MQTT_PASSWORD` esportate nell’ambiente.

```powershell
cd simulator
mvn compile exec:java
```

**Da VS Code**: pannello *Run and Debug* (Ctrl+Shift+D) → configurazione **"Smart Farm Simulator"** → ▶.

All'avvio, la console mostra l'anagrafica caricata (`Farm registry loaded from ...` con un riepilogo per campo), poi `MQTT connection established` e le misure pubblicate. Se `config/farm.json` non è valido, il simulatore si ferma subito e indica l'errore. Usa **Ctrl+C** nel terminale o il pulsante di arresto dell'IDE per fermare il simulatore.

### Configurazione

Il file `simulator/config/simulator.properties` viene letto all'avvio:

| Chiave | Default | Significato |
|---|---|---|
| `mqtt.broker.url` | `tcp://127.0.0.1:1883` | Indirizzo del broker (porta pubblicata da Docker) |
| `mqtt.client.id` | `smartfarm-simulator` | Identificativo del client: deve essere unico sul broker |
| `farm.config.path` | `../config/farm.json` | File dell'anagrafica. I percorsi relativi partono dalla cartella `simulator`, la directory di lavoro di tutte le modalità di avvio |

Il file viene letto dal disco a ogni avvio: dopo una modifica basta riavviare il simulatore, senza ricompilare. Si può passare un altro file di impostazioni come primo argomento.

### Test

Dalla cartella `simulator`:

```powershell
mvn test
```

I test JUnit verificano l'anagrafica della demo (quattro colture, 31 sensori, due sonde di umidità a profondità diverse per campo) e che il caricamento rifiuti i file non validi: id duplicati o non utilizzabili nei topic, sonde di umidità senza profondità, chiavi sconosciute, coordinate fuori intervallo.

## Anagrafica dell'azienda (`config/farm.json`)

Il file descrive l'azienda, la stazione meteo e i campi con i loro sensori. È l'unica fonte di questi dati: il simulatore lo legge all'avvio, Node-RED lo legge dalla cartella montata in sola lettura `/config`.

```
farm
  id, name, location { lat, lon }
  weatherStation
    sensors [ { id, type } ]
fields [
  { id, name, crop, areaHa, location { lat, lon },
    sensors [ { id, type, depthCm (solo per le sonde di umidità) } ] }
]
```

La demo contiene quattro campi (`field-tomato`, `field-vine`, `field-maize`, `field-olive`) con sette sensori ciascuno e una stazione meteo con pioggia, radiazione solare e vento.

| Tipo (`type`) | Dove | Note |
|---|---|---|
| `soil_moisture` | campo | due sonde per campo, `depthCm` obbligatorio |
| `soil_temperature`, `air_temperature`, `air_humidity`, `soil_ph`, `soil_salinity` | campo | |
| `rain`, `solar_radiation`, `wind_speed` | stazione meteo | |

**Regole controllate al caricamento** (dal simulatore e da Node-RED):

- gli id di azienda, campi e sensori usano solo lettere minuscole, cifre e trattini singoli (`tomato-soil-ph`), perché compaiono nei topic MQTT;
- ogni id di campo e di sensore è unico in tutto il file; un sensore appartiene a un solo campo oppure alla stazione meteo;
- i tipi usano lettere minuscole, cifre e `_`;
- le coordinate sono nei limiti (latitudine ±90, longitudine ±180) e la superficie è positiva;
- il simulatore rifiuta anche le chiavi sconosciute, per esempio un nome scritto male.

**Aggiungere un campo o un sensore.** Modifica `config/farm.json` rispettando le regole, poi:

1. esegui `mvn test` dalla cartella `simulator`: il test sulla demo segnala il numero di sensori cambiato, da aggiornare se la modifica è voluta;
2. riavvia il simulatore;
3. in Node-RED, nella scheda **Farm registry**, premi il pulsante del nodo **load at start-up** per ricaricare il file senza riavviare.

In Node-RED l'anagrafica è disponibile a tutti i flow nel contesto globale: `global.get("farm")` contiene il file intero, `global.get("sensors")[id]` restituisce tipo, profondità, posizione (`field` o `weather`), campo e coltura di un sensore. Se il file non è valido, il nodo **validate and store registry** diventa rosso, il pannello Debug mostra gli errori e resta in uso l'anagrafica caricata in precedenza.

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
| Anagrafica di azienda, campi e sensori | `config/farm.json` | ✅ |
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

**Il simulatore scrive `Simulator settings not found` o `Farm registry not found`.** Il messaggio indica il percorso cercato. Verifica che il simulatore parta dalla cartella `simulator` (le configurazioni di IntelliJ e VS Code lo fanno già) e che `farm.config.path` punti a `config/farm.json`.

**Il simulatore si ferma con un errore sull'anagrafica** (per esempio `Duplicate sensor id`). Il messaggio indica il campo o il sensore da correggere in `config/farm.json`.

**Un container resta in `Restarting`.** Di solito c'è un errore nel file di configurazione: `docker compose logs <servizio>` indica file e riga.

## Stato delle funzionalità

- **US-01** comprende lo stack Docker Compose e l'avvio del simulatore sul PC.
- **US-02** comprende autenticazione e ACL MQTT, token InfluxDB separati per scrittura e lettura e una chiave per cifrare le credenziali di Node-RED. La [guida al primo avvio](README-SETUP.md) descrive i controlli di accesso.
- **US-03** comprende l'anagrafica di azienda, campi e sensori in `config/farm.json`, validata e caricata dal simulatore all'avvio e da Node-RED nel contesto globale, con test JUnit.
- **US-04** comprende la telemetria della sonda simulata `temp-01`, consultabile in Grafana. Riavviare Node-RED può registrare di nuovo l'ultima misura con un nuovo orario.
