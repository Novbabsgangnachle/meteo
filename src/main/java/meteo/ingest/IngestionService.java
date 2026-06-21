package meteo.ingest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import meteo.config.Config;
import meteo.db.CityDao;
import meteo.db.Database;
import meteo.db.IngestionLogDao;
import meteo.db.ObservationDao;
import meteo.etl.EtlProcessor;
import meteo.etl.EtlReport;
import meteo.model.City;
import meteo.model.HourlySeries;
import meteo.model.IngestionLog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class IngestionService {

    private static final Logger LOG = LoggerFactory.getLogger(IngestionService.class);

    private final CityDao cityDao;
    private final ObservationDao observationDao;
    private final IngestionLogDao ingestionLogDao;
    private final OpenMeteoClient client;
    private final EtlProcessor etl;

    public IngestionService(Database database) {
        this.cityDao = new CityDao(database);
        this.observationDao = new ObservationDao(database);
        this.ingestionLogDao = new IngestionLogDao(database);
        this.client = new OpenMeteoClient();
        this.etl = new EtlProcessor();
    }

    public void run(Config config, Set<String> cityFilter) {
        for (Config.CityConfig cityConfig : config.cities()) {
            if (!cityFilter.isEmpty() && !cityFilter.contains(cityConfig.name())) {
                continue;
            }
            City city = cityDao.upsert(cityConfig);
            ingestCity(city, config.startDate(), config.endDate());
        }
    }

    private void ingestCity(City city, LocalDate start, LocalDate end) {
        LocalDateTime startedAt = LocalDateTime.now();
        LOG.info("Загрузка данных: {} ({}..{})", city.name(), start, end);
        try {
            int totalRows = 0;
            int totalInvalid = 0;
            int totalMissing = 0;
            int totalInterpolated = 0;
            for (LocalDate[] chunk : yearlyChunks(start, end)) {
                HourlySeries series = client.fetch(city.latitude(), city.longitude(),
                        city.timezone(), chunk[0], chunk[1]);
                EtlReport report = etl.process(city.id(), series);
                observationDao.saveAll(report.dailyObservations());
                totalRows += report.dailyRows();
                totalInvalid += report.invalidValues();
                totalMissing += report.missingValues();
                totalInterpolated += report.interpolatedValues();
                LOG.info("  {}: {} суток, недопустимых {}, пропусков {}, интерполировано {}",
                        chunk[0].getYear(), report.dailyRows(), report.invalidValues(),
                        report.missingValues(), report.interpolatedValues());
            }
            ingestionLogDao.save(new IngestionLog(city.id(), startedAt, LocalDateTime.now(),
                    "SUCCESS", totalRows, null));
            LOG.info("Готово: {} — {} суток (недопустимых {}, пропусков {}, интерполировано {})",
                    city.name(), totalRows, totalInvalid, totalMissing, totalInterpolated);
        } catch (RuntimeException e) {
            ingestionLogDao.save(new IngestionLog(city.id(), startedAt, LocalDateTime.now(),
                    "FAILED", 0, e.getMessage()));
            LOG.error("Ошибка загрузки для города {}: {}", city.name(), e.getMessage());
        }
    }

    private List<LocalDate[]> yearlyChunks(LocalDate start, LocalDate end) {
        List<LocalDate[]> chunks = new ArrayList<>();
        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            LocalDate yearEnd = LocalDate.of(cursor.getYear(), 12, 31);
            LocalDate chunkEnd = yearEnd.isBefore(end) ? yearEnd : end;
            chunks.add(new LocalDate[]{cursor, chunkEnd});
            cursor = chunkEnd.plusDays(1);
        }
        return chunks;
    }
}
