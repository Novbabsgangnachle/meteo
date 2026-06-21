package meteo.analytics;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import meteo.model.DailyObservation;
import meteo.stat.Regression;

public final class AnalyticsService {

    public record OverallStats(
            Double tempMean, Double tempMin, Double tempMax,
            Double totalPrecipitation, Double avgHumidity,
            long days, LocalDate from, LocalDate to) {
    }

    public record MonthlyTemperature(int month, Double mean, Double min, Double max) {
    }

    public record SeasonalTemperature(String season, Double mean) {
    }

    public record YearlyMean(int year, double meanTemperature) {
    }

    public record TrendResult(double slopePerYear, double slopePerDecade, List<YearlyMean> yearly, Regression regression) {
    }

    public record ExtremeDay(LocalDate date, double temperature) {
    }

    public record CityComparison(
            String cityName, Double avgTemp, Double totalPrecipitation,
            Double avgHumidity, Double avgWind) {
    }

    public List<CityComparison> compareCities(Map<String, List<DailyObservation>> observationsByCity) {
        List<CityComparison> result = new ArrayList<>();
        for (Map.Entry<String, List<DailyObservation>> entry : observationsByCity.entrySet()) {
            List<DailyObservation> obs = entry.getValue();
            result.add(new CityComparison(
                    entry.getKey(),
                    average(obs, DailyObservation::tempMean),
                    total(obs, DailyObservation::precipitation),
                    average(obs, DailyObservation::humidity),
                    average(obs, DailyObservation::windSpeed)));
        }
        return result;
    }

    public OverallStats overallStats(List<DailyObservation> observations) {
        if (observations.isEmpty()) {
            return new OverallStats(null, null, null, null, null, 0, null, null);
        }
        Double mean = average(observations, DailyObservation::tempMean);
        Double min = minimum(observations, DailyObservation::tempMin);
        Double max = maximum(observations, DailyObservation::tempMax);
        Double precip = total(observations, DailyObservation::precipitation);
        Double humidity = average(observations, DailyObservation::humidity);
        LocalDate from = observations.getFirst().date();
        LocalDate to = observations.getLast().date();
        return new OverallStats(mean, min, max, precip, humidity, observations.size(), from, to);
    }

    public List<MonthlyTemperature> monthlyTemperatures(List<DailyObservation> observations, int year) {
        Map<Integer, List<DailyObservation>> byMonth = new TreeMap<>();
        for (DailyObservation o : observations) {
            if (o.date().getYear() == year) {
                byMonth.computeIfAbsent(o.date().getMonthValue(), key -> new ArrayList<>()).add(o);
            }
        }
        List<MonthlyTemperature> result = new ArrayList<>();
        for (Map.Entry<Integer, List<DailyObservation>> entry : byMonth.entrySet()) {
            result.add(new MonthlyTemperature(
                    entry.getKey(),
                    average(entry.getValue(), DailyObservation::tempMean),
                    minimum(entry.getValue(), DailyObservation::tempMin),
                    maximum(entry.getValue(), DailyObservation::tempMax)));
        }
        return result;
    }

    public List<MonthlyTemperature> monthlyClimateNormals(List<DailyObservation> observations) {
        Map<Integer, List<DailyObservation>> byMonth = new TreeMap<>();
        for (DailyObservation o : observations) {
            byMonth.computeIfAbsent(o.date().getMonthValue(), key -> new ArrayList<>()).add(o);
        }
        List<MonthlyTemperature> result = new ArrayList<>();
        for (Map.Entry<Integer, List<DailyObservation>> entry : byMonth.entrySet()) {
            result.add(new MonthlyTemperature(
                    entry.getKey(),
                    average(entry.getValue(), DailyObservation::tempMean),
                    minimum(entry.getValue(), DailyObservation::tempMin),
                    maximum(entry.getValue(), DailyObservation::tempMax)));
        }
        return result;
    }

