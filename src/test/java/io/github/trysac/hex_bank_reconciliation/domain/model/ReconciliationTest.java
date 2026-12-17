package io.github.trysac.hex_bank_reconciliation.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.event.DomainEvent;
import io.github.trysac.hex_bank_reconciliation.domain.policy.ExactMatch;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Tests of the reconciliation aggregate, its invariants, events and difference classification. */
class ReconciliationTest {

  private static final LocalDate BASE_DATE = LocalDate.of(2025, 1, 1);

  @Test
  void reportsAllSeededDifferencesAndNoOthers() {
    List<StatementLine> lines = new ArrayList<>();
    List<BankPayment> payments = new ArrayList<>();
    for (int i = 1; i <= 1000; i++) {
      String reference = "L" + i;
      Money amount = new Money(BigDecimal.valueOf(10000 + i, 2));
      LocalDate date = BASE_DATE.plusDays(i % 28);
      lines.add(new StatementLine(i, reference, amount, date));
      payments.add(new BankPayment(reference, amount, date));
    }
    // 7 missing payments: the statement line has no counterpart.
    for (int i = 1; i <= 7; i++) {
      payments.remove(0);
    }
    // 6 duplicated statement lines repeating an already reconciled reference.
    for (int k = 0; k < 6; k++) {
      int i = 101 + k;
      lines.add(
          new StatementLine(
              1000 + k + 1,
              "L" + i,
              new Money(BigDecimal.valueOf(10000 + i, 2)),
              BASE_DATE.plusDays(i % 28)));
    }
    // 6 amount mismatches: the payment carries a different amount.
    for (int i = 201; i <= 206; i++) {
      final int index = i;
      replace(
          payments,
          "L" + i,
          p ->
              new BankPayment(
                  "L" + index, new Money(BigDecimal.valueOf(20000 + index, 2)), p.date()));
    }
    // 6 date mismatches: the payment carries the same amount on another date.
    for (int i = 301; i <= 306; i++) {
      final int index = i;
      replace(
          payments, "L" + i, p -> new BankPayment("L" + index, p.amount(), p.date().plusDays(1)));
    }

    ReconciliationReport report = Reconciliation.of(new ExactMatch(), lines, payments).report();

    assertEquals(25, report.differences().size());
    Map<String, Long> byCode =
        report.differences().stream()
            .collect(Collectors.groupingBy(Difference::code, Collectors.counting()));
    assertEquals(7L, byCode.get("MISSING_ENTRY"));
    assertEquals(6L, byCode.get("DUPLICATE_ENTRY"));
    assertEquals(6L, byCode.get("AMOUNT_MISMATCH"));
    assertEquals(6L, byCode.get("DATE_MISMATCH"));
    assertEquals(981, report.matchedLines());

    Set<String> seeded = new HashSet<>();
    for (int i = 1; i <= 7; i++) {
      seeded.add("L" + i);
    }
    for (int i = 201; i <= 206; i++) {
      seeded.add("L" + i);
    }
    for (int i = 301; i <= 306; i++) {
      seeded.add("L" + i);
    }
    for (int i = 101; i <= 106; i++) {
      seeded.add("L" + i);
    }
    for (Difference difference : report.differences()) {
      assertTrue(seeded.contains(difference.reference()), "unexpected difference " + difference);
    }
  }

  private static void replace(
      List<BankPayment> payments, String reference, Function<BankPayment, BankPayment> update) {
    for (int i = 0; i < payments.size(); i++) {
      if (payments.get(i).reference().equals(reference)) {
        payments.set(i, update.apply(payments.get(i)));
        return;
      }
    }
    throw new AssertionError("payment " + reference + " not found");
  }

  @Test
  void raisesDomainEventsForMatchesAndDifferences() {
    StatementLine matched = new StatementLine(1, "L1", Money.of("10.00"), BASE_DATE);
    StatementLine missing = new StatementLine(2, "L2", Money.of("20.00"), BASE_DATE);
    BankPayment payment = new BankPayment("L1", Money.of("10.00"), BASE_DATE);
    Reconciliation reconciliation =
        Reconciliation.of(new ExactMatch(), List.of(matched, missing), List.of(payment));
    List<DomainEvent> events = reconciliation.events();
    assertEquals(2, events.size());
    assertEquals(1, reconciliation.matchedLines());
    assertEquals(1, reconciliation.differences().size());
    DomainEvent.LineMatched lineMatched = (DomainEvent.LineMatched) events.get(0);
    assertEquals("L1", lineMatched.line().reference());
    DomainEvent.DifferenceDetected detected = (DomainEvent.DifferenceDetected) events.get(1);
    assertEquals("MISSING_ENTRY", detected.difference().code());
  }

