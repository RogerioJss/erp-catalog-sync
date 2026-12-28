package io.github.rogeriojss.erpsync.sync.catalog;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class BookWriter {

    private static final int BATCH_SIZE = 500;
    private static final String UPSERT = """
            INSERT INTO book (sku, title, author, price, stock, source_updated_at)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (sku) DO UPDATE
            SET title = excluded.title,
                author = excluded.author,
                price = excluded.price,
                stock = excluded.stock,
                source_updated_at = excluded.source_updated_at,
                active = TRUE,
                synced_at = now()
            WHERE book.source_updated_at < excluded.source_updated_at
            """;
    private static final String UPSERT_OR_CORRECT = UPSERT + """
               OR (book.synced_at < ?
                   AND (book.title, book.author, book.price, book.stock, book.source_updated_at, book.active)
                       IS DISTINCT FROM
                       (excluded.title, excluded.author, excluded.price, excluded.stock,
                        excluded.source_updated_at, TRUE))
            """;

    private final JdbcTemplate jdbc;
    private final Counter savedBooks;

    public BookWriter(JdbcTemplate jdbc, MeterRegistry metrics) {
        this.jdbc = jdbc;
        this.savedBooks = metrics.counter("catalog.books.saved");
    }

    public void saveNewerVersions(List<Book> books) {
        save(UPSERT, books, null);
    }

    public int saveOrCorrect(List<Book> books, Instant readStartedAt) {
        return save(UPSERT_OR_CORRECT, books, readStartedAt.atOffset(ZoneOffset.UTC));
    }

    private int save(String sql, List<Book> books, OffsetDateTime readStartedAt) {
        List<Book> inLockOrder = books.stream().sorted(Comparator.comparing(Book::sku)).toList();
        int[][] changedRows = jdbc.batchUpdate(sql, inLockOrder, BATCH_SIZE, (statement, book) -> {
            statement.setString(1, book.sku());
            statement.setString(2, book.title());
            statement.setString(3, book.author());
            statement.setBigDecimal(4, book.price());
            statement.setInt(5, book.stock());
            statement.setObject(6, book.updatedAt().atOffset(ZoneOffset.UTC));
            if (readStartedAt != null) {
                statement.setObject(7, readStartedAt);
            }
        });
        int saved = Arrays.stream(changedRows).flatMapToInt(Arrays::stream).sum();
        savedBooks.increment(saved);
        return saved;
    }
}
