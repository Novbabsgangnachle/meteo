package meteo.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.Yaml;

public final class ConfigLoader {

    private ConfigLoader() {
    }

    public static Config load(Path path) {
        try (InputStream in = Files.newInputStream(path)) {
            return parse(in);
        } catch (IOException e) {
            throw new ConfigException("Не удалось прочитать конфигурацию: " + path, e);
        }
    }

    static Config parse(InputStream in) {
        Map<String, Object> root = new Yaml().load(in);
        if (root == null) {
            throw new ConfigException("Конфигурация пуста");
        }

        Map<String, Object> db = section(root, "database");
        Config.Database database = new Config.Database(
                env("METEO_DB_URL", string(db, "url")),
                env("METEO_DB_USER", string(db, "user")),
                env("METEO_DB_PASSWORD", string(db, "password")));

        Map<String, Object> ingestion = section(root, "ingestion");
        LocalDate start = LocalDate.parse(string(ingestion, "startDate"));
        LocalDate end = LocalDate.parse(string(ingestion, "endDate"));

        List<Config.CityConfig> cities = new ArrayList<>();
        Object rawCities = root.get("cities");
        if (!(rawCities instanceof List<?> list) || list.isEmpty()) {
            throw new ConfigException("Не задан список городов (cities)");
        }
        for (Object item : list) {
            Map<?, ?> city = (Map<?, ?>) item;
            cities.add(new Config.CityConfig(
                    String.valueOf(city.get("name")),
                    asDouble(city.get("latitude")),
                    asDouble(city.get("longitude")),
                    String.valueOf(city.get("country")),
                    String.valueOf(city.get("timezone"))));
        }

        Map<String, Object> analysis = section(root, "analysis");
        Map<String, Object> forecast = section(root, "forecast");

        return new Config(
                database,
                start,
                end,
                cities,
                asDouble(analysis.get("precipitationThresholdMm")),
                asDouble(analysis.get("anomalySigma")),
                ((Number) analysis.get("seasonalWindowDays")).intValue(),
                ((Number) forecast.get("horizonDays")).intValue(),
                ((Number) forecast.get("movingAverageWindow")).intValue(),
                asDouble(forecast.get("exponentialAlpha")),
                ((Number) forecast.get("regressionWindowDays")).intValue());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> section(Map<String, Object> root, String key) {
        Object value = root.get(key);
        if (!(value instanceof Map)) {
            throw new ConfigException("Отсутствует секция конфигурации: " + key);
        }
        return (Map<String, Object>) value;
    }

    private static String string(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) {
            throw new ConfigException("Отсутствует параметр: " + key);
        }
        return String.valueOf(value);
    }

    private static double asDouble(Object value) {
        return ((Number) value).doubleValue();
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
