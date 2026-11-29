package edu.sjsu.cmpe202.analyzer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sjsu.cmpe202.analyzer.cli.CliOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AnalyzerApplicationTest {
    @TempDir Path temporary;
    private final ByteArrayOutputStream errors = new ByteArrayOutputStream();
    private final ObjectMapper mapper = new ObjectMapper();

    private int run(String... args) {
        return AnalyzerApplication.run(args, new PrintStream(errors, true, StandardCharsets.UTF_8));
    }

    private JsonNode read(Path outdir, String name) throws Exception {
        return mapper.readTree(Files.readString(outdir.resolve(name + ".json")));
    }

    @Test
    void mixedFileProducesAllReportsAndSilentlySkipsInvalidLines() throws Exception {
        Path input = temporary.resolve("events with spaces.txt");
        Path output = temporary.resolve("nested/results");
        Files.writeString(input, """
                ts=t sensor=temp reading=10
                ts=t sensor=temp reading=20
                ts=t device=lock severity=ERROR msg="Latch jammed"
                ts=t device=lock severity=INFO
                ts=t user=u door=A result=DENIED duration_ms=30
                ts=t user=u door=A result=DENIED duration_ms=10
                ts=t user=u door=A result=DENIED duration_ms=20
                ts=t user=v door=A result=GRANTED duration_ms=40
                ts=t ###CORRUPTED!!!
                ts=t sensor=temp reading=NaN
                ts=t extra=x
                ts=t device=lock severity=CRITICAL extra=x extra=x
                """);
        assertEquals(0, run("--outdir", output.toString(), "--file", input.toString()));
        assertEquals("", errors.toString(StandardCharsets.UTF_8));
        assertEquals(mapper.readTree("""
                {"temp":{"count":2,"minimum":10,"median":15,"average":15,"maximum":20,"std_dev":5}}
                """), read(output, "sensors"));
        assertEquals(mapper.readTree("""
                {"by_severity":{"CRITICAL":0,"ERROR":1,"WARN":0,"INFO":1},
                 "by_device":{"lock":{"total":2,"most_frequent_severity":"ERROR"}}}
                """), read(output, "devices"));
        assertEquals(mapper.readTree("""
                {"A":{"decision_times":{"min":10,"50_percentile":20,"90_percentile":40,
                "99_percentile":40,"max":40},"results":{"GRANTED":1,"DENIED":3},"flagged_users":["u"]}}
                """), read(output, "access"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "bad line\nsensor=x reading=abc\n"})
    void emptyAndInvalidOnlyInputWritesThreeEmptyObjects(String contents) throws Exception {
        Path input = temporary.resolve("events.txt");
        Path out = temporary.resolve("out");
        Files.writeString(input, contents);
        assertEquals(0, run("--file", input.toString(), "--outdir", out.toString()));
        for (String name : new String[]{"sensors", "devices", "access"}) {
            assertEquals("{}\n", Files.readString(out.resolve(name + ".json")));
        }
        assertEquals(0, errors.size());
    }

    @Test
    void invalidUtf8DiscardsOnlyTheAffectedLine() throws Exception {
        Path input = temporary.resolve("events.txt");
        Path output = temporary.resolve("out");
        ByteArrayOutputStream contents = new ByteArrayOutputStream();
        contents.write("ts=t sensor=s reading=10\nts=t sensor=s reading=100 msg=\"".getBytes(StandardCharsets.UTF_8));
        contents.write(0xff);
        contents.write("\"\nts=t sensor=s reading=20 msg=\"\uFFFD 𐀀\"\n".getBytes(StandardCharsets.UTF_8));
        Files.write(input, contents.toByteArray());

        assertEquals(0, run("--file", input.toString(), "--outdir", output.toString()));
        assertEquals(0, errors.size());
        assertEquals(mapper.readTree("""
                {"s":{"count":2,"minimum":10,"median":15,"average":15,"maximum":20,"std_dev":5}}
                """), read(output, "sensors"));
    }

    @Test
    void outputUsesTwoSpaceIndentationAndNumericTokensAndOverwritesOldReports() throws Exception {
        Path input = temporary.resolve("events.txt");
        Path out = temporary.resolve("out");
        Files.writeString(input, "sensor=温度 reading=21.35\n");
        assertEquals(0, run("--file", input.toString(), "--outdir", out.toString()));
        String json = Files.readString(out.resolve("sensors.json"));
        assertTrue(json.contains("\n  \"温度\""), json);
        assertTrue(json.contains("\n    \"average\""), json);
        assertTrue(read(out, "sensors").get("温度").get("average").isNumber());
        assertEquals(21.4, read(out, "sensors").get("温度").get("average").asDouble());
        assertEquals("{}\n", Files.readString(out.resolve("devices.json")));
        Files.writeString(input, "sensor=s reading=40\n");
        assertEquals(0, run("--file", input.toString(), "--outdir", out.toString()));
        assertFalse(read(out, "sensors").has("温度"));
        assertTrue(read(out, "sensors").get("s").get("average").isIntegralNumber());
    }

    @Test
    void defaultsOutputToCurrentDirectory() {
        assertEquals(Path.of("."), CliOptions.parse(new String[]{"--file", "events.txt"}).outdir());
    }

    @Test
    void rejectsMissingFileArgument() {
        assertEquals(2, run());
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("Missing required --file"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"--file", "--outdir", "--unknown"})
    void rejectsMissingValuesAndUnknownArguments(String argument) {
        assertEquals(2, run(argument));
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("Usage:"));
    }

    @Test
    void rejectsDuplicateArgumentsAndInvalidPaths() {
        assertEquals(2, run("--file", "a", "--file", "b"));
        assertEquals(2, run("--file", "a", "--outdir", "x", "--outdir", "y"));
        assertEquals(2, run("--file", "\u0000"));
        assertEquals(2, run("--file", "--outdir", "x"));
    }

    @Test
    void nonexistentFileAndDirectoryInputReturnIoFailure() {
        assertEquals(1, run("--file", temporary.resolve("missing.txt").toString()));
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("does not exist"));
        assertEquals(1, run("--file", temporary.toString()));
    }

    @Test
    void outputFailureProducesNonzeroStatusAndClearError() throws Exception {
        Path input = temporary.resolve("events.txt");
        Path output = temporary.resolve("not-a-directory");
        Files.writeString(input, "sensor=s reading=1");
        Files.writeString(output, "occupied");
        assertEquals(1, run("--file", input.toString(), "--outdir", output.toString()));
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("output directory"));
    }
}
