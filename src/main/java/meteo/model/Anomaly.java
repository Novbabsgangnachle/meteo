package meteo.model;

import java.time.LocalDate;

public record Anomaly(
        int cityId,
        LocalDate date,
        String metric,
        double value,
        double expected,
        double deviation,
        String type) {
}
