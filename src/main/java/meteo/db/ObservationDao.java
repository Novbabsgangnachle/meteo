package meteo.db;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import meteo.model.DailyObservation;

public final class ObservationDao {

    private final Database database;

    public ObservationDao(Database database) {
        this.database = database;
    }

    public int saveAll(List<DailyObservation> observations) {
        String sql = """
                INSERT INTO observation
                    (city_id, obs_date, temp_mean, temp_min, temp_max, humidity,
                     pressure, wind_speed, wind_max, precipitation, cloud_cover)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (city_id, obs_date) DO UPDATE SET
                    temp_mean = EXCLUDED.temp_mean,
                    temp_min = EXCLUDED.temp_min,
                    temp_max = EXCLUDED.temp_max,
                    humidity = EXCLUDED.humidity,
                    pressure = EXCLUDED.pressure,
                    wind_speed = EXCLUDED.wind_speed,
                    wind_max = EXCLUDED.wind_max,
                    precipitation = EXCLUDED.precipitation,
                    cloud_cover = EXCLUDED.cloud_cover
                """;
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (DailyObservation o : observations) {
                statement.setInt(1, o.cityId());
                statement.setDate(2, Date.valueOf(o.date()));
                setNullableDouble(statement, 3, o.tempMean());
                setNullableDouble(statement, 4, o.tempMin());
                setNullableDouble(statement, 5, o.tempMax());
                setNullableDouble(statement, 6, o.humidity());
                setNullableDouble(statement, 7, o.pressure());
                setNullableDouble(statement, 8, o.windSpeed());
                setNullableDouble(statement, 9, o.windMax());
                setNullableDouble(statement, 10, o.precipitation());
                setNullableDouble(statement, 11, o.cloudCover());
                statement.addBatch();
            }
            int[] result = statement.executeBatch();
            return result.length;
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось сохранить наблюдения", e);
        }
    }

    public List<DailyObservation> findByCity(int cityId) {
        String sql = """
                SELECT city_id, obs_date, temp_mean, temp_min, temp_max, humidity,
                       pressure, wind_speed, wind_max, precipitation, cloud_cover
                FROM observation
                WHERE city_id = ?
                ORDER BY obs_date
                """;
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, cityId);
            try (ResultSet rs = statement.executeQuery()) {
                List<DailyObservation> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(read(rs));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось загрузить наблюдения города " + cityId, e);
        }
    }

    public long countByCity(int cityId) {
        String sql = "SELECT count(*) FROM observation WHERE city_id = ?";
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, cityId);
            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось подсчитать наблюдения города " + cityId, e);
        }
    }

    private void setNullableDouble(PreparedStatement statement, int index, Double value) throws SQLException {
        if (value == null || value.isNaN()) {
            statement.setNull(index, Types.DOUBLE);
        } else {
            statement.setDouble(index, value);
        }
    }

    private DailyObservation read(ResultSet rs) throws SQLException {
        return new DailyObservation(
                rs.getInt("city_id"),
                rs.getDate("obs_date").toLocalDate(),
                nullable(rs, "temp_mean"),
                nullable(rs, "temp_min"),
                nullable(rs, "temp_max"),
                nullable(rs, "humidity"),
                nullable(rs, "pressure"),
                nullable(rs, "wind_speed"),
                nullable(rs, "wind_max"),
                nullable(rs, "precipitation"),
                nullable(rs, "cloud_cover"));
    }

    private Double nullable(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }
}
