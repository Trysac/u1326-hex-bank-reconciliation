package io.github.trysac.hex_bank_reconciliation.adapters.out.csv;

import io.github.trysac.hex_bank_reconciliation.application.port.outbound.StatementLineReader;
import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.Money;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * A bounded CSV {@link StatementLineReader}. Each non-blank row is {@code reference,amount,date}
 * with an ISO-8601 date; rows are numbered 1..n in file order, blank rows do not consume a line
 * number.
 */
public final class CsvStatementLineReader implements StatementLineReader {

  /** The maximum number of statement lines one CSV input may contain. */
  public static final int MAX_LINES = 100_000;

  /** The maximum length of one CSV row. */
  public static final int MAX_LINE_LENGTH = 512;

  /** The maximum number of lines one read may return. */
  public static final int MAX_CHUNK_LINES = 10_000;

  private final List<StatementLine> lines;

  /**
   * Parses the whole CSV input eagerly, enforcing the row and size limits.
   *
   * @param reader the CSV source, never null
   * @throws DomainValidationException when the input is null, unreadable or malformed
   */
  public CsvStatementLineReader(Reader reader) {
    if (reader == null) {
      throw new DomainValidationException("reader must not be null");
    }
    this.lines = parse(reader);
  }

  private static List<StatementLine> parse(Reader reader) {
    List<StatementLine> parsed = new ArrayList<>();
    try (BufferedReader buffer = new BufferedReader(reader)) {
      long row = 0;
      String raw;
      while ((raw = buffer.readLine()) != null) {
        row++;
        if (raw.isBlank()) {
          continue;
        }
        if (raw.length() > MAX_LINE_LENGTH) {
          throw new DomainValidationException(
              "CSV row " + row + " exceeds the maximum length of " + MAX_LINE_LENGTH);
        }
        if (parsed.size() >= MAX_LINES) {
          throw new DomainValidationException(
              "CSV input exceeds the maximum of " + MAX_LINES + " lines");
        }
        parsed.add(parseRow(raw, parsed.size() + 1L, row));
      }
    } catch (IOException e) {
      throw new DomainValidationException("CSV input could not be read");
    }
    return List.copyOf(parsed);
  }

  private static StatementLine parseRow(String raw, long lineNumber, long row) {
    String[] fields = raw.split(",", -1);
    if (fields.length != 3) {
      throw new DomainValidationException("CSV row " + row + " must have exactly 3 fields");
    }
    Money amount;
    try {
      amount = Money.of(fields[1].trim());
    } catch (DomainValidationException e) {
      throw new DomainValidationException("CSV row " + row + " has an invalid amount");
    }
    LocalDate date;
    try {
      date = LocalDate.parse(fields[2].trim());
    } catch (DateTimeParseException e) {
      throw new DomainValidationException("CSV row " + row + " has an invalid date");
    }
    return new StatementLine(lineNumber, fields[0].trim(), amount, date);
  }

  /**
   * Reads the next chunk of lines.
   *
   * @param afterLineNumber returns only lines with a number strictly greater than this value
   * @param maxLines the maximum number of lines, between 1 and {@value #MAX_CHUNK_LINES}
   * @return the lines in ascending order, empty when the input is exhausted
   * @throws DomainValidationException when the arguments are out of range
   */
  @Override
  public List<StatementLine> read(long afterLineNumber, int maxLines) {
    if (afterLineNumber < 0 || maxLines < 1 || maxLines > MAX_CHUNK_LINES) {
      throw new DomainValidationException(
          "afterLineNumber must be non-negative and maxLines between 1 and " + MAX_CHUNK_LINES);
    }
    int from = (int) Math.min(afterLineNumber, lines.size());
    int to = (int) Math.min(afterLineNumber + maxLines, lines.size());
    return List.copyOf(lines.subList(from, to));
  }
}
