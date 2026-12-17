# Architecture

## Layers

The build file is fixed to one Maven module, so the four hexagonal layers are top-level packages
under `io.github.trysac.hex_bank_reconciliation`:

| Package | Layer | May import |
|---|---|---|
| `domain` | Domain | Only the JDK. |
| `application` | Application (use cases, inbound and outbound ports) | Domain and the JDK. |
| `adapters` | Adapters (batch, persistence, CSV) | Application, domain and the JDK. |
| `bootstrap` | Composition root | Adapters, application and domain. |

Dependencies always point inward. ArchUnit tests in
`src/test/java/.../architecture/HexagonalArchitectureTest.java` enforce the rules in `make ci`:
the domain is framework-free, ports are interfaces, and no adapter is called from the domain or
the application core.

## Flow

1. `CheckpointedBatchAdapter` loads the checkpoint of its job from the `CheckpointStore` port.
2. It reads chunks of `100` statement lines through the `StatementLineReader` port.
3. Each chunk goes to the `Reconcile` inbound port; `ReconcileUseCase` runs the `Reconciliation`
   aggregate with the configured matching policy.
4. After every chunk the adapter saves a `Checkpoint` (last committed line number). A failure
   aborts the chunk before its commit, so the next run resumes after the last committed line:
   no committed chunk is reprocessed and no line is skipped.

## Decision log

The ADR in `docs/decisions/` records the batch decision (a plain chunked, checkpointed adapter
instead of Jakarta Batch). The remaining design decisions are recorded here:

- **Single-module packages as layers.** The factory build file is fixed to one Maven module, so
  the layers are top-level packages, not Maven modules. ArchUnit replaces module boundaries as
  the enforcement mechanism.
- **Chosen adapters.** Outbound only: a bounded CSV statement-line reader (CSV is the only bank
  file format in scope), an in-memory checkpoint store with a 1024-entry eviction policy for
  tests and demos, and the chunked batch adapter. No web, messaging or database adapter is
  shipped; hosts implement the ports for their infrastructure.
- **Event handling.** The `Reconciliation` aggregate raises domain events synchronously onto an
  immutable, in-run list (sealed `DomainEvent` hierarchy: `LineMatched`, `DifferenceDetected`).
  There is no event bus and no async dispatch: a failed run never leaves partially applied side
  effects, and callers read the events from the aggregate after the run.
- **Error model.** One base error, `ReconciliationException`, extends `IllegalArgumentException`
  and carries a stable machine-readable `code` (`DOMAIN_VALIDATION`, `BATCH_FAILURE`). Messages
  never quote more than a short prefix of the offending input.
- **Size limits.** `Money` two decimal places and bounded magnitude; references and job ids at
  most 64 characters; a reconciliation run at most 10 000 lines and 10 000 payments; the CSV
  reader at most 100 000 lines of at most 512 characters; the many-to-one subset search bounded
  to groups of at most 8 payments among the leading 20 candidates; the in-memory checkpoint store
  evicts the oldest job beyond 1024 entries.