    public List<SeasonalTemperature> seasonalTemperatures(List<DailyObservation> observations) {
        Map<String, List<DailyObservation>> bySeason = new LinkedHashMap<>();
        for (String season : List.of("Зима", "Весна", "Лето", "Осень")) {
            bySeason.put(season, new ArrayList<>());
        }
        for (DailyObservation o : observations) {
            bySeason.get(season(o.date().getMonthValue())).add(o);
        }
        List<SeasonalTemperature> result = new ArrayList<>();
        for (Map.Entry<String, List<DailyObservation>> entry : bySeason.entrySet()) {
            result.add(new SeasonalTemperature(entry.getKey(), average(entry.getValue(), DailyObservation::tempMean)));
        }
        return result;
    }

    public long precipitationDaysAbove(List<DailyObservation> observations, double thresholdMm) {
        return observations.stream()
                .filter(o -> o.precipitation() != null && o.precipitation() > thresholdMm)
                .count();
    }

    public TrendResult yearlyTrend(List<DailyObservation> observations) {
        Map<Integer, List<DailyObservation>> byYear = new TreeMap<>();
        for (DailyObservation o : observations) {
            byYear.computeIfAbsent(o.date().getYear(), key -> new ArrayList<>()).add(o);
        }
        List<YearlyMean> yearly = new ArrayList<>();
        for (Map.Entry<Integer, List<DailyObservation>> entry : byYear.entrySet()) {
            Double mean = average(entry.getValue(), DailyObservation::tempMean);
            if (mean != null) {
                yearly.add(new YearlyMean(entry.getKey(), mean));
            }
        }
        if (yearly.size() < 2) {
            return new TrendResult(0, 0, yearly, new Regression(0, 0, 0));
        }
        double[] x = new double[yearly.size()];
        double[] y = new double[yearly.size()];
        for (int i = 0; i < yearly.size(); i++) {
            x[i] = yearly.get(i).year();
            y[i] = yearly.get(i).meanTemperature();
        }
        Regression regression = Regression.fit(x, y);
        return new TrendResult(regression.slope(), regression.slope() * 10, yearly, regression);
    }

    public List<ExtremeDay> warmestDays(List<DailyObservation> observations, int limit) {
        return extremes(observations, Comparator.comparingDouble(ExtremeDay::temperature).reversed(), limit);
    }

    public List<ExtremeDay> coldestDays(List<DailyObservation> observations, int limit) {
        return extremes(observations, Comparator.comparingDouble(ExtremeDay::temperature), limit);
    }

    private List<ExtremeDay> extremes(List<DailyObservation> observations, Comparator<ExtremeDay> order, int limit) {
        return observations.stream()
                .filter(o -> o.tempMean() != null)
                .map(o -> new ExtremeDay(o.date(), o.tempMean()))
                .sorted(order)
                .limit(limit)
                .toList();
    }

    private String season(int month) {
        return switch (month) {
            case 12, 1, 2 -> "Зима";
            case 3, 4, 5 -> "Весна";
            case 6, 7, 8 -> "Лето";
            default -> "Осень";
        };
    }

    private Double average(List<DailyObservation> observations, Function<DailyObservation, Double> field) {
        double sum = 0;
        int count = 0;
        for (DailyObservation o : observations) {
            Double value = field.apply(o);
            if (value != null) {
                sum += value;
                count++;
            }
        }
        return count == 0 ? null : sum / count;
    }

    private Double total(List<DailyObservation> observations, Function<DailyObservation, Double> field) {
        double sum = 0;
        boolean found = false;
        for (DailyObservation o : observations) {
            Double value = field.apply(o);
            if (value != null) {
                sum += value;
                found = true;
            }
        }
        return found ? sum : null;
    }

    private Double minimum(List<DailyObservation> observations, Function<DailyObservation, Double> field) {
        double best = Double.POSITIVE_INFINITY;
        boolean found = false;
        for (DailyObservation o : observations) {
            Double value = field.apply(o);
            if (value != null) {
                best = Math.min(best, value);
                found = true;
            }
        }
        return found ? best : null;
    }

    private Double maximum(List<DailyObservation> observations, Function<DailyObservation, Double> field) {
        double best = Double.NEGATIVE_INFINITY;
        boolean found = false;
        for (DailyObservation o : observations) {
            Double value = field.apply(o);
            if (value != null) {
                best = Math.max(best, value);
                found = true;
            }
        }
        return found ? best : null;
    }
}
