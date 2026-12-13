# Smart Farm IoT · Guida al primo avvio

Al termine di questa guida vedrai in Grafana le misure prodotte dai sensori simulati sul tuo PC. Il percorso di una misura è **Java → Mosquitto → Node-RED → InfluxDB → Grafana**. Node-RED inizializza anche SQLite per l’anagrafica e la configurazione della farm. Apri un terminale nella cartella che contiene `docker-compose.yml`.

## 1. Prepara il progetto

Servono Docker con Compose v2, JDK 25 e Maven. Verifica con
`docker compose version`, `java -version` e `mvn -version`.
Esegui i comandi dalla radice del progetto, dove trovi docker-compose.yml.
Docker avvia Mosquitto, Node-RED, InfluxDB e Grafana. Il simulatore Java gira sul PC.

Nel checkout devono essere presenti `.env.example`, `mosquitto/config/mosquitto.conf`,
`mosquitto/config/acl`, `nodered/flows.json`, `nodered/package.json`,
`nodered/package-lock.json`, `database/database.sql` e `grafana/provisioning/datasources/influxdb.yml`.
Se uno di questi file manca, usa il checkout aggiornato prima di procedere.

Al primo avvio, crea .env copiando .env.example. Se .env esiste già, tienilo.
- macOS/Linux: `cp -n .env.example .env`
- PowerShell: `if (!(Test-Path .env)) { Copy-Item .env.example .env }`

Apri `.env` nella radice del progetto con un editor. Il contenuto finale avrà questa forma. Sostituisci i segnaposto sul tuo PC. Puoi completare le righe dei token al passo 3.

```dotenv
MQTT_USERNAME=simulator
MQTT_PASSWORD='<password MQTT scelta per simulator>'
NODE_RED_CREDENTIAL_SECRET=<chiave casuale stabile>
INFLUXDB_NODERED_TOKEN=<token Write del bucket smartfarm>
INFLUXDB_GRAFANA_TOKEN=<token Read del bucket smartfarm>
```

Compose passa i token ai rispettivi container. La configurazione di avvio di VS Code legge dallo stesso file le credenziali MQTT per Java. La password MQTT di `nodered` si inserisce nell’editor Node-RED al passo 4. La chiave `NODE_RED_CREDENTIAL_SECRET` serve a cifrare le credenziali che Node-RED salva dopo il Deploy. Puoi generarla con un gestore di password oppure, se hai OpenSSL, con `openssl rand -hex 32`.

Imposta NODE_RED_CREDENTIAL_SECRET in .env con una stringa casuale lunga e
mantieni lo stesso valore tra gli avvii. Compila i due token InfluxDB al punto 3.
Le credenziali locali restano in .env, nel file passwords di Mosquitto o nel
file delle credenziali di Node-RED. Tieni questi file fuori da Git e usa
credenziali diverse per ogni ruolo.

## 2. Attiva l’autenticazione MQTT e crea gli utenti

Nel file `mosquitto/config/mosquitto.conf` il progetto usa queste tre direttive:

```conf
allow_anonymous false
password_file /mosquitto/config/passwords
acl_file /mosquitto/config/acl
```

Al collegamento, il broker richiede username e password e verifica la password rispetto all’hash nel file `passwords`. A connessione stabilita applica le regole del file `acl` a ogni operazione. I percorsi qui sopra sono interni al container. Sul PC i file corrispondenti si trovano in `mosquitto/config/`.

Solo se mosquitto/config/passwords non esiste, esegui questi due comandi in
ordine. Inserisci una password distinta quando richiesta da ciascun comando.


```
docker compose run --rm --no-deps --entrypoint mosquitto_passwd mosquitto -c /mosquitto/config/passwords simulator
docker compose run --rm --no-deps --entrypoint mosquitto_passwd mosquitto /mosquitto/config/passwords nodered
```


Se il file esiste, usa il secondo formato senza -c per aggiungere un utente
o reimpostarne la password. L'opzione -c sovrascrive un file già esistente.

`mosquitto_passwd` crea il file come utente root, mentre il broker gira come
utente `mosquitto` e non riuscirebbe a leggerlo (nel log: `Unable to open pwfile`,
container in `Restarting`). Dopo ogni modifica al file, restituiscilo all'utente
del broker e riavvialo:

