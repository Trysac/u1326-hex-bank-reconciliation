package io.github.trysac.hex_bank_reconciliation.adapters.out.persistence;

import io.github.trysac.hex_bank_reconciliation.application.model.Checkpoint;
import io.github.trysac.hex_bank_reconciliation.application.port.outbound.CheckpointStore;
import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * An in-memory {@link CheckpointStore} for tests and demos. It keeps one checkpoint per job and
 * evicts the oldest job when the entry cap is reached.
 */
public final class InMemoryCheckpointStore implements CheckpointStore {

  /** The maximum number of jobs whose checkpoints are kept. */
  public static final int MAX_ENTRIES = 1024;

  private final Map<String, Checkpoint> checkpoints = new LinkedHashMap<>();

  /** Creates an empty store. */
  public InMemoryCheckpointStore() {}

  /**
   * Saves the checkpoint, replacing any previous checkpoint of the same job.
   *
   * @param checkpoint the checkpoint to persist, never null
   * @throws DomainValidationException when the checkpoint is null
   */
  @Override
  public void save(Checkpoint checkpoint) {
    if (checkpoint == null) {
      throw new DomainValidationException("checkpoint must not be null");
    }
    checkpoints.remove(checkpoint.jobId());
    checkpoints.put(checkpoint.jobId(), checkpoint);
    while (checkpoints.size() > MAX_ENTRIES) {
      Iterator<Checkpoint> oldest = checkpoints.values().iterator();
      oldest.next();
      oldest.remove();
    }
  }

  /**
   * Loads the latest checkpoint of a job.
   *
   * @param jobId the job identifier, non-blank
   * @return the checkpoint, or empty when the job has none
   */
  @Override
  public Optional<Checkpoint> load(String jobId) {
    if (jobId == null || jobId.isBlank()) {
      throw new DomainValidationException("job id must not be blank");
    }
    return Optional.ofNullable(checkpoints.get(jobId));
  }
}
