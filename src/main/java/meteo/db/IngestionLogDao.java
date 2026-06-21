package meteo.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import meteo.model.IngestionLog;

public final class IngestionLogDao {

    private final Database database;

    public IngestionLogDao(Database database) {
        this.database = database;
    }

    public void save(IngestionLog log) {
        String sql = """
                INSERT INTO ingestion_log
                    (city_id, started_at, finished_at, status, rows_loaded, error_message)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, log.cityId());
            statement.setTimestamp(2, Timestamp.valueOf(log.startedAt()));
            statement.setTimestamp(3, Timestamp.valueOf(log.finishedAt()));
            statement.setString(4, log.status());
            statement.setInt(5, log.rowsLoaded());
            if (log.errorMessage() == null) {
                statement.setNull(6, Types.VARCHAR);
            } else {
                statement.setString(6, log.errorMessage());
            }
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось сохранить запись журнала загрузки", e);
        }
    }
}
