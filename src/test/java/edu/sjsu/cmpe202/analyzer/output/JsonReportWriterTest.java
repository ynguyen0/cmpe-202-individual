package edu.sjsu.cmpe202.analyzer.output;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonReportWriterTest {
    @TempDir Path output;

    @Test
    void indentsNestedObjectsAndArrayItemsByTwoSpaces() throws Exception {
        new JsonReportWriter().write(output, List.of(new Report("access",
                Map.of("door", Map.of("flagged_users", List.of("a", "z"))))));
        assertEquals("""
                {
                  "door" : {
                    "flagged_users" : [
                      "a",
                      "z"
                    ]
                  }
                }
                """, Files.readString(output.resolve("access.json")));
    }

    @Test
    void escapesNamesAndValuesAndRoundTripsUtf8() throws Exception {
        Map<String, Object> data = Map.of("door\"\\\n", Map.of("flagged_users", List.of("用户\"\\\t")));
        new JsonReportWriter().write(output, List.of(new Report("access", data)));
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        assertEquals(mapper.valueToTree(data), mapper.readTree(Files.readString(output.resolve("access.json"))));
    }
}
