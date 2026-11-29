# Event Stream Analyzer architecture

Status: architecture implemented through step 9, including the CLI, orchestration, typed routing, and JSON output. The final design is available in [design.pdf](design.pdf).

## Problem and processing flow

The application turns a text file of mixed building events into three JSON reports. It must recognize valid records, skip bad lines silently, compute statistics for each record category, and remain easy to extend with additional record types or formats.

```mermaid
flowchart LR
    CLI[CLI options] --> Reader[Buffered file reader]
    Reader --> Parser[LineParser strategy]
    Parser --> Chain[Classification chain]
    Chain --> Dispatcher[RecordDispatcher]
    Dispatcher --> Aggregators[Typed aggregators]
    Aggregators --> Reports[Report data]
    Reports --> Writer[ReportWriter strategy]
```

Read one line at a time. Parse it into fields, ask classification handlers for the first valid record, and dispatch that record to its registered aggregator. After the file is consumed, obtain a report from every aggregator and pass all reports to the configured writer. Always include all three reports, including empty ones.

Parsing, classification, aggregation, and output have separate responsibilities. None of the aggregators reads files or serializes JSON. The writer receives calculated report data and does not compute statistics.

## Major classes and contracts

All packages below are relative to `edu.sjsu.cmpe202.analyzer`.

| Package | Class/interface | Responsibility |
| --- | --- | --- |
| root | `AnalyzerApplication` | Composition root: create dependencies, register handlers and aggregators, call the runner, and translate its status into a process exit code |
| cli | `CliOptions` | Parse `--file` and `--outdir`; hold input and output paths |
| root | `AnalyzerRunner` | Own the buffered reading loop and coordinate the pipeline; propagate I/O failures to the application entry point |
| parsing | `LineParser` | Strategy contract: `Optional<Map<String, String>> parse(String line)` |
| parsing | `KeyValueLineParser` | Tokenize quoted/unquoted key-value input and reject syntactically malformed lines |
| classification | `RecordClassifier` | Contract: `Optional<EventRecord> classify(Map<String, String> fields)` |
| classification | `ClassificationChain` | Implement `RecordClassifier` by asking an ordered list of handlers until one returns a record |
| classification | `SensorRecordClassifier`, `DeviceRecordClassifier`, `AccessRecordClassifier` | Validate required fields and values, convert them, and construct the appropriate immutable record |
| model | `EventRecord` | Open marker interface for valid event records; keep it unsealed to allow future record types |
| model | `SensorReading`, `DeviceEvent`, `AccessRecord` | Java records implementing `EventRecord`; hold validated, typed fields |
| model | `Severity`, `AccessResult` | Enums for supported values; severity also defines the tie-breaking priority |
| aggregation | `Aggregator<T extends EventRecord>` | Contract: `void accept(T record)` and `Report snapshot()` |
| aggregation | `SensorAggregator`, `DeviceAggregator`, `AccessAggregator` | Own category-specific accumulated state and calculate their report snapshots |
| aggregation | `RecordDispatcher` | Map a record class to a typed aggregator binding; dispatch without category-specific branches |
| output | `Report` | Format-neutral value containing a report name and a JSON-compatible map/list/number/string data tree |
| output | `ReportWriter` | Strategy contract: `void write(Path outdir, List<Report> reports) throws IOException` |
| output | `JsonReportWriter` | Serialize reports using Jackson with the required filenames, numeric representation, and two-space indentation |

Implemented record fields:

- `SensorReading(String sensor, double reading)`
- `DeviceEvent(String device, Severity severity)`
- `AccessRecord(String user, String door, AccessResult result, long durationMs)`

The timestamp and extra fields do not need to be carried into these models because they do not affect aggregation. Malformed syntax is a parser concern; required keys and numeric/enum validity are classifier concerns.

Report names are `sensors`, `devices`, and `access`. A writer adds its format extension. Report data uses the assignment's field names. Sensor calculations retain precision until report construction, where decimal results are rounded and whole-number results are normalized. Jackson handles serialization rather than statistical calculations. Empty aggregators return an empty map so their output is exactly an empty JSON object in meaning.