```
docker compose run --rm --no-deps --entrypoint chown mosquitto mosquitto:mosquitto /mosquitto/config/passwords
docker compose restart mosquitto
```

Mosquitto rifiuta l'accesso anonimo. Le ACL assegnano la pubblicazione su
`agriculture/+/+/sensor/+/+` a `simulator` e la sottoscrizione sullo stesso ramo a `nodered`.

### Quale password usa un dispositivo?

Il simulatore attuale apre una connessione MQTT con l’utente `simulator`. Il campo `sensorId` nel messaggio identifica la sonda. Le sonde rappresentate dalla stessa connessione usano le credenziali del simulatore. Se in futuro un dispositivo avrà una connessione e un utente propri, aggiungilo con `mosquitto_passwd` senza `-c`, assegna nel file ACL i topic necessari e imposta quelle credenziali sul dispositivo. Per esempio, un dispositivo con utente `sonda01` che pubblica sul suo topic richiederebbe:

```conf
user sonda01
topic write agriculture/1/field-tomato/sensor/soil_moisture/sonda01
```

Il nodo **Sensor telemetry** ascolta `agriculture/+/+/sensor/+/+`, che include anche questo topic.

## 3. Inizializza InfluxDB e genera i token


```
docker compose up -d mosquitto influxdb
```


Apri http://127.0.0.1:8086. Su una nuova installazione, completa Get Started
creando un account amministratore e impostando smartfarm sia come organizzazione
sia come bucket iniziale. Se l'istanza è già configurata, usa i dati esistenti.

Nell’interfaccia InfluxDB apri **Load Data → API Tokens → Generate API Token → Custom API Token**. Assegna al primo token la descrizione `smartfarm-nodered`, espandi **Buckets**, seleziona **Write** solo per `smartfarm` e genera il token. Copia subito il valore completo in `INFLUXDB_NODERED_TOKEN`.
Ripeti per `smartfarm-grafana`, selezionando solo **Read** sullo stesso bucket. Copia il valore in `INFLUXDB_GRAFANA_TOKEN`. Il token amministratore del primo avvio resta separato.
Salva i valori quando li generi e inseriscili nel file .env.

  INFLUXDB_NODERED_TOKEN  → Write sul bucket smartfarm
  INFLUXDB_GRAFANA_TOKEN  → Read sul bucket smartfarm, con Write disattivato

### Installa le palette di Node-RED e avvia lo stack

Al primo setup e quando cambia `nodered/package-lock.json`, installa le dipendenze
dal lockfile, inclusa `node-red-node-sqlite`. Esegui `npm ci` nel container per
installare il modulo nativo di SQLite per l’ambiente Docker. Se Node-RED è già
in esecuzione, fermalo con `docker compose stop nodered` prima di reinstallare i
pacchetti.

```sh
docker compose run --rm --no-deps --workdir /data --entrypoint npm nodered ci --omit=dev --no-audit --no-fund
docker compose up -d
docker compose ps
```

### Verifica SQLite e apri il database in IntelliJ

Compose monta `database/` in lettura e scrittura su `/database`. All’avvio, il
flow **SQLite initialization** legge `/database/database.sql`, apre o crea
`database/smartfarm.db` sul PC ed esegue tutto lo schema. Le istruzioni
`CREATE TABLE IF NOT EXISTS` consentono di ripetere l’avvio conservando le righe
già presenti. Se la tabella `farm` è vuota, lo script aggiunge Smart Farm Demo
con quattro campi e 34 sensori, inclusi i 31 richiesti dalla US4. Il nodo **initialize at startup** riesegue lo schema.

Esegui `docker compose logs --tail=80 nodered` e cerca il messaggio
`SQLite schema applied; foreign_keys=1`, visibile anche nel pannello Debug.
Il controllo usa la stessa connessione SQLite che esegue lo schema. Riutilizza
la stessa configurazione SQLite per le future query di Node-RED, dopo
l’inizializzazione. Ogni nuova connessione deve abilitare i propri vincoli.

