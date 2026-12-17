package io.github.trysac.hex_bank_reconciliation.domain.policy;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import java.util.List;

/**
 * A domain matching policy: it decides which candidate payments a statement line consumes. Policies
 * are pure and deterministic; they never mutate the candidate list.
 */
public interface MatchingPolicy {

  /** The maximum number of candidate payments a policy inspects. */
  int MAX_CANDIDATES = 10_000;

  /**
   * Matches a statement line against the candidate payments.
   *
   * @param line the statement line to match, never null
   * @param candidates the unconsumed payments, never null, at most {@value #MAX_CANDIDATES} entries
   * @return the match result, never null
   * @throws io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException when an
   *     argument violates the contract
   */
  MatchResult match(StatementLine line, List<BankPayment> candidates);

  /**
   * The outcome of a policy decision.
   *
   * @param matched whether the line was matched
   * @param consumed the payments the line consumed; empty when not matched
   */
  record MatchResult(boolean matched, List<BankPayment> consumed) {

    /** Validates the result invariants and defensively copies the consumed payments. */
    public MatchResult {
      consumed = List.copyOf(consumed == null ? List.of() : consumed);
      if (!matched && !consumed.isEmpty()) {
        throw new DomainValidationException("an unmatched result must not consume payments");
      }
      if (matched && consumed.isEmpty()) {
        throw new DomainValidationException("a matched result must consume at least one payment");
      }
    }

    /**
     * Returns a non-match that consumes nothing.
     *
     * @return the empty result, never null
     */
    public static MatchResult none() {
      return new MatchResult(false, List.of());
    }

    /**
     * Returns a match that consumes a single payment.
     *
     * @param payment the consumed payment, never null
     * @return the match result, never null
     */
    public static MatchResult of(BankPayment payment) {
      return new MatchResult(true, List.of(payment));
    }

    /**
     * Returns a match that consumes several payments.
     *
     * @param payments the consumed payments, non-empty
     * @return the match result, never null
     */
    public static MatchResult of(List<BankPayment> payments) {
      return new MatchResult(true, payments);
    }
  }
}