  @Test
  void classifiesAmountAndDateMismatchesByReference() {
    StatementLine amountLine = new StatementLine(1, "A1", Money.of("10.00"), BASE_DATE);
    StatementLine dateLine = new StatementLine(2, "A2", Money.of("30.00"), BASE_DATE);
    BankPayment amountPayment = new BankPayment("A1", Money.of("11.00"), BASE_DATE);
    BankPayment datePayment = new BankPayment("A2", Money.of("30.00"), BASE_DATE.plusDays(2));
    List<Difference> differences =
        Reconciliation.of(
                new ExactMatch(),
                List.of(amountLine, dateLine),
                List.of(amountPayment, datePayment))
            .differences();
    assertEquals(2, differences.size());
    Difference.AmountMismatch amountMismatch = (Difference.AmountMismatch) differences.get(0);
    assertEquals("A1", amountMismatch.reference());
    assertEquals(Money.of("10.00"), amountMismatch.expected());
    assertEquals(Money.of("11.00"), amountMismatch.actual());
    Difference.DateMismatch dateMismatch = (Difference.DateMismatch) differences.get(1);
    assertEquals("A2", dateMismatch.reference());
    assertEquals(BASE_DATE, dateMismatch.expected());
    assertEquals(BASE_DATE.plusDays(2), dateMismatch.actual());
  }

  @Test
  void reportsLeftoverPaymentsAsMissingEntries() {
    StatementLine line = new StatementLine(1, "L1", Money.of("10.00"), BASE_DATE);
    BankPayment matched = new BankPayment("L1", Money.of("10.00"), BASE_DATE);
    BankPayment leftover = new BankPayment("L9", Money.of("99.00"), BASE_DATE);
    List<Difference> differences =
        Reconciliation.of(new ExactMatch(), List.of(line), List.of(matched, leftover))
            .differences();
    assertEquals(1, differences.size());
    Difference.MissingEntry missing = (Difference.MissingEntry) differences.get(0);
    assertEquals("L9", missing.reference());
  }

  @Test
  void rejectsInvalidConstructorArguments() {
    StatementLine line = new StatementLine(1, "L1", Money.of("10.00"), BASE_DATE);
    BankPayment payment = new BankPayment("L1", Money.of("10.00"), BASE_DATE);
    assertThrows(
        DomainValidationException.class,
        () -> Reconciliation.of(null, List.of(line), List.of(payment)));
    assertThrows(
        DomainValidationException.class,
        () -> Reconciliation.of(new ExactMatch(), null, List.of(payment)));
    assertThrows(
        DomainValidationException.class,
        () -> Reconciliation.of(new ExactMatch(), List.of(line), null));
    assertThrows(
        DomainValidationException.class,
        () -> Reconciliation.of(new ExactMatch(), Arrays.asList(line, null), List.of(payment)));
    assertThrows(
        DomainValidationException.class,
        () -> Reconciliation.of(new ExactMatch(), List.of(line), Arrays.asList(payment, null)));
  }

  @Test
  void rejectsBatchesAboveTheSizeLimits() {
    List<StatementLine> tooManyLines = new ArrayList<>();
    for (int i = 1; i <= Reconciliation.MAX_LINES + 1; i++) {
      tooManyLines.add(new StatementLine(i, "L" + i, Money.of("1.00"), BASE_DATE));
    }
    DomainValidationException linesError =
        assertThrows(
            DomainValidationException.class,
            () ->
                Reconciliation.of(
                    new ExactMatch(),
                    tooManyLines,
                    List.of(new BankPayment("X", Money.of("1.00"), BASE_DATE))));
    assertEquals(
        "a reconciliation accepts at most " + Reconciliation.MAX_LINES + " lines",
        linesError.getMessage());

    List<BankPayment> tooManyPayments = new ArrayList<>();
    for (int i = 1; i <= Reconciliation.MAX_PAYMENTS + 1; i++) {
      tooManyPayments.add(new BankPayment("P" + i, Money.of("1.00"), BASE_DATE));
    }
    assertThrows(
        DomainValidationException.class,
        () -> Reconciliation.of(new ExactMatch(), List.of(), tooManyPayments));
  }

  @Test
  void rejectsInvalidStatementLines() {
    Money amount = Money.of("10.00");
    assertThrows(
        DomainValidationException.class, () -> new StatementLine(0, "L1", amount, BASE_DATE));
    assertThrows(
        DomainValidationException.class, () -> new StatementLine(1, " ", amount, BASE_DATE));
    assertThrows(
        DomainValidationException.class,
        () -> new StatementLine(1, "R" + "x".repeat(64), amount, BASE_DATE));
    assertThrows(
        DomainValidationException.class, () -> new StatementLine(1, "L1", null, BASE_DATE));
    assertThrows(DomainValidationException.class, () -> new StatementLine(1, "L1", amount, null));
  }

  @Test
  void rejectsInvalidPayments() {
    Money amount = Money.of("10.00");
    assertThrows(DomainValidationException.class, () -> new BankPayment(" ", amount, BASE_DATE));
    assertThrows(DomainValidationException.class, () -> new BankPayment("L1", null, BASE_DATE));
    assertThrows(DomainValidationException.class, () -> new BankPayment("L1", amount, null));
    assertThrows(
        DomainValidationException.class,
        () -> new BankPayment("R" + "x".repeat(64), amount, BASE_DATE));
  }
}
