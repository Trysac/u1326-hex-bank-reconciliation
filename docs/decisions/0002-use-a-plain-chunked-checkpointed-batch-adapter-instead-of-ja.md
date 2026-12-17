# Use a plain chunked, checkpointed batch adapter instead of Jakarta Batch

Status: accepted (generated, pending human review)

## Context

The factory build file is fixed to a single Maven module with standard-library-only production dependencies, so a Jakarta Batch runtime cannot be added. Reconciliation jobs must still restart after a failure without reprocessing committed work or skipping lines.

## Decision

Implement CheckpointedBatchAdapter in adapters/out/batch: it reads fixed chunks of 100 statement lines through the StatementLineReader port, reconciles each chunk through the Reconcile use case, and saves a Checkpoint (last committed line number) through the CheckpointStore port after every chunk. A run first loads the checkpoint and resumes from the line after it; a failed chunk is never committed, so it is retried from its first line on the next run.

## Consequences

No batch container, job XML or extra dependency: resume semantics are owned by the library, deterministic and testable offline. Commit granularity is one chunk, so a failure mid-chunk replays that chunk only. Jakarta Batch remains out of scope, matching the request.
