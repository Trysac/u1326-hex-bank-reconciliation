package io.github.trysac.hex_bank_reconciliation.domain;

/**
 * Base error of this library. Every failure carries a stable machine-readable code; messages never
 * contain secrets and quote at most 200 characters of the offending input.
 */
public class ReconciliationException extends IllegalArgumentException {

  private static final long serialVersionUID = 1L;

  private final String code;

  /**
   * Creates a new exception.
   *
   * @param code the stable machine-readable error code
   * @param message the human-readable message
   */
  public ReconciliationException(String code, String message) {
    super(message);
    this.code = code;
  }

  /**
   * Creates a new exception with a cause.
   *
   * @param code the stable machine-readable error code
   * @param message the human-readable message
   * @param cause the underlying cause
   */
  public ReconciliationException(String code, String message, Throwable cause) {
    super(message, cause);
    this.code = code;
  }

  /**
   * Returns the stable machine-readable error code.
   *
   * @return the error code, never null
   */
  public final String getCode() {
    return code;
  }
}
