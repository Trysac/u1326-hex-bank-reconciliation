package io.github.trysac.hex_bank_reconciliation.adapters.out.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_bank_reconciliation.application.model.BatchOutcome;
import io.github.trysac.hex_bank_reconciliation.application.model.Checkpoint;
import io.github.trysac.hex_bank_reconciliation.application.port.inbound.Reconcile;
import io.github.trysac.hex_bank_reconciliation.application.port.outbound.CheckpointStore;
import io.github.trysac.hex_bank_reconciliation.application.port.outbound.StatementLineReader;
import io.github.trysac.hex_bank_reconciliation.application.usecase.ReconcileUseCase;
import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.Difference;
import io.github.trysac.hex_bank_reconciliation.domain.model.Money;
import io.github.trysac.hex_bank_reconciliation.domain.model.ReconciliationReport;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import io.github.trysac.hex_bank_reconciliation.domain.policy.ExactMatch;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Tests of the chunked batch adapter: chunks of 100 lines, a checkpoint per commit, and a resume
 * from line 401 after a failure injected at line 450, with every line processed exactly once.
 */
class CheckpointedBatchAdapterTest {

  private static final LocalDate DATE = LocalDate.of(2025, 4, 1);

  @Test
  void commitsChunksOf100AndResumesAtLine401AfterAFailureAtLine450() {
    List<StatementLine> allLines = new ArrayList<>();
    List<BankPayment> payments = new ArrayList<>();
    for (int i = 1; i <= 1000; i++) {
      String reference = "L" + i;
      Money amount = new Money(BigDecimal.valueOf(10000 + i, 2));
      allLines.add(new StatementLine(i, reference, amount, DATE));
      payments.add(new BankPayment(reference, amount, DATE));
    }
    RecordingReader reader = new RecordingReader(allLines, 450);
    RecordingStore store = new RecordingStore();
    RecordingReconcile reconcile = new RecordingReconcile();
    CheckpointedBatchAdapter batch =
        new CheckpointedBatchAdapter(reader, store, reconcile, "job-1");

    BatchAdapterException failure =
        assertThrows(BatchAdapterException.class, () -> batch.run(payments));
    assertEquals("BATCH_FAILURE", failure.getCode());
    assertTrue(failure.getCause().getMessage().contains("450"));
    assertEquals(List.of(100L, 200L, 300L, 400L), store.savedLines);
    assertEquals(400, reconcile.seenLines.size());
    assertTrue(reconcile.chunkSizes.stream().allMatch(size -> size == 100));

    BatchOutcome outcome = batch.run(payments);

    assertEquals(600, outcome.linesProcessed());
    assertEquals(1000, outcome.lastCommittedLineNumber());
    assertEquals(401, reconcile.seenLines.get(400));
    assertEquals(1000, reconcile.seenLines.size());
    Set<Long> unique = new HashSet<>(reconcile.seenLines);
    assertEquals(reconcile.seenLines.size(), unique.size(), "no line may be reprocessed");
    for (long lineNumber = 1; lineNumber <= 1000; lineNumber++) {
      assertTrue(unique.contains(lineNumber), "no line may be skipped: " + lineNumber);
    }
    assertFalse(store.savedLines.isEmpty());
    assertEquals(1000L, store.savedLines.get(store.savedLines.size() - 1));
  }

  @Test
  void processesAllLinesInOneRunWithoutFailures() {
    List<StatementLine> lines = new ArrayList<>();
    List<BankPayment> payments = new ArrayList<>();
    for (int i = 1; i <= 250; i++) {
      String reference = "L" + i;
      Money amount = new Money(BigDecimal.valueOf(10000 + i, 2));
      lines.add(new StatementLine(i, reference, amount, DATE));
      payments.add(new BankPayment(reference, amount, DATE));
    }
    RecordingReconcile reconcile = new RecordingReconcile();
    CheckpointedBatchAdapter batch =
        new CheckpointedBatchAdapter(
            new RecordingReader(lines, 0), new RecordingStore(), reconcile, "job-2", 100);
    BatchOutcome outcome = batch.run(payments);
    assertEquals(250, outcome.linesProcessed());
    assertEquals(250, outcome.lastCommittedLineNumber());
    assertEquals(List.of(100, 100, 50), reconcile.chunkSizes);
    // Every chunk is reconciled against the whole payment list, and the domain reports
    // unconsumed payments as leftover MissingEntry differences, so the payments outside each
    // chunk surface as missing: 150 after chunk 1, 150 after chunk 2 and 200 after chunk 3.
    assertEquals(500, outcome.differences().size());
    for (Difference difference : outcome.differences()) {
      assertInstanceOf(Difference.MissingEntry.class, difference);
    }
  }

  @Test
  void anEmptyReaderCommitsNothing() {
    RecordingStore store = new RecordingStore();
    CheckpointedBatchAdapter batch =
        new CheckpointedBatchAdapter(
            new RecordingReader(List.of(), 0), store, new RecordingReconcile(), "job-3");
    BatchOutcome outcome = batch.run(List.of());
    assertEquals(0, outcome.linesProcessed());
    assertEquals(0, outcome.lastCommittedLineNumber());
    assertTrue(store.savedLines.isEmpty());
  }

