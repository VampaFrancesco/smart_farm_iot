PRAGMA foreign_keys = ON;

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
                                      sampling_interval INTEGER NOT NULL
                                      CHECK (sampling_interval > 0),
    FOREIGN KEY (farm_id) REFERENCES farm(id),
    FOREIGN KEY (field_id, farm_id)
    REFERENCES field(id, farm_id)
    );

CREATE TABLE IF NOT EXISTS threshold (
                                         id INTEGER PRIMARY KEY AUTOINCREMENT,
                                         crop_id INTEGER NOT NULL,
                                         sensor_type TEXT NOT NULL,
                                         min_value REAL,
                                         max_value REAL,
                                         severity TEXT NOT NULL
                                         CHECK (severity IN ('warning', 'critical')),
    FOREIGN KEY (crop_id) REFERENCES crop(id),
    UNIQUE (crop_id, sensor_type, severity)
    );

