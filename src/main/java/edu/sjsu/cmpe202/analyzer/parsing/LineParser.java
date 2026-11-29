package edu.sjsu.cmpe202.analyzer.parsing;

import java.util.Map;
import java.util.Optional;

/** Converts a line into fields without validating any record category. */
public interface LineParser {
    /** Returns an immutable field map, or empty for a blank or malformed line. */
    Optional<Map<String, String>> parse(String line);
}