`SensorAggregator` converts validated doubles with `BigDecimal.valueOf`, retains decimal readings per sensor, and sorts a copy at snapshot time. It calculates the sum, median, and population variance numerator with exact decimal arithmetic. It divides directly to the reported mean and uses a scaled integer square root to resolve the standard deviation's rounding boundary. Final statistics use `HALF_UP` and whole numbers have scale zero. Each sensor's statistics map and the top-level report map are immutable. `Report` copies the outer map; each aggregator is responsible for detaching its nested values.

## Pattern 1: Strategy

`LineParser` is the parsing strategy, with `KeyValueLineParser` as the initial implementation. `ReportWriter` is the output strategy, with `JsonReportWriter` as the initial implementation. `AnalyzerRunner` receives these dependencies through its constructor.

A simpler alternative would place tokenization and Jackson calls directly inside the runner. That would be shorter initially, but changing input or output formats would also change the processing loop. Strategy gives each format an explicit boundary and allows tests to supply a small parser or writer without using real files for every scenario.

Benefits:

- Input and output formats can change independently of classification and statistics.
- Format-specific validation and serialization have focused tests.
- The runner depends on small contracts rather than Jackson or tokenizer details.

Costs:

- Two interfaces and dependency wiring add indirection to a small application.
- Strategies need a common representation: parsed fields at the input boundary and report trees at the output boundary.
- A report tree is less strongly typed than dedicated report DTOs; schema tests must verify its keys and value types. A future CSV writer must explicitly flatten nested report structures.

Use constructor injection and explicit registration. A dependency-injection framework or reflection-based discovery is unnecessary here.

## Pattern 2: Chain of Responsibility

`ClassificationChain` implements a list-based Chain of Responsibility. Its handlers implement `RecordClassifier`. For each parsed line, it calls handlers in order and returns as soon as one returns a valid record. An empty result means that handler cannot classify the line, so the next handler gets a chance. If every handler declines, the line is skipped silently.

The accepted order is sensor, device, access. Multiple valid category matches are unspecified in the brief; step 4 resolves this with first-valid-match precedence. An invalid sensor candidate does not prevent a valid device or access match later in the chain. A syntactically corrupt line never reaches the chain. See [behavior decisions](behavior-decisions.md) for duplicate-key rejection, finite numeric validation, rounding, and zero-count rules.

`ClassificationChain.standard()` provides this default configuration. Its public list constructor copies the supplied handlers for immutable configuration and supports future record types. Application setup selects the standard configuration; extensions can supply their own list.

A simpler alternative is a central `if/else` classifier. The chain is appropriate because new categories are an explicit extension requirement: adding a handler and registering it leaves the existing handlers and chain traversal unchanged.

Benefits:

- Each handler validates one category and can be tested independently.
- Classification has a clear first-match policy and no growing category switch.
- New record types extend the list rather than rewrite the classifier.

Costs:

- Registration order affects overlapping categories and needs a regression test.
- Each line may visit every handler; with three categories this cost is small.
- More classes and an extra delegation step are required.

The list belongs to `ClassificationChain`; individual handlers do not need mutable `next` pointers. This is still a chain: each handler either handles the request or allows it to pass to the next handler.

## Routing without a second category switch

`RecordDispatcher` has a generic registration method:

```java
<T extends EventRecord> void register(Class<T> type, Aggregator<T> aggregator);
```

Registration creates a binding that uses `type.cast(record)` before calling `aggregator.accept(...)`. This keeps the runtime type check inside one generic adapter and avoids unchecked casts in the runner. Duplicate registrations are configuration errors. Dispatch of an unregistered record is also a configuration error, rather than silently losing a valid record.

`AnalyzerApplication` selects the standard classifier chain and registers each model/aggregator binding. It passes the same aggregator instances to report collection so every accepted record contributes to the eventual snapshots. The dispatcher does not know about sensor, device, or access fields.

Do not use a sealed record hierarchy or exhaustive category switches: both would require changing core logic for every new record type.

## State, failures, and resource use

