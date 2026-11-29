package edu.sjsu.cmpe202.analyzer.model;

import java.util.Objects;

public record SensorReading(String sensor, double reading) implements EventRecord {
    public SensorReading {
        Objects.requireNonNull(sensor, "sensor");
        if (!Double.isFinite(reading)) {
            throw new IllegalArgumentException("reading must be finite");
        }
    }
}
