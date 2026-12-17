package io.github.trysac.hex_bank_reconciliation.application.model;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.Difference;
import java.util.List;

/**
 * The outcome of one batch run (a fresh run or a resumed run).
 *
 * @param linesProcessed the number of statement lines this run processed
 * @param differences the differences detected by this run, in chunk order
 * @param lastCommittedLineNumber the last committed line number after this run
 */
public record BatchOutcome(
    long linesProcessed, List<Difference> differences, long lastCommittedLineNumber) {

  /** Validates and defensively copies the differences. */
  public BatchOutcome {
    if (differences == null) {
      throw new DomainValidationException("differences must not be null");
    }
    if (linesProcessed < 0 || lastCommittedLineNumber < 0) {
      throw new DomainValidationException("counts must not be negative");
    }
    differences = List.copyOf(differences);
  }
}
