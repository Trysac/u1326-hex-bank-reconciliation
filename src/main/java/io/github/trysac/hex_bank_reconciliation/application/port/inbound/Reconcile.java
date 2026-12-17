package io.github.trysac.hex_bank_reconciliation.application.port.inbound;

import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.ReconciliationReport;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import java.util.List;

/**
 * The inbound port every reconciliation use case implements: reconcile a set of statement lines
 * against a set of ledger payments and report every difference.
 */
public interface Reconcile {

  /**
   * Reconciles the statement lines against the payments.
   *
   * @param lines the statement lines, never null
   * @param payments the ledger payments, never null
   * @return the report of the run, never null
   */
  ReconciliationReport reconcile(List<StatementLine> lines, List<BankPayment> payments);
}
