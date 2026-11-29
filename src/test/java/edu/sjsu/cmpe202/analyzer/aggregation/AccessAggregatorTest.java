package edu.sjsu.cmpe202.analyzer.aggregation;

import edu.sjsu.cmpe202.analyzer.model.AccessRecord;
import edu.sjsu.cmpe202.analyzer.model.AccessResult;
import edu.sjsu.cmpe202.analyzer.output.Report;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AccessAggregatorTest {
    private final AccessAggregator aggregator = new AccessAggregator();

    private void add(String door, String user, AccessResult result, long... durations) {
        for (long duration : durations) aggregator.accept(new AccessRecord(user, door, result, duration));
    }

    private Map<?, ?> door(String name) {
        return (Map<?, ?>) aggregator.snapshot().data().get(name);
    }

    private Map<String, Long> times(long min, long p50, long p90, long p99, long max) {
        return Map.of("min", min, "50_percentile", p50, "90_percentile", p90,
                "99_percentile", p99, "max", max);
    }

    @Test
    void emptyReportIsEmptyObject() {
        assertEquals(new Report("access", Map.of()), aggregator.snapshot());
    }

    @ParameterizedTest
    @EnumSource(AccessResult.class)
    void singleRecordIncludesBothResultsAndEmptyFlags(AccessResult result) {
        add("d", "u", result, 12);
        assertEquals(Map.of("decision_times", times(12, 12, 12, 12, 12),
                "results", Map.of("GRANTED", result == AccessResult.GRANTED ? 1L : 0L,
                        "DENIED", result == AccessResult.DENIED ? 1L : 0L),
                "flagged_users", List.of()), door("d"));
    }

    @Test
    void evenNearestRankIsNotArithmeticMedian() {
        add("d", "u", AccessResult.GRANTED, 40, 10, 30, 20);
        assertEquals(times(10, 20, 40, 40, 40), door("d").get("decision_times"));
    }

    @Test
    void oddAndRepeatedDurationsUseNearestRank() {
        add("d", "u", AccessResult.GRANTED, 30, 10, 20, 20, 40);
        assertEquals(times(10, 20, 40, 40, 40), door("d").get("decision_times"));
    }

    @Test
    void percentileRanksHandleExactBoundaries() {
        for (int value = 100; value >= 1; value--) add("d", "u", AccessResult.GRANTED, value);
        assertEquals(times(1, 50, 90, 99, 100), door("d").get("decision_times"));
    }

    @Test
    void twoValuesAndExtremeSignedDurationsDoNotOverflow() {
        add("d", "u", AccessResult.GRANTED, Long.MAX_VALUE, Long.MIN_VALUE);
        assertEquals(times(Long.MIN_VALUE, Long.MIN_VALUE, Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE),
                door("d").get("decision_times"));
    }

    @Test
    void flagsAtThreeDenialsAndNeverCombinesDoorsOrGrantedAttempts() {
        add("A", "flagged", AccessResult.DENIED, 30, 28, 35);
        add("A", "below", AccessResult.DENIED, 10, 20);
        add("A", "below", AccessResult.GRANTED, 12, 13, 14);
        add("B", "below", AccessResult.DENIED, 40);
        add("B", "flagged", AccessResult.DENIED, 50, 60);
        assertEquals(List.of("flagged"), door("A").get("flagged_users"));
        assertEquals(List.of(), door("B").get("flagged_users"));
        assertEquals(Map.of("GRANTED", 3L, "DENIED", 5L), door("A").get("results"));
        assertEquals(Map.of("GRANTED", 0L, "DENIED", 3L), door("B").get("results"));
        assertEquals(times(40, 50, 60, 60, 60), door("B").get("decision_times"));
    }

    @Test
    void flagsAreSortedUniqueAndIncludeMoreThanThreeDenials() {
        add("d", "z", AccessResult.DENIED, 1, 2, 3, 4);
        add("d", "a", AccessResult.DENIED, 1, 2, 3);
        assertEquals(List.of("a", "z"), door("d").get("flagged_users"));
    }

    @Test
    void snapshotsAreDetachedRepeatableAndDeeplyImmutable() {
        add("d", "u", AccessResult.DENIED, 20, 10);
        Report before = aggregator.snapshot();
        assertEquals(before, aggregator.snapshot());
        add("d", "u", AccessResult.DENIED, 30);
        Map<?, ?> oldDoor = (Map<?, ?>) before.data().get("d");
        assertEquals(times(10, 10, 20, 20, 20), oldDoor.get("decision_times"));
        assertEquals(List.of(), oldDoor.get("flagged_users"));
        assertEquals(List.of("u"), door("d").get("flagged_users"));
        assertThrows(UnsupportedOperationException.class, () -> before.data().clear());
        assertThrows(UnsupportedOperationException.class, oldDoor::clear);
        assertThrows(UnsupportedOperationException.class, () -> ((Map<?, ?>) oldDoor.get("results")).clear());
        assertThrows(UnsupportedOperationException.class, () -> ((Map<?, ?>) oldDoor.get("decision_times")).clear());
        assertThrows(UnsupportedOperationException.class, () -> ((List<?>) oldDoor.get("flagged_users")).clear());
        assertTrue(new AccessAggregator().snapshot().data().isEmpty());
    }
}
