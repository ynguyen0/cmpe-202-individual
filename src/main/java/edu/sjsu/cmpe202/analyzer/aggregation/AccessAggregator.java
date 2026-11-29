package edu.sjsu.cmpe202.analyzer.aggregation;

import edu.sjsu.cmpe202.analyzer.model.AccessRecord;
import edu.sjsu.cmpe202.analyzer.model.AccessResult;
import edu.sjsu.cmpe202.analyzer.output.Report;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Retains decision durations and counts results and denied users within each door. */
public final class AccessAggregator implements Aggregator<AccessRecord> {
    private final Map<String, DoorState> doors = new HashMap<>();

    @Override
    public void accept(AccessRecord record) {
        DoorState door = doors.computeIfAbsent(record.door(), ignored -> new DoorState());
        door.durations.add(record.durationMs());
        door.results.merge(record.result(), 1L, Long::sum);
        if (record.result() == AccessResult.DENIED) {
            door.deniedUsers.merge(record.user(), 1L, Long::sum);
        }
    }

    @Override
    public Report snapshot() {
        Map<String, Object> report = new HashMap<>();
        doors.forEach((name, door) -> {
            List<Long> sorted = new ArrayList<>(door.durations);
            sorted.sort(Long::compareTo);
            Map<String, Object> times = Map.of("min", sorted.get(0),
                    "50_percentile", percentile(sorted, 50),
                    "90_percentile", percentile(sorted, 90),
                    "99_percentile", percentile(sorted, 99),
                    "max", sorted.get(sorted.size() - 1));
            List<String> flagged = door.deniedUsers.entrySet().stream()
                    .filter(entry -> entry.getValue() >= 3)
                    .map(Map.Entry::getKey).sorted().toList();
            report.put(name, Map.of("decision_times", times,
                    "results", Map.of("GRANTED", door.results.getOrDefault(AccessResult.GRANTED, 0L),
                            "DENIED", door.results.getOrDefault(AccessResult.DENIED, 0L)),
                    "flagged_users", flagged));
        });
        return new Report("access", report);
    }

    private long percentile(List<Long> sorted, int percent) {
        // ceil(percent * N / 100) - 1, using integer arithmetic to avoid rounding error.
        int index = (int) ((percent * (long) sorted.size() + 99) / 100 - 1);
        return sorted.get(index);
    }

    private static final class DoorState {
        private final List<Long> durations = new ArrayList<>();
        private final Map<AccessResult, Long> results = new EnumMap<>(AccessResult.class);
        private final Map<String, Long> deniedUsers = new HashMap<>();
    }
}