- Create fresh aggregators for each run; do not use global mutable state.
- Use a buffered reader with try-with-resources. An expected malformed line produces an empty parse/classification result and no console message.
- Missing CLI arguments, unreadable input, and output failures produce a clear message and a nonzero exit status. Catch specific expected failures; do not catch all exceptions per line and hide programming defects.
- Keep sensor readings and door decision durations for exact sorting-based medians and percentiles. Count device severities and per-door/user denials incrementally. Input reading is streamed, but retained statistical data can still require memory proportional to valid input size.
- Calculate population standard deviation and nearest-rank access percentiles in their respective aggregators. Keep the access 50th percentile distinct from sensor median.

## Extension walkthrough

| Change | Add | Modify in setup | Existing core logic |
| --- | --- | --- | --- |
| Network logs | `NetworkLog`, `NetworkLogClassifier`, `NetworkLogAggregator`, and a `NetworkLogReport` schema model mapped into `Report("network", data)` | Supply an explicit classifier list and register its typed aggregator binding and snapshot source in `AnalyzerApplication` | Parser, chain traversal, dispatcher, existing aggregators, and generic JSON writer stay reusable |
| JSON Lines input | `JsonLinesParser implements LineParser`, producing the same field map | Select the parser in `AnalyzerApplication`; extend CLI options if users must select the format | Classifiers, aggregators, and writers remain reusable |
| CSV in addition to JSON | `CsvReportWriter implements ReportWriter`, defining table layouts and escaping | Register both writers in the existing list in `AnalyzerApplication` | Parsing, classification, aggregation, and existing JSON writer remain reusable |

To make simultaneous output formats available without changing runner logic later, the runner accepts `List<ReportWriter>` from the start, initially containing only `JsonReportWriter`. CSV layout rules belong to the future CSV implementation; no additional format is implemented in this step.

## Implementation and verification checkpoints

1. Implement contracts and immutable models with the parser/classifier work; keep the CLI entry point small.
2. Test each parser and handler separately, then test chain order and fallback.
3. Implement typed aggregators and test their arithmetic with independently calculated values.
4. Verify dispatcher bindings and integration so accepted records reach the correct state.
5. Verify report schemas, empty snapshots, JSON numeric formatting, and all three filenames.
6. Test the runner with injected strategies and temporary files, then verify the packaged CLI.
7. Update the UML and this document to match actual code before producing `docs/design.pdf`.

The accompanying [PlantUML class diagram](class-diagram.puml) labels both patterns and shows the major relationships. The class diagram is split into orchestration, classification, and aggregation sheets for readability; most private helpers and internal maps are omitted. The design PDF uses prose from `build_design.py` and includes all three UML sheets.

## Device and access aggregation (step 8)

`DeviceAggregator` keeps global severity counts and per-device severity counts.
Snapshots include every severity for nonempty input and select each device's most
frequent severity by count, then explicit severity priority. No device events
produces an empty report map.

`AccessAggregator` keeps durations, result counts, and denied-user counts per door.
It sorts a copy of durations and computes nearest-rank indices with integer
arithmetic: `(percent * (long) N + 99) / 100 - 1`. This is equivalent to
`ceil(percent / 100 * N) - 1` without floating-point boundary errors. Counts include
both results, flags include users with at least three denials on that door, and
flag lists are sorted and unique. No access records produces an empty report map.

Both aggregators return detached immutable nested snapshots and use long event
counts. Access durations retain the full signed long range without arithmetic
on the durations themselves. All three aggregators are connected through typed routing and
writer integration; they do not perform file I/O.

## CLI and JSON integration (step 9)

`AnalyzerApplication.run` parses options, constructs fresh aggregators and their
class bindings, and invokes `AnalyzerRunner`. It returns 0 on success, 2 on usage
errors, and 1 on I/O failures. `main` forwards this status to `System.exit`.
Configuration/programming errors are not swallowed as malformed-line failures.

The runner reads UTF-8 lines through a buffered reader, discards lines containing
encoding errors, and closes the reader before
collecting report snapshots and calling each configured writer. `JsonReportWriter`
creates the output directory, serializes report data (not the Report wrapper), and
writes all report files with two-space object/array indentation. Empty reports
are written as `{}` followed by a newline. Existing files are replaced. Output is
not transactional across files, so a write error may leave partial results.
