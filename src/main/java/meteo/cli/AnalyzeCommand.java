package meteo.cli;

import java.util.List;
import java.util.concurrent.Callable;
import meteo.anomaly.AnomalyDetector;
import meteo.config.Config;
import meteo.db.AnomalyDao;
import meteo.db.CityDao;
import meteo.db.Database;
import meteo.db.ForecastDao;
import meteo.db.ObservationDao;
import meteo.forecast.Forecaster;
import meteo.model.Anomaly;
import meteo.model.City;
import meteo.model.DailyObservation;
import meteo.model.Forecast;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;

@Command(name = "analyze", description = "Рассчитать аномалии и прогнозы и сохранить их в базе данных.")
public final class AnalyzeCommand implements Callable<Integer> {

    @Mixin
    private ConfigOptions options;

    @Override
    public Integer call() {
        Config config = options.load();
        Database database = options.database(config);

        CityDao cityDao = new CityDao(database);
        ObservationDao observationDao = new ObservationDao(database);
        AnomalyDao anomalyDao = new AnomalyDao(database);
        ForecastDao forecastDao = new ForecastDao(database);
        AnomalyDetector detector = new AnomalyDetector(config.anomalySigma(), config.seasonalWindowDays());
        Forecaster forecaster = new Forecaster(config.forecastHorizonDays(),
                config.movingAverageWindow(), config.exponentialAlpha(), config.regressionWindowDays());

        for (City city : cityDao.findAll()) {
            List<DailyObservation> obs = observationDao.findByCity(city.id());
            if (obs.isEmpty()) {
                continue;
            }
            List<Anomaly> anomalies = detector.detect(city.id(), obs);
            anomalyDao.deleteByCity(city.id());
            anomalyDao.saveAll(anomalies);

            List<Forecast> forecasts = forecaster.forecast(city.id(), obs);
            forecastDao.deleteByCity(city.id());
            forecastDao.saveAll(forecasts);

            System.out.printf("%s: аномалий %d, прогнозных точек %d%n",
                    city.name(), anomalies.size(), forecasts.size());
        }
        System.out.println("Анализ завершён.");
        return 0;
    }
}
