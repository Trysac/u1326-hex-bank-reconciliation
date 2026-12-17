package io.github.trysac.hex_bank_reconciliation.adapters.out.batch;

import io.github.trysac.hex_bank_reconciliation.application.model.BatchOutcome;
import io.github.trysac.hex_bank_reconciliation.application.model.Checkpoint;
import io.github.trysac.hex_bank_reconciliation.application.port.inbound.Reconcile;
import io.github.trysac.hex_bank_reconciliation.application.port.outbound.CheckpointStore;
import io.github.trysac.hex_bank_reconciliation.application.port.outbound.StatementLineReader;
import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import io.github.trysac.hex_bank_reconciliation.domain.model.BankPayment;
import io.github.trysac.hex_bank_reconciliation.domain.model.Difference;
import io.github.trysac.hex_bank_reconciliation.domain.model.ReconciliationReport;
import io.github.trysac.hex_bank_reconciliation.domain.model.StatementLine;
import java.util.ArrayList;
import java.util.List;

/**
 * A plain chunked batch adapter. It processes statement lines in fixed chunks, commits a checkpoint
 * after every chunk, and resumes from the last committed line on the next run, so a failure never
 * reprocesses committed chunks and never skips lines.
 */
public final class CheckpointedBatchAdapter {

  /** The default chunk size: {@value} statement lines per commit. */
  public static final int DEFAULT_CHUNK_SIZE = 100;

  /** The largest supported chunk size. */
  public static final int MAX_CHUNK_SIZE = 10_000;

  private final StatementLineReader reader;
  private final CheckpointStore checkpointStore;
  private final Reconcile reconcile;
  private final String jobId;
  private final int chunkSize;

  /**
   * Creates the adapter with the default chunk size of {@value #DEFAULT_CHUNK_SIZE} lines.
   *
   * @param reader the statement line reader, never null
   * @param checkpointStore the checkpoint store, never null
   * @param reconcile the reconcile use case, never null
   * @param jobId the job identifier, non-blank, at most 64 characters
   */
  public CheckpointedBatchAdapter(
      StatementLineReader reader,
      CheckpointStore checkpointStore,
      Reconcile reconcile,
      String jobId) {
    this(reader, checkpointStore, reconcile, jobId, DEFAULT_CHUNK_SIZE);
  }

  /**
   * Creates the adapter.
   *
   * @param reader the statement line reader, never null
   * @param checkpointStore the checkpoint store, never null
   * @param reconcile the reconcile use case, never null
   * @param jobId the job identifier, non-blank, at most 64 characters
   * @param chunkSize the chunk size, between 1 and {@value #MAX_CHUNK_SIZE}
   * @throws DomainValidationException when an argument violates the contract
   */
  public CheckpointedBatchAdapter(
      StatementLineReader reader,
      CheckpointStore checkpointStore,
      Reconcile reconcile,
      String jobId,
      int chunkSize) {
    if (reader == null) {
      throw new DomainValidationException("statement line reader must not be null");
    }
    if (checkpointStore == null) {
      throw new DomainValidationException("checkpoint store must not be null");
    }
    if (reconcile == null) {
      throw new DomainValidationException("reconcile use case must not be null");
    }
    if (jobId == null || jobId.isBlank() || jobId.length() > 64) {
      throw new DomainValidationException(
          "job id must be a non-blank string of at most 64 characters");
    }
    if (chunkSize < 1 || chunkSize > MAX_CHUNK_SIZE) {
      throw new DomainValidationException("chunk size must be between 1 and " + MAX_CHUNK_SIZE);
    }
    this.reader = reader;
    this.checkpointStore = checkpointStore;
    this.reconcile = reconcile;
    this.jobId = jobId;
    this.chunkSize = chunkSize;
  }

  /**
   * Runs the job from the last committed checkpoint (or from the beginning when there is none) and
   * returns the outcome of this run.
   *
   * @param payments the ledger payments, never null
   * @return the outcome of this run, never null
   * @throws BatchAdapterException when a chunk or its checkpoint commit fails; the failed chunk is
   */
  public BatchOutcome run(List<BankPayment> payments) {
    if (payments == null) {
      throw new DomainValidationException("payments must not be null");
    }
    long lastCommitted = loadCheckpoint();
    long processed = 0;
    List<Difference> differences = new ArrayList<>();
    while (true) {
      List<StatementLine> chunk = readChunk(lastCommitted);
      if (chunk.isEmpty()) {
        break;
      }
      validateChunk(chunk, lastCommitted);
      ReconciliationReport report = reconcileChunk(chunk, payments);
      differences.addAll(report.differences());
      processed += chunk.size();
      lastCommitted = chunk.get(chunk.size() - 1).lineNumber();
      saveCheckpoint(lastCommitted);
    }
    return new BatchOutcome(processed, differences, lastCommitted);
  }

  private long loadCheckpoint() {
    try {
      return checkpointStore.load(jobId).map(Checkpoint::lastCommittedLineNumber).orElse(0L);
    } catch (RuntimeException e) {
      throw new BatchAdapterException("failed to load the checkpoint of job " + jobId, e);
    }
  }

  private List<StatementLine> readChunk(long after) {
    try {
      return reader.read(after, chunkSize);
    } catch (RuntimeException e) {
      throw new BatchAdapterException(
          "failed to read the chunk after line " + after + " of job " + jobId, e);
    }
  }

  private ReconciliationReport reconcileChunk(
      List<StatementLine> chunk, List<BankPayment> payments) {
    try {
      return reconcile.reconcile(chunk, payments);
    } catch (RuntimeException e) {
      throw new BatchAdapterException(
          "failed to reconcile the chunk starting at line " + chunk.get(0).lineNumber(), e);
    }
  }

  private void saveCheckpoint(long lastCommitted) {
    try {
      checkpointStore.save(new Checkpoint(jobId, lastCommitted));
    } catch (RuntimeException e) {
      throw new BatchAdapterException(
          "failed to commit the checkpoint at line " + lastCommitted + " of job " + jobId, e);
    }
  }

  private void validateChunk(List<StatementLine> chunk, long after) {
    if (chunk.size() > chunkSize) {
      throw new BatchAdapterException(
          "the reader returned " + chunk.size() + " lines, more than the chunk size " + chunkSize);
    }
    long previous = after;
    for (StatementLine line : chunk) {
      if (line.lineNumber() <= previous) {
        throw new BatchAdapterException(
            "the reader returned line " + line.lineNumber() + " out of order");
      }
      previous = line.lineNumber();
    }
  }
}
