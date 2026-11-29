package edu.sjsu.cmpe202.analyzer.classification;

import edu.sjsu.cmpe202.analyzer.model.EventRecord;
import edu.sjsu.cmpe202.analyzer.model.SensorReading;
import java.util.Map;
import java.util.Optional;

public final class SensorRecordClassifier implements RecordClassifier {
    @Override
    public Optional<EventRecord> classify(Map<String, String> fields) {
        String sensor = fields.get("sensor");
        String value = fields.get("reading");
        if (sensor == null || value == null) {
            return Optional.empty();
        }
        try {
            double reading = Double.parseDouble(value);
            return Double.isFinite(reading)
                    ? Optional.of(new SensorReading(sensor, reading)) : Optional.empty();
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }
}
