package meteo.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import meteo.config.Config;
import meteo.model.City;

public final class CityDao {

    private final Database database;

    public CityDao(Database database) {
        this.database = database;
    }

    public City upsert(Config.CityConfig city) {
        String sql = """
                INSERT INTO city (name, latitude, longitude, country, timezone)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (name) DO UPDATE SET
                    latitude = EXCLUDED.latitude,
                    longitude = EXCLUDED.longitude,
                    country = EXCLUDED.country,
                    timezone = EXCLUDED.timezone
                RETURNING id, name, latitude, longitude, country, timezone
                """;
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, city.name());
            statement.setDouble(2, city.latitude());
            statement.setDouble(3, city.longitude());
            statement.setString(4, city.country());
            statement.setString(5, city.timezone());
            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
                return read(rs);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось сохранить город: " + city.name(), e);
        }
    }

    public List<City> findAll() {
        String sql = "SELECT id, name, latitude, longitude, country, timezone FROM city ORDER BY name";
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            List<City> cities = new ArrayList<>();
            while (rs.next()) {
                cities.add(read(rs));
            }
            return cities;
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось загрузить список городов", e);
        }
    }

    private City read(ResultSet rs) throws SQLException {
        return new City(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getDouble("latitude"),
                rs.getDouble("longitude"),
                rs.getString("country"),
                rs.getString("timezone"));
    }
}
