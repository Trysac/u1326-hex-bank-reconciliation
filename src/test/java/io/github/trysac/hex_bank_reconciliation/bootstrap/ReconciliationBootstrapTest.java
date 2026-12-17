package io.github.trysac.hex_bank_reconciliation.bootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.trysac.hex_bank_reconciliation.adapters.out.batch.CheckpointedBatchAdapter;
import io.github.trysac.hex_bank_reconciliation.adapters.out.csv.CsvStatementLineReader;
import io.github.trysac.hex_bank_reconciliation.application.model.BatchOutcome;
import io.github.trysac.hex_bank_reconciliation.application.usecase.ReconcileUseCase;
import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.Money;
import io.github.trysac.hex_bank_reconciliation.domain.policy.ExactMatch;
import java.io.StringReader;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests that the composition root wires a working default stack. */
class ReconciliationBootstrapTest {

  @Test
  void wiresAnEndToEndRun() {
    String csv = "INV-1,100.00,2025-01-02\nINV-2,50.00,2025-01-03\nINV-3,20.00,2025-01-04\n";
    ReconcileUseCase reconcile = ReconciliationBootstrap.reconcileUseCase(new ExactMatch());
    CheckpointedBatchAdapter batch =
        ReconciliationBootstrap.batchAdapter(
            new CsvStatementLineReader(new StringReader(csv)),
            ReconciliationBootstrap.inMemoryCheckpointStore(),
            reconcile,
            "demo-job");
    BatchOutcome outcome =
        batch.run(List.of(new BankPayment("INV-1", Money.of("100.00"), LocalDate.of(2025, 1, 2))));
    assertEquals(3, outcome.linesProcessed());
    assertEquals(3, outcome.lastCommittedLineNumber());
    assertEquals(2, outcome.differences().size());
  }

  @Test
  void rejectsANullPolicy() {
    DomainValidationException error =
        assertThrows(
            DomainValidationException.class, () -> ReconciliationBootstrap.reconcileUseCase(null));
    assertEquals("matching policy must not be null", error.getMessage());
  }
}
