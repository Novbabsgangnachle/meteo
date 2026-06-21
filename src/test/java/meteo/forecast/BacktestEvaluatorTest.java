package meteo.forecast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import meteo.forecast.BacktestEvaluator.MethodScore;
import meteo.model.DailyObservation;
import org.junit.jupiter.api.Test;

class BacktestEvaluatorTest {

    @Test
    void evaluatesEveryMethodWithFiniteErrors() {
        Forecaster forecaster = new Forecaster(5, 7, 0.3, 30);
        BacktestEvaluator evaluator = new BacktestEvaluator(forecaster, 5, 7);

        List<MethodScore> scores = evaluator.evaluate(List.of(series(120)));

        assertEquals(3, scores.size());
        for (MethodScore score : scores) {
            assertTrue(score.samples() > 0);
            assertFalse(Double.isNaN(score.maeLong()));
            assertFalse(Double.isNaN(score.rmseLong()));
        }
    }

    private List<DailyObservation> series(int days) {
        List<DailyObservation> obs = new ArrayList<>();
        LocalDate date = LocalDate.of(2022, 1, 1);
        for (int i = 0; i < days; i++) {
            double temp = 5 + 10 * Math.sin(i / 15.0);
            obs.add(new DailyObservation(1, date.plusDays(i), temp, temp, temp,
                    50.0, 1000.0, 5.0, 8.0, 0.0, 40.0));
        }
        return obs;
    }
}
