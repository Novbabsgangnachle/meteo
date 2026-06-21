package meteo.forecast;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import meteo.model.DailyObservation;
import meteo.model.Forecast;

public final class BacktestEvaluator {

    public record MethodScore(
            String method,
            int shortHorizon,
            int midHorizon,
            int longHorizon,
            double maeShort,
            double maeMid,
            double maeLong,
            double rmseLong,
            int samples) {
    }

    private final Forecaster forecaster;
    private final int horizon;
    private final int movingAverageWindow;

    public BacktestEvaluator(Forecaster forecaster, int horizon, int movingAverageWindow) {
        this.forecaster = forecaster;
        this.horizon = horizon;
        this.movingAverageWindow = movingAverageWindow;
    }

    public List<MethodScore> evaluate(Collection<List<DailyObservation>> seriesByCity) {
        Map<String, Map<Integer, List<Double>>> errors = new LinkedHashMap<>();
        for (List<DailyObservation> obs : seriesByCity) {
            accumulate(obs, errors);
        }

        int shortHorizon = 1;
        int midHorizon = Math.min(7, horizon);
        List<MethodScore> scores = new ArrayList<>();
        for (Map.Entry<String, Map<Integer, List<Double>>> entry : errors.entrySet()) {
            Map<Integer, List<Double>> byOffset = entry.getValue();
            scores.add(new MethodScore(
                    entry.getKey(),
                    shortHorizon, midHorizon, horizon,
                    mae(byOffset.get(shortHorizon)),
                    mae(byOffset.get(midHorizon)),
                    mae(byOffset.get(horizon)),
                    rmse(byOffset.get(horizon)),
                    count(byOffset.get(horizon))));
        }
        return scores;
    }

    private void accumulate(List<DailyObservation> obs, Map<String, Map<Integer, List<Double>>> errors) {
        List<DailyObservation> series = obs.stream().filter(o -> o.tempMean() != null).toList();
        Map<LocalDate, Double> actuals = new HashMap<>();
        for (DailyObservation o : series) {
            actuals.put(o.date(), o.tempMean());
        }
        for (int i = movingAverageWindow + 1; i < series.size() - 1; i++) {
            List<DailyObservation> prefix = series.subList(0, i + 1);
            LocalDate origin = prefix.getLast().date();
            for (Forecast forecast : forecaster.forecast(0, prefix)) {
                Double actual = actuals.get(forecast.targetDate());
                if (actual == null) {
                    continue;
                }
                int offset = (int) ChronoUnit.DAYS.between(origin, forecast.targetDate());
                errors.computeIfAbsent(forecast.method(), k -> new LinkedHashMap<>())
                        .computeIfAbsent(offset, k -> new ArrayList<>())
                        .add(actual - forecast.predicted());
            }
        }
    }

    private double mae(List<Double> values) {
        if (values == null || values.isEmpty()) {
            return Double.NaN;
        }
        double sum = 0;
        for (double value : values) {
            sum += Math.abs(value);
        }
        return sum / values.size();
    }

    private double rmse(List<Double> values) {
        if (values == null || values.isEmpty()) {
            return Double.NaN;
        }
        double sum = 0;
        for (double value : values) {
            sum += value * value;
        }
        return Math.sqrt(sum / values.size());
    }

    private int count(List<Double> values) {
        return values == null ? 0 : values.size();
    }
}
