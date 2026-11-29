package edu.sjsu.cmpe202.analyzer.output;

import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Writes the report data as UTF-8 JSON with two-space indentation. */
public final class JsonReportWriter implements ReportWriter {
    private final ObjectWriter writer;

    public JsonReportWriter() {
        DefaultPrettyPrinter printer = new DefaultPrettyPrinter();
        DefaultIndenter indenter = new DefaultIndenter("  ", "\n");
        printer.indentObjectsWith(indenter);
        printer.indentArraysWith(indenter);
        writer = new ObjectMapper().writer(printer);
    }

    @Override
    public void write(Path outdir, List<Report> reports) throws IOException {
        Files.createDirectories(outdir);
        for (Report report : reports) {
            // Empty maps are explicitly written as {}, without the printer's internal spaces.
            String json = report.data().isEmpty() ? "{}" : writer.writeValueAsString(report.data());
            Files.writeString(outdir.resolve(report.name() + ".json"), json + "\n", StandardCharsets.UTF_8);
        }
    }
}
