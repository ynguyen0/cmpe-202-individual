package edu.sjsu.cmpe202.analyzer;

import edu.sjsu.cmpe202.analyzer.aggregation.*;
import edu.sjsu.cmpe202.analyzer.classification.ClassificationChain;
import edu.sjsu.cmpe202.analyzer.cli.CliOptions;
import edu.sjsu.cmpe202.analyzer.model.*;
import edu.sjsu.cmpe202.analyzer.output.JsonReportWriter;
import edu.sjsu.cmpe202.analyzer.parsing.KeyValueLineParser;

import java.io.IOException;
import java.io.PrintStream;
import java.util.List;

/** Entry point and composition root for the Event Stream Analyzer. */
public final class AnalyzerApplication {
    private AnalyzerApplication() {
    }

    public static void main(String[] args) {
        System.exit(run(args, System.err));
    }

    /** Creates fresh per-run state; returns 0 for success, 2 for usage, or 1 for I/O errors. */
    public static int run(String[] args, PrintStream errors) {
        CliOptions options;
        try {
            options = CliOptions.parse(args);
        } catch (IllegalArgumentException exception) {
            errors.println("Error: " + exception.getMessage());
            errors.println("Usage: java -jar analyzer.jar --file <input.txt> [--outdir <directory>]");
            return 2;
        }
        SensorAggregator sensors = new SensorAggregator();
        DeviceAggregator devices = new DeviceAggregator();
        AccessAggregator access = new AccessAggregator();
        RecordDispatcher dispatcher = new RecordDispatcher();
        dispatcher.register(SensorReading.class, sensors);
        dispatcher.register(DeviceEvent.class, devices);
        dispatcher.register(AccessRecord.class, access);
        AnalyzerRunner runner = new AnalyzerRunner(new KeyValueLineParser(), ClassificationChain.standard(),
                dispatcher, List.of(sensors, devices, access), List.of(new JsonReportWriter()));
        try {
            runner.run(options);
            return 0;
        } catch (IOException exception) {
            errors.println("Error processing input '" + options.file() + "' or output directory '"
                    + options.outdir() + "': " + exception.getMessage());
            return 1;
        }
    }
}
