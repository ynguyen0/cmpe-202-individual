package edu.sjsu.cmpe202.analyzer.aggregation;

import edu.sjsu.cmpe202.analyzer.model.DeviceEvent;
import edu.sjsu.cmpe202.analyzer.model.Severity;
import edu.sjsu.cmpe202.analyzer.output.Report;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** Counts events globally and per device, resolving frequency ties by severity. */
public final class DeviceAggregator implements Aggregator<DeviceEvent> {
    private final Map<Severity, Long> severityCounts = new EnumMap<>(Severity.class);
    private final Map<String, Map<Severity, Long>> devices = new HashMap<>();

    @Override
    public void accept(DeviceEvent record) {
        severityCounts.merge(record.severity(), 1L, Long::sum);
        devices.computeIfAbsent(record.device(), ignored -> new EnumMap<>(Severity.class))
                .merge(record.severity(), 1L, Long::sum);
    }

    @Override
    public Report snapshot() {
        if (devices.isEmpty()) {
            return new Report("devices", Map.of());
        }
        Map<String, Object> bySeverity = new HashMap<>();
        for (Severity severity : Severity.values()) {
            bySeverity.put(severity.name(), severityCounts.getOrDefault(severity, 0L));
        }
        Map<String, Object> byDevice = new HashMap<>();
        devices.forEach((device, counts) -> {
            Severity mostFrequent = counts.keySet().stream().max(
                    Comparator.<Severity>comparingLong(counts::get)
                            .thenComparingInt(Severity::priority)).orElseThrow();
            long total = counts.values().stream().mapToLong(Long::longValue).sum();
            byDevice.put(device, Map.of("total", total,
                    "most_frequent_severity", mostFrequent.name()));
        });
        return new Report("devices", Map.of("by_severity", Map.copyOf(bySeverity),
                "by_device", Map.copyOf(byDevice)));
    }
}
