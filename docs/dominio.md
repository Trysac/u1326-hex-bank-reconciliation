# Domain model (dominio)

This document is written in English despite its name. It records the ubiquitous language, the
aggregates with their invariants, and the context map of `hex-bank-reconciliation`.

## Ubiquitous language

| Term | Meaning |
|---|---|
| Statement line | One row of the bank statement: line number, business reference, amount, booking date. |
| Payment | One ledger payment, the counterpart candidate of a statement line. |
| Reference | The business identifier shared by a statement line and its payment (at most 64 characters). |
| Matching policy | A domain rule deciding which payments a statement line consumes: `ExactMatch`, `ToleranceMatch`, `ManyToOneMatch`. |
| Difference | A reconciliation finding: `MISSING_ENTRY`, `DUPLICATE_ENTRY`, `AMOUNT_MISMATCH`, `DATE_MISMATCH`. |
| Reconciliation | The aggregate that runs one matching pass and reports every difference. |
| Chunk | A fixed block of `100` statement lines processed and committed together. |
| Checkpoint | The last committed line number of a batch job; the resume point after a failure. |
| Job | One batch execution identified by a job id. |

## Aggregates and invariants

### Reconciliation (aggregate root)

Owns one matching pass over statement lines and payments. Invariants, enforced inside the
aggregate itself:

- At most `10_000` statement lines and `10_000` payments per run; neither list may contain null.
- A matching policy must be present.
- A reference that appears twice among the statement lines is reported once as
  `DUPLICATE_ENTRY` (the second and later occurrences); only the first occurrence is matched.
- An unmatched statement line is classified against a payment with the same reference:
  different amounts mean `AMOUNT_MISMATCH`, equal amounts on different dates mean `DATE_MISMATCH`,
  otherwise (the policy simply declined an otherwise identical counterpart) `MISSING_ENTRY`.
- A statement line with no counterpart payment is a `MISSING_ENTRY`; a payment no statement line
  consumed is also a `MISSING_ENTRY`.
- Every match raises a `LineMatched` event and every difference a `DifferenceDetected` event;
  events are collected synchronously on the aggregate and never leave it partially applied.

### Value objects

- `Money`: exactly two decimal places, magnitude at most `999999999999.99`, immutable.
- `StatementLine`: positive line number, non-blank reference (max 64), money, date.
- `BankPayment`: non-blank reference (max 64), money, date.
- `Checkpoint`: non-blank job id (max 64), non-negative last committed line number.

### Policies

- `ExactMatch`: first payment with the same amount on the same date.
- `ToleranceMatch(tolerance)`: first payment on the same date whose amount differs by at most the
  strictly positive tolerance (at most two decimal places).
- `ManyToOneMatch(maxGroupSize)`: the smallest group of two to `maxGroupSize` payments whose
  amounts sum exactly to the line amount; the search is bounded to the leading 20 candidates.

## Context map

- **Core domain: reconciliation.** Matching policies, difference classification, the
  `Reconciliation` aggregate and its events. Pure JDK, no framework.
- **Supporting subdomain: batch processing.** Chunked reading, checkpoint commit and resume
  (`CheckpointedBatchAdapter`, `StatementLineReader`, `CheckpointStore`). It calls the core
  through the `Reconcile` inbound port; the core never calls it.
- **Generic subdomain: statement input.** The bounded CSV reader
  (`reference,amount,date` rows, at most 100 000 lines, rows at most 512 characters).
- **Anti-corruption:** the CSV adapter translates rows into domain `StatementLine` values and
  rejects anything malformed with a typed domain error; no bank format beyond CSV is in scope.

## Known boundary

The batch adapter reconciles each chunk against the full payment list, so a payment consumed in
one chunk is not remembered across chunks by the core. Within one run this is the documented
trade-off of chunked, checkpoint-resumable processing; the per-run `Reconciliation` aggregate
remains the authority for a complete pass.
