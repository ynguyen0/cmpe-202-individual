package edu.sjsu.cmpe202.analyzer;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sjsu.cmpe202.analyzer.classification.ClassificationChain;
import edu.sjsu.cmpe202.analyzer.model.*;
import edu.sjsu.cmpe202.analyzer.parsing.KeyValueLineParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AssignmentSampleTest {
    @TempDir Path output;

    static Path input() {
        return Path.of("examples/assignment-sample.txt").toAbsolutePath();
    }

    static void assertExpectedReports(Path output) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        for (String type : List.of("sensors", "devices", "access")) {
            try (var expected = AssignmentSampleTest.class.getResourceAsStream(
                    "/assignment-sample/" + type + ".json")) {
                assertNotNull(expected);
                assertEquals(mapper.readTree(expected),
                        mapper.readTree(Files.readString(output.resolve(type + ".json"))), type);
            }
        }
        try (var files = Files.list(output)) {
            assertEquals(List.of("access.json", "devices.json", "sensors.json"),
                    files.map(path -> path.getFileName().toString()).sorted().toList());
        }
    }

    @Test
    void exactAssignmentSampleHasExpectedAcceptedAndSkippedCounts() throws Exception {
        KeyValueLineParser parser = new KeyValueLineParser();
        ClassificationChain chain = ClassificationChain.standard();
        List<String> lines = Files.readAllLines(input());
        List<EventRecord> accepted = new ArrayList<>();
        lines.forEach(line -> parser.parse(line).flatMap(chain::classify).ifPresent(accepted::add));
        assertEquals(14, lines.size());
        assertEquals(3, accepted.stream().filter(SensorReading.class::isInstance).count());
        assertEquals(4, accepted.stream().filter(DeviceEvent.class::isInstance).count());
        assertEquals(5, accepted.stream().filter(AccessRecord.class::isInstance).count());
        assertEquals(2, lines.size() - accepted.size());
    }

    @Test
    void exactAssignmentSampleMatchesIndependentExpectedReports() throws Exception {
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        assertEquals(0, AnalyzerApplication.run(new String[]{"--file", input().toString(),
                "--outdir", output.toString()}, new PrintStream(errors)));
        assertEquals(0, errors.size());
        assertExpectedReports(output);
    }
}
