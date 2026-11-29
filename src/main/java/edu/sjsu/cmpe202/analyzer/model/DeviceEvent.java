package edu.sjsu.cmpe202.analyzer.model;

import java.util.Objects;

public record DeviceEvent(String device, Severity severity) implements EventRecord {
    public DeviceEvent {
        Objects.requireNonNull(device, "device");
        Objects.requireNonNull(severity, "severity");
    }
}
