package meteo.cli;

import java.nio.file.Path;
import meteo.config.Config;
import meteo.config.ConfigLoader;
import meteo.db.Database;
import picocli.CommandLine.Option;

public final class ConfigOptions {

    @Option(names = {"-c", "--config"}, description = "Путь к файлу конфигурации (по умолчанию config.yml)")
    private Path configPath = Path.of("config.yml");

    public Config load() {
        return ConfigLoader.load(configPath);
    }

    public Database database(Config config) {
        return new Database(config.database());
    }
}
