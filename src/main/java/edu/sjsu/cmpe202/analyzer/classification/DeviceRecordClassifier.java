package edu.sjsu.cmpe202.analyzer.classification;

import edu.sjsu.cmpe202.analyzer.model.DeviceEvent;
import edu.sjsu.cmpe202.analyzer.model.EventRecord;
import edu.sjsu.cmpe202.analyzer.model.Severity;
import java.util.Map;
import java.util.Optional;

public final class DeviceRecordClassifier implements RecordClassifier {
    @Override
    public Optional<EventRecord> classify(Map<String, String> fields) {
        String device = fields.get("device");
        String severity = fields.get("severity");
        if (device == null || severity == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new DeviceEvent(device, Severity.valueOf(severity)));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
