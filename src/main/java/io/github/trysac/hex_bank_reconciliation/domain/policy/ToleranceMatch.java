package io.github.trysac.hex_bank_reconciliation.domain.policy;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import java.math.BigDecimal;
import java.util.List;

/**
 * Matches a statement line with the first candidate payment booked on the same date whose amount
 * differs from the line amount by at most the configured tolerance.
 */
public final class ToleranceMatch implements MatchingPolicy {

  private static final BigDecimal MAX_TOLERANCE = new BigDecimal("1000000");

  private final BigDecimal tolerance;

  /**
   * Creates a tolerance policy.
   *
   * @param tolerance the inclusive absolute tolerance, strictly positive, at most two decimal n
   *     * @throws DomainValidationException when the tolerance is null, not positive or out of
   *     range
   */
  public ToleranceMatch(BigDecimal tolerance) {
    if (tolerance == null) {
      throw new DomainValidationException("tolerance must not be null");
    }
    BigDecimal stripped = tolerance.stripTrailingZeros();
    if (stripped.scale() > 2) {
      throw new DomainValidationException("tolerance supports at most 2 decimal places");
    }
    if (stripped.signum() <= 0) {
      throw new DomainValidationException("tolerance must be strictly positive");
    }
    if (stripped.compareTo(MAX_TOLERANCE) > 0) {
      throw new DomainValidationException("tolerance exceeds the supported maximum");
    }
    this.tolerance = stripped;
  }

  /**
   * Creates a tolerance policy.
   *
   * @param tolerance the inclusive absolute tolerance
   * @return the policy, never null
   */
  public static ToleranceMatch of(BigDecimal tolerance) {
    return new ToleranceMatch(tolerance);
  }

  /**
   * Returns the configured tolerance.
   *
   * @return the tolerance, never null
   */
  public BigDecimal tolerance() {
    return tolerance;
  }

  /**
   * Matches the line against the candidates.
   *
   * @param line the statement line, never null
   * @param candidates the unconsumed payments, never null
   * @return the first candidate within the tolerance on the same date, or a non-match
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
      boolean sameDate = payment.date().equals(line.date());
      BigDecimal delta = line.amount().amount().subtract(payment.amount().amount()).abs();
      if (sameDate && delta.compareTo(tolerance) <= 0) {
        return MatchResult.of(payment);
      }
    }
    return MatchResult.none();
  }
}
