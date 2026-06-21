package meteo.cli;

import java.nio.file.Path;
import java.util.concurrent.Callable;
import meteo.config.Config;
import meteo.db.Database;
import meteo.report.ReportService;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;

@Command(name = "report", description = "Сформировать PDF-отчёт по данным базы.")
public final class ReportCommand implements Callable<Integer> {

    @Mixin
    private ConfigOptions options;

    @Option(names = {"-o", "--output"}, description = "Путь к PDF-файлу (по умолчанию meteo-report.pdf)")
    private Path output = Path.of("meteo-report.pdf");

    @Override
    public Integer call() {
        Config config = options.load();
        Database database = options.database(config);
        new ReportService(config, database).build(output);
        System.out.println("Отчёт сформирован: " + output.toAbsolutePath());
        return 0;
    }
}
