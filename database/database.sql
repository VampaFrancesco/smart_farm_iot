PRAGMA foreign_keys = ON;

BEGIN IMMEDIATE;

CREATE TABLE IF NOT EXISTS farm (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS crop (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS field (
    id TEXT PRIMARY KEY NOT NULL,
    farm_id INTEGER NOT NULL,
    crop_id INTEGER NOT NULL,
    name TEXT NOT NULL,
    area REAL,
    latitude REAL,
    longitude REAL,
    FOREIGN KEY (farm_id) REFERENCES farm(id),
    FOREIGN KEY (crop_id) REFERENCES crop(id),
    UNIQUE (id, farm_id)
);

CREATE TABLE IF NOT EXISTS sensor (
    id TEXT PRIMARY KEY NOT NULL,
    farm_id INTEGER NOT NULL,
    field_id TEXT,
    type TEXT NOT NULL,
    unit TEXT NOT NULL,
    depth REAL,
    sampling_interval INTEGER NOT NULL CHECK (sampling_interval > 0),
    FOREIGN KEY (farm_id) REFERENCES farm(id),
    FOREIGN KEY (field_id, farm_id) REFERENCES field(id, farm_id)
);

CREATE TABLE IF NOT EXISTS threshold (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    crop_id INTEGER NOT NULL,
    sensor_type TEXT NOT NULL,
    min_value REAL,
    max_value REAL,
    severity TEXT NOT NULL CHECK (severity IN ('warning', 'critical')),
    FOREIGN KEY (crop_id) REFERENCES crop(id),
    UNIQUE (crop_id, sensor_type, severity)
);

-- Populate the demo only when there are no farms. The temporary table holds
-- the new farm ID for this initialization and stays empty on later startups.
CREATE TEMP TABLE demo_farm_id (id INTEGER PRIMARY KEY);

INSERT INTO farm (name)
SELECT 'Smart Farm Demo'
WHERE NOT EXISTS (SELECT 1 FROM farm);

INSERT INTO demo_farm_id (id)
SELECT last_insert_rowid()
WHERE changes() = 1;

WITH demo_crops (name) AS (
    VALUES ('tomato'), ('grapevine'), ('maize'), ('olive')
)
INSERT OR IGNORE INTO crop (name)
SELECT demo_crops.name
FROM demo_crops CROSS JOIN demo_farm_id;

WITH demo_fields (id, crop_name, name, area, latitude, longitude) AS (
    VALUES
        ('field-tomato', 'tomato', 'Campo di pomodori', 1.2, 42.3512, 13.4021),
        ('field-vine', 'grapevine', 'Vigneto', 2.5, 42.3490, 13.4055),
        ('field-maize', 'maize', 'Campo di mais', 3.0, 42.3478, 13.3987),
        ('field-olive', 'olive', 'Oliveto', 1.8, 42.3525, 13.3960)
)
INSERT INTO field (id, farm_id, crop_id, name, area, latitude, longitude)
SELECT demo_fields.id, demo_farm_id.id, crop.id, demo_fields.name,
       demo_fields.area, demo_fields.latitude, demo_fields.longitude
FROM demo_fields
JOIN crop ON crop.name = demo_fields.crop_name
CROSS JOIN demo_farm_id;

-- Depth is in centimetres and sampling_interval is in seconds.
-- A NULL field_id identifies a sensor of the farm's weather station.
WITH demo_sensors (id, field_id, type, unit, depth, sampling_interval) AS (
    VALUES
        ('tomato-soil-moisture-20', 'field-tomato', 'soil_moisture', '%', 20, 5),
        ('tomato-soil-moisture-40', 'field-tomato', 'soil_moisture', '%', 40, 5),
        ('tomato-soil-temperature', 'field-tomato', 'soil_temperature', '°C', NULL, 5),
        ('tomato-air-temperature', 'field-tomato', 'air_temperature', '°C', NULL, 5),
        ('tomato-air-humidity', 'field-tomato', 'air_humidity', '%', NULL, 5),
        ('tomato-soil-ph', 'field-tomato', 'soil_ph', '1', NULL, 5),
        ('tomato-soil-salinity', 'field-tomato', 'soil_salinity', 'dS/m', NULL, 5),
        ('vine-soil-moisture-30', 'field-vine', 'soil_moisture', '%', 30, 10),
        ('vine-soil-moisture-60', 'field-vine', 'soil_moisture', '%', 60, 10),
        ('vine-soil-temperature', 'field-vine', 'soil_temperature', '°C', NULL, 10),
        ('vine-air-temperature', 'field-vine', 'air_temperature', '°C', NULL, 10),
        ('vine-air-humidity', 'field-vine', 'air_humidity', '%', NULL, 10),
        ('vine-soil-ph', 'field-vine', 'soil_ph', '1', NULL, 10),
        ('vine-soil-salinity', 'field-vine', 'soil_salinity', 'dS/m', NULL, 10),
        ('vine-light-intensity', 'field-vine', 'light_intensity', 'lx', NULL, 10),
        ('vine-air-quality-pm25', 'field-vine', 'air_quality', 'µg/m³', NULL, 10),
        ('maize-soil-moisture-20', 'field-maize', 'soil_moisture', '%', 20, 5),
        ('maize-soil-moisture-40', 'field-maize', 'soil_moisture', '%', 40, 5),
        ('maize-soil-temperature', 'field-maize', 'soil_temperature', '°C', NULL, 5),
        ('maize-air-temperature', 'field-maize', 'air_temperature', '°C', NULL, 5),
        ('maize-air-humidity', 'field-maize', 'air_humidity', '%', NULL, 5),
        ('maize-soil-ph', 'field-maize', 'soil_ph', '1', NULL, 5),
        ('maize-soil-salinity', 'field-maize', 'soil_salinity', 'dS/m', NULL, 5),
        ('olive-soil-moisture-30', 'field-olive', 'soil_moisture', '%', 30, 15),
        ('olive-soil-moisture-60', 'field-olive', 'soil_moisture', '%', 60, 15),
        ('olive-soil-temperature', 'field-olive', 'soil_temperature', '°C', NULL, 15),
        ('olive-air-temperature', 'field-olive', 'air_temperature', '°C', NULL, 15),
        ('olive-air-humidity', 'field-olive', 'air_humidity', '%', NULL, 15),
        ('olive-soil-ph', 'field-olive', 'soil_ph', '1', NULL, 15),
        ('olive-soil-salinity', 'field-olive', 'soil_salinity', 'dS/m', NULL, 15),
        ('weather-rain', NULL, 'rain', 'mm', NULL, 10),
        ('weather-solar-radiation', NULL, 'solar_radiation', 'W/m²', NULL, 10),
        ('weather-wind-speed', NULL, 'wind_speed', 'm/s', NULL, 10),
        ('weather-snow', NULL, 'snow', 'cm', NULL, 10)
)
INSERT INTO sensor (id, farm_id, field_id, type, unit, depth, sampling_interval)
SELECT demo_sensors.id, demo_farm_id.id, demo_sensors.field_id, demo_sensors.type,
       demo_sensors.unit, demo_sensors.depth, demo_sensors.sampling_interval
FROM demo_sensors
CROSS JOIN demo_farm_id;

DROP TABLE demo_farm_id;
COMMIT;
