package io.github.trysac.hex_bank_reconciliation.domain.model;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.event.DomainEvent;
import io.github.trysac.hex_bank_reconciliation.domain.policy.MatchingPolicy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The reconciliation aggregate. It owns the matching run: it enforces its size invariants, applies
 * the matching policy to every first-occurrence statement line, classifies the leftovers into
 * {@link Difference} instances and raises {@link DomainEvent}s for every outcome.
 */
public final class Reconciliation {

  /** The maximum number of statement lines one run accepts. */
  public static final int MAX_LINES = 10_000;

  /** The maximum number of payments one run accepts. */
  public static final int MAX_PAYMENTS = 10_000;

  private final MatchingPolicy policy;
  private final List<StatementLine> lines;
  private final List<BankPayment> payments;
  private final List<Difference> differences = new ArrayList<>();
  private final List<DomainEvent> events = new ArrayList<>();
  private int matchedLines;

  private Reconciliation(
      MatchingPolicy policy, List<StatementLine> lines, List<BankPayment> payments) {
    if (policy == null) {
      throw new DomainValidationException("matching policy must not be null");
    }
    if (lines == null || payments == null) {
      throw new DomainValidationException("statement lines and payments must not be null");
    }
    if (lines.size() > MAX_LINES) {
      throw new DomainValidationException(
          "a reconciliation accepts at most " + MAX_LINES + " lines");
    }
    if (payments.size() > MAX_PAYMENTS) {
      throw new DomainValidationException(
          "a reconciliation accepts at most " + MAX_PAYMENTS + " payments");
    }
    if (lines.stream().anyMatch(Objects::isNull) || payments.stream().anyMatch(Objects::isNull)) {
      throw new DomainValidationException("statement lines and payments must not contain null");
    }
    this.policy = policy;
    this.lines = List.copyOf(lines);
    this.payments = List.copyOf(payments);
  }

  /**
   * Runs a reconciliation of the given statement lines against the given payments.
   *
   * @param policy the matching policy that decides which payments a statement line consumes
   * @param lines the statement lines, at most {@value #MAX_LINES} entries
   * @param payments the ledger payments, at most {@value #MAX_PAYMENTS} entries
   * @return the completed aggregate, never null
   * @throws DomainValidationException when any argument violates the invariants
   */
  public static Reconciliation of(
      MatchingPolicy policy, List<StatementLine> lines, List<BankPayment> payments) {
    Reconciliation reconciliation = new Reconciliation(policy, lines, payments);
    reconciliation.run();
    return reconciliation;
  }

  private void run() {
    Set<String> seenReferences = new HashSet<>();
    List<BankPayment> pool = new ArrayList<>(payments);
    for (StatementLine line : lines) {
      if (!seenReferences.add(line.reference())) {
        addDifference(new Difference.DuplicateEntry(line.reference(), line.lineNumber()));
        continue;
      }
      MatchingPolicy.MatchResult result = policy.match(line, pool);
      if (result.matched()) {
        for (BankPayment consumed : result.consumed()) {
          pool.remove(consumed);
        }
        matchedLines++;
        events.add(new DomainEvent.LineMatched(line, result.consumed()));
      } else {
        classify(line, pool);
      }
    }
    for (BankPayment leftover : pool) {
      addDifference(new Difference.MissingEntry(leftover.reference()));
    }
  }

  private void classify(StatementLine line, List<BankPayment> pool) {
    int counterpart = -1;
    for (int i = 0; i < pool.size(); i++) {
      if (pool.get(i).reference().equals(line.reference())) {
        counterpart = i;
        break;
      }
    }
    if (counterpart < 0) {
      addDifference(new Difference.MissingEntry(line.reference()));
      return;
    }
    BankPayment payment = pool.get(counterpart);
    pool.remove(counterpart);
    if (!payment.amount().equals(line.amount())) {
      addDifference(
          new Difference.AmountMismatch(line.reference(), line.amount(), payment.amount()));
    } else if (!payment.date().equals(line.date())) {
      addDifference(new Difference.DateMismatch(line.reference(), line.date(), payment.date()));
    } else {
      addDifference(new Difference.MissingEntry(line.reference()));
    }
  }

  private void addDifference(Difference difference) {
    differences.add(difference);
    events.add(new DomainEvent.DifferenceDetected(difference));
  }

  /**
   * Returns the detected differences in detection order.
   *
   * @return an unmodifiable copy of the differences, never null
   */
  public List<Difference> differences() {
    return List.copyOf(differences);
  }

  /**
   * Returns the domain events raised by this run, in order.
   *
   * @return an unmodifiable copy of the events, never null
   */
  public List<DomainEvent> events() {
    return List.copyOf(events);
  }

  /**
   * Returns the number of matched statement lines.
   *
   * @return the matched line count
   */
  public int matchedLines() {
    return matchedLines;
  }

  /**
   * Returns the immutable report of this run.
   *
   * @return the report, never null
   */
  public ReconciliationReport report() {
    return new ReconciliationReport(matchedLines, differences);
  }
}