In IntelliJ, dalla finestra **Database**, aggiungi un’origine dati **SQLite** o
aggiorna quella che punta al vecchio file. Seleziona `database/smartfarm.db`
dalla radice del checkout. Se IntelliJ lo richiede, scarica il driver JDBC.
Dopo la connessione, aggiorna la vista delle tabelle oppure esegui le seguenti
query nella console SQL.

```sql
PRAGMA foreign_keys = ON;
PRAGMA foreign_keys;
SELECT name FROM sqlite_schema
WHERE type = 'table' AND name NOT LIKE 'sqlite_%'
ORDER BY name;
PRAGMA foreign_key_check;
```

La prima verifica restituisce `1` per la connessione della console. La query
elenca `crop`, `farm`, `field`, `sensor` e `threshold`. `foreign_key_check`
restituisce zero righe quando i dati rispettano i vincoli.

Se hai già dati in `nodered/smartfarm.db`, ferma Node-RED e chiudi le connessioni
al file precedente. Prima dell’avvio con il nuovo mount, usa il comando `.backup`
della CLI SQLite per copiarlo in `database/smartfarm.db`, solo se la destinazione
è libera. Conserva l’originale. Se entrambi i file contengono dati, verifica le
due copie prima di decidere come unirle.


## 4. Collega Node-RED e avvia il simulatore

Apri Node-RED su http://127.0.0.1:1880. Apri la configurazione del broker dal
nodo MQTT in e imposta server mosquitto, porta 1883, utente nodered e la sua
password. Conferma e fai Deploy. Se il flow contiene un broker separato per
il test MQTT out, configura anche quello con lo stesso utente nodered.
Usa l'host mosquitto da Node-RED e 127.0.0.1 dal PC.

Verifica l’anagrafica prima di avviare Java:

```sh
curl -fsS http://127.0.0.1:1880/api/farm/1
```

La risposta contiene i campi e i sensori letti da SQLite. Se l’azienda ha un altro ID, aggiornalo anche in `simulator/config/simulator.properties`.

Se usi VS Code, apri la radice del progetto e avvia **Run and Debug → Smart Farm Simulator**. Questa configurazione carica il tuo `.env`. Per avviare Java da terminale, segui invece i comandi sotto.

Nel terminale che lancia Java, imposta MQTT_USERNAME=simulator e
MQTT_PASSWORD con la password dell'utente simulator. La variabile d'ambiente
deve arrivare al processo Maven, anche quando si usa un IDE.

macOS (zsh):

```
export MQTT_USERNAME=simulator
read -rs 'MQTT_PASSWORD?Password MQTT di simulator: '
export MQTT_PASSWORD
```


Windows (PowerShell):

```
$env:MQTT_USERNAME = 'simulator'
$env:MQTT_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Password MQTT di simulator' -AsSecureString)).Password
```


Poi, da entrambi i sistemi:

```
cd simulator
mvn compile exec:java
```


Il simulatore carica i campi e i sensori via HTTP e pubblica ogni misura su
`agriculture/<farm>/<field>/sensor/<type>/<id_sensor>` all’intervallo indicato in SQLite.
Controlla che il nodo **Sensor telemetry** sia connesso e che nel pannello Debug
la scrittura su InfluxDB restituisca HTTP 204.

Apri Grafana su http://127.0.0.1:3000. Al primo accesso al container, usa
l'account iniziale admin/admin e imposta una nuova password. La datasource
Smart Farm InfluxDB viene caricata automaticamente. In Explore selezionala
e prova questa query mentre il simulatore è attivo.


```
from(bucket: "smartfarm") |> range(start: -15m) |> filter(fn: (r) => r._measurement == "telemetry" and r._field == "value")
```


## 5. Verifica gli accessi (US-02)

Torna alla radice del progetto prima di usare Docker Compose.

### A. MQTT senza credenziali
   Prova a connetterti da MQTT Explorer con username e password vuoti, oppure:


```
docker compose exec -T mosquitto mosquitto_sub -h 127.0.0.1 -p 1883 -t 'agriculture/1/weather/sensor/rain/weather-rain' -W 5
```


   Atteso: Mosquitto rifiuta la connessione per mancata autorizzazione.

