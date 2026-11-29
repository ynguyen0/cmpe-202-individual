package edu.sjsu.cmpe202.analyzer.aggregation;

import edu.sjsu.cmpe202.analyzer.model.SensorReading;
import edu.sjsu.cmpe202.analyzer.output.Report;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Retains readings for exact order statistics; rounds only report values. */
public final class SensorAggregator implements Aggregator<SensorReading> {
    private static final MathContext CALCULATION = MathContext.DECIMAL128;
    private final Map<String, List<BigDecimal>> readings = new HashMap<>();

    @Override
    public void accept(SensorReading record) {
        readings.computeIfAbsent(record.sensor(), ignored -> new ArrayList<>())
                .add(BigDecimal.valueOf(record.reading()));
    }

    @Override
    public Report snapshot() {
        Map<String, Object> sensors = new HashMap<>();
        readings.forEach((sensor, values) -> sensors.put(sensor, statistics(values)));
        return new Report("sensors", sensors);
    }

    private Map<String, Object> statistics(List<BigDecimal> values) {
        List<BigDecimal> sorted = new ArrayList<>(values);
        sorted.sort(BigDecimal::compareTo);
        int count = sorted.size();
        BigDecimal size = BigDecimal.valueOf(count);
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal value : sorted) {
            sum = sum.add(value);
        }
        BigDecimal average = sum.divide(size, CALCULATION);
        BigDecimal median = sorted.get(count / 2);
        if (count % 2 == 0) {
            median = median.add(sorted.get(count / 2 - 1)).divide(BigDecimal.valueOf(2));
        }

        BigDecimal squaredDeviations = BigDecimal.ZERO;
        for (BigDecimal value : sorted) {
            BigDecimal deviation = value.subtract(average);
            squaredDeviations = squaredDeviations.add(deviation.multiply(deviation));
        }
        BigDecimal stdDev = squaredDeviations.divide(size, CALCULATION).sqrt(CALCULATION);
        return Map.of("count", count,
                "minimum", rounded(sorted.get(0)),
                "median", rounded(median),
                "average", rounded(average),
                "maximum", rounded(sorted.get(count - 1)),
                "std_dev", rounded(stdDev));
    }

    private BigDecimal rounded(BigDecimal value) {
        BigDecimal result = value.setScale(1, RoundingMode.HALF_UP).stripTrailingZeros();
        // Avoid exponent notation for whole numbers, e.g. 40 rather than 4E+1.
        return result.scale() < 0 ? result.setScale(0) : result;
    }
}
