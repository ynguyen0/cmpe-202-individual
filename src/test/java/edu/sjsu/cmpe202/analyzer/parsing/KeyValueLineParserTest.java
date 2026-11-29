package edu.sjsu.cmpe202.analyzer.parsing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class KeyValueLineParserTest {
    private final LineParser parser = new KeyValueLineParser();

    @Test
    void parsesSensorFieldsWithoutConvertingValues() {
        assertEquals(Map.of("ts", "2024-05-10T08:00:00Z", "sensor", "temperature_celsius",
                        "device", "thermostat-01", "reading", "-21.5"),
                parser.parse("ts=2024-05-10T08:00:00Z sensor=temperature_celsius "
                        + "device=thermostat-01 reading=-21.5").orElseThrow());
    }

    @Test
    void parsesQuotedSpacesAndPreservesExtraFields() {
        assertEquals(Map.of("ts", "t", "severity", "ERROR", "device", "lock-07",
                        "msg", "Latch jammed", "code", "E41"),
                parser.parse("ts=t severity=ERROR device=lock-07 msg=\"Latch jammed\" code=E41")
                        .orElseThrow());
    }

    @Test
    void parsesAccessFields() {
        assertEquals(Map.of("ts", "t", "user", "user-42", "door", "door-A",
                        "result", "DENIED", "duration_ms", "30"),
                parser.parse("ts=t user=user-42 door=door-A result=DENIED duration_ms=30")
                        .orElseThrow());
    }

    @Test
    void allowsSurroundingAndRepeatedWhitespace() {
        assertEquals(Map.of("ts", "t", "reading", "45"),
                parser.parse(" \tts=t   \treading=45  ").orElseThrow());
    }

    @Test
    void preservesWhitespaceAndEqualsInsideQuotedValue() {
        assertEquals("  Heartbeat\tOK = yes  ",
                parser.parse("ts=t msg=\"  Heartbeat\tOK = yes  \"").orElseThrow().get("msg"));
    }

    @Test
    void allowsExplicitEmptyQuotedValue() {
        assertEquals("", parser.parse("ts=t msg=\"\"").orElseThrow().get("msg"));
    }

    @Test
    void permitsEqualsInsideUnquotedValue() {
        assertEquals("a=b", parser.parse("ts=t extra=a=b").orElseThrow().get("extra"));
    }

    @Test
    void preservesBackslashesLiterally() {
        assertEquals("a\\b", parser.parse("ts=t msg=\"a\\b\"").orElseThrow().get("msg"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "NaN", "Infinity", "-Infinity", "1e309"})
    void leavesNumericValidationToClassifier(String reading) {
        assertEquals(reading, parser.parse("ts=t sensor=custom reading=" + reading)
                .orElseThrow().get("reading"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t  ", "###CORRUPTED LINE### !!!",
            "ts=t ###CORRUPTED LINE### !!!", "ts=t stray", "=value", "ts=t key",
            "ts=t key=", "ts=t key= value", "ts=t key =value", "ts=t msg=\"unclosed",
            "ts=t msg=\"ok\"junk", "ts=t msg=\"ok\"device=x", "ts=t msg=bad\"quote",
            "ts=t msg=\"a\"b\"", "ts=t \"key\"=value"})
    void rejectsBlankOrMalformedLines(String line) {
        assertTrue(parser.parse(line).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ts=t reading=1 reading=2", "ts=t ts=t", "ts=t extra=x extra=y",
            "ts=t msg=\"\" msg=\"\""})
    void rejectsEveryDuplicateKey(String line) {
        assertTrue(parser.parse(line).isEmpty());
    }

    @Test
    void returnsImmutableFields() {
        Map<String, String> fields = parser.parse("ts=t sensor=custom").orElseThrow();
        assertThrows(UnsupportedOperationException.class, () -> fields.put("reading", "1"));
    }

    @Test
    void failureDoesNotAffectNextLine() {
        assertTrue(parser.parse("ts=t msg=\"unclosed").isEmpty());
        assertEquals(Map.of("ts", "next", "reading", "1"),
                parser.parse("ts=next reading=1").orElseThrow());
    }

    @Test
    void doesNotRequireOrValidateTimestamp() {
        assertEquals(Map.of("sensor", "custom", "reading", "0"),
                parser.parse("sensor=custom reading=0").orElseThrow());
    }
}
