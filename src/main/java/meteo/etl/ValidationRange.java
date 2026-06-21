package meteo.etl;

public record ValidationRange(double min, double max) {

    public static final ValidationRange TEMPERATURE = new ValidationRange(-90.0, 60.0);
    public static final ValidationRange HUMIDITY = new ValidationRange(0.0, 100.0);
    public static final ValidationRange PRESSURE = new ValidationRange(800.0, 1100.0);
    public static final ValidationRange WIND_SPEED = new ValidationRange(0.0, 150.0);
    public static final ValidationRange PRECIPITATION = new ValidationRange(0.0, 500.0);
    public static final ValidationRange CLOUD_COVER = new ValidationRange(0.0, 100.0);

    public boolean contains(double value) {
        return value >= min && value <= max;
    }
}
