package edu.sjsu.cmpe202.analyzer.classification;

import edu.sjsu.cmpe202.analyzer.model.*;
import edu.sjsu.cmpe202.analyzer.parsing.KeyValueLineParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ClassificationTest {
    private final KeyValueLineParser parser = new KeyValueLineParser();
    private final ClassificationChain chain = ClassificationChain.standard();

    private Optional<EventRecord> classify(String line) {
        return parser.parse(line).flatMap(chain::classify);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-21.5", "0", "1e3", "45"})
    void acceptsArbitrarySensorsAndFiniteReadings(String reading) {
        assertEquals(new SensorReading("custom_sensor", Double.parseDouble(reading)),
                classify("ts=t sensor=custom_sensor reading=" + reading).orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "NaN", "Infinity", "-Infinity", "1e309", ""})
    void rejectsInvalidSensorNumbers(String reading) {
        assertTrue(new SensorRecordClassifier().classify(
                Map.of("sensor", "s", "reading", reading)).isEmpty());
    }

    @ParameterizedTest
    @EnumSource(Severity.class)
    void acceptsEverySeverity(Severity severity) {
        assertEquals(new DeviceEvent("lock", severity),
                classify("ts=t device=lock severity=" + severity).orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEBUG", "info", "Info", ""})
    void rejectsUnsupportedSeverity(String severity) {
        assertTrue(new DeviceRecordClassifier().classify(
                Map.of("device", "lock", "severity", severity)).isEmpty());
    }

    @ParameterizedTest
    @EnumSource(AccessResult.class)
    void acceptsBothAccessResults(AccessResult result) {
        assertEquals(new AccessRecord("u", "d", result, 30),
                classify("ts=t user=u door=d result=" + result + " duration_ms=30").orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "9223372036854775807", "-9223372036854775808"})
    void acceptsSignedLongDurations(String duration) {
        assertEquals(new AccessRecord("u", "d", AccessResult.GRANTED, Long.parseLong(duration)),
                classify("user=u door=d result=GRANTED duration_ms=" + duration).orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.5", "1e3", "abc", "NaN", "Infinity", "9223372036854775808", ""})
    void rejectsInvalidOrOverflowingDurations(String duration) {
        assertTrue(new AccessRecordClassifier().classify(Map.of("user", "u", "door", "d",
                "result", "GRANTED", "duration_ms", duration)).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"granted", "ALLOW", ""})
    void rejectsUnsupportedAccessResults(String result) {
        assertTrue(new AccessRecordClassifier().classify(Map.of("user", "u", "door", "d",
                "result", result, "duration_ms", "1")).isEmpty());
    }

    @Test
    void eachRequiredFieldIsNecessaryForItsHandler() {
        assertMissingFieldsRejected(new SensorRecordClassifier(), Map.of("sensor", "s", "reading", "1"));
        assertMissingFieldsRejected(new DeviceRecordClassifier(), Map.of("device", "d", "severity", "INFO"));
        assertMissingFieldsRejected(new AccessRecordClassifier(), Map.of("user", "u", "door", "d",
                "result", "DENIED", "duration_ms", "1"));
    }

    private void assertMissingFieldsRejected(RecordClassifier handler, Map<String, String> valid) {
        for (String key : valid.keySet()) {
            Map<String, String> incomplete = new HashMap<>(valid);
            incomplete.remove(key);
            assertTrue(handler.classify(incomplete).isEmpty(), "Missing " + key);
        }
    }

    @Test
    void sensorWinsWhenAllCategoriesAreValid() {
        assertEquals(new SensorReading("s", 1), classify("sensor=s reading=1 device=d severity=ERROR "
                + "user=u door=x result=DENIED duration_ms=2").orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "NaN", "Infinity", "1e309"})
    void invalidSensorFallsThroughToDevice(String reading) {
        assertEquals(new DeviceEvent("d", Severity.INFO),
                classify("sensor=s reading=" + reading + " device=d severity=INFO").orElseThrow());
    }

    @Test
    void deviceWinsOverValidAccess() {
        assertEquals(new DeviceEvent("d", Severity.WARN), classify("device=d severity=WARN "
                + "user=u door=x result=DENIED duration_ms=2").orElseThrow());
    }

    @Test
    void invalidSensorAndDeviceFallThroughToAccess() {
        assertEquals(new AccessRecord("u", "x", AccessResult.DENIED, 2), classify(
                "sensor=s reading=abc device=d severity=DEBUG user=u door=x result=DENIED duration_ms=2")
                .orElseThrow());
    }

    @Test
    void extraFieldsAndTimestampDoNotAffectClassification() {
        assertEquals(new DeviceEvent("d", Severity.INFO), classify(
                "ts=not-a-date device=d severity=INFO msg=\"Heartbeat OK\" reading=abc other=x")
                .orElseThrow());
    }

    @Test
    void unmatchedAndMalformedLinesProduceNoRecord() {
        assertTrue(chain.classify(Map.of()).isEmpty());
        assertTrue(classify("ts=t other=x").isEmpty());
        assertTrue(classify("ts=t device=d severity=INFO junk").isEmpty());
        assertTrue(classify("ts=t device=d severity=INFO extra=x extra=x").isEmpty());
        assertEquals(new DeviceEvent("d", Severity.INFO),
                classify("ts=t device=d severity=INFO").orElseThrow());
    }

    @Test
    void chainSupportsNewHandlersAndStopsAtFirstMatch() {
        record CustomRecord(String value) implements EventRecord { }
        CustomRecord expected = new CustomRecord("custom");
        ClassificationChain custom = new ClassificationChain(List.of(
                fields -> Optional.empty(), fields -> Optional.of(expected),
                fields -> { fail("A match must stop traversal"); return Optional.empty(); }));
        assertEquals(expected, custom.classify(Map.of()).orElseThrow());
    }

    @Test
    void chainCopiesItsHandlerListAndAllowsEmptyConfiguration() {
        List<RecordClassifier> handlers = new ArrayList<>();
        handlers.add(new DeviceRecordClassifier());
        ClassificationChain configured = new ClassificationChain(handlers);
        handlers.clear();
        assertTrue(configured.classify(Map.of("device", "d", "severity", "INFO")).isPresent());
        assertTrue(new ClassificationChain(List.of()).classify(Map.of()).isEmpty());
    }

    @Test
    void modelsEnforceInvariantsForDirectConstruction() {
        assertThrows(IllegalArgumentException.class, () -> new SensorReading("s", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new SensorReading("s", Double.POSITIVE_INFINITY));
        assertThrows(NullPointerException.class, () -> new SensorReading(null, 1));
        assertThrows(NullPointerException.class, () -> new DeviceEvent(null, Severity.INFO));
        assertThrows(NullPointerException.class, () -> new DeviceEvent("d", null));
        assertThrows(NullPointerException.class, () -> new AccessRecord(null, "d", AccessResult.DENIED, 1));
        assertThrows(NullPointerException.class, () -> new AccessRecord("u", null, AccessResult.DENIED, 1));
        assertThrows(NullPointerException.class, () -> new AccessRecord("u", "d", null, 1));
    }

    @Test
    void severityPriorityMatchesRequiredTieBreakOrder() {
        assertTrue(Severity.CRITICAL.priority() > Severity.ERROR.priority());
        assertTrue(Severity.ERROR.priority() > Severity.WARN.priority());
        assertTrue(Severity.WARN.priority() > Severity.INFO.priority());
    }
}
