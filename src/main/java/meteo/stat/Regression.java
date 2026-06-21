package meteo.stat;

public record Regression(double slope, double intercept, double residualStd) {

    public double predict(double x) {
        return slope * x + intercept;
    }

    public static Regression fit(double[] x, double[] y) {
        int n = x.length;
        if (n != y.length || n < 2) {
            throw new IllegalArgumentException("Для регрессии нужно не менее двух точек одинаковой длины");
        }
        double meanX = Statistics.mean(x);
        double meanY = Statistics.mean(y);
        double covariance = 0;
        double varianceX = 0;
        for (int i = 0; i < n; i++) {
            double dx = x[i] - meanX;
            covariance += dx * (y[i] - meanY);
            varianceX += dx * dx;
        }
        double slope = varianceX == 0 ? 0 : covariance / varianceX;
        double intercept = meanY - slope * meanX;

        double sumSquares = 0;
        for (int i = 0; i < n; i++) {
            double residual = y[i] - (slope * x[i] + intercept);
            sumSquares += residual * residual;
        }
        double residualStd = n > 2 ? Math.sqrt(sumSquares / (n - 2)) : 0;

        return new Regression(slope, intercept, residualStd);
    }
}
