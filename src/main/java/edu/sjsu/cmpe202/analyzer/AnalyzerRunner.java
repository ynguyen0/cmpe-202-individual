package edu.sjsu.cmpe202.analyzer;

import edu.sjsu.cmpe202.analyzer.aggregation.Aggregator;
import edu.sjsu.cmpe202.analyzer.aggregation.RecordDispatcher;
import edu.sjsu.cmpe202.analyzer.classification.RecordClassifier;
import edu.sjsu.cmpe202.analyzer.cli.CliOptions;
import edu.sjsu.cmpe202.analyzer.output.Report;
import edu.sjsu.cmpe202.analyzer.output.ReportWriter;
import edu.sjsu.cmpe202.analyzer.parsing.LineParser;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/** Coordinates one analysis run; expected line failures remain silent. */
public final class AnalyzerRunner {
    private final LineParser parser;
    private final RecordClassifier classifier;
    private final RecordDispatcher dispatcher;
    private final List<Aggregator<?>> aggregators;
    private final List<ReportWriter> writers;

    public AnalyzerRunner(LineParser parser, RecordClassifier classifier, RecordDispatcher dispatcher,
                          List<Aggregator<?>> aggregators, List<ReportWriter> writers) {
        this.parser = parser;
        this.classifier = classifier;
        this.dispatcher = dispatcher;
        this.aggregators = List.copyOf(aggregators);
        this.writers = List.copyOf(writers);
    }

    public void run(CliOptions options) throws IOException {
        if (!Files.isRegularFile(options.file())) {
            throw new IOException("Input file does not exist or is not a regular file: " + options.file());
        }
        try (BufferedReader reader = Files.newBufferedReader(options.file(), StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                parser.parse(line).flatMap(classifier::classify).ifPresent(dispatcher::dispatch);
            }
        }
        List<Report> reports = aggregators.stream().map(Aggregator::snapshot).toList();
        for (ReportWriter writer : writers) {
            writer.write(options.outdir(), reports);
        }
    }
}
