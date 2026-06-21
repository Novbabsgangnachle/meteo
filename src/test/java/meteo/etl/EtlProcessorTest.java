package meteo.etl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import meteo.model.DailyObservation;
import meteo.model.HourlySeries;
import org.junit.jupiter.api.Test;

class EtlProcessorTest {

    @Test
    void aggregatesHoursIntoDays() {
        HourlySeries series = buildTwoDays();
        EtlReport report = new EtlProcessor().process(1, series);

        assertEquals(2, report.dailyRows());
        DailyObservation day = report.dailyObservations().getFirst();
        assertEquals(10.0, day.tempMean(), 1e-9);
        assertEquals(10.0, day.tempMax(), 1e-9);
        assertEquals(24.0, day.precipitation(), 1e-9);
    }

    @Test
    void interpolatesShortGap() {
        HourlySeries series = buildTwoDays();
        series.temperature()[5] = Double.NaN;

        EtlReport report = new EtlProcessor().process(1, series);

        assertEquals(1, report.missingValues());
        assertEquals(1, report.interpolatedValues());
        assertEquals(10.0, report.dailyObservations().getFirst().tempMean(), 1e-9);
    }

    @Test
    void invalidValuesAreRejected() {
        HourlySeries series = buildTwoDays();
        series.temperature()[12] = 999.0;

        EtlReport report = new EtlProcessor().process(1, series);

        assertEquals(1, report.invalidValues());
        assertNotNull(report.dailyObservations().getFirst().tempMean());
    }

    private HourlySeries buildTwoDays() {
        List<LocalDateTime> times = new ArrayList<>();
        LocalDateTime start = LocalDateTime.of(2020, 1, 1, 0, 0);
        int hours = 48;
        double[] temperature = new double[hours];
        double[] humidity = new double[hours];
        double[] pressure = new double[hours];
        double[] wind = new double[hours];
        double[] precipitation = new double[hours];
        double[] cloud = new double[hours];
        for (int i = 0; i < hours; i++) {
            times.add(start.plusHours(i));
            temperature[i] = 10.0;
            humidity[i] = 50.0;
            pressure[i] = 1000.0;
            wind[i] = 5.0;
            precipitation[i] = 1.0;
            cloud[i] = 40.0;
        }
        return new HourlySeries(times, temperature, humidity, pressure, wind, precipitation, cloud);
    }
}
