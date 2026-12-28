package io.github.rogeriojss.erpsync.sync.ingestion;

import static io.github.rogeriojss.erpsync.sync.Books.NOON;
import static io.github.rogeriojss.erpsync.sync.Books.book;
import static io.github.rogeriojss.erpsync.sync.Books.bookWithoutPrice;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.rogeriojss.erpsync.sync.IntegrationTest;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;

class BlockFailureTest extends IntegrationTest {

    @Autowired
    private CatalogSync sync;

    @Autowired
    private FailedBlocks failedBlocks;

    @Autowired
    private RabbitTemplate rabbit;

    @AfterEach
    void restoreDatabase() {
        jdbc.sql("ALTER TABLE IF EXISTS book_offline RENAME TO book").update();
    }

    @Test
    void sendsOnlyTheInvalidBookToTheFailedQueue() {
        ERP.willReturnPage(null,
                book("BK-1", "10.00", NOON),
                bookWithoutPrice("BK-2", NOON),
                book("BK-3", "30.00", NOON));

        awaitStatus(sync.run().orElseThrow(), "COMPLETED");

        assertThat(countBooks()).isEqualTo(2);
        Message failed = rabbit.receive(BlockQueueConfig.FAILED_BLOCK_QUEUE, 2000);
        assertThat(new String(failed.getBody())).contains("BK-2").doesNotContain("BK-1", "BK-3");
        assertThat(failed.getMessageProperties().<String>getHeader(FailedBlocks.REASON_HEADER)).contains("price");
    }

    @Test
    void survivesAShortDatabaseFailure() throws InterruptedException {
        takeDatabaseOffline();
        ERP.willReturnPage(null, book("BK-1", "10.00", NOON));

        long runId = sync.run().orElseThrow();
        Thread.sleep(100);
        restoreDatabase();

        awaitStatus(runId, "COMPLETED");
        assertThat(countBooks()).isEqualTo(1);
        assertThat(waitingInFailedQueue()).isZero();
    }

    @Test
    void keepsTheBlockForReplayWhenTheRetriesRunOut() {
        takeDatabaseOffline();
        ERP.willReturnPage(null, book("BK-1", "10.00", NOON));

        awaitStatus(sync.run().orElseThrow(), "FAILED");
        await().untilAsserted(() -> assertThat(waitingInFailedQueue()).isEqualTo(1));
        restoreDatabase();

        assertThat(failedBlocks.replay()).isEqualTo(1);
        await().untilAsserted(() -> assertThat(countBooks()).isEqualTo(1));
        assertThat(waitingInFailedQueue()).isZero();
    }

    private void takeDatabaseOffline() {
        jdbc.sql("ALTER TABLE book RENAME TO book_offline").update();
    }

    private long waitingInFailedQueue() {
        return queues.getQueueInfo(BlockQueueConfig.FAILED_BLOCK_QUEUE).getMessageCount();
    }

    private void awaitStatus(long runId, String status) {
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(
                jdbc.sql("SELECT status FROM sync_run WHERE id = ?").param(runId).query(String.class).single())
                .isEqualTo(status));
    }
}
