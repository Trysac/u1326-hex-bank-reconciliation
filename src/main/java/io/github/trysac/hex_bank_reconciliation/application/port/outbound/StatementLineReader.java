package io.github.trysac.hex_bank_reconciliation.application.port.outbound;

import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import java.util.List;

/**
 * The outbound port that feeds statement lines into the application core, one bounded chunk at a
 * time.
 */
public interface StatementLineReader {

  /**
   * Reads the next chunk of statement lines.
   *
   * @param afterLineNumber returns only lines with a line number strictly greater than this value;
   * @param maxLines the maximum number of lines to return, between 1 and the reader's limit
   * @return the lines in ascending line-number order, at most {@code maxLines} entries; empty when
   */
  List<StatementLine> read(long afterLineNumber, int maxLines);
}
