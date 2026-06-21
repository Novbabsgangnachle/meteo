package meteo.model;

import java.time.LocalDate;

public record DailyObservation(
        int cityId,
        LocalDate date,
        Double tempMean,
        Double tempMin,
        Double tempMax,
        Double humidity,
        Double pressure,
        Double windSpeed,
        Double windMax,
        Double precipitation,
        Double cloudCover) {
}
