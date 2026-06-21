package meteo.forecast;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import meteo.model.DailyObservation;
import meteo.model.Forecast;
import meteo.stat.Regression;
import meteo.stat.Statistics;

public final class Forecaster {

    public static final String MOVING_AVERAGE = "Скользящее среднее";
    public static final String EXPONENTIAL_SMOOTHING = "Экспоненциальное сглаживание";
    public static final String LINEAR_REGRESSION = "Линейная регрессия";

    private static final double CONFIDENCE_Z = 1.96;
    private static final String METRIC = "temperature";

    private final int horizonDays;
    private final int movingAverageWindow;
    private final double alpha;
    private final int regressionWindow;

    public Forecaster(int horizonDays, int movingAverageWindow, double alpha, int regressionWindow) {
        this.horizonDays = horizonDays;
        this.movingAverageWindow = movingAverageWindow;
        this.alpha = alpha;
        this.regressionWindow = regressionWindow;
    }

    public List<Forecast> forecast(int cityId, List<DailyObservation> observations) {
        List<DailyObservation> series = observations.stream()
                .filter(o -> o.tempMean() != null)
                .toList();
        List<Forecast> forecasts = new ArrayList<>();
        if (series.size() < movingAverageWindow + 2) {
            return forecasts;
        }
        LocalDate lastDate = series.getLast().date();
        forecasts.addAll(movingAverage(cityId, series, lastDate));
        forecasts.addAll(exponentialSmoothing(cityId, series, lastDate));
        forecasts.addAll(linearRegression(cityId, series, lastDate));
        return forecasts;
    }

    private List<Forecast> movingAverage(int cityId, List<DailyObservation> series, LocalDate lastDate) {
        double[] window = lastValues(series, movingAverageWindow);
        double level = Statistics.mean(window);
        double band = CONFIDENCE_Z * Statistics.standardDeviation(window);
        return flatForecast(cityId, lastDate, level, band, MOVING_AVERAGE);
    }

    private List<Forecast> exponentialSmoothing(int cityId, List<DailyObservation> series, LocalDate lastDate) {
        double level = series.getFirst().tempMean();
        List<Double> errors = new ArrayList<>();
        for (int i = 1; i < series.size(); i++) {
            double actual = series.get(i).tempMean();
            errors.add(actual - level);
            level = alpha * actual + (1 - alpha) * level;
        }
        double band = CONFIDENCE_Z * Statistics.standardDeviation(toArray(errors));
        return flatForecast(cityId, lastDate, level, band, EXPONENTIAL_SMOOTHING);
    }

    private List<Forecast> linearRegression(int cityId, List<DailyObservation> series, LocalDate lastDate) {
        int from = Math.max(0, series.size() - regressionWindow);
        List<DailyObservation> window = series.subList(from, series.size());
        double[] x = new double[window.size()];
        double[] y = new double[window.size()];
        long origin = window.getFirst().date().toEpochDay();
        for (int i = 0; i < window.size(); i++) {
            x[i] = window.get(i).date().toEpochDay() - origin;
            y[i] = window.get(i).tempMean();
        }
        Regression regression = Regression.fit(x, y);
        double band = CONFIDENCE_Z * regression.residualStd();

        List<Forecast> forecasts = new ArrayList<>();
        for (int day = 1; day <= horizonDays; day++) {
            LocalDate target = lastDate.plusDays(day);
            double predicted = regression.predict(target.toEpochDay() - origin);
            forecasts.add(new Forecast(cityId, METRIC, target, LINEAR_REGRESSION,
                    predicted, predicted - band, predicted + band));
        }
        return forecasts;
    }

    private List<Forecast> flatForecast(int cityId, LocalDate lastDate, double level, double band, String method) {
        List<Forecast> forecasts = new ArrayList<>();
        for (int day = 1; day <= horizonDays; day++) {
            LocalDate target = lastDate.plusDays(day);
            forecasts.add(new Forecast(cityId, METRIC, target, method, level, level - band, level + band));
        }
        return forecasts;
    }

    private double[] lastValues(List<DailyObservation> series, int count) {
        int from = Math.max(0, series.size() - count);
        double[] values = new double[series.size() - from];
        for (int i = from; i < series.size(); i++) {
            values[i - from] = series.get(i).tempMean();
        }
        return values;
    }

    private double[] toArray(List<Double> list) {
        double[] array = new double[list.size()];
        for (int i = 0; i < list.size(); i++) {
            array[i] = list.get(i);
        }
        return array;
    }
}
