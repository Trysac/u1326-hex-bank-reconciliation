# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Added the hexagonal bank-reconciliation core: `ExactMatch`, `ToleranceMatch` and `ManyToOneMatch` domain policies, the `Reconcile` use case with `CheckpointStore` and `StatementLineReader` ports, a chunked batch adapter that resumes from its last checkpoint, a bounded CSV statement-line reader and an in-memory checkpoint store.
- Initial project structure from the factory utility template.
