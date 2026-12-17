package io.github.trysac.hex_bank_reconciliation.domain.model;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import java.util.List;

/**
 * The immutable outcome of one reconciliation run.
 *
 * @param matchedLines the number of statement lines matched by the policy
 * @param differences the detected differences, in detection order, never null
 */
public record ReconciliationReport(int matchedLines, List<Difference> differences) {

  /** Validates and defensively copies the differences. */
  public ReconciliationReport {
    if (differences == null) {
      throw new DomainValidationException("differences must not be null");
    }
    differences = List.copyOf(differences);
  }
}
