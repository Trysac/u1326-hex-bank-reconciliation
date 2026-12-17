package io.github.trysac.hex_bank_reconciliation.application.usecase;

import io.github.trysac.hex_bank_reconciliation.application.port.inbound.Reconcile;
import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.Reconciliation;
import io.github.trysac.hex_bank_reconciliation.domain.model.ReconciliationReport;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import io.github.trysac.hex_bank_reconciliation.domain.policy.MatchingPolicy;
import java.util.List;

/**
 * The application service behind the {@link Reconcile} inbound port: it runs the domain aggregate
 * with the configured matching policy.
 */
public final class ReconcileUseCase implements Reconcile {

  private final MatchingPolicy policy;

  /**
   * Creates the use case.
   *
   * @param policy the domain matching policy, never null
   * @throws DomainValidationException when the policy is null
   */
  public ReconcileUseCase(MatchingPolicy policy) {
    if (policy == null) {
      throw new DomainValidationException("matching policy must not be null");
    }
    this.policy = policy;
  }

  /**
   * Reconciles the statement lines against the payments with the configured policy.
   *
   * @param lines the statement lines, never null
   * @param payments the ledger payments, never null
   * @return the report of the run, never null
   */
  @Override
  public ReconciliationReport reconcile(List<StatementLine> lines, List<BankPayment> payments) {
    return Reconciliation.of(policy, lines, payments).report();
  }
}
