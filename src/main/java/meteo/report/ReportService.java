package meteo.report;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import meteo.analytics.AnalyticsService;
import meteo.analytics.AnalyticsService.CityComparison;
import meteo.analytics.AnalyticsService.ExtremeDay;
import meteo.analytics.AnalyticsService.MonthlyTemperature;
import meteo.analytics.AnalyticsService.OverallStats;
import meteo.analytics.AnalyticsService.SeasonalTemperature;
import meteo.analytics.AnalyticsService.TrendResult;
import meteo.analytics.AnalyticsService.YearlyMean;
import meteo.anomaly.AnomalyDetector;
import meteo.config.Config;
import meteo.db.CityDao;
import meteo.db.Database;
import meteo.db.ObservationDao;
import meteo.forecast.BacktestEvaluator;
import meteo.forecast.BacktestEvaluator.MethodScore;
import meteo.forecast.Forecaster;
import meteo.model.Anomaly;
import meteo.model.City;
import meteo.model.DailyObservation;
import meteo.model.Forecast;
import meteo.viz.Charts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ReportService {

    private static final Logger LOG = LoggerFactory.getLogger(ReportService.class);
    private static final int HISTORY_TAIL_DAYS = 90;
    private static final int EXTREME_LIMIT = 5;
    private static final int ANOMALY_LIMIT = 20;

    private final Config config;
    private final CityDao cityDao;
    private final ObservationDao observationDao;
    private final AnalyticsService analytics;
    private final AnomalyDetector anomalyDetector;
    private final Forecaster forecaster;
    private final Charts charts;

    public ReportService(Config config, Database database) {
        this.config = config;
        this.cityDao = new CityDao(database);
        this.observationDao = new ObservationDao(database);
        this.analytics = new AnalyticsService();
        this.anomalyDetector = new AnomalyDetector(config.anomalySigma(), config.seasonalWindowDays());
        this.forecaster = new Forecaster(config.forecastHorizonDays(),
                config.movingAverageWindow(), config.exponentialAlpha(), config.regressionWindowDays());
        this.charts = new Charts();
    }

    public void build(Path outputPath) {
        List<City> cities = cityDao.findAll();
        Map<City, List<DailyObservation>> observations = new LinkedHashMap<>();
        for (City city : cities) {
            observations.put(city, observationDao.findByCity(city.id()));
        }

        try (PdfDoc doc = new PdfDoc(outputPath)) {
            writeTitle(doc, cities);
            writeOverview(doc, observations);
            for (Map.Entry<City, List<DailyObservation>> entry : observations.entrySet()) {
                if (!entry.getValue().isEmpty()) {
                    writeCitySection(doc, entry.getKey(), entry.getValue());
                }
            }
            writeForecastAccuracy(doc, observations.values());
            writeConclusion(doc, observations);
        }
        LOG.info("Отчёт сохранён: {}", outputPath.toAbsolutePath());
    }

    private void writeTitle(PdfDoc doc, List<City> cities) {
        doc.title("Аналитический отчёт по историческим метеорологическим данным");
        doc.paragraph("Период наблюдений: " + config.startDate() + " — " + config.endDate());
        doc.paragraph("Источник данных: Open-Meteo Archive API (реанализ ERA5)");
        List<String> names = cities.stream().map(City::name).toList();
        doc.paragraph("Города: " + String.join(", ", names));
        doc.paragraph("Дата формирования отчёта: " + LocalDate.now());
    }

    private void writeOverview(PdfDoc doc, Map<City, List<DailyObservation>> observations) {
        doc.heading("1. Сводные показатели по городам");

        List<String> headers = List.of("Город", "Суток", "Ср. t, °C", "Мин. t, °C",
                "Макс. t, °C", "Осадки, мм", "Влажн., %");
        List<List<String>> rows = new ArrayList<>();
        Map<String, List<DailyObservation>> byName = new LinkedHashMap<>();
        for (Map.Entry<City, List<DailyObservation>> entry : observations.entrySet()) {
            OverallStats stats = analytics.overallStats(entry.getValue());
            rows.add(List.of(
                    entry.getKey().name(),
                    String.valueOf(stats.days()),
                    fmt(stats.tempMean()),
                    fmt(stats.tempMin()),
                    fmt(stats.tempMax()),
                    fmt(stats.totalPrecipitation()),
                    fmt(stats.avgHumidity())));
            byName.put(entry.getKey().name(), entry.getValue());
        }
        doc.table(headers, rows);

        List<CityComparison> comparison = analytics.compareCities(byName);
        doc.image(charts.cityComparisonTemperature("Средняя температура по городам", comparison));

        Map<String, double[]> precipitation = new LinkedHashMap<>();
        Map<String, List<YearlyMean>> trends = new LinkedHashMap<>();
        for (Map.Entry<String, List<DailyObservation>> entry : byName.entrySet()) {
            precipitation.put(entry.getKey(), monthlyPrecipitationNormals(entry.getValue()));
            trends.put(entry.getKey(), analytics.yearlyTrend(entry.getValue()).yearly());
        }
        doc.image(charts.monthlyPrecipitation("Средние месячные осадки по городам", precipitation));
        doc.image(charts.yearlyTrend("Динамика средней годовой температуры", trends));
    }

    private void writeCitySection(PdfDoc doc, City city, List<DailyObservation> obs) {
        doc.pageBreak();
        doc.heading("Город: " + city.name());

        OverallStats stats = analytics.overallStats(obs);
        doc.paragraph(String.format(Locale.US,
                "За период наблюдалось %d суток. Средняя температура %s °C, "
                        + "абсолютный минимум %s °C, абсолютный максимум %s °C. "
                        + "Суммарные осадки %s мм, средняя влажность %s %%.",
                stats.days(), fmt(stats.tempMean()), fmt(stats.tempMin()),
                fmt(stats.tempMax()), fmt(stats.totalPrecipitation()), fmt(stats.avgHumidity())));

        List<MonthlyTemperature> normals = analytics.monthlyClimateNormals(obs);
        doc.image(charts.monthlyTemperature("Климатические нормы температуры по месяцам — " + city.name(), normals));
        writeMonthlyTable(doc, normals);

        writeSeasonalTable(doc, analytics.seasonalTemperatures(obs));

        TrendResult trend = analytics.yearlyTrend(obs);
        doc.paragraph(String.format(Locale.US,
                "Долгосрочный тренд средней годовой температуры: %+.2f °C за десятилетие "
                        + "(наклон регрессии %+.4f °C/год).",
                trend.slopePerDecade(), trend.slopePerYear()));

        writeExtremes(doc, obs);

        long rainyDays = analytics.precipitationDaysAbove(obs, config.precipitationThresholdMm());
        doc.paragraph(String.format(Locale.US,
                "Число суток с осадками выше %.0f мм: %d.", config.precipitationThresholdMm(), rainyDays));

        writeAnomalies(doc, city, obs);
        writeForecast(doc, city, obs);
    }

    private void writeMonthlyTable(PdfDoc doc, List<MonthlyTemperature> normals) {
        List<String> headers = List.of("Месяц", "Средняя, °C", "Минимум, °C", "Максимум, °C");
        String[] months = {"Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
                "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"};
        List<List<String>> rows = new ArrayList<>();
        for (MonthlyTemperature m : normals) {
            rows.add(List.of(months[m.month() - 1], fmt(m.mean()), fmt(m.min()), fmt(m.max())));
        }
        doc.table(headers, rows);
    }

    private void writeSeasonalTable(PdfDoc doc, List<SeasonalTemperature> seasonal) {
        List<String> headers = List.of("Сезон", "Средняя температура, °C");
        List<List<String>> rows = new ArrayList<>();
        for (SeasonalTemperature s : seasonal) {
            rows.add(List.of(s.season(), fmt(s.mean())));
        }
        doc.table(headers, rows);
    }

    private void writeExtremes(PdfDoc doc, List<DailyObservation> obs) {
        List<String> headers = List.of("Самые тёплые дни", "t, °C", "Самые холодные дни", "t, °C");
        List<ExtremeDay> warmest = analytics.warmestDays(obs, EXTREME_LIMIT);
        List<ExtremeDay> coldest = analytics.coldestDays(obs, EXTREME_LIMIT);
        List<List<String>> rows = new ArrayList<>();
        for (int i = 0; i < EXTREME_LIMIT; i++) {
            ExtremeDay warm = i < warmest.size() ? warmest.get(i) : null;
            ExtremeDay cold = i < coldest.size() ? coldest.get(i) : null;
            rows.add(List.of(
                    warm == null ? "—" : warm.date().toString(),
                    warm == null ? "—" : fmt(warm.temperature()),
                    cold == null ? "—" : cold.date().toString(),
                    cold == null ? "—" : fmt(cold.temperature())));
        }
        doc.table(headers, rows);
    }

    private void writeAnomalies(PdfDoc doc, City city, List<DailyObservation> obs) {
        List<Anomaly> anomalies = anomalyDetector.detect(city.id(), obs);
        doc.heading("Выявленные аномалии (" + anomalies.size() + ")");
        if (anomalies.isEmpty()) {
            doc.paragraph("Аномалий не обнаружено.");
            return;
        }
        List<Anomaly> top = anomalies.stream()
                .sorted((a, b) -> Double.compare(Math.abs(b.deviation()), Math.abs(a.deviation())))
                .limit(ANOMALY_LIMIT)
                .toList();
        List<String> headers = List.of("Дата", "Тип", "Значение", "Ожидалось", "Отклонение");
        List<List<String>> rows = new ArrayList<>();
        for (Anomaly a : top) {
            rows.add(List.of(a.date().toString(), a.type(),
                    fmt(a.value()), fmt(a.expected()), fmt(a.deviation())));
        }
        doc.table(headers, rows);
        doc.paragraph("Показаны до " + ANOMALY_LIMIT + " наиболее значимых аномалий по величине отклонения.");
    }

    private void writeForecast(PdfDoc doc, City city, List<DailyObservation> obs) {
        List<Forecast> forecasts = forecaster.forecast(city.id(), obs);
        doc.heading("Прогноз средней температуры на " + config.forecastHorizonDays() + " дней");
        if (forecasts.isEmpty()) {
            doc.paragraph("Недостаточно данных для построения прогноза.");
            return;
        }
        List<Forecast> regression = forecasts.stream()
                .filter(f -> f.method().equals(Forecaster.LINEAR_REGRESSION))
                .toList();
        List<DailyObservation> tail = obs.subList(Math.max(0, obs.size() - HISTORY_TAIL_DAYS), obs.size());
        doc.image(charts.forecastChart("Прогноз температуры (линейная регрессия) — " + city.name(),
                tail, regression));

        List<String> headers = List.of("Дата", "Прогноз, °C", "Нижняя, °C", "Верхняя, °C");
        List<List<String>> rows = new ArrayList<>();
        for (Forecast f : regression) {
            rows.add(List.of(f.targetDate().toString(),
                    fmt(f.predicted()), fmt(f.lowerBound()), fmt(f.upperBound())));
        }
        doc.table(headers, rows);
        doc.paragraph("Также рассчитаны прогнозы методами скользящего среднего и "
                + "экспоненциального сглаживания (сохраняются в базе данных при выполнении команды analyze).");
    }

    private void writeForecastAccuracy(PdfDoc doc, Collection<List<DailyObservation>> observations) {
        doc.pageBreak();
        doc.heading("Оценка точности прогноза (бэктест)");
        doc.paragraph("Скользящий бэктест: для каждой даты строится прогноз и сравнивается с "
                + "фактическим наблюдением. Ошибки усреднены по всем городам. MAE — средняя "
                + "абсолютная ошибка, RMSE — среднеквадратичная ошибка, °C. Чем меньше, тем точнее.");

        BacktestEvaluator evaluator = new BacktestEvaluator(forecaster,
                config.forecastHorizonDays(), config.movingAverageWindow());
        List<MethodScore> scores = evaluator.evaluate(observations);
        if (scores.isEmpty()) {
            doc.paragraph("Недостаточно данных для бэктеста.");
            return;
        }

        int midHorizon = scores.getFirst().midHorizon();
        int longHorizon = scores.getFirst().longHorizon();
        List<String> headers = List.of("Метод", "MAE 1 сут",
                "MAE " + midHorizon + " сут", "MAE " + longHorizon + " сут",
                "RMSE " + longHorizon + " сут", "Прогнозов");
        List<List<String>> rows = new ArrayList<>();
        for (MethodScore score : scores) {
            rows.add(List.of(score.method(),
                    num(score.maeShort()), num(score.maeMid()), num(score.maeLong()),
                    num(score.rmseLong()), String.valueOf(score.samples())));
        }
        doc.table(headers, rows);
        doc.paragraph("Ошибка прогноза закономерно растёт с горизонтом. Это простые модели "
                + "демонстрационного уровня — задача не требует промышленной точности прогноза.");
    }

    private void writeConclusion(PdfDoc doc, Map<City, List<DailyObservation>> observations) {
        doc.pageBreak();
        doc.heading("Итоговый аналитический раздел");
        City warmest = null;
        City coldest = null;
        double warmestTemp = Double.NEGATIVE_INFINITY;
        double coldestTemp = Double.POSITIVE_INFINITY;
        for (Map.Entry<City, List<DailyObservation>> entry : observations.entrySet()) {
            OverallStats stats = analytics.overallStats(entry.getValue());
            if (stats.tempMean() == null) {
                continue;
            }
            if (stats.tempMean() > warmestTemp) {
                warmestTemp = stats.tempMean();
                warmest = entry.getKey();
            }
            if (stats.tempMean() < coldestTemp) {
                coldestTemp = stats.tempMean();
                coldest = entry.getKey();
            }
        }
        if (warmest != null && coldest != null) {
            doc.paragraph(String.format(Locale.US,
                    "Самый тёплый город выборки — %s (средняя температура %.1f °C), "
                            + "самый холодный — %s (%.1f °C).",
                    warmest.name(), warmestTemp, coldest.name(), coldestTemp));
        }
        doc.paragraph("Отчёт сформирован автоматически системой Meteo на основе агрегированных "
                + "суточных наблюдений. Для каждого города рассчитаны климатические нормы, "
                + "сезонная динамика, долгосрочный тренд, выявлены аномалии и построен прогноз "
                + "средней температуры.");
    }

    private double[] monthlyPrecipitationNormals(List<DailyObservation> obs) {
        Map<Integer, double[]> perYear = new LinkedHashMap<>();
        for (DailyObservation o : obs) {
            if (o.precipitation() == null) {
                continue;
            }
            perYear.computeIfAbsent(o.date().getYear(), key -> new double[12])[o.date().getMonthValue() - 1]
                    += o.precipitation();
        }
        double[] normals = new double[12];
        if (perYear.isEmpty()) {
            return normals;
        }
        for (double[] monthly : perYear.values()) {
            for (int month = 0; month < 12; month++) {
                normals[month] += monthly[month];
            }
        }
        for (int month = 0; month < 12; month++) {
            normals[month] /= perYear.size();
        }
        return normals;
    }

    private String fmt(Double value) {
        return value == null ? "—" : String.format(Locale.US, "%.1f", value);
    }

    private String num(double value) {
        return Double.isNaN(value) ? "—" : String.format(Locale.US, "%.2f", value);
    }
}
