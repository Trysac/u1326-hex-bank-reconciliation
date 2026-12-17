package io.github.trysac.hex_bank_reconciliation.application.model;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;

/**
 * The resume point of a batch job: everything up to and including this statement line is committed.
 *
 * @param jobId the job identifier, non-blank, at most 64 characters
 * @param lastCommittedLineNumber the last statement line number whose chunk was committed
 */
public record Checkpoint(String jobId, long lastCommittedLineNumber) {

  /** The maximum length of a job identifier. */
  public static final int MAX_JOB_ID_LENGTH = 64;

  /** Validates the checkpoint invariants. */
  public Checkpoint {
    if (jobId == null || jobId.isBlank()) {
      throw new DomainValidationException("job id must not be blank");
    }
    if (jobId.length() > MAX_JOB_ID_LENGTH) {
      throw new DomainValidationException(
          "job id must be at most " + MAX_JOB_ID_LENGTH + " characters");
    }
    if (lastCommittedLineNumber < 0) {
      throw new DomainValidationException("last committed line number must not be negative");
    }
  }
}
