package io.github.trysac.hex_bank_reconciliation.application.port.outbound;

import io.github.trysac.hex_bank_reconciliation.application.model.Checkpoint;
import java.util.Optional;

/** The outbound port that persists batch checkpoints so a run can resume after a failure. */
public interface CheckpointStore {

  /**
   * Saves the latest checkpoint of a job, replacing any previous checkpoint of the same job.
   *
   * @param checkpoint the checkpoint to persist, never null
   */
  void save(Checkpoint checkpoint);

  /**
   * Loads the latest checkpoint of a job.
   *
   * @param jobId the job identifier, non-blank
   * @return the checkpoint, or empty when the job has no checkpoint yet
   */
  Optional<Checkpoint> load(String jobId);
}
