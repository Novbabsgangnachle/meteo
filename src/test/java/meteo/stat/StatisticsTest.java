package meteo.stat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StatisticsTest {

    @Test
    void meanOfValues() {
        assertEquals(3.0, Statistics.mean(new double[]{1, 2, 3, 4, 5}), 1e-9);
    }

    @Test
    void standardDeviationOfValues() {
        assertEquals(2.138, Statistics.standardDeviation(new double[]{2, 4, 4, 4, 5, 5, 7, 9}), 1e-3);
    }
}
