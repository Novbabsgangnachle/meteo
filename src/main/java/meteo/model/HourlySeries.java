package meteo.model;

import java.time.LocalDateTime;
import java.util.List;

public record HourlySeries(
        List<LocalDateTime> times,
        double[] temperature,
        double[] humidity,
        double[] pressure,
        double[] windSpeed,
        double[] precipitation,
        double[] cloudCover) {

    public int size() {
        return times.size();
    }
}
