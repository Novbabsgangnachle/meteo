package meteo.db;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import meteo.model.Forecast;

public final class ForecastDao {

    private final Database database;

    public ForecastDao(Database database) {
        this.database = database;
    }

    public void deleteByCity(int cityId) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM forecast WHERE city_id = ?")) {
            statement.setInt(1, cityId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось очистить прогнозы города " + cityId, e);
        }
    }

    public void saveAll(List<Forecast> forecasts) {
        String sql = """
                INSERT INTO forecast (city_id, metric, target_date, method, predicted, lower_bound, upper_bound)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (Forecast f : forecasts) {
                statement.setInt(1, f.cityId());
                statement.setString(2, f.metric());
                statement.setDate(3, Date.valueOf(f.targetDate()));
                statement.setString(4, f.method());
                statement.setDouble(5, f.predicted());
                statement.setDouble(6, f.lowerBound());
                statement.setDouble(7, f.upperBound());
                statement.addBatch();
            }
            statement.executeBatch();
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось сохранить прогнозы", e);
        }
    }
}
