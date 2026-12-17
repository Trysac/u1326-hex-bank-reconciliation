package io.github.trysac.hex_bank_reconciliation.domain.event;

import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.Difference;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import java.util.List;

/** A domain event raised by the reconciliation aggregate. The sealed hierarchy is exhaustive. */
public sealed interface DomainEvent
    permits DomainEvent.LineMatched, DomainEvent.DifferenceDetected {

  /**
   * A statement line was matched with one or more payments.
   *
   * @param line the matched statement line
   * @param payments the payments consumed by the match
   */
  record LineMatched(StatementLine line, List<BankPayment> payments) implements DomainEvent {

    /** Validates the event payload. */
    public LineMatched {
      if (line == null) {
        throw new DomainValidationException("matched line must not be null");
      }
      if (payments == null || payments.isEmpty()) {
        throw new DomainValidationException("matched payments must not be empty");
      }
      payments = List.copyOf(payments);
    }
  }

  /**
   * A reconciliation difference was detected.
   *
   * @param difference the detected difference
   */
  record DifferenceDetected(Difference difference) implements DomainEvent {

    /** Validates the event payload. */
    public DifferenceDetected {
      if (difference == null) {
        throw new DomainValidationException("detected difference must not be null");
      }
    }
  }
}
