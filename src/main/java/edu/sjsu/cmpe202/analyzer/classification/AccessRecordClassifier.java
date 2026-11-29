package edu.sjsu.cmpe202.analyzer.classification;

import edu.sjsu.cmpe202.analyzer.model.AccessRecord;
import edu.sjsu.cmpe202.analyzer.model.AccessResult;
import edu.sjsu.cmpe202.analyzer.model.EventRecord;
import java.util.Map;
import java.util.Optional;

public final class AccessRecordClassifier implements RecordClassifier {
    @Override
    public Optional<EventRecord> classify(Map<String, String> fields) {
        String user = fields.get("user");
        String door = fields.get("door");
        String result = fields.get("result");
        String duration = fields.get("duration_ms");
        if (user == null || door == null || result == null || duration == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new AccessRecord(user, door, AccessResult.valueOf(result),
                    Long.parseLong(duration)));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
