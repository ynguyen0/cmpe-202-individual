package edu.sjsu.cmpe202.analyzer.aggregation;

import edu.sjsu.cmpe202.analyzer.model.EventRecord;
import edu.sjsu.cmpe202.analyzer.output.Report;

/** Accumulates one record type and produces a detached report snapshot. */
public interface Aggregator<T extends EventRecord> {
    void accept(T record);

    Report snapshot();
}
