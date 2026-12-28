package io.github.rogeriojss.erpsync.sync.ingestion;

import static io.github.rogeriojss.erpsync.sync.Books.NOON;
import static io.github.rogeriojss.erpsync.sync.Books.book;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.rogeriojss.erpsync.sync.IntegrationTest;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SyncMetricsTest extends IntegrationTest {

    @Autowired
    private MeterRegistry metrics;

    @Autowired
    private CatalogSync sync;

    @Autowired
    private FailedBlocks failedBlocks;

    @Test
    void measuresTheDurationTheAgeAndTheBooksOfARun() {
        double savedBefore = metrics.get("catalog.books.saved").counter().count();
        long runsBefore = metrics.get("sync.run.duration").timer().count();
        ERP.willReturnPage(null, book("BK-1", "10.00", NOON), book("BK-2", "20.00", NOON));

        sync.run();

        await().untilAsserted(
                () -> assertThat(metrics.get("sync.run.duration").timer().count()).isEqualTo(runsBefore + 1));
        assertThat(metrics.get("catalog.books.saved").counter().count()).isEqualTo(savedBefore + 2);
        assertThat(age()).isBetween(0.0, 30.0);
    }

    @Test
    void doesNotPretendToBeUpToDateBeforeTheFirstRun() {
        assertThat(age()).isNaN();
    }

    @Test
    void showsHowManyBlocksAreWaitingInTheFailedQueue() {
        failedBlocks.add(new BookBlock(1, 1, List.of()), new IllegalStateException("test"));

        await().untilAsserted(() -> assertThat(metrics.get("sync.failed.blocks").gauge().value()).isEqualTo(1));
    }

    private double age() {
        return metrics.get("sync.last.completed.age").gauge().value();
    }
}
