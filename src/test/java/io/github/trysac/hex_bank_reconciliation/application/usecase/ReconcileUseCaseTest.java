package io.github.trysac.hex_bank_reconciliation.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.Money;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import io.github.trysac.hex_bank_reconciliation.domain.policy.MatchingPolicy;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the use case with hand-written fakes of its policy dependency. */
class ReconcileUseCaseTest {

  private static final LocalDate DATE = LocalDate.of(2025, 2, 2);

  @Test
  void reportsDifferencesWhenTheFakePolicyMatchesNothing() {
    ReconcileUseCase useCase = new ReconcileUseCase(new RejectAllPolicy());
    List<StatementLine> lines =
        List.of(
            new StatementLine(1, "L1", Money.of("10.00"), DATE),
            new StatementLine(2, "L2", Money.of("20.00"), DATE));
    List<BankPayment> payments = List.of(new BankPayment("L1", Money.of("10.00"), DATE));
    assertEquals(2, useCase.reconcile(lines, payments).differences().size());
  }

  @Test
  void matchesEverythingWhenTheFakePolicyAcceptsTheFirstCandidate() {
    ReconcileUseCase useCase = new ReconcileUseCase(new AcceptFirstPolicy());
    List<StatementLine> lines =
        List.of(
            new StatementLine(1, "L1", Money.of("10.00"), DATE),
            new StatementLine(2, "L2", Money.of("20.00"), DATE));
    List<BankPayment> payments =
        List.of(
            new BankPayment("L1", Money.of("10.00"), DATE),
            new BankPayment("L2", Money.of("20.00"), DATE));
    assertEquals(2, useCase.reconcile(lines, payments).matchedLines());
    assertEquals(0, useCase.reconcile(lines, payments).differences().size());
  }

  @Test
  void rejectsNullPolicy() {
    DomainValidationException error =
        assertThrows(DomainValidationException.class, () -> new ReconcileUseCase(null));
    assertEquals("matching policy must not be null", error.getMessage());
  }

  @Test
  void propagatesAggregateValidationErrors() {
    ReconcileUseCase useCase = new ReconcileUseCase(new RejectAllPolicy());
    assertThrows(
        DomainValidationException.class,
        () -> useCase.reconcile(null, List.of()),
        "statement lines and payments must not be null");
  }

  private static final class RejectAllPolicy implements MatchingPolicy {

    @Override
    public MatchResult match(StatementLine line, List<BankPayment> candidates) {
      return MatchResult.none();
    }
  }

  private static final class AcceptFirstPolicy implements MatchingPolicy {

    @Override
    public MatchResult match(StatementLine line, List<BankPayment> candidates) {
      if (candidates.isEmpty()) {
        return MatchResult.none();
      }
      return MatchResult.of(candidates.get(0));
    }
  }
}
