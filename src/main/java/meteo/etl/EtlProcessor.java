package meteo.etl;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import meteo.model.DailyObservation;
import meteo.model.HourlySeries;

public final class EtlProcessor {

    private final int maxGapHours;

    public EtlProcessor() {
        this(6);
    }

    public EtlProcessor(int maxGapHours) {
        this.maxGapHours = maxGapHours;
    }

    public EtlReport process(int cityId, HourlySeries series) {
        double[] temperature = series.temperature().clone();
        double[] humidity = series.humidity().clone();
        double[] pressure = series.pressure().clone();
        double[] windSpeed = series.windSpeed().clone();
        double[] precipitation = series.precipitation().clone();
        double[] cloudCover = series.cloudCover().clone();

        int invalid = 0;
        invalid += validate(temperature, ValidationRange.TEMPERATURE);
        invalid += validate(humidity, ValidationRange.HUMIDITY);
        invalid += validate(pressure, ValidationRange.PRESSURE);
        invalid += validate(windSpeed, ValidationRange.WIND_SPEED);
        invalid += validate(precipitation, ValidationRange.PRECIPITATION);
        invalid += validate(cloudCover, ValidationRange.CLOUD_COVER);

        int missing = countMissing(temperature) + countMissing(humidity) + countMissing(pressure)
                + countMissing(windSpeed) + countMissing(precipitation) + countMissing(cloudCover);

        int interpolated = 0;
        interpolated += interpolate(temperature);
        interpolated += interpolate(humidity);
        interpolated += interpolate(pressure);
        interpolated += interpolate(windSpeed);
        interpolated += interpolate(precipitation);
        interpolated += interpolate(cloudCover);

        List<DailyObservation> daily = aggregate(cityId, series, temperature, humidity, pressure,
                windSpeed, precipitation, cloudCover);

        return new EtlReport(series.size(), invalid, missing, interpolated, daily);
    }

    private int validate(double[] values, ValidationRange range) {
        int count = 0;
        for (int i = 0; i < values.length; i++) {
            if (!Double.isNaN(values[i]) && !range.contains(values[i])) {
                values[i] = Double.NaN;
                count++;
            }
        }
        return count;
    }

    private int countMissing(double[] values) {
        int count = 0;
        for (double value : values) {
            if (Double.isNaN(value)) {
                count++;
            }
        }
        return count;
    }

    private int interpolate(double[] values) {
        int count = 0;
        int i = 0;
        while (i < values.length) {
            if (!Double.isNaN(values[i])) {
                i++;
                continue;
            }
            int gapStart = i;
            while (i < values.length && Double.isNaN(values[i])) {
                i++;
            }
            int gapEnd = i;
            int gapLength = gapEnd - gapStart;
            boolean bounded = gapStart > 0 && gapEnd < values.length;
            if (bounded && gapLength <= maxGapHours) {
                double left = values[gapStart - 1];
                double right = values[gapEnd];
                for (int j = gapStart; j < gapEnd; j++) {
                    double fraction = (double) (j - gapStart + 1) / (gapLength + 1);
                    values[j] = left + (right - left) * fraction;
                    count++;
                }
            }
        }
        return count;
    }

    private List<DailyObservation> aggregate(int cityId, HourlySeries series, double[] temperature,
                                             double[] humidity, double[] pressure, double[] windSpeed,
                                             double[] precipitation, double[] cloudCover) {
        Map<LocalDate, List<Integer>> byDate = new LinkedHashMap<>();
        for (int i = 0; i < series.size(); i++) {
            LocalDate date = series.times().get(i).toLocalDate();
            byDate.computeIfAbsent(date, key -> new ArrayList<>()).add(i);
        }

        List<DailyObservation> result = new ArrayList<>(byDate.size());
        for (Map.Entry<LocalDate, List<Integer>> entry : byDate.entrySet()) {
            int[] indices = toArray(entry.getValue());
            result.add(new DailyObservation(
                    cityId,
                    entry.getKey(),
                    mean(temperature, indices),
                    min(temperature, indices),
                    max(temperature, indices),
                    mean(humidity, indices),
                    mean(pressure, indices),
                    mean(windSpeed, indices),
                    max(windSpeed, indices),
                    sum(precipitation, indices),
                    mean(cloudCover, indices)));
        }
        return result;
    }

    private int[] toArray(List<Integer> list) {
        int[] array = new int[list.size()];
        for (int i = 0; i < list.size(); i++) {
            array[i] = list.get(i);
        }
        return array;
    }

    private Double mean(double[] values, int[] indices) {
        double sum = 0;
        int count = 0;
        for (int index : indices) {
            if (!Double.isNaN(values[index])) {
                sum += values[index];
                count++;
            }
        }
        return count == 0 ? null : sum / count;
    }

    private Double min(double[] values, int[] indices) {
        double best = Double.POSITIVE_INFINITY;
        boolean found = false;
        for (int index : indices) {
            if (!Double.isNaN(values[index])) {
                best = Math.min(best, values[index]);
                found = true;
            }
        }
        return found ? best : null;
    }

    private Double max(double[] values, int[] indices) {
        double best = Double.NEGATIVE_INFINITY;
        boolean found = false;
        for (int index : indices) {
            if (!Double.isNaN(values[index])) {
                best = Math.max(best, values[index]);
                found = true;
            }
        }
        return found ? best : null;
    }

    private Double sum(double[] values, int[] indices) {
        double sum = 0;
        boolean found = false;
        for (int index : indices) {
            if (!Double.isNaN(values[index])) {
                sum += values[index];
                found = true;
            }
        }
        return found ? sum : null;
    }
}
