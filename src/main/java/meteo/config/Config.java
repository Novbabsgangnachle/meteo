package meteo.config;

import java.time.LocalDate;
import java.util.List;

public record Config(
        Database database,
        LocalDate startDate,
        LocalDate endDate,
        List<CityConfig> cities,
        double precipitationThresholdMm,
        double anomalySigma,
        int seasonalWindowDays,
        int forecastHorizonDays,
        int movingAverageWindow,
        double exponentialAlpha,
        int regressionWindowDays) {

    public record Database(String url, String user, String password) {
    }

    public record CityConfig(String name, double latitude, double longitude, String country, String timezone) {
    }
}
