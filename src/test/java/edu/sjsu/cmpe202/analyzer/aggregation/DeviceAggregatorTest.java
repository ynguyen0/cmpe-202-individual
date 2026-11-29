package edu.sjsu.cmpe202.analyzer.aggregation;

import edu.sjsu.cmpe202.analyzer.model.DeviceEvent;
import edu.sjsu.cmpe202.analyzer.model.Severity;
import edu.sjsu.cmpe202.analyzer.output.Report;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DeviceAggregatorTest {
    private final DeviceAggregator aggregator = new DeviceAggregator();

    private void add(String device, Severity severity, int count) {
        for (int i = 0; i < count; i++) aggregator.accept(new DeviceEvent(device, severity));
    }

    @Test
    void emptyReportIsEmptyObject() {
        assertEquals(new Report("devices", Map.of()), aggregator.snapshot());
    }

    @ParameterizedTest
    @EnumSource(Severity.class)
    void includesEverySeverityWithZeroCountsWhenAbsent(Severity observed) {
        add("d", observed, 1);
        Map<?, ?> counts = (Map<?, ?>) aggregator.snapshot().data().get("by_severity");
        assertEquals(4, counts.size());
        for (Severity severity : Severity.values()) {
            assertEquals(severity == observed ? 1L : 0L, counts.get(severity.name()));
        }
        assertEquals(Map.of("d", Map.of("total", 1L, "most_frequent_severity", observed.name())),
                aggregator.snapshot().data().get("by_device"));
    }

    @Test
    void countsGloballyAndPerDeviceAndFrequencyWinsOverPriority() {
        add("thermostat", Severity.INFO, 3);
        add("thermostat", Severity.CRITICAL, 1);
        add("lock", Severity.ERROR, 2);
        add("lock", Severity.WARN, 1);
        assertEquals(Map.of("CRITICAL", 1L, "ERROR", 2L, "WARN", 1L, "INFO", 3L),
                aggregator.snapshot().data().get("by_severity"));
        assertEquals(Map.of("thermostat", Map.of("total", 4L, "most_frequent_severity", "INFO"),
                        "lock", Map.of("total", 3L, "most_frequent_severity", "ERROR")),
                aggregator.snapshot().data().get("by_device"));
    }

    @Test
    void everySeverityPairBreaksTiesByPriorityRegardlessOfInsertionOrder() {
        for (Severity first : Severity.values()) {
            for (Severity second : Severity.values()) {
                if (first == second) continue;
                DeviceAggregator pair = new DeviceAggregator();
                pair.accept(new DeviceEvent("d", first));
                pair.accept(new DeviceEvent("d", second));
                String expected = first.priority() > second.priority() ? first.name() : second.name();
                assertEquals(Map.of("d", Map.of("total", 2L, "most_frequent_severity", expected)),
                        pair.snapshot().data().get("by_device"));
            }
        }
    }

    @Test
    void fourWayTieChoosesCritical() {
        for (Severity severity : Severity.values()) add("d", severity, 2);
        assertEquals(Map.of("d", Map.of("total", 8L, "most_frequent_severity", "CRITICAL")),
                aggregator.snapshot().data().get("by_device"));
    }

    @Test
    void snapshotsAreDetachedRepeatableAndDeeplyImmutable() {
        add("d", Severity.INFO, 1);
        Report before = aggregator.snapshot();
        assertEquals(before, aggregator.snapshot());
        add("d", Severity.ERROR, 2);
        Map<?, ?> devices = (Map<?, ?>) before.data().get("by_device");
        assertEquals(Map.of("total", 1L, "most_frequent_severity", "INFO"), devices.get("d"));
        assertThrows(UnsupportedOperationException.class, () -> before.data().clear());
        assertThrows(UnsupportedOperationException.class, devices::clear);
        assertThrows(UnsupportedOperationException.class, () -> ((Map<?, ?>) devices.get("d")).clear());
        assertThrows(UnsupportedOperationException.class,
                () -> ((Map<?, ?>) before.data().get("by_severity")).clear());
        assertTrue(new DeviceAggregator().snapshot().data().isEmpty());
    }
}
