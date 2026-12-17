package io.github.trysac.hex_bank_reconciliation.bootstrap;

import io.github.trysac.hex_bank_reconciliation.adapters.out.batch.CheckpointedBatchAdapter;
import io.github.trysac.hex_bank_reconciliation.adapters.out.persistence.InMemoryCheckpointStore;
import io.github.trysac.hex_bank_reconciliation.application.port.inbound.Reconcile;
import io.github.trysac.hex_bank_reconciliation.application.port.outbound.CheckpointStore;
import io.github.trysac.hex_bank_reconciliation.application.port.outbound.StatementLineReader;
import io.github.trysac.hex_bank_reconciliation.application.usecase.ReconcileUseCase;
import io.github.trysac.hex_bank_reconciliation.domain.policy.MatchingPolicy;

/**
 * The composition root: it wires the default adapters around the application core. Host
 * applications can replace any piece by constructing the objects themselves.
 */
public final class ReconciliationBootstrap {

  private ReconciliationBootstrap() {}

  /**
   * Creates the reconcile use case with the given matching policy.
   *
   * @param policy the domain matching policy, never null
   * @return the wired use case, never null
   */
  public static ReconcileUseCase reconcileUseCase(MatchingPolicy policy) {
    return new ReconcileUseCase(policy);
  }

  /**
   * Creates the default in-memory checkpoint store.
   *
   * @return a new store, never null
   */
  public static InMemoryCheckpointStore inMemoryCheckpointStore() {
    return new InMemoryCheckpointStore();
  }

  /**
   * Wires the chunked batch adapter with the default chunk size.
   *
   * @param reader the statement line reader, never null
   * @param store the checkpoint store, never null
   * @param reconcile the reconcile use case, never null
   * @param jobId the job identifier, non-blank
   * @return the wired adapter, never null
   */
  public static CheckpointedBatchAdapter batchAdapter(
      StatementLineReader reader, CheckpointStore store, Reconcile reconcile, String jobId) {
    return new CheckpointedBatchAdapter(reader, store, reconcile, jobId);
  }
}