### B. MQTT PUBLISH con l'utente nodered
   Collega Inject → MQTT out. Imposta payload numerico 24, topic
   `agriculture/1/weather/sensor/rain/us02-test`, QoS 1, Retain disattivato e broker con utente
   nodered. Lascia vuoto il Topic di MQTT out per usare msg.topic.

   Per vedere il rifiuto, assicurati che mosquitto.conf contenga log_dest stdout
   e la direttiva temporanea log_type all. Dopo aver modificato il file, esegui:


```
docker compose restart mosquitto
docker compose logs -f --since 1m mosquitto
```


   Quando MQTT out torna connesso, premi Inject. Atteso: Denied PUBLISH sul topic
   di test. Con MQTT 5 il PUBACK può riportare rc135 (Not authorized). Rimuovi la
   direttiva temporanea e riavvia Mosquitto quando hai finito di raccogliere i log.

### C. InfluxDB con token non valido
   Esegui sul PC. Su Windows usa curl.exe al posto di curl.


```
curl -i 'http://127.0.0.1:8086/api/v2/buckets?org=smartfarm' -H 'Authorization: Token us02-token-non-valido'
```


   Atteso: risposta unauthorized.

### D. InfluxDB con il token di Grafana
   Dopo aver confermato che Explore legge le misure, prova una scrittura col
   valore di INFLUXDB_GRAFANA_TOKEN. Carica lo stesso token nel terminale.

   macOS (zsh):  read -rs 'grafanaToken?Token InfluxDB usato da Grafana: '
   PowerShell:  $grafanaToken = [System.Net.NetworkCredential]::new('', (Read-Host 'Token InfluxDB usato da Grafana' -AsSecureString)).Password

   Esegui sul PC. Su Windows usa curl.exe al posto di curl.


```
curl -i 'http://127.0.0.1:8086/api/v2/write?org=smartfarm&bucket=smartfarm' -H "Authorization: Token $grafanaToken" -H 'Content-Type: text/plain' --data-binary 'us02_grafana_write_test value=1i'
```


   Atteso: scrittura rifiutata. Per esempio, forbidden con il messaggio
   insufficient permissions for write. Una risposta 204 indica che il token ha
   scritto un punto di prova e che il controllo non è passato.

   Pulisci la variabile dopo il test.
   macOS (zsh):  unset grafanaToken
   PowerShell:  Remove-Variable grafanaToken

## 6. Ferma e riavvia lo stack

Ferma il simulatore con Ctrl+C. Usa docker compose stop per fermare i container
oppure docker compose down per rimuoverli conservando i volumi. Lo storico
resta nel volume influxdb-data, le dashboard salvate in grafana-data e
l’anagrafica SQLite nel file `database/smartfarm.db` sul PC.
docker compose down -v elimina i volumi e i relativi dati.

Per ripartire, dalla radice esegui `docker compose up -d` e avvia nuovamente Java. Se aggiorni i token in `.env`, esegui di nuovo `docker compose up -d` per applicare le variabili ai container.

## Se la prima misura non arriva

| Sintomo | Controllo |
|---|---|
| Mosquitto si riavvia | Apri `docker compose logs mosquitto` e verifica che esistano i file `passwords` e `acl` montati nel container. |
| Java si ferma durante il caricamento dell’anagrafica | Controlla che Node-RED risponda su `/api/farm/<id>` e che l’azienda esista in SQLite. |
| Java segnala che mancano le credenziali | Verifica che Maven riceva le due variabili MQTT oppure usa la configurazione VS Code dalla radice del progetto. |
| MQTT in resta disconnesso | Controlla hostname `mosquitto`, porta 1883 e password dell’utente `nodered`, poi premi Deploy. |
| Node-RED riceve le misure e InfluxDB rifiuta la scrittura | Controlla il token Write, l’organizzazione e il bucket. Dopo una modifica a `.env`, esegui `docker compose up -d`. |
| Node-RED riceve HTTP 204 ma Grafana non mostra dati | In Explore scegli la datasource Smart Farm InfluxDB e un intervallo che includa l’ultima pubblicazione. |

## Riferimenti

Mosquitto — gestione utenti: https://mosquitto.org/man/mosquitto_passwd-1.html
InfluxDB OSS v2 — token: https://docs.influxdata.com/influxdb/v2/admin/tokens/create-token/
InfluxDB OSS v2 — scrittura: https://docs.influxdata.com/influxdb/v2/api/write/
