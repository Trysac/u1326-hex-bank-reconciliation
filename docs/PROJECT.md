# Project record

## Objective

Bank reconciliation with DDD (matching rules as policies) and a chunked batch adapter that resumes from its last checkpoint

## Scope

- In scope: the public API documented in [README.md](../README.md), documented and tested.
- Out of scope: anything that needs dependencies or I/O without an accepted ADR.

## Timeline

| Date | Event |
|---|---|
| 2026 | Repository created from the factory utility template. |

## Effort metrics

Measured values only; a value that has not been measured stays "pending measurement".

| Metric | Value |
|---|---|
| Tokens (input / output) | 1894031 / 109571 |
| Hours (human) | pending measurement |
| Cost (USD) | 0.8776 |

## Factory run u1326 (measured from API usage)

| Date (UTC) | Phase | Model | Batch | Input | Output | Cache write | Cache read | Cost (USD) |
|---|---|---|---|---|---|---|---|---|
| 2026-12-17 | generation | glm-5.3 | yes | 6131 | 57359 | 0 | 0 | 0.2610 |
| 2026-12-17 | fix-1 | glm-5.3 | no | 118465 | 9293 | 0 | 350272 | 0.2978 |
| 2026-12-17 | fix-2 | glm-5.3 | no | 81266 | 8310 | 0 | 198976 | 0.2021 |
| 2026-12-17 | audit | deepseek-v4.1-flash-1017 | no | 210681 | 18609 | 0 | 906368 | 0.0910 |
| 2026-12-17 | docs | deepseek-v4.1-flash-1017 | no | 21872 | 16000 | 0 | 0 | 0.0258 |

Total: $0.8776. Prices: huawei line, as measured by its adapter. Providers serve the current version of each model id, so the date tells which version answered; versions, launch stages and price sources per line are in the factory's model register (docs/MODELS.md).

### Run summary

| Field | Value |
|---|---|
| Configuration | config-2 |
| Generation model | glm-5.3 |
| Generation effort | low |
| Fix rounds | 2 |
| Elapsed (queue to ready) | 509.9 min |

| Round | Gate results |
|---|---|
| 0 | format ok, lint failed |
| 1 | format ok, lint ok, semgrep ok, tests failed |
| 2 | format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit ok, osv ok |
