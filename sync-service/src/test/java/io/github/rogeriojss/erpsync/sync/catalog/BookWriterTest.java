package io.github.rogeriojss.erpsync.sync.catalog;

import static io.github.rogeriojss.erpsync.sync.Books.NOON;
import static io.github.rogeriojss.erpsync.sync.Books.book;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.rogeriojss.erpsync.sync.IntegrationTest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class BookWriterTest extends IntegrationTest {

    @Autowired
    private BookWriter writer;

    @Autowired
    private TransactionTemplate transaction;

    @Test
    void savesANewBookWithEveryField() {
        writer.saveNewerVersions(List.of(book("BK-1", "50.00", NOON)));

        Book saved = jdbc.sql("SELECT sku, title, author, price, stock, source_updated_at FROM book")
                .query((row, index) -> new Book(
                        row.getString(1), row.getString(2), row.getString(3), row.getBigDecimal(4), row.getInt(5),
                        row.getObject(6, OffsetDateTime.class).toInstant()))
                .single();
        assertThat(saved).isEqualTo(book("BK-1", "50.00", NOON));
    }

    @Test
    void replacesABookWithItsNewerVersion() {
        writer.saveNewerVersions(List.of(book("BK-1", "50.00", NOON)));
        writer.saveNewerVersions(List.of(book("BK-1", "45.00", NOON.plusMillis(1))));

        assertThat(countBooks()).isEqualTo(1);
        assertThat(priceOf("BK-1")).isEqualByComparingTo("45.00");
    }

    @Test
    void ignoresAnOlderVersionThatArrivesLate() {
        writer.saveNewerVersions(List.of(book("BK-1", "45.00", NOON.plusMillis(1))));
        writer.saveNewerVersions(List.of(book("BK-1", "50.00", NOON)));

        assertThat(priceOf("BK-1")).isEqualByComparingTo("45.00");
    }

    @Test
    void changesNothingWhenTheSameVersionIsRepeated() {
        writer.saveNewerVersions(List.of(book("BK-1", "50.00", NOON)));
        OffsetDateTime firstSync = syncedAt();
        writer.saveNewerVersions(List.of(book("BK-1", "50.00", NOON)));

        assertThat(countBooks()).isEqualTo(1);
        assertThat(syncedAt()).isEqualTo(firstSync);
    }

    @Test
    void doesNotDeadlockWhenTwoBlocksShareBooksInOppositeOrders() throws Exception {
        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < 10; round++) {
                List<Book> books = manyBooks(NOON.plusSeconds(round));
                List<Callable<Void>> tasks = List.of(save(books), save(books.reversed()));
                for (Future<Void> task : threads.invokeAll(tasks)) {
                    task.get();
                }
            }
        }

        assertThat(countBooks()).isEqualTo(300);
    }

    private Callable<Void> save(List<Book> books) {
        return () -> {
            transaction.executeWithoutResult(status -> writer.saveNewerVersions(books));
            return null;
        };
    }

    private static List<Book> manyBooks(Instant updatedAt) {
        return IntStream.range(0, 300).mapToObj(i -> book("BK-%03d".formatted(i), "50.00", updatedAt)).toList();
    }

    private BigDecimal priceOf(String sku) {
        return jdbc.sql("SELECT price FROM book WHERE sku = ?").param(sku).query(BigDecimal.class).single();
    }

    private OffsetDateTime syncedAt() {
        return jdbc.sql("SELECT synced_at FROM book").query(OffsetDateTime.class).single();
    }
}
