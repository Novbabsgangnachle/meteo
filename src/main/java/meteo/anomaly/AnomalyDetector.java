package meteo.anomaly;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import meteo.model.Anomaly;
import meteo.model.DailyObservation;
import meteo.stat.Statistics;

public final class AnomalyDetector {

    private static final double SHARP_CHANGE_THRESHOLD = 12.0;
    private static final double HEAVY_PRECIPITATION_MM = 40.0;
    private static final double STRONG_WIND = 70.0;
    private static final int DRY_SPELL_DAYS = 20;
    private static final double DRY_DAY_PRECIPITATION = 0.2;

    private final double sigma;
    private final int windowDays;

    public AnomalyDetector(double sigma, int windowDays) {
        this.sigma = sigma;
        this.windowDays = windowDays;
    }

    public List<Anomaly> detect(int cityId, List<DailyObservation> observations) {
        List<Anomaly> anomalies = new ArrayList<>();
        anomalies.addAll(seasonalTemperatureAnomalies(cityId, observations));
        anomalies.addAll(sharpTemperatureChanges(cityId, observations));
        anomalies.addAll(thresholdAnomalies(cityId, observations));
        anomalies.addAll(drySpells(cityId, observations));
        return anomalies;
    }

    private List<Anomaly> seasonalTemperatureAnomalies(int cityId, List<DailyObservation> observations) {
        Map<Integer, List<Double>> byDayOfYear = new HashMap<>();
        for (DailyObservation o : observations) {
            if (o.tempMean() != null) {
                byDayOfYear.computeIfAbsent(o.date().getDayOfYear(), key -> new ArrayList<>()).add(o.tempMean());
            }
        }

        List<Anomaly> anomalies = new ArrayList<>();
        for (DailyObservation o : observations) {
            if (o.tempMean() == null) {
                continue;
            }
            double[] window = collectWindow(byDayOfYear, o.date().getDayOfYear());
            if (window.length < 5) {
                continue;
            }
            double mean = Statistics.mean(window);
            double std = Statistics.standardDeviation(window);
            if (Double.isNaN(std) || std == 0) {
                continue;
            }
            double deviation = o.tempMean() - mean;
            if (Math.abs(deviation) > sigma * std) {
                String type = deviation > 0
                        ? "Аномально высокая температура"
                        : "Аномально низкая температура";
                anomalies.add(new Anomaly(cityId, o.date(), "temperature", o.tempMean(), mean, deviation, type));
            }
        }
        return anomalies;
    }

    private double[] collectWindow(Map<Integer, List<Double>> byDayOfYear, int dayOfYear) {
        List<Double> values = new ArrayList<>();
        for (int offset = -windowDays; offset <= windowDays; offset++) {
            int day = wrapDay(dayOfYear + offset);
            List<Double> bucket = byDayOfYear.get(day);
            if (bucket != null) {
                values.addAll(bucket);
            }
        }
        double[] array = new double[values.size()];
        for (int i = 0; i < values.size(); i++) {
            array[i] = values.get(i);
        }
        return array;
    }

    private int wrapDay(int day) {
        int wrapped = day % 366;
        if (wrapped <= 0) {
            wrapped += 366;
        }
        return wrapped;
    }

    private List<Anomaly> sharpTemperatureChanges(int cityId, List<DailyObservation> observations) {
        List<Anomaly> anomalies = new ArrayList<>();
        for (int i = 1; i < observations.size(); i++) {
            DailyObservation previous = observations.get(i - 1);
            DailyObservation current = observations.get(i);
            if (previous.tempMean() == null || current.tempMean() == null) {
                continue;
            }
            double change = current.tempMean() - previous.tempMean();
            if (Math.abs(change) >= SHARP_CHANGE_THRESHOLD) {
                String type = change < 0 ? "Резкое падение температуры" : "Резкий рост температуры";
                anomalies.add(new Anomaly(cityId, current.date(), "temperature",
                        current.tempMean(), previous.tempMean(), change, type));
            }
        }
        return anomalies;
    }

    private List<Anomaly> thresholdAnomalies(int cityId, List<DailyObservation> observations) {
        List<Anomaly> anomalies = new ArrayList<>();
        for (DailyObservation o : observations) {
            if (o.precipitation() != null && o.precipitation() > HEAVY_PRECIPITATION_MM) {
                anomalies.add(new Anomaly(cityId, o.date(), "precipitation", o.precipitation(),
                        HEAVY_PRECIPITATION_MM, o.precipitation() - HEAVY_PRECIPITATION_MM,
                        "Необычно высокий уровень осадков"));
            }
            if (o.windMax() != null && o.windMax() > STRONG_WIND) {
                anomalies.add(new Anomaly(cityId, o.date(), "wind", o.windMax(),
                        STRONG_WIND, o.windMax() - STRONG_WIND, "Аномально сильный ветер"));
            }
        }
        return anomalies;
    }

    private List<Anomaly> drySpells(int cityId, List<DailyObservation> observations) {
        List<Anomaly> anomalies = new ArrayList<>();
        int runLength = 0;
        for (DailyObservation o : observations) {
            boolean dry = o.precipitation() != null && o.precipitation() < DRY_DAY_PRECIPITATION;
            if (dry) {
                runLength++;
            } else {
                if (runLength >= DRY_SPELL_DAYS) {
                    anomalies.add(new Anomaly(cityId, o.date(), "precipitation", 0, DRY_SPELL_DAYS,
                            runLength, "Длительный период без осадков (" + runLength + " дней)"));
                }
                runLength = 0;
            }
        }
        if (runLength >= DRY_SPELL_DAYS && !observations.isEmpty()) {
            anomalies.add(new Anomaly(cityId, observations.getLast().date(), "precipitation", 0,
                    DRY_SPELL_DAYS, runLength, "Длительный период без осадков (" + runLength + " дней)"));
        }
        return anomalies;
    }
}
