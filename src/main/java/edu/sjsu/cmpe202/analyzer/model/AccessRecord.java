package edu.sjsu.cmpe202.analyzer.model;

import java.util.Objects;

public record AccessRecord(String user, String door, AccessResult result, long durationMs)
        implements EventRecord {
    public AccessRecord {
        Objects.requireNonNull(user, "user");
        Objects.requireNonNull(door, "door");
        Objects.requireNonNull(result, "result");
    }
}
