# hex-bank-reconciliation

Bank reconciliation with DDD: matching rules are domain policies and the chunked batch adapter
resumes from its last checkpoint instead of restarting from zero.

## Why

Reconciliation jobs that restart from zero after a failure waste work and hide unmatched items.
This library puts the matching rules in the domain (`ExactMatch`, `ToleranceMatch`,
`ManyToOneMatch`), keeps the use case `Reconcile` behind an inbound port, and commits a
checkpoint after every chunk of `100` statement lines so a failed run resumes exactly where it
stopped, without reprocessing committed chunks and without skipping lines.

## Install

The artifact is not on Maven Central yet. Build it from the source (Java 21, Maven 3.9):

```bash
git clone https://github.com/Trysac/u1326-hex-bank-reconciliation
cd u1326-hex-bank-reconciliation
mvn install -DskipTests
```

```xml
<dependency>
  <groupId>io.github.trysac</groupId>
  <artifactId>hex-bank-reconciliation</artifactId>
  <version>0.1.0</version>
</dependency>
```

## Usage

```java
ReconcileUseCase reconcile = ReconciliationBootstrap.reconcileUseCase(new ExactMatch());
CheckpointStore checkpoints = ReconciliationBootstrap.inMemoryCheckpointStore();
CheckpointedBatchAdapter batch = ReconciliationBootstrap.batchAdapter(
    new CsvStatementLineReader(new StringReader("INV-1,100.00,2025-01-02\n")),
    checkpoints, reconcile, "daily-reconciliation");
BatchOutcome outcome = batch.run(List.of(
    new BankPayment("INV-1", Money.of("100.00"), LocalDate.of(2025, 1, 2))));
```

The CSV format is one row per statement line: `reference,amount,date` with an ISO-8601 date.
Every difference is reported, never hidden: `MISSING_ENTRY`, `DUPLICATE_ENTRY`,
`AMOUNT_MISMATCH` and `DATE_MISMATCH`.

## How to verify

```bash
mvn dependency:go-offline
mvn test
java scripts/Check.java
```

`mvn test` runs the unit, property (jqwik) and ArchUnit layer-rule tests offline; no network,
container or external service is required. `java scripts/Check.java` runs the full gate sequence
(format, lint, tests with coverage, documentation, secret scan).

## Architecture

Hexagonal, in one Maven module with four top-level layer packages under
`io.github.trysac.hex_bank_reconciliation`: `domain` (pure JDK), `application` (use cases and
ports), `adapters` (inbound/outbound) and `bootstrap` (wiring). Dependencies point inward and
ArchUnit tests enforce the rules in CI. See `docs/ARCHITECTURE.md` and `docs/dominio.md`.

## License

MIT
