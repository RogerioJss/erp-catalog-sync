package io.github.rogeriojss.erpsync.sync.ingestion;

import static io.github.rogeriojss.erpsync.sync.Books.NOON;
import static io.github.rogeriojss.erpsync.sync.Books.book;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.rogeriojss.erpsync.sync.IntegrationTest;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CatalogSyncTest extends IntegrationTest {

    @Autowired
    private CatalogSync sync;

    @Autowired
    private BlockListener listener;

    @Autowired
    private SyncRunRepository runs;

    @Test
    void loadsTheWholeCatalogOnTheFirstRun() {
        ERP.willReturnPage("next", book("BK-1", "10.00", NOON), book("BK-2", "20.00", NOON.plusSeconds(1)));
        ERP.willReturnPage(null, book("BK-3", "30.00", NOON.plusSeconds(2)));

        awaitCompleted(sync.run());

        assertThat(countBooks()).isEqualTo(3);
        assertThat(ERP.queries()).containsExactly("size=500", "size=500&cursor=next");
        assertThat(runs.lastCompletedReadUntil()).contains(NOON.plusSeconds(2));
    }

    @Test
    void asksOnlyForWhatChangedSinceTheLastCompletedRun() {
        completeARunUntilNoon();

        ERP.willReturnPage(null, book("BK-1", "45.00", NOON.plusSeconds(9)));
        awaitCompleted(sync.run());

        assertThat(ERP.queries().getLast()).isEqualTo("size=500&updatedSince=" + NOON);
        assertThat(runs.lastCompletedReadUntil()).contains(NOON.plusSeconds(9));
    }

    @Test
    void startsAgainFromTheSamePointAfterAFailure() {
        completeARunUntilNoon();

        ERP.willReturnPage("next", book("BK-2", "20.00", NOON.plusSeconds(5)));
        ERP.willFail();
        long failed = sync.run();

        ERP.willReturnPage(null, book("BK-2", "20.00", NOON.plusSeconds(5)));
        awaitCompleted(sync.run());

        assertThat(statusOf(failed)).isEqualTo("FAILED");
        assertThat(ERP.queries().getLast()).isEqualTo("size=500&updatedSince=" + NOON);
        assertThat(countBooks()).isEqualTo(2);
    }

    @Test
    void completesWhenNothingChanged() {
        completeARunUntilNoon();

        ERP.willReturnPage(null);
        awaitCompleted(sync.run());

        assertThat(runs.lastCompletedReadUntil()).contains(NOON);
    }

    @Test
    void completesWhenTheLastBlocksFinishAtTheSameTime() throws Exception {
        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < 30; round++) {
                long runId = runs.start(null);
                runs.finishReading(runId, 2, NOON);

                List<Callable<Void>> tasks = List.of(receive(runId, 1), receive(runId, 2));
                for (Future<Void> task : threads.invokeAll(tasks)) {
                    task.get();
                }

                assertThat(statusOf(runId)).isEqualTo("COMPLETED");
            }
        }
    }

    private Callable<Void> receive(long runId, int blockNumber) {
        return () -> {
            listener.receive(new BookBlock(runId, blockNumber, List.of(book("BK-" + blockNumber, "10.00", NOON))));
            return null;
        };
    }

    private void completeARunUntilNoon() {
        ERP.willReturnPage(null, book("BK-1", "50.00", NOON));
        awaitCompleted(sync.run());
    }

    private void awaitCompleted(long runId) {
        await().atMost(Duration.ofSeconds(10))
                .pollInterval(Duration.ofMillis(50))
                .untilAsserted(() -> assertThat(statusOf(runId)).isEqualTo("COMPLETED"));
    }

    private String statusOf(long runId) {
        return jdbc.sql("SELECT status FROM sync_run WHERE id = ?").param(runId).query(String.class).single();
    }
}
