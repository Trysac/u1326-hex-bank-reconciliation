package io.github.trysac.hex_bank_reconciliation.application.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import org.junit.jupiter.api.Test;

/** Tests of the {@link Checkpoint} model. */
class CheckpointTest {

  @Test
  void acceptsAValidCheckpoint() {
    Checkpoint checkpoint = new Checkpoint("daily-reconciliation", 400);
    assertEquals("daily-reconciliation", checkpoint.jobId());
    assertEquals(400, checkpoint.lastCommittedLineNumber());
  }

  @Test
  void rejectsBlankJobId() {
    DomainValidationException error =
        assertThrows(DomainValidationException.class, () -> new Checkpoint(" ", 0));
    assertEquals("job id must not be blank", error.getMessage());
  }

  @Test
  void rejectsNullJobId() {
    assertThrows(DomainValidationException.class, () -> new Checkpoint(null, 0));
  }

  @Test
  void rejectsOverlongJobId() {
    assertThrows(DomainValidationException.class, () -> new Checkpoint("j".repeat(65), 0));
  }

  @Test
  void rejectsNegativeLineNumber() {
    DomainValidationException error =
        assertThrows(DomainValidationException.class, () -> new Checkpoint("job", -1));
    assertEquals("last committed line number must not be negative", error.getMessage());
  }
}
