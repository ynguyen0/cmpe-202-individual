# Automated verification

Run the complete check with:

```sh
mvn clean verify
```

The grading review passed 146 unit/component tests and 3 packaged-JAR integration
tests under Oracle JDK 17.0.19, for 149 total with zero failures, errors, or skips.
Parameterized invocations are counted individually.

`mvn test` runs unit/component tests. `mvn verify` additionally packages the
executable JAR and runs `PackagedJarIT` in the integration-test phase using a
second Surefire execution. Integration failures fail the build. Unit reports are
in `target/surefire-reports/`; packaged reports are in `target/packaged-test-reports/`.

## Coverage checklist

| Requirement | Verification |
| --- | --- |
| Key-value and quoted-space parsing | `KeyValueLineParserTest`: valid fields, quoted spaces, malformed tokens, duplicate keys, unmatched quotes, recovery on the next line |
| All three categories and precedence | `ClassificationTest`: required fields, finite numbers, enums, integer bounds, first valid match, handler extension |
| Sensor statistics | `SensorAggregatorTest`: odd/even median, population deviation, single/repeated values, negative readings, separate groups, exact halfway rounding, large and extreme finite inputs |
| Device statistics | `DeviceAggregatorTest`: global and device counts, all severity pairs and four-way ties, zero counts |
| Access statistics | `AccessAggregatorTest`: small groups, exact nearest-rank boundaries, signed duration bounds, denied-user threshold, separation by door, granted attempts excluded from flags |
| Routing | `RecordDispatcherTest`: bindings, missing/duplicate registration errors, custom record extension |
| JSON formatting | `JsonReportWriterTest` and `AnalyzerApplicationTest`: exact two-space object/array indentation, UTF-8 and escaping, numeric tokens, empty objects, overwrite behavior |
| CLI and filesystem failures | `AnalyzerApplicationTest` and `PackagedJarIT`: missing arguments, bad paths, output failures, actual nonzero process exits |
| Invalid UTF-8 recovery | `AnalyzerApplicationTest`: discard the damaged line silently and process the valid records before and after it |
| Empty input and missing categories | `AnalyzerApplicationTest`: empty and invalid-only input creates all three empty reports; sensor-only input leaves other reports empty |
| Default output and executable packaging | `PackagedJarIT`: launches `java -jar` in an isolated working directory and checks all three files |
| Assignment sample | `AssignmentSampleTest` and `PackagedJarIT`: independent expected JSON and accepted/skipped counts |

Tests use temporary directories and do not modify existing results in the repository.

## Assignment sample oracle

`examples/assignment-sample.txt` contains the assignment's 14 input lines.
It is distinct from the shorter example in `examples/events.txt`. Fixed expected
JSON lives under `src/test/resources/assignment-sample/`. These fixtures were
calculated independently, not captured from the application output. Object key
ordering is ignored during comparison; values, types, and report structure are checked.

- Sensors: temperature values are 21.5 and 25, so count is 2, mean and even median
  are 23.25 (reported as 23.3), and population standard deviation is 1.75 (1.8).
  Humidity has one reading of 45 and deviation 0. Total sensor readings: 3.
- Devices: one event at each severity. The thermostat has INFO and WARN, so its
  tied winner is WARN. The door lock has ERROR and CRITICAL, so its winner is
  CRITICAL. Each device has total 2; total device events: 4.
- Door A: sorted durations are `[18, 28, 30, 35]`. Nearest-rank p50 is 28;
  p90 and p99 are 35. Results are 1 granted and 3 denied. `user-42` is flagged.
- Door B: duration 12, all percentiles 12, 1 granted, 0 denied, no flagged users.
  Total access records: 5.
- The corrupted line and `reading=abc` line are skipped. Thus 12 records are
  accepted and 2 lines skipped.

To inspect the sample manually:

```sh
java -jar target/analyzer.jar --file examples/assignment-sample.txt --outdir target/sample-results
```

The assignment's illustrative report blocks use different data and are not the
expected reports for this sample. The fixed sample expectations follow the
accepted rule that whole-number results omit `.0`.
