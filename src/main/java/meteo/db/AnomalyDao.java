package meteo.db;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import meteo.model.Anomaly;

public final class AnomalyDao {

    private final Database database;

    public AnomalyDao(Database database) {
        this.database = database;
    }

    public void deleteByCity(int cityId) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM anomaly WHERE city_id = ?")) {
            statement.setInt(1, cityId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось очистить аномалии города " + cityId, e);
        }
    }

    public void saveAll(List<Anomaly> anomalies) {
        String sql = """
                INSERT INTO anomaly (city_id, obs_date, metric, value, expected, deviation, type)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (Anomaly a : anomalies) {
                statement.setInt(1, a.cityId());
                statement.setDate(2, Date.valueOf(a.date()));
                statement.setString(3, a.metric());
                statement.setDouble(4, a.value());
                statement.setDouble(5, a.expected());
                statement.setDouble(6, a.deviation());
                statement.setString(7, a.type());
                statement.addBatch();
            }
            statement.executeBatch();
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось сохранить аномалии", e);
        }
    }
}
