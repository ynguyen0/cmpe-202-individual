package edu.sjsu.cmpe202.analyzer.output;

import java.util.Map;
import java.util.Objects;

/** Format-neutral report. Producers must also detach nested data from mutable state. */
public record Report(String name, Map<String, Object> data) {
    public Report {
        Objects.requireNonNull(name, "name");
        data = Map.copyOf(data);
    }
}
