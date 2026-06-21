package meteo.forecast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import meteo.model.DailyObservation;
import meteo.model.Forecast;
import org.junit.jupiter.api.Test;

class ForecasterTest {

    @Test
    void producesForecastForEachMethodAndDay() {
        List<DailyObservation> obs = risingSeries(60);
        List<Forecast> forecasts = new Forecaster(5, 7, 0.3, 30).forecast(1, obs);

        assertFalse(forecasts.isEmpty());
        assertEquals(15, forecasts.size());
    }

    @Test
    void linearRegressionFollowsRisingTrend() {
        List<DailyObservation> obs = risingSeries(60);
        List<Forecast> regression = new Forecaster(5, 7, 0.3, 30).forecast(1, obs).stream()
                .filter(f -> f.method().equals(Forecaster.LINEAR_REGRESSION))
                .toList();

        for (int i = 1; i < regression.size(); i++) {
            assertTrue(regression.get(i).predicted() > regression.get(i - 1).predicted());
        }
        double lastActual = obs.getLast().tempMean();
        assertTrue(regression.getFirst().predicted() > lastActual - 1e-6);
    }

    private List<DailyObservation> risingSeries(int days) {
        List<DailyObservation> obs = new ArrayList<>();
        LocalDate date = LocalDate.of(2024, 1, 1);
        for (int i = 0; i < days; i++) {
            double temp = 0.1 * i;
            obs.add(new DailyObservation(1, date.plusDays(i), temp, temp, temp,
                    50.0, 1000.0, 5.0, 8.0, 0.0, 40.0));
        }
        return obs;
    }
}
