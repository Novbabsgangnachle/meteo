package meteo.model;

import java.time.LocalDate;

public record Forecast(
        int cityId,
        String metric,
        LocalDate targetDate,
        String method,
        double predicted,
        double lowerBound,
        double upperBound) {
}
