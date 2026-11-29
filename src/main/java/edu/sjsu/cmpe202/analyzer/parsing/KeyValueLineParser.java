package edu.sjsu.cmpe202.analyzer.parsing;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Scans whitespace-separated key=value fields. Double quotes delimit values;
 * escape sequences are not interpreted. Duplicate keys invalidate the line.
 */
public final class KeyValueLineParser implements LineParser {
    @Override
    public Optional<Map<String, String>> parse(String line) {
        if (line == null) {
            return Optional.empty();
        }

        Map<String, String> fields = new HashMap<>();
        int position = 0;
        while (position < line.length()) {
            while (position < line.length() && Character.isWhitespace(line.charAt(position))) {
                position++;
            }
            if (position == line.length()) {
                break;
            }

            int keyStart = position;
            while (position < line.length() && line.charAt(position) != '=') {
                char character = line.charAt(position);
                if (Character.isWhitespace(character) || character == '"') {
                    return Optional.empty();
                }
                position++;
            }
            if (position == keyStart || position == line.length()) {
                return Optional.empty();
            }
            String key = line.substring(keyStart, position);
            position++; // '='
            if (position == line.length() || Character.isWhitespace(line.charAt(position))) {
                return Optional.empty();
            }

            String value;
            if (line.charAt(position) == '"') {
                int valueStart = ++position;
                while (position < line.length() && line.charAt(position) != '"') {
                    position++;
                }
                if (position == line.length()) {
                    return Optional.empty();
                }
                value = line.substring(valueStart, position++);
                if (position < line.length() && !Character.isWhitespace(line.charAt(position))) {
                    return Optional.empty();
                }
            } else {
                int valueStart = position;
                while (position < line.length() && !Character.isWhitespace(line.charAt(position))) {
                    if (line.charAt(position) == '"') {
                        return Optional.empty();
                    }
                    position++;
                }
                value = line.substring(valueStart, position);
            }

            if (fields.putIfAbsent(key, value) != null) {
                return Optional.empty();
            }
        }
        return fields.isEmpty() ? Optional.empty() : Optional.of(Map.copyOf(fields));
    }
}
