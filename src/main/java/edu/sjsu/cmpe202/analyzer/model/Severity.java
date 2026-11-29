package edu.sjsu.cmpe202.analyzer.model;

/** Supported severities with explicit priority for frequency tie-breaking. */
public enum Severity {
    CRITICAL(4), ERROR(3), WARN(2), INFO(1);

    private final int priority;

    Severity(int priority) {
        this.priority = priority;
    }

    public int priority() {
        return priority;
    }
}
