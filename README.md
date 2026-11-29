# Event Stream Analyzer

Java command-line project for analyzing IoT and smart-building event records.
The application reads mixed event records and writes sensor, device, and access
reports as JSON. Parsing, classification, aggregation, and CLI output are implemented.

## Requirements

- JDK 17 or newer
- Maven 3.8 or newer

The compiler targets Java 17, even when Maven runs on a newer JDK.

## Build and test

```sh
mvn clean verify
```

This runs JUnit 5 tests and packages Jackson and the application into an executable JAR.
It also launches the packaged JAR for integration tests. `mvn test` runs only the
unit/component suite. See [test coverage and sample calculations](docs/test-verification.md)
for the verification checklist and independently calculated expected reports.

The full suite currently passes 146 tests (143 unit/component cases and 3 packaged-JAR cases).

## Run

```sh
java -jar target/analyzer.jar --file examples/events.txt --outdir results/
```

For the assignment's exact sample input:

```sh
java -jar target/analyzer.jar --file examples/assignment-sample.txt --outdir target/sample-results
```

`--file <path>` is required. `--outdir <directory>` is optional and defaults to the
current directory. Quote paths containing spaces. Output directories are created
as needed; existing report files are overwritten.

The command creates `sensors.json`, `devices.json`, and `access.json`, including
`{}` for categories with no valid records. JSON is UTF-8 with two-space indentation.
Successful runs are silent and exit with code 0. Malformed or unrecognized lines
are silently skipped. Usage errors exit with code 2; input/output failures exit
with code 1 and a clear message on stderr. A failure during writing can leave
some output files updated; the three-file write is not transactional.

## Project structure

- `src/main/java/edu/sjsu/cmpe202/analyzer/`: entry point and packages for CLI, parsing, classification, models, aggregation, and output
- `src/test/java/`: JUnit 5 tests
- `src/test/resources/`: future test fixtures
- `examples/`: runnable sample input
- `docs/`: future design PDF and UML source

Only Jackson is included for core application functionality. JUnit is test-scoped.

## Architecture

See [the proposed architecture and pattern decisions](docs/architecture.md) and
[the UML class diagram source](docs/class-diagram.puml). The design uses Strategy
for input/output formats and Chain of Responsibility for classification.
These documents describe the architecture implemented through step 9. The final design PDF remains planned.

## Parser

`KeyValueLineParser` implements `LineParser`, returning an immutable field map or
`Optional.empty()` for blank or malformed input. It supports quoted values with
spaces, preserves extra fields, and rejects duplicate keys, unmatched quotes,
and stray text. Spaces and tabs may separate fields. Empty values must be
explicitly quoted (`msg=""`); backslashes are literal and quote escaping is unsupported.
The parser does not require or validate `ts`, and leaves numeric and category
validation to classifiers. A malformed line does not affect subsequent parses.

## Classification

`ClassificationChain.standard()` tries sensor, device, and access handlers in
order, returning the first valid immutable `EventRecord` or `Optional.empty()`.
The chain also accepts an explicit list of handlers for extensions.

- `SensorReading` requires `sensor` and a finite numeric `reading`.
- `DeviceEvent` requires `device` and an exact uppercase `Severity` value.
- `AccessRecord` requires `user`, `door`, an exact uppercase `AccessResult`, and
  an integer `duration_ms` representable as a Java `long`. Negative durations are allowed.

Handlers ignore timestamps and extra fields. An invalid candidate allows the next
handler to try; malformed syntax and duplicate keys are rejected by the parser
before classification. Expected validation failures return empty results silently.
Record constructors enforce nonnull fields and finite sensor readings. A typed
`RecordDispatcher` routes each accepted record to its registered aggregator.

## Sensor aggregation

`SensorAggregator` implements `Aggregator<SensorReading>`. It groups readings by
sensor name and returns a detached `Report("sensors", data)` containing count,
minimum, median, average, maximum, and `std_dev`. No readings produces an empty map.

Median averages the two middle values for even groups. Standard deviation uses
the population formula (divide by N). Readings are retained for sorting. Decimal
arithmetic avoids overflow in intermediate sums and squares; division and square
root use `DECIMAL128` precision. Final values use `HALF_UP` rounding to one decimal,
with whole numbers and zero normalized for JSON output. Snapshots do not mutate
accumulated readings and remain unchanged when additional readings arrive.

## Accepted behavior

The [step 4 behavior decisions](docs/behavior-decisions.md) define the contract for
implementation and tests:

- Round final sensor statistics to one decimal using `HALF_UP`, then omit `.0` for whole numbers. Emit JSON numbers.
- Classify once using the first valid match: sensor, then device, then access.
- Reject lines containing duplicate keys, including repeated extra keys.
- Sensor readings must be finite; reject `NaN`, infinity, and overflow to infinity.
- Nonempty device reports include all four severity counts. Each access door includes both result counts, including zeros.
- An empty record category produces `{}`; all three output files are always created.
- Allow negative readings and arbitrary sensor names; do not impose additional domain restrictions.

## Device and access aggregation

`DeviceAggregator` reports global severity counts and per-device totals and most
frequent severity. Frequency ties select `CRITICAL > ERROR > WARN > INFO`.
Nonempty reports include all four severity counts, including zeros.

`AccessAggregator` groups decision times and result counts by door. Percentiles
use nearest rank: sort N durations and select index `ceil(p / 100 * N) - 1`.
For `[10, 20, 30, 40]`, the 50th percentile is 20; the median would be 25.
Each door includes both result counts and a sorted list of users with at least
three denied attempts on that door. Granted attempts do not contribute to flags.

Both aggregators return empty report maps when no records exist, and detached,
immutable snapshots otherwise. The runner collects all snapshots after buffered
UTF-8 input reading and passes them to the configured output strategies.
