package meteo.stat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RegressionTest {

    @Test
    void fitsExactLine() {
        double[] x = {0, 1, 2, 3, 4};
        double[] y = {1, 3, 5, 7, 9};
        Regression regression = Regression.fit(x, y);
        assertEquals(2.0, regression.slope(), 1e-9);
        assertEquals(1.0, regression.intercept(), 1e-9);
        assertEquals(0.0, regression.residualStd(), 1e-9);
        assertEquals(21.0, regression.predict(10), 1e-9);
    }
}
