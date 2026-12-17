package io.github.trysac.hex_bank_reconciliation.domain.model;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import java.time.LocalDate;

/**
 * A reconciliation difference detected between the bank statement and the ledger. The sealed
 * hierarchy is exhaustive: every kind of difference the domain can report is listed here.
 */
public sealed interface Difference
    permits Difference.MissingEntry,
        Difference.DuplicateEntry,
        Difference.AmountMismatch,
        Difference.DateMismatch {

  /**
   * Returns the business reference the difference is about.
   *
   * @return the reference, never null
   */
  String reference();

  /**
   * Returns the stable machine-readable code of this difference kind.
   *
   * @return the difference code, never null
   */
  String code();

  /**
   * A statement line or payment has no counterpart on the other side.
   *
   * @param reference the business reference of the missing entry
   */
  record MissingEntry(String reference) implements Difference {

    /** Validates the reference. */
    public MissingEntry {
      if (reference == null || reference.isBlank()) {
        throw new DomainValidationException("missing entry reference must not be blank");
      }
    }

    @Override
    public String code() {
      return "MISSING_ENTRY";
    }
  }

  /**
   * A statement line repeats a reference already reconciled in the same run.
   *
   * @param reference the repeated business reference
   * @param lineNumber the file line number of the duplicate
   */
  record DuplicateEntry(String reference, long lineNumber) implements Difference {

    /** Validates the reference and line number. */
    public DuplicateEntry {
      if (reference == null || reference.isBlank()) {
        throw new DomainValidationException("duplicate entry reference must not be blank");
      }
      if (lineNumber < 1) {
        throw new DomainValidationException("duplicate entry line number must be positive");
      }
    }

    @Override
    public String code() {
      return "DUPLICATE_ENTRY";
    }
  }

  /**
   * A statement line and its counterpart payment carry different amounts.
   *
   * @param reference the business reference
   * @param expected the statement line amount
   * @param actual the payment amount
   */
  record AmountMismatch(String reference, Money expected, Money actual) implements Difference {

    /** Validates the mismatch fields. */
    public AmountMismatch {
      if (reference == null || reference.isBlank()) {
        throw new DomainValidationException("amount mismatch reference must not be blank");
      }
      if (expected == null || actual == null) {
        throw new DomainValidationException("amount mismatch amounts must not be null");
      }
    }

    @Override
    public String code() {
      return "AMOUNT_MISMATCH";
    }
  }

  /**
   * A statement line and its counterpart payment carry the same amount on different dates.
   *
   * @param reference the business reference
   * @param expected the statement line date
   * @param actual the payment date
   */
  record DateMismatch(String reference, LocalDate expected, LocalDate actual)
      implements Difference {

    /** Validates the mismatch fields. */
    public DateMismatch {
      if (reference == null || reference.isBlank()) {
        throw new DomainValidationException("date mismatch reference must not be blank");
      }
      if (expected == null || actual == null) {
        throw new DomainValidationException("date mismatch dates must not be null");
      }
    }

    @Override
    public String code() {
      return "DATE_MISMATCH";
    }
  }
}
