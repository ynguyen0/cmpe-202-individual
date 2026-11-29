package edu.sjsu.cmpe202.analyzer.classification;

import edu.sjsu.cmpe202.analyzer.model.EventRecord;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** First valid handler wins; an invalid candidate allows subsequent handlers to run. */
public final class ClassificationChain implements RecordClassifier {
    private final List<RecordClassifier> handlers;

    public ClassificationChain(List<RecordClassifier> handlers) {
        this.handlers = List.copyOf(handlers);
    }

    /** Standard project precedence: sensor, device, access. */
    public static ClassificationChain standard() {
        return new ClassificationChain(List.of(new SensorRecordClassifier(),
                new DeviceRecordClassifier(), new AccessRecordClassifier()));
    }

    @Override
    public Optional<EventRecord> classify(Map<String, String> fields) {
        for (RecordClassifier handler : handlers) {
            Optional<EventRecord> record = handler.classify(fields);
            if (record.isPresent()) {
                return record;
            }
        }
        return Optional.empty();
    }
}
