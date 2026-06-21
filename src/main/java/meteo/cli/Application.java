package meteo.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;

@Command(
        name = "meteo",
        mixinStandardHelpOptions = true,
        version = "meteo 1.0.0",
        description = "Информационно-аналитическая система исторических метеоданных.",
        subcommands = {
                IngestCommand.class,
                AnalyzeCommand.class,
                ReportCommand.class
        })
public final class Application implements Runnable {

    @Override
    public void run() {
        new CommandLine(this).usage(System.out);
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new Application()).execute(args);
        System.exit(exitCode);
    }
}
