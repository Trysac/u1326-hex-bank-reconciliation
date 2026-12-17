package io.github.trysac.hex_bank_reconciliation.domain.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the three matching policies, including adversarial neighbours and error paths. */
class MatchingPoliciesTest {

  private static final LocalDate DATE = LocalDate.of(2025, 3, 15);

  @Test
  void exactMatchMatchesIdenticalAmountAndDate() {
    StatementLine line = new StatementLine(1, "L1", MatchingPoliciesTest.money("100.00"), DATE);
    BankPayment exact = new BankPayment("P1", MatchingPoliciesTest.money("100.00"), DATE);
    MatchingPolicy.MatchResult result = new ExactMatch().match(line, List.of(exact));
    assertTrue(result.matched());
    assertEquals(List.of(exact), result.consumed());
  }

  @Test
  void exactMatchRejectsAmountAndDateNeighbours() {
    StatementLine line = new StatementLine(1, "L1", MatchingPoliciesTest.money("100.00"), DATE);
    assertFalse(
        new ExactMatch()
            .match(line, List.of(new BankPayment("P1", MatchingPoliciesTest.money("100.01"), DATE)))
            .matched());
    assertFalse(
        new ExactMatch()
            .match(
                line,
                List.of(
                    new BankPayment("P1", MatchingPoliciesTest.money("100.00"), DATE.plusDays(1))))
            .matched());
    assertFalse(new ExactMatch().match(line, List.of()).matched());
  }

  @Test
  void exactMatchRejectsInvalidArguments() {
    StatementLine line = new StatementLine(1, "L1", MatchingPoliciesTest.money("1.00"), DATE);
    assertThrows(DomainValidationException.class, () -> new ExactMatch().match(null, List.of()));
    assertThrows(DomainValidationException.class, () -> new ExactMatch().match(line, null));
    List<BankPayment> tooMany = new ArrayList<>();
    for (int i = 0; i <= MatchingPolicy.MAX_CANDIDATES; i++) {
      tooMany.add(new BankPayment("P" + i, MatchingPoliciesTest.money("1.00"), DATE));
    }
    assertThrows(DomainValidationException.class, () -> new ExactMatch().match(line, tooMany));
  }

  @Test
  void toleranceOfOneCentMatches100_00With100_01ButNotWith100_02() {
    ToleranceMatch policy = new ToleranceMatch(new BigDecimal("0.01"));
    StatementLine line = new StatementLine(1, "L1", MatchingPoliciesTest.money("100.00"), DATE);
    assertTrue(
        policy
            .match(line, List.of(new BankPayment("P1", MatchingPoliciesTest.money("100.01"), DATE)))
            .matched());
    assertFalse(
        policy
            .match(line, List.of(new BankPayment("P1", MatchingPoliciesTest.money("100.02"), DATE)))
            .matched());
    assertTrue(
        policy
            .match(line, List.of(new BankPayment("P1", MatchingPoliciesTest.money("99.99"), DATE)))
            .matched());
  }

  @Test
  void toleranceMatchStillRequiresTheSameDate() {
    StatementLine line = new StatementLine(1, "L1", MatchingPoliciesTest.money("100.00"), DATE);
    assertFalse(
        new ToleranceMatch(new BigDecimal("0.01"))
            .match(
                line,
                List.of(
                    new BankPayment("P1", MatchingPoliciesTest.money("100.00"), DATE.plusDays(1))))
            .matched());
  }

  @Test
  void toleranceMatchRejectsInvalidTolerance() {
    assertThrows(DomainValidationException.class, () -> new ToleranceMatch(null));
    assertThrows(DomainValidationException.class, () -> new ToleranceMatch(BigDecimal.ZERO));
    assertThrows(
        DomainValidationException.class, () -> new ToleranceMatch(new BigDecimal("-0.01")));
    assertThrows(
        DomainValidationException.class, () -> new ToleranceMatch(new BigDecimal("0.001")));
    assertThrows(
        DomainValidationException.class, () -> new ToleranceMatch(new BigDecimal("1000001")));
    assertEquals(new BigDecimal("0.01"), ToleranceMatch.of(new BigDecimal("0.01")).tolerance());
  }

  @Test
  void manyToOneMatches3PaymentsTo1Invoice() {
    StatementLine invoice =
        new StatementLine(1, "INV-1", MatchingPoliciesTest.money("300.00"), DATE);
    List<BankPayment> payments =
        List.of(
            new BankPayment("P1", MatchingPoliciesTest.money("100.00"), DATE),
            new BankPayment("P2", MatchingPoliciesTest.money("50.00"), DATE),
            new BankPayment("P3", MatchingPoliciesTest.money("150.00"), DATE));
    MatchingPolicy.MatchResult result = new ManyToOneMatch(3).match(invoice, payments);
    assertTrue(result.matched());
    assertEquals(3, result.consumed().size());
    assertEquals(MatchingPoliciesTest.money("300.00"), MatchingPoliciesTest.sum(result.consumed()));
  }

