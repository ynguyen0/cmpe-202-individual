# Event Stream Analyzer

Java command-line project for analyzing IoT and smart-building event records.
The current scaffold prints a startup message; event processing will be implemented next.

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
These documents describe planned components; the application remains a scaffold.
