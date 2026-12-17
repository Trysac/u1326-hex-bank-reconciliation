package io.github.trysac.hex_bank_reconciliation.domain.policy;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import java.util.List;

/**
 * Matches a statement line with the first candidate payment carrying exactly the same amount on the
 * same date.
 */
public final class ExactMatch implements MatchingPolicy {

  /** Creates the policy. */
  public ExactMatch() {}

  /**
   * Matches the line against the candidates.
   *
   * @param line the statement line, never null
   * @param candidates the unconsumed payments, never null
   * @return the first exact match, or a non-match
   */
  @Override
  public MatchResult match(StatementLine line, List<BankPayment> candidates) {
    if (line == null || candidates == null) {
      throw new DomainValidationException("line and candidates must not be null");
    }
    if (candidates.size() > MAX_CANDIDATES) {
      throw new DomainValidationException(
          "candidates exceed the supported maximum of " + MAX_CANDIDATES);
    }
    for (BankPayment payment : candidates) {
      if (payment.amount().equals(line.amount()) && payment.date().equals(line.date())) {
        return MatchResult.of(payment);
      }
    }
    return MatchResult.none();
  }
}
