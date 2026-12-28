package io.github.rogeriojss.erpsync.sync.reconciliation;

import static io.github.rogeriojss.erpsync.sync.Books.NOON;
import static io.github.rogeriojss.erpsync.sync.Books.book;
import static io.github.rogeriojss.erpsync.sync.Books.bookWithoutPrice;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.rogeriojss.erpsync.sync.IntegrationTest;
import io.github.rogeriojss.erpsync.sync.catalog.Book;
import io.github.rogeriojss.erpsync.sync.catalog.BookWriter;
import io.github.rogeriojss.erpsync.sync.reconciliation.ReconciliationRepository.Started;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ReconciliationTest extends IntegrationTest {

    private static final Book FIRST = book("BK-1", "10.00", NOON);
    private static final Book SECOND = book("BK-2", "20.00", NOON);
    private static final Book THIRD = book("BK-3", "30.00", NOON);

    @Autowired
    private Reconciliation reconciliation;

    @Autowired
    private ReconciliationRepository reconciliations;

    @Autowired
    private BookWriter writer;

    @BeforeEach
    void saveThreeBooks() {
        writer.saveNewerVersions(List.of(FIRST, SECOND, THIRD));
    }

    @Test
    void correctsAChangeThatKeptTheSameDate() {
        ERP.willReturnPage("next", book("BK-1", "11.00", NOON), SECOND);
        ERP.willReturnPage(null, THIRD);

        Map<String, Object> result = reconcile();

        assertThat(priceOf("BK-1")).isEqualByComparingTo("11.00");
        assertThat(result).containsEntry("status", "COMPLETED")
                .containsEntry("books_read", 3)
                .containsEntry("books_corrected", 1);
        assertThat(ERP.queries()).containsExactly("size=500", "size=500&cursor=next");
    }

    @Test
    void correctsABookWhoseDateWentBackInTheErp() {
        ERP.willReturnPage(null, book("BK-1", "9.00", NOON.minusSeconds(60)), SECOND, THIRD);

        reconcile();

        assertThat(priceOf("BK-1")).isEqualByComparingTo("9.00");
    }

    @Test
    void doesNotUndoAChangeSavedWhileTheErpWasBeingRead() {
        Runnable newerVersionArrives =
                () -> writer.saveNewerVersions(List.of(book("BK-1", "15.00", NOON.plusSeconds(5))));
        ERP.willReturnPageAfter(newerVersionArrives, null, FIRST, SECOND, THIRD);

        reconcile();

        assertThat(priceOf("BK-1")).isEqualByComparingTo("15.00");
    }

    @Test
    void deactivatesABookThatDisappearedFromTheErp() {
        ERP.willReturnPage(null, FIRST, SECOND);

        Map<String, Object> result = reconcile();

        assertThat(activeBooks()).containsExactly("BK-1", "BK-2");
        assertThat(result).containsEntry("status", "COMPLETED").containsEntry("books_deactivated", 1);
    }

    @Test
    void doesNotDeactivateABookCreatedWhileTheErpWasBeingRead() {
        Runnable newBookArrives = () -> writer.saveNewerVersions(List.of(book("BK-4", "40.00", NOON.plusSeconds(5))));
        ERP.willReturnPageAfter(newBookArrives, null, FIRST, SECOND, THIRD);

        reconcile();

        assertThat(activeBooks()).contains("BK-4");
    }

    @Test
    void blocksInsteadOfDeactivatingWhenTooManyBooksDisappear() {
        ERP.willReturnPage(null, book("BK-1", "11.00", NOON));

        Map<String, Object> result = reconcile();

        assertThat(activeBooks()).containsExactly("BK-1", "BK-2", "BK-3");
        assertThat(result).containsEntry("status", "BLOCKED")
                .containsEntry("books_missing", 2)
                .containsEntry("books_deactivated", 0);
        assertThat(priceOf("BK-1")).isEqualByComparingTo("11.00");
    }

    @Test
    void reactivatesABookThatCameBack() {
        ERP.willReturnPage(null, FIRST, SECOND);
        reconcile();

        ERP.willReturnPage(null, FIRST, SECOND, THIRD);
        reconcile();

        assertThat(activeBooks()).containsExactly("BK-1", "BK-2", "BK-3");
    }

    @Test
    void correctsTheOthersWhenABookIsInvalid() {
        ERP.willReturnPage(null, book("BK-1", "11.00", NOON), bookWithoutPrice("BK-2", NOON), THIRD);

        Map<String, Object> result = reconcile();

        assertThat(priceOf("BK-1")).isEqualByComparingTo("11.00");
        assertThat(priceOf("BK-2")).isEqualByComparingTo("20.00");
        assertThat(activeBooks()).contains("BK-2");
        assertThat(result).containsEntry("books_corrected", 1).containsEntry("books_rejected", 1);
    }

    @Test
    void deactivatesNothingWhenTheErpFailsInTheMiddle() {
        ERP.willReturnPage("next", FIRST, SECOND);
        ERP.willFail(4);

        Map<String, Object> result = reconcile();

        assertThat(result).containsEntry("status", "FAILED");
        assertThat(activeBooks()).hasSize(3);
    }

    @Test
    void anAbandonedReconciliationCannotDeactivateBooks() {
        Started abandoned = reconciliations.startIfNoneIsRunning().orElseThrow();
        jdbc.sql("UPDATE reconciliation SET last_progress_at = now() - interval '4 minutes'").update();

        assertThat(reconciliations.startIfNoneIsRunning()).isEmpty();
        assertThat(reconciliations.failStalled(Duration.ofMinutes(3))).isEqualTo(1);
        assertThat(reconciliations.deactivateMissingBooks(abandoned)).isZero();
        assertThat(reconciliations.startIfNoneIsRunning()).isPresent();
    }

    private Map<String, Object> reconcile() {
        long id = reconciliation.run().orElseThrow();
        return jdbc.sql("SELECT * FROM reconciliation WHERE id = ?").param(id).query().singleRow();
    }

    private BigDecimal priceOf(String sku) {
        return jdbc.sql("SELECT price FROM book WHERE sku = ?").param(sku).query(BigDecimal.class).single();
    }

    private List<String> activeBooks() {
        return jdbc.sql("SELECT sku FROM book WHERE active ORDER BY sku").query(String.class).list();
    }
}
