package io.github.trysac.hex_bank_reconciliation.domain.model;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import java.time.LocalDate;

/**
 * One line of a bank statement, identified by its position in the file and a business reference.
 *
 * @param lineNumber the 1-based position of the line in the statement, strictly positive
 * @param reference the business reference, non-blank, at most 64 characters
 * @param amount the booked amount, never null
 * @param date the booking date, never null
 */
public record StatementLine(long lineNumber, String reference, Money amount, LocalDate date) {

  /** The maximum length of a business reference. */
  public static final int MAX_REFERENCE_LENGTH = 64;

  /** Validates the line's invariants. */
  public StatementLine {
    if (lineNumber < 1) {
      throw new DomainValidationException("statement line number must be positive");
    }
    if (reference == null || reference.isBlank()) {
      throw new DomainValidationException("statement line reference must not be blank");
    }
    if (reference.length() > MAX_REFERENCE_LENGTH) {
      throw new DomainValidationException(
          "statement line reference must be at most " + MAX_REFERENCE_LENGTH + " characters");
    }
    if (amount == null) {
      throw new DomainValidationException("statement line amount must not be null");
    }
    if (date == null) {
      throw new DomainValidationException("statement line date must not be null");
    }
  }
}
