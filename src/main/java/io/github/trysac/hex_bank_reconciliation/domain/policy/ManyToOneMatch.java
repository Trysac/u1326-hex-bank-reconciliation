package io.github.trysac.hex_bank_reconciliation.domain.policy;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Matches one statement line (the invoice) with a group of several payments whose amounts sum
 * exactly to the line amount. The search is deterministic: it tries the smallest group size first
 * and scans candidate combinations in order.
 */
public final class ManyToOneMatch implements MatchingPolicy {

  /** The largest group size the policy accepts. */
  public static final int MAX_GROUP_SIZE = 8;

  /** The number of leading candidates the bounded subset search inspects. */
  public static final int SEARCH_WINDOW = 20;

  private final int maxGroupSize;

  /**
   * Creates a many-to-one policy.
   *
   * @param maxGroupSize the largest number of payments that may sum to one line, between 2 and n
   *     * @throws DomainValidationException when the group size is out of range
   */
  public ManyToOneMatch(int maxGroupSize) {
    if (maxGroupSize < 2 || maxGroupSize > MAX_GROUP_SIZE) {
      throw new DomainValidationException("group size must be between 2 and " + MAX_GROUP_SIZE);
    }
    this.maxGroupSize = maxGroupSize;
  }

  /**
   * Creates a many-to-one policy.
   *
   * @param maxGroupSize the largest number of payments that may sum to one line
   * @return the policy, never null
   */
  public static ManyToOneMatch of(int maxGroupSize) {
    return new ManyToOneMatch(maxGroupSize);
  }

  /**
   * Returns the configured maximum group size.
   *
   * @return the maximum group size
   */
  public int maxGroupSize() {
    return maxGroupSize;
  }

  /**
   * Matches the line against the candidates. Only the first {@value #SEARCH_WINDOW} candidates are
   * inspected to keep the subset search bounded.
   *
   * @param line the statement line, never null
   * @param candidates the unconsumed payments, never null
   * @return the smallest in-order group summing exactly to the line amount, or a non-match
   */
  @Override
  public MatchResult match(StatementLine line, List<BankPayment> candidates) {
    if (line == null || candidates == null) {
      throw new DomainValidationException("line and candidates must not be null");
    }
    List<BankPayment> window =
        candidates.size() <= SEARCH_WINDOW ? candidates : candidates.subList(0, SEARCH_WINDOW);
    BigDecimal target = line.amount().amount();
    for (int size = 2; size <= maxGroupSize; size++) {
      List<BankPayment> group = search(window, target, size, 0, new ArrayList<>());
      if (group != null) {
        return MatchResult.of(group);
      }
    }
    return MatchResult.none();
  }

  private List<BankPayment> search(
      List<BankPayment> window,
      BigDecimal remaining,
      int size,
      int start,
      List<BankPayment> current) {
    if (current.size() == size) {
      return remaining.signum() == 0 ? new ArrayList<>(current) : null;
    }
    for (int i = start; i < window.size(); i++) {
      BigDecimal next = window.get(i).amount().amount();
      if (next.compareTo(remaining) > 0) {
        continue;
      }
      current.add(window.get(i));
      List<BankPayment> found = search(window, remaining.subtract(next), size, i + 1, current);
      current.remove(current.size() - 1);
      if (found != null) {
        return found;
      }
    }
    return null;
  }
}
