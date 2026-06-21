package meteo.cli;

import java.util.Set;
import java.util.concurrent.Callable;
import meteo.config.Config;
import meteo.db.Database;
import meteo.db.SchemaManager;
import meteo.ingest.IngestionService;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;

@Command(name = "ingest", description = "Загрузить исторические данные из Open-Meteo в базу данных.")
public final class IngestCommand implements Callable<Integer> {

    @Mixin
    private ConfigOptions options;

    @Option(names = {"--city"}, description = "Загрузить только указанные города (можно несколько раз)")
    private Set<String> cities = Set.of();

    @Override
    public Integer call() {
        Config config = options.load();
        Database database = options.database(config);
        new SchemaManager(database).initialize();
        new IngestionService(database).run(config, cities);
        System.out.println("Загрузка данных завершена.");
        return 0;
    }
}