  @Test
  void manyToOnePrefersTheSmallestGroup() {
    StatementLine invoice =
        new StatementLine(1, "INV-1", MatchingPoliciesTest.money("200.00"), DATE);
    List<BankPayment> payments =
        List.of(
            new BankPayment("P1", MatchingPoliciesTest.money("200.00"), DATE),
            new BankPayment("P2", MatchingPoliciesTest.money("100.00"), DATE),
            new BankPayment("P3", MatchingPoliciesTest.money("100.00"), DATE));
    MatchingPolicy.MatchResult result = new ManyToOneMatch(3).match(invoice, payments);
    assertTrue(result.matched());
    assertEquals(2, result.consumed().size());
  }

  @Test
  void manyToOneRejectsNeighboursAndSinglePayments() {
    StatementLine invoice =
        new StatementLine(1, "INV-1", MatchingPoliciesTest.money("300.00"), DATE);
    List<BankPayment> noPair =
        List.of(
            new BankPayment("P1", MatchingPoliciesTest.money("100.00"), DATE),
            new BankPayment("P2", MatchingPoliciesTest.money("100.00"), DATE),
            new BankPayment("P3", MatchingPoliciesTest.money("50.00"), DATE),
            new BankPayment("P4", MatchingPoliciesTest.money("150.00"), DATE));
    assertFalse(new ManyToOneMatch(2).match(invoice, noPair).matched());
    assertTrue(new ManyToOneMatch(3).match(invoice, noPair).matched());
    assertFalse(
        new ManyToOneMatch(3)
            .match(
                invoice, List.of(new BankPayment("P1", MatchingPoliciesTest.money("300.00"), DATE)))
            .matched());
    assertFalse(
        new ManyToOneMatch(3)
            .match(
                invoice,
                List.of(
                    new BankPayment("P1", MatchingPoliciesTest.money("300.01"), DATE),
                    new BankPayment("P2", MatchingPoliciesTest.money("0.01"), DATE)))
            .matched());
  }

  @Test
  void manyToOneSearchIsBoundedToTheLeadingWindow() {
    StatementLine invoice =
        new StatementLine(1, "INV-1", MatchingPoliciesTest.money("300.00"), DATE);
    List<BankPayment> candidates = new ArrayList<>();
    for (int i = 0; i < 20; i++) {
      candidates.add(new BankPayment("F" + i, MatchingPoliciesTest.money("1.00"), DATE));
    }
    candidates.add(new BankPayment("P1", MatchingPoliciesTest.money("150.00"), DATE));
    candidates.add(new BankPayment("P2", MatchingPoliciesTest.money("150.00"), DATE));
    assertFalse(new ManyToOneMatch(2).match(invoice, candidates).matched());
    assertEquals(3, new ManyToOneMatch(3).maxGroupSize());
  }

  @Test
  void manyToOneRejectsInvalidArguments() {
    StatementLine line = new StatementLine(1, "L1", MatchingPoliciesTest.money("1.00"), DATE);
    assertThrows(DomainValidationException.class, () -> new ManyToOneMatch(1));
    assertThrows(DomainValidationException.class, () -> new ManyToOneMatch(9));
    assertThrows(
        DomainValidationException.class, () -> new ManyToOneMatch(3).match(null, List.of()));
    assertThrows(DomainValidationException.class, () -> new ManyToOneMatch(3).match(line, null));
  }

  @Test
  void matchResultEnforcesItsInvariants() {
    BankPayment payment = new BankPayment("P1", MatchingPoliciesTest.money("1.00"), DATE);
    assertFalse(MatchingPolicy.MatchResult.none().matched());
    assertEquals(List.of(), MatchingPolicy.MatchResult.none().consumed());
    assertEquals(1, MatchingPolicy.MatchResult.of(payment).consumed().size());
    assertThrows(
        DomainValidationException.class,
        () -> new MatchingPolicy.MatchResult(false, List.of(payment)));
    assertThrows(
        DomainValidationException.class, () -> new MatchingPolicy.MatchResult(true, List.of()));
    List<BankPayment> consumed = new ArrayList<>();
    consumed.add(payment);
    MatchingPolicy.MatchResult result = MatchingPolicy.MatchResult.of(consumed);
    consumed.clear();
    assertEquals(1, result.consumed().size());
  }

  private static io.github.trysac.hex_bank_reconciliation.domain.model.Money money(String amount) {
    return io.github.trysac.hex_bank_reconciliation.domain.model.Money.of(amount);
  }

  private static io.github.trysac.hex_bank_reconciliation.domain.model.Money sum(
      List<BankPayment> payments) {
    BigDecimal total = BigDecimal.ZERO;
    for (BankPayment payment : payments) {
      total = total.add(payment.amount().amount());
    }
    return new io.github.trysac.hex_bank_reconciliation.domain.model.Money(total);
  }
}
