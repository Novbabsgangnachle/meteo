package meteo.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import meteo.config.Config;

public final class Database {

    private final String url;
    private final String user;
    private final String password;

    public Database(Config.Database config) {
        this.url = config.url();
        this.user = config.user();
        this.password = config.password();
    }

    public Connection open() {
        try {
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось подключиться к базе данных: " + url, e);
        }
    }
}
