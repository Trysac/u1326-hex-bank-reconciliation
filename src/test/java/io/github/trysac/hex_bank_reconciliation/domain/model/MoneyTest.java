package io.github.trysac.hex_bank_reconciliation.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Tests of the {@link Money} value object, including every error path. */
class MoneyTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "100.00|100.00",
        "100|100.00",
        "100.5|100.50",
        "1.500|1.50",
        "0.00|0.00",
        "-3.20|-3.20"
      })
  void normalizesToTwoDecimalPlaces(String input, String expected) {
    assertEquals(new BigDecimal(expected), Money.of(input).amount());
  }

  @Test
  void rejectsNullAmount() {
    assertThrows(
        DomainValidationException.class, () -> new Money(null), "money amount must not be null");
  }

  @Test
  void rejectsMoreThanTwoDecimalPlaces() {
    DomainValidationException error =
        assertThrows(DomainValidationException.class, () -> Money.of("1.234"));
    assertEquals("money amount supports at most 2 decimal places", error.getMessage());
  }

  @Test
  void rejectsExcessiveMagnitude() {
    DomainValidationException error =
        assertThrows(DomainValidationException.class, () -> Money.of("1000000000000.00"));
    assertEquals("money amount magnitude exceeds the supported maximum", error.getMessage());
  }

  @Test
  void rejectsNonNumericText() {
    DomainValidationException error =
        assertThrows(DomainValidationException.class, () -> Money.of("abc"));
    assertEquals("money text is not a decimal number", error.getMessage());
  }

  @Test
  void rejectsNullText() {
    DomainValidationException error =
        assertThrows(DomainValidationException.class, () -> Money.of(null));
    assertEquals("money text must not be null", error.getMessage());
  }

  @Test
  void returnsAbsoluteValue() {
    assertEquals(new BigDecimal("3.20"), Money.of("-3.20").abs().amount());
  }
}
