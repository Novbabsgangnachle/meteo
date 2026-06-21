package meteo.anomaly;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import meteo.model.Anomaly;
import meteo.model.DailyObservation;
import org.junit.jupiter.api.Test;

class AnomalyDetectorTest {

    @Test
    void detectsSeasonalHighTemperature() {
        List<DailyObservation> obs = new ArrayList<>();
        for (int year = 2010; year <= 2019; year++) {
            obs.add(observation(LocalDate.of(year, 1, 15), 0.0));
        }
        obs.add(observation(LocalDate.of(2020, 1, 15), 30.0));

        List<Anomaly> anomalies = new AnomalyDetector(2.5, 0).detect(1, obs);

        long high = anomalies.stream()
                .filter(a -> a.type().equals("Аномально высокая температура"))
                .count();
        assertEquals(1, high);
    }

    @Test
    void detectsSharpTemperatureDrop() {
        List<DailyObservation> obs = List.of(
                observation(LocalDate.of(2020, 3, 1), 10.0),
                observation(LocalDate.of(2020, 3, 2), -5.0));

        List<Anomaly> anomalies = new AnomalyDetector(2.5, 0).detect(1, obs);

        assertTrue(anomalies.stream().anyMatch(a -> a.type().equals("Резкое падение температуры")));
    }

    private DailyObservation observation(LocalDate date, double temp) {
        return new DailyObservation(1, date, temp, temp, temp, 50.0, 1000.0, 5.0, 8.0, null, 40.0);
    }
}
