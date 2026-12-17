package io.github.trysac.hex_bank_reconciliation.adapters.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_bank_reconciliation.application.model.Checkpoint;
import io.github.trysac.hex_bank_reconciliation.domain.DomainValidationException;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Tests of the in-memory checkpoint store, including its eviction policy. */
class InMemoryCheckpointStoreTest {

  @Test
  void savesAndLoadsTheLatestCheckpointPerJob() {
    InMemoryCheckpointStore store = new InMemoryCheckpointStore();
    store.save(new Checkpoint("job", 100));
    store.save(new Checkpoint("job", 400));
    Optional<Checkpoint> loaded = store.load("job");
    assertEquals(400, loaded.orElseThrow().lastCommittedLineNumber());
    assertEquals("job", loaded.orElseThrow().jobId());
  }

  @Test
  void returnsEmptyForAnUnknownJob() {
    InMemoryCheckpointStore store = new InMemoryCheckpointStore();
    assertTrue(store.load("unknown").isEmpty());
  }

  @Test
  void evictsTheOldestJobWhenTheEntryCapIsReached() {
    InMemoryCheckpointStore store = new InMemoryCheckpointStore();
    for (int i = 0; i <= InMemoryCheckpointStore.MAX_ENTRIES; i++) {
      store.save(new Checkpoint("job-" + i, i));
    }
    assertTrue(store.load("job-0").isEmpty());
    assertEquals(1, store.load("job-1").orElseThrow().lastCommittedLineNumber());
    assertEquals(
        InMemoryCheckpointStore.MAX_ENTRIES,
        store
            .load("job-" + InMemoryCheckpointStore.MAX_ENTRIES)
            .orElseThrow()
            .lastCommittedLineNumber());
  }

  @Test
  void rejectsInvalidArguments() {
    InMemoryCheckpointStore store = new InMemoryCheckpointStore();
    DomainValidationException saveError =
        assertThrows(DomainValidationException.class, () -> store.save(null));
    assertEquals("checkpoint must not be null", saveError.getMessage());
    DomainValidationException loadError =
        assertThrows(DomainValidationException.class, () -> store.load(" "));
    assertEquals("job id must not be blank", loadError.getMessage());
  }
}
