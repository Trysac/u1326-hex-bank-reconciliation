package io.github.trysac.hex_bank_reconciliation.domain.model;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import java.math.BigDecimal;

/**
 * Immutable monetary amount normalized to exactly two decimal places.
 *
 * @param amount the amount, never null, at most two decimal places and a bounded magnitude
 */
public record Money(BigDecimal amount) {

  /** The maximum number of decimal places a bank amount may carry. */
  public static final int MAX_SCALE = 2;

  private static final BigDecimal MAX_ABS = new BigDecimal("999999999999.99");

  /** Validates and normalizes the amount to two decimal places. */
  public Money {
    if (amount == null) {
      throw new DomainValidationException("money amount must not be null");
    }
    BigDecimal stripped = amount.stripTrailingZeros();
    if (stripped.scale() > MAX_SCALE) {
      throw new DomainValidationException("money amount supports at most 2 decimal places");
    }
    BigDecimal normalized = stripped.setScale(MAX_SCALE);
    if (normalized.abs().compareTo(MAX_ABS) > 0) {
      throw new DomainValidationException("money amount magnitude exceeds the supported maximum");
    }
    amount = normalized;
  }

  /**
   * Parses a decimal text into a {@link Money}.
   *
   * @param amount the decimal text, for example {@code "100.00"}
   * @return the parsed amount, never null
   * @throws DomainValidationException when the text is null or not a decimal number
   */
  public static Money of(String amount) {
    if (amount == null) {
      throw new DomainValidationException("money text must not be null");
    }
    try {
      return new Money(new BigDecimal(amount));
    } catch (NumberFormatException e) {
      throw new DomainValidationException("money text is not a decimal number");
    }
  }

  /**
   * Returns the absolute value of this amount.
   *
   * @return a new {@link Money} with the absolute amount
   */
  public Money abs() {
    return new Money(amount.abs());
  }
}
