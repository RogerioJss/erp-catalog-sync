package io.github.rogeriojss.erpsync.sync.ingestion;

import static io.github.rogeriojss.erpsync.sync.Books.NOON;
import static io.github.rogeriojss.erpsync.sync.Books.book;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.rogeriojss.erpsync.sync.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

class AdminApiTest extends IntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void startsARunOnDemand() {
        ERP.willReturnPage(null, book("BK-1", "10.00", NOON));

        assertThat(mvc.post().uri("/admin/sync-runs")).hasStatusOk();

        await().untilAsserted(() -> assertThat(countBooks()).isEqualTo(1));
    }

    @Test
    void refusesToStartWhileAnotherRunIsInProgress() {
        jdbc.sql("INSERT INTO sync_run (status) VALUES ('RUNNING')").update();

        assertThat(mvc.post().uri("/admin/sync-runs")).hasStatus(409);
        assertThat(ERP.queries()).isEmpty();
    }

    @Test
    void refusesToReconcileWhileAnotherReconciliationIsInProgress() {
        jdbc.sql("INSERT INTO reconciliation (status) VALUES ('RUNNING')").update();

        assertThat(mvc.post().uri("/admin/reconciliations")).hasStatus(409);
        assertThat(ERP.queries()).isEmpty();
    }

    @Test
    void replaysNothingWhenTheFailedQueueIsEmpty() {
        assertThat(mvc.post().uri("/admin/failed-blocks/replay"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.replayed").isEqualTo(0);
    }
}
