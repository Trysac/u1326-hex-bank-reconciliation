package io.github.trysac.hex_bank_reconciliation.adapters.out.csv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.Money;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the CSV statement-line reader, including every limit and error path. */
class CsvStatementLineReaderTest {

  @Test
  void parsesRowsAndNumbersThemInFileOrder() {
    String csv = "INV-1,100.00,2025-01-02\nINV-2,50.00,2025-01-03\n\nINV-3,20.00,2025-01-04\n";
    CsvStatementLineReader reader = new CsvStatementLineReader(new StringReader(csv));
    List<StatementLine> first = reader.read(0, 2);
    assertEquals(2, first.size());
    assertEquals(1, first.get(0).lineNumber());
    assertEquals("INV-1", first.get(0).reference());
    assertEquals(Money.of("100.00"), first.get(0).amount());
    assertEquals(LocalDate.of(2025, 1, 2), first.get(0).date());
    List<StatementLine> rest = reader.read(2, 10);
    assertEquals(1, rest.size());
    assertEquals(3, rest.get(0).lineNumber());
    assertTrue(reader.read(3, 10).isEmpty());
  }

  @Test
  void rejectsMalformedRows() {
    assertRejected("INV-1|100.00|2025-01-02\n", "CSV row 1 must have exactly 3 fields");
    assertRejected("INV-1,abc,2025-01-02\n", "CSV row 1 has an invalid amount");
    assertRejected("INV-1,100.00,2025-13-40\n", "CSV row 1 has an invalid date");
    assertRejected("INV-1,100.00,2025-01-02,extra\n", "CSV row 1 must have exactly 3 fields");
  }

  @Test
  void rejectsRowsAboveTheLengthLimit() {
    StringBuilder row = new StringBuilder();
    for (int i = 0; i < 513; i++) {
      row.append('a');
    }
    row.append(",1.00,2025-01-02");
    DomainValidationException error =
        assertThrows(
            DomainValidationException.class,
            () -> new CsvStatementLineReader(new StringReader(row.toString())));
    assertTrue(error.getMessage().contains("maximum length"));
  }

  @Test
  void rejectsInputsAboveTheLineLimit() {
    StringBuilder csv = new StringBuilder();
    for (int i = 0; i <= CsvStatementLineReader.MAX_LINES; i++) {
      csv.append("R,1.00,2025-01-01\n");
    }
    DomainValidationException error =
        assertThrows(
            DomainValidationException.class,
            () -> new CsvStatementLineReader(new StringReader(csv.toString())));
    assertTrue(error.getMessage().contains("maximum of " + CsvStatementLineReader.MAX_LINES));
  }

  @Test
  void rejectsUnreadableInput() {
    DomainValidationException error =
        assertThrows(
            DomainValidationException.class,
            () -> new CsvStatementLineReader(new ThrowingReader()));
    assertEquals("CSV input could not be read", error.getMessage());
  }

  @Test
  void rejectsInvalidReadArguments() {
    CsvStatementLineReader reader =
        new CsvStatementLineReader(new StringReader("INV-1,1.00,2025-01-02\n"));
    assertThrows(DomainValidationException.class, () -> reader.read(-1, 1));
    assertThrows(DomainValidationException.class, () -> reader.read(0, 0));
    assertThrows(
        DomainValidationException.class,
        () -> reader.read(0, CsvStatementLineReader.MAX_CHUNK_LINES + 1));
  }

  @Test
  void rejectsNullReader() {
    DomainValidationException error =
        assertThrows(DomainValidationException.class, () -> new CsvStatementLineReader(null));
    assertEquals("reader must not be null", error.getMessage());
  }

  private static void assertRejected(String csv, String expectedMessage) {
    DomainValidationException error =
        assertThrows(
            DomainValidationException.class,
            () -> new CsvStatementLineReader(new StringReader(csv)));
    assertEquals(expectedMessage, error.getMessage());
  }

  private static final class ThrowingReader extends Reader {

    @Override
    public int read(char[] buffer, int offset, int length) throws IOException {
      throw new IOException("broken stream");
    }

    @Override
    public void close() {}
  }
}
