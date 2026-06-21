package meteo.analytics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import meteo.analytics.AnalyticsService.OverallStats;
import meteo.analytics.AnalyticsService.TrendResult;
import meteo.model.DailyObservation;
import org.junit.jupiter.api.Test;

class AnalyticsServiceTest {

    private final AnalyticsService service = new AnalyticsService();

    @Test
    void overallStatsComputed() {
        List<DailyObservation> obs = List.of(
                day(LocalDate.of(2020, 1, 1), 0.0, -5.0, 5.0, 2.0),
                day(LocalDate.of(2020, 1, 2), 10.0, 4.0, 16.0, 3.0));
        OverallStats stats = service.overallStats(obs);
        assertEquals(5.0, stats.tempMean(), 1e-9);
        assertEquals(-5.0, stats.tempMin(), 1e-9);
        assertEquals(16.0, stats.tempMax(), 1e-9);
        assertEquals(5.0, stats.totalPrecipitation(), 1e-9);
        assertEquals(2, stats.days());
    }

    @Test
    void yearlyTrendSlope() {
        List<DailyObservation> obs = new ArrayList<>();
        obs.addAll(constantYear(2020, 10.0));
        obs.addAll(constantYear(2021, 12.0));
        TrendResult trend = service.yearlyTrend(obs);
        assertEquals(2.0, trend.slopePerYear(), 1e-6);
        assertEquals(20.0, trend.slopePerDecade(), 1e-6);
    }

    @Test
    void precipitationDaysAboveThreshold() {
        List<DailyObservation> obs = List.of(
                day(LocalDate.of(2020, 1, 1), 0.0, 0.0, 0.0, 5.0),
                day(LocalDate.of(2020, 1, 2), 0.0, 0.0, 0.0, 15.0),
                day(LocalDate.of(2020, 1, 3), 0.0, 0.0, 0.0, 20.0));
        assertEquals(2, service.precipitationDaysAbove(obs, 10.0));
    }

    private List<DailyObservation> constantYear(int year, double temp) {
        List<DailyObservation> obs = new ArrayList<>();
        LocalDate date = LocalDate.of(year, 1, 1);
        LocalDate end = LocalDate.of(year, 12, 31);
        while (!date.isAfter(end)) {
            obs.add(day(date, temp, temp, temp, 0.0));
            date = date.plusDays(1);
        }
        return obs;
    }

    private DailyObservation day(LocalDate date, double mean, double min, double max, double precip) {
        return new DailyObservation(1, date, mean, min, max, 50.0, 1000.0, 5.0, 8.0, precip, 40.0);
    }
}
