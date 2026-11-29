package edu.sjsu.cmpe202.analyzer.aggregation;

import edu.sjsu.cmpe202.analyzer.model.EventRecord;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/** Routes records through checked class bindings instead of category switches. */
public final class RecordDispatcher {
    private final Map<Class<?>, Consumer<EventRecord>> bindings = new HashMap<>();

    public <T extends EventRecord> void register(Class<T> type, Aggregator<T> aggregator) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(aggregator, "aggregator");
        if (bindings.putIfAbsent(type, record -> aggregator.accept(type.cast(record))) != null) {
            throw new IllegalArgumentException("Duplicate aggregator for " + type.getName());
        }
    }

    public void dispatch(EventRecord record) {
        Consumer<EventRecord> binding = bindings.get(record.getClass());
        if (binding == null) {
            throw new IllegalStateException("No aggregator for " + record.getClass().getName());
        }
        binding.accept(record);
    }
}
