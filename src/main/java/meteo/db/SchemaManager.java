package meteo.db;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class SchemaManager {

    private static final String[] DDL = {
            """
            CREATE TABLE IF NOT EXISTS city (
                id          SERIAL PRIMARY KEY,
                name        TEXT NOT NULL UNIQUE,
                latitude    DOUBLE PRECISION NOT NULL,
                longitude   DOUBLE PRECISION NOT NULL,
                country     TEXT NOT NULL,
                timezone    TEXT NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS observation (
                id            SERIAL PRIMARY KEY,
                city_id       INTEGER NOT NULL REFERENCES city(id),
                obs_date      DATE NOT NULL,
                temp_mean     DOUBLE PRECISION,
                temp_min      DOUBLE PRECISION,
                temp_max      DOUBLE PRECISION,
                humidity      DOUBLE PRECISION,
                pressure      DOUBLE PRECISION,
                wind_speed    DOUBLE PRECISION,
                wind_max      DOUBLE PRECISION,
                precipitation DOUBLE PRECISION,
                cloud_cover   DOUBLE PRECISION,
                UNIQUE (city_id, obs_date)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS ingestion_log (
                id            SERIAL PRIMARY KEY,
                city_id       INTEGER REFERENCES city(id),
                started_at    TIMESTAMP NOT NULL,
                finished_at   TIMESTAMP NOT NULL,
                status        TEXT NOT NULL,
                rows_loaded   INTEGER NOT NULL,
                error_message TEXT
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS anomaly (
                id          SERIAL PRIMARY KEY,
                city_id     INTEGER NOT NULL REFERENCES city(id),
                obs_date    DATE NOT NULL,
                metric      TEXT NOT NULL,
                value       DOUBLE PRECISION NOT NULL,
                expected    DOUBLE PRECISION NOT NULL,
                deviation   DOUBLE PRECISION NOT NULL,
                type        TEXT NOT NULL,
                detected_at TIMESTAMP NOT NULL DEFAULT now()
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS forecast (
                id          SERIAL PRIMARY KEY,
                city_id     INTEGER NOT NULL REFERENCES city(id),
                metric      TEXT NOT NULL,
                target_date DATE NOT NULL,
                method      TEXT NOT NULL,
                predicted   DOUBLE PRECISION NOT NULL,
                lower_bound DOUBLE PRECISION NOT NULL,
                upper_bound DOUBLE PRECISION NOT NULL,
                created_at  TIMESTAMP NOT NULL DEFAULT now()
            )
            """,
            "CREATE INDEX IF NOT EXISTS idx_observation_city_date ON observation (city_id, obs_date)",
            "CREATE INDEX IF NOT EXISTS idx_anomaly_city ON anomaly (city_id)",
            "CREATE INDEX IF NOT EXISTS idx_forecast_city ON forecast (city_id)"
    };

    private final Database database;

    public SchemaManager(Database database) {
        this.database = database;
    }

    public void initialize() {
        try (Connection connection = database.open();
             Statement statement = connection.createStatement()) {
            for (String ddl : DDL) {
                statement.execute(ddl);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось создать схему базы данных", e);
        }
    }
}
