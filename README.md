# Event Stream Analyzer

Java command-line project for analyzing IoT and smart-building event records.
The CLI scaffold prints a startup message. Parsing, typed records, and
classification and sensor aggregation are implemented and unit tested; connecting event processing
to the CLI is still planned.

## Requirements

- JDK 17 or newer
- Maven 3.8 or newer

The compiler targets Java 17, even when Maven runs on a newer JDK.

## Build and test

```sh
mvn clean verify
```

This runs JUnit 5 tests and packages Jackson and the application into an executable JAR.

## Run

```sh
java -jar target/analyzer.jar
```

Expected scaffold output: `Event Stream Analyzer is ready.`
The planned `--file` and `--outdir` arguments are not implemented yet.

## Project structure

- `src/main/java/edu/sjsu/cmpe202/analyzer/`: entry point and packages for CLI, parsing, classification, models, aggregation, and output
- `src/test/java/`: JUnit 5 tests
- `src/test/resources/`: future test fixtures
- `examples/`: future sample inputs
- `docs/`: future design PDF and UML source

Only Jackson is included for core application functionality. JUnit is test-scoped.

## Architecture

See [the proposed architecture and pattern decisions](docs/architecture.md) and
[the UML class diagram source](docs/class-diagram.puml). The design uses Strategy
for input/output formats and Chain of Responsibility for classification.
These documents describe the target design; parsing, classification, and sensor aggregation are implemented.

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
Record constructors enforce nonnull fields and finite sensor readings. Aggregator
routing and CLI integration will be added in later steps.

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
future implementation and tests:

- Round final sensor statistics to one decimal using `HALF_UP`, then omit `.0` for whole numbers. Emit JSON numbers.
- Classify once using the first valid match: sensor, then device, then access.
- Reject lines containing duplicate keys, including repeated extra keys.
- Sensor readings must be finite; reject `NaN`, infinity, and overflow to infinity.
- Nonempty device reports include all four severity counts. Each access door includes both result counts, including zeros.
- An empty record category produces `{}`; all three output files are always created.
- Allow negative readings and arbitrary sensor names; do not impose additional domain restrictions.
