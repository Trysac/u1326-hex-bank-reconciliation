package io.github.trysac.hex_bank_reconciliation.adapters.out.batch;

import io.github.trysac.hex_bank_reconciliation.domain.ReconciliationException;

/**
 * Raised when the batch adapter fails while reading a chunk, reconciling it or committing its
 * checkpoint. The chunk in flight is never committed, so the next run retries it from its first
 * line.
 */
public class BatchAdapterException extends ReconciliationException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates a new batch failure.
   *
   * @param message the human-readable message
   */
  public BatchAdapterException(String message) {
    super("BATCH_FAILURE", message);
  }

  /**
   * Creates a new batch failure with a cause.
   *
   * @param message the human-readable message
   * @param cause the underlying cause
   */
  public BatchAdapterException(String message, Throwable cause) {
    super("BATCH_FAILURE", message, cause);
  }
}
