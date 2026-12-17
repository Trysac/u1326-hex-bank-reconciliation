package io.github.trysac.hex_bank_reconciliation.domain;

/**
 * Raised when untrusted input violates a domain invariant or a documented size limit. The message
 * quotes at most a short prefix of the offending value, never the full body.
 */
public class DomainValidationException extends ReconciliationException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates a new validation error.
   *
   * @param message the human-readable message
   */
  public DomainValidationException(String message) {
    super("DOMAIN_VALIDATION", message);
  }
}
