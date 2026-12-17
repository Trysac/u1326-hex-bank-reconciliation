package io.github.trysac.hex_bank_reconciliation.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.Money;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import io.github.trysac.hex_bank_reconciliation.domain.policy.ExactMatch;
import io.github.trysac.hex_bank_reconciliation.domain.policy.ToleranceMatch;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;

/** jqwik property tests of the domain invariants. */
class DomainPropertiesTest {

  @Property
  void exactMatchAcceptsIdenticalCounterpart(
      @ForAll @IntRange(min = 0, max = 1_000_000) int cents,
      @ForAll @IntRange(min = 0, max = 364) int day) {
    LocalDate date = LocalDate.of(2025, 1, 1).plusDays(day);
    Money amount = new Money(BigDecimal.valueOf(cents, 2));
    StatementLine line = new StatementLine(1, "L1", amount, date);
    BankPayment payment = new BankPayment("L1", amount, date);
    assertTrue(new ExactMatch().match(line, List.of(payment)).matched());
  }

  @Property
  void toleranceMatchAcceptsDifferencesWithinTolerance(
      @ForAll @IntRange(min = 0, max = 1_000_000) int baseCents,
      @ForAll @IntRange(min = 0, max = 1) int deltaCents) {
    LocalDate date = LocalDate.of(2025, 6, 1);
    StatementLine line =
        new StatementLine(1, "L1", new Money(BigDecimal.valueOf(baseCents, 2)), date);
    BankPayment payment =
        new BankPayment("L1", new Money(BigDecimal.valueOf(baseCents + deltaCents, 2)), date);
    assertTrue(new ToleranceMatch(new BigDecimal("0.01")).match(line, List.of(payment)).matched());
  }

  @Property
  void moneyNormalizesScaleToTwo(@ForAll @IntRange(min = 0, max = 1_000_000) int whole) {
    Money money = new Money(BigDecimal.valueOf(whole));
    assertEquals(2, money.amount().scale());
    assertEquals(BigDecimal.valueOf(whole).setScale(2), money.amount());
  }
}
