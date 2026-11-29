package edu.sjsu.cmpe202.analyzer;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Confirms that JUnit discovery and the JSON dependency work together. */
class BuildSmokeTest {
    @Test
    void jacksonSerializesAndReadsJson() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        String json = mapper.writeValueAsString(Map.of("status", "ready"));

        assertEquals("ready", mapper.readTree(json).get("status").asText());
    }
}