  @Test
  void wrapsStoreFailures() {
    CheckpointStore broken =
        new CheckpointStore() {
          @Override
          public void save(Checkpoint checkpoint) {
            throw new IllegalStateException("store down");
          }

          @Override
          public Optional<Checkpoint> load(String jobId) {
            return Optional.empty();
          }
        };
    StatementLine line = new StatementLine(1, "L1", Money.of("1.00"), DATE);
    CheckpointedBatchAdapter batch =
        new CheckpointedBatchAdapter(
            new RecordingReader(List.of(line), 0), broken, new RecordingReconcile(), "job-4");
    BatchAdapterException error =
        assertThrows(BatchAdapterException.class, () -> batch.run(List.of()));
    assertTrue(error.getMessage().contains("checkpoint"));
  }

  @Test
  void rejectsOutOfOrderAndOversizedChunks() {
    StatementLine line = new StatementLine(1, "L1", Money.of("1.00"), DATE);
    StatementLine repeated = new StatementLine(1, "L1", Money.of("1.00"), DATE);
    CheckpointedBatchAdapter outOfOrder =
        new CheckpointedBatchAdapter(
            new FixedReader(List.of(line, repeated)),
            new RecordingStore(),
            new RecordingReconcile(),
            "job-5");
    assertThrows(BatchAdapterException.class, () -> outOfOrder.run(List.of()));

    List<StatementLine> oversized = new ArrayList<>();
    for (int i = 1; i <= 101; i++) {
      oversized.add(new StatementLine(i, "L" + i, Money.of("1.00"), DATE));
    }
    CheckpointedBatchAdapter tooBig =
        new CheckpointedBatchAdapter(
            new FixedReader(oversized), new RecordingStore(), new RecordingReconcile(), "job-6");
    assertThrows(BatchAdapterException.class, () -> tooBig.run(List.of()));
  }

  @Test
  void rejectsInvalidConstructorArguments() {
    StatementLine line = new StatementLine(1, "L1", Money.of("1.00"), DATE);
    RecordingReader reader = new RecordingReader(List.of(line), 0);
    RecordingStore store = new RecordingStore();
    RecordingReconcile reconcile = new RecordingReconcile();
    assertThrows(
        DomainValidationException.class,
        () -> new CheckpointedBatchAdapter(null, store, reconcile, "job"));
    assertThrows(
        DomainValidationException.class,
        () -> new CheckpointedBatchAdapter(reader, null, reconcile, "job"));
    assertThrows(
        DomainValidationException.class,
        () -> new CheckpointedBatchAdapter(reader, store, null, "job"));
    assertThrows(
        DomainValidationException.class,
        () -> new CheckpointedBatchAdapter(reader, store, reconcile, " "));
    assertThrows(
        DomainValidationException.class,
        () -> new CheckpointedBatchAdapter(reader, store, reconcile, "job", 0));
    assertThrows(
        DomainValidationException.class,
        () -> new CheckpointedBatchAdapter(reader, store, reconcile, "job", 10_001));
    assertThrows(
        DomainValidationException.class,
        () -> new CheckpointedBatchAdapter(reader, store, reconcile, "job").run(null));
  }

  private static final class RecordingReader implements StatementLineReader {

    private final List<StatementLine> lines;
    private final long failAtLine;
    private boolean failOnce;

    RecordingReader(List<StatementLine> lines, long failAtLine) {
      this.lines = List.copyOf(lines);
      this.failAtLine = failAtLine;
      this.failOnce = failAtLine > 0;
    }

    @Override
    public List<StatementLine> read(long afterLineNumber, int maxLines) {
      if (failOnce && afterLineNumber < failAtLine && afterLineNumber + maxLines >= failAtLine) {
        failOnce = false;
        throw new IllegalStateException("injected failure at line " + failAtLine);
      }
      int from = (int) Math.min(Math.max(afterLineNumber, 0), lines.size());
      int to = (int) Math.min(afterLineNumber + maxLines, lines.size());
      return List.copyOf(lines.subList(from, to));
    }
  }

  private static final class FixedReader implements StatementLineReader {

    private final List<StatementLine> lines;

    FixedReader(List<StatementLine> lines) {
      this.lines = List.copyOf(lines);
    }

    @Override
    public List<StatementLine> read(long afterLineNumber, int maxLines) {
      return lines;
    }
  }

  private static final class RecordingStore implements CheckpointStore {

    private final List<Long> savedLines = new ArrayList<>();

    @Override
    public void save(Checkpoint checkpoint) {
      savedLines.add(checkpoint.lastCommittedLineNumber());
    }

    @Override
    public Optional<Checkpoint> load(String jobId) {
      if (savedLines.isEmpty()) {
        return Optional.empty();
      }
      return Optional.of(new Checkpoint(jobId, savedLines.get(savedLines.size() - 1)));
    }
  }

  private static final class RecordingReconcile implements Reconcile {

    private final Reconcile delegate = new ReconcileUseCase(new ExactMatch());
    private final List<Long> seenLines = new ArrayList<>();
    private final List<Integer> chunkSizes = new ArrayList<>();

    @Override
    public ReconciliationReport reconcile(List<StatementLine> lines, List<BankPayment> payments) {
      for (StatementLine line : lines) {
        seenLines.add(line.lineNumber());
      }
      chunkSizes.add(lines.size());
      return delegate.reconcile(lines, payments);
    }
  }
}
