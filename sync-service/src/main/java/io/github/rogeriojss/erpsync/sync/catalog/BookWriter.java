package io.github.rogeriojss.erpsync.sync.catalog;

import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class BookWriter {

    private static final int BATCH_SIZE = 500;
    private static final String SAVE_IF_NEWER = """
            INSERT INTO book (sku, title, author, price, stock, source_updated_at)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (sku) DO UPDATE
            SET title = excluded.title,
                author = excluded.author,
                price = excluded.price,
                stock = excluded.stock,
                source_updated_at = excluded.source_updated_at,
                synced_at = now()
            WHERE book.source_updated_at < excluded.source_updated_at
            """;

    private final JdbcTemplate jdbc;

    public BookWriter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void saveNewerVersions(List<Book> books) {
        List<Book> inLockOrder = books.stream().sorted(Comparator.comparing(Book::sku)).toList();
        jdbc.batchUpdate(SAVE_IF_NEWER, inLockOrder, BATCH_SIZE, (statement, book) -> {
            statement.setString(1, book.sku());
            statement.setString(2, book.title());
            statement.setString(3, book.author());
            statement.setBigDecimal(4, book.price());
            statement.setInt(5, book.stock());
            statement.setObject(6, book.updatedAt().atOffset(ZoneOffset.UTC));
        });
    }
}
