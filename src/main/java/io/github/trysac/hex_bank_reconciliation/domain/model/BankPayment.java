package io.github.trysac.hex_bank_reconciliation.domain.model;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import java.time.LocalDate;

/**
 * One payment recorded on the ledger side, the counterpart candidate of a statement line.
 *
 * @param reference the business reference shared with the statement line, non-blank, at most 64
 * @param amount the paid amount, never null
 * @param date the payment date, never null
 */
public record BankPayment(String reference, Money amount, LocalDate date) {

  /** The maximum length of a business reference. */
  public static final int MAX_REFERENCE_LENGTH = 64;

  /** Validates the payment's invariants. */
  public BankPayment {
    if (reference == null || reference.isBlank()) {
      throw new DomainValidationException("payment reference must not be blank");
    }
    if (reference.length() > MAX_REFERENCE_LENGTH) {
      throw new DomainValidationException(
          "payment reference must be at most " + MAX_REFERENCE_LENGTH + " characters");
    }
    if (amount == null) {
      throw new DomainValidationException("payment amount must not be null");
    }
    if (date == null) {
      throw new DomainValidationException("payment date must not be null");
    }
  }
}
