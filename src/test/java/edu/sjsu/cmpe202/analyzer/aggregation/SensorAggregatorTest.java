package edu.sjsu.cmpe202.analyzer.aggregation;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sjsu.cmpe202.analyzer.classification.ClassificationChain;
import edu.sjsu.cmpe202.analyzer.model.SensorReading;
import edu.sjsu.cmpe202.analyzer.output.Report;
import edu.sjsu.cmpe202.analyzer.parsing.KeyValueLineParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SensorAggregatorTest {
    private final SensorAggregator aggregator = new SensorAggregator();

    private void add(String sensor, double... readings) {
        for (double reading : readings) {
            aggregator.accept(new SensorReading(sensor, reading));
        }
    }

    private void assertStats(String sensor, int count, String min, String median,
                             String average, String max, String stdDev) {
        assertEquals(Map.of("count", count, "minimum", new BigDecimal(min),
                "median", new BigDecimal(median), "average", new BigDecimal(average),
                "maximum", new BigDecimal(max), "std_dev", new BigDecimal(stdDev)),
                aggregator.snapshot().data().get(sensor));
    }

    @Test
    void emptyInputProducesEmptySensorsReport() throws Exception {
        assertEquals("sensors", aggregator.snapshot().name());
        assertEquals("{}", new ObjectMapper().writeValueAsString(aggregator.snapshot().data()));
    }

    @Test
    void evenMedianAndPopulationDeviationUseAllUnsortedValues() {
        add("temperature", 40, 10, 30, 20);
        assertStats("temperature", 4, "10", "25", "25", "40", "11.2");
    }

    @Test
    void oddMedianIsMiddleValueRatherThanAverage() {
        add("custom", 9, 1, 2);
        assertStats("custom", 3, "1", "2", "4", "9", "3.6");
    }

    @Test
    void singleReadingHasZeroPopulationDeviation() {
        add("single", 18.56);
        assertStats("single", 1, "18.6", "18.6", "18.6", "18.6", "0");
    }

    @Test
    void repeatedValuesAreCountedAndHaveZeroDeviation() {
        add("repeat", 5, 5, 5);
        assertStats("repeat", 3, "5", "5", "5", "5", "0");
    }

    @Test
    void twoValuesUsePopulationRatherThanSampleDeviation() {
        add("pair", 40, 50);
        assertStats("pair", 2, "40", "45", "45", "50", "5");
    }

    @Test
    void negativeAndZeroReadingsAreValid() {
        add("negative", -10, 0, -20);
        assertStats("negative", 3, "-20", "-10", "-10", "0", "8.2");
    }

    @Test
    void sensorGroupsAndAggregatorInstancesAreIndependent() {
        add("arbitrary name", 10, 20);
        add("humidity", 40, 50);
        assertStats("arbitrary name", 2, "10", "15", "15", "20", "5");
        assertStats("humidity", 2, "40", "45", "45", "50", "5");
        assertEquals(2, aggregator.snapshot().data().size());
        assertTrue(new SensorAggregator().snapshot().data().isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"21.35,21.4", "-21.35,-21.4", "25.04,25", "-0.04,0", "40.0,40", "-0.0,0"})
    void roundsHalfUpAndNormalizesWholeNumbers(double reading, String expected) throws Exception {
        add("s", reading);
        assertStats("s", 1, expected, expected, expected, expected, "0");
        String json = new ObjectMapper().writeValueAsString(aggregator.snapshot().data());
        assertTrue(json.contains("\"average\":" + expected + ",")
                || json.contains("\"average\":" + expected + "}"), json);
    }

    @Test
    void doesNotRoundInputsBeforeCalculatingStatistics() {
        add("precision", 1.04, 1.14);
        assertStats("precision", 2, "1", "1.1", "1.1", "1.1", "0.1");
    }

    @Test
    void roundsOnlyAfterLocatingTheExactHalfwayBoundary() {
        add("average", 0.15, 0.15, 0.3, -1e-40);
        assertStats("average", 4, "0", "0.2", "0.1", "0.3", "0.1");

        add("deviation", 0.1, 1e-40);
        assertStats("deviation", 2, "0", "0.1", "0.1", "0.1", "0");
    }

    @Test
    void largeStatisticsKeepAllDigitsThroughFinalRounding() {
        add("large", 0, 0, 1e40);
        assertStats("large", 3, "0", "0", "3333333333333333333333333333333333333333.3",
                "10000000000000000000000000000000000000000", "4714045207910316829338962414032326928565.6");
    }

    @Test
    void snapshotsAreRepeatableDetachedAndImmutable() {
        add("s", 1, 3);
        Report before = aggregator.snapshot();
        assertEquals(before, aggregator.snapshot());
        add("s", 5);
        assertEquals(Map.of("count", 2, "minimum", new BigDecimal("1"),
                "median", new BigDecimal("2"), "average", new BigDecimal("2"),
                "maximum", new BigDecimal("3"), "std_dev", new BigDecimal("1")), before.data().get("s"));
        assertStats("s", 3, "1", "3", "3", "5", "1.6");
        assertThrows(UnsupportedOperationException.class, () -> before.data().clear());
        assertThrows(UnsupportedOperationException.class, () -> ((Map<?, ?>) before.data().get("s")).clear());
    }

    @Test
    void finiteExtremeReadingsDoNotOverflowIntermediateArithmetic() {
        add("extreme", -Double.MAX_VALUE, Double.MAX_VALUE);
        Map<?, ?> stats = (Map<?, ?>) aggregator.snapshot().data().get("extreme");
        assertEquals(BigDecimal.ZERO, stats.get("average"));
        assertEquals(BigDecimal.ZERO, stats.get("median"));
        assertEquals(0, BigDecimal.valueOf(Double.MAX_VALUE)
                .compareTo((BigDecimal) stats.get("std_dev")));
    }

    @Test
    void parsedAndClassifiedSensorsFeedAggregator() {
        KeyValueLineParser parser = new KeyValueLineParser();
        ClassificationChain chain = ClassificationChain.standard();
        for (String line : new String[]{"ts=t sensor=s reading=21.5", "ts=t sensor=s reading=25",
                "ts=t sensor=s reading=abc", "ts=t ###corrupted"}) {
            parser.parse(line).flatMap(chain::classify).ifPresent(record ->
                    aggregator.accept(assertInstanceOf(SensorReading.class, record)));
        }
        assertStats("s", 2, "21.5", "23.3", "23.3", "25", "1.8");
    }
}
