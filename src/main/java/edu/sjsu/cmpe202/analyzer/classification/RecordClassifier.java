package edu.sjsu.cmpe202.analyzer.classification;

import edu.sjsu.cmpe202.analyzer.model.EventRecord;
import java.util.Map;
import java.util.Optional;

/** Declines fields that do not form a valid record, without emitting diagnostics. */
public interface RecordClassifier {
    Optional<EventRecord> classify(Map<String, String> fields);
}
