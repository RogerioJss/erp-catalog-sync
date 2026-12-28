package io.github.rogeriojss.erpsync.sync.reconciliation;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class ReconciliationRepository {

    record Started(long id, Instant startedAt) {
    }

    private final JdbcClient jdbc;
    private final JdbcTemplate batch;

    ReconciliationRepository(JdbcClient jdbc, JdbcTemplate batch) {
        this.jdbc = jdbc;
        this.batch = batch;
    }

    Optional<Started> startIfNoneIsRunning() {
        return jdbc.sql("""
                        INSERT INTO reconciliation (status) VALUES ('RUNNING')
                        ON CONFLICT DO NOTHING
                        RETURNING id, started_at
                        """)
                .query((row, index) -> new Started(
                        row.getLong("id"), row.getObject("started_at", OffsetDateTime.class).toInstant()))
                .optional();
    }

    int failStalled(Duration stalledAfter) {
        return jdbc.sql("""
                        UPDATE reconciliation SET status = 'FAILED', finished_at = now()
                        WHERE status = 'RUNNING'
                          AND last_progress_at < now() - make_interval(secs => :stalledSeconds)
                        """)
                .param("stalledSeconds", stalledAfter.toSeconds())
                .update();
    }

    void forgetBooksSeenBefore(long id) {
        jdbc.sql("DELETE FROM reconciliation_seen_book WHERE reconciliation_id < :id").param("id", id).update();
    }

    void registerPage(long id, List<String> skus, int corrected, int rejected) {
        batch.batchUpdate(
                "INSERT INTO reconciliation_seen_book (reconciliation_id, sku) VALUES (?, ?) ON CONFLICT DO NOTHING",
                skus, skus.size(), (statement, sku) -> {
                    statement.setLong(1, id);
                    statement.setString(2, sku);
                });
        jdbc.sql("""
                        UPDATE reconciliation
                        SET books_read = books_read + :read,
                            books_corrected = books_corrected + :corrected,
                            books_rejected = books_rejected + :rejected,
                            last_progress_at = now()
                        WHERE id = :id
                        """)
                .param("read", skus.size())
                .param("corrected", corrected)
                .param("rejected", rejected)
                .param("id", id)
                .update();
    }

    int countActiveBooks() {
        return jdbc.sql("SELECT count(*) FROM book WHERE active").query(Integer.class).single();
    }

    int countMissingBooks(Started reconciliation) {
        return jdbc.sql("""
                        SELECT count(*) FROM book
                        WHERE active
                          AND synced_at < :startedAt
                          AND NOT EXISTS (SELECT 1 FROM reconciliation_seen_book seen
                                          WHERE seen.reconciliation_id = :id AND seen.sku = book.sku)
                        """)
                .param("startedAt", reconciliation.startedAt().atOffset(ZoneOffset.UTC))
                .param("id", reconciliation.id())
                .query(Integer.class)
                .single();
    }

    int deactivateMissingBooks(Started reconciliation) {
        return jdbc.sql("""
                        UPDATE book SET active = FALSE, synced_at = now()
                        WHERE active
                          AND synced_at < :startedAt
                          AND NOT EXISTS (SELECT 1 FROM reconciliation_seen_book seen
                                          WHERE seen.reconciliation_id = :id AND seen.sku = book.sku)
                          AND EXISTS (SELECT 1 FROM reconciliation WHERE id = :id AND status = 'RUNNING')
                        """)
                .param("startedAt", reconciliation.startedAt().atOffset(ZoneOffset.UTC))
                .param("id", reconciliation.id())
                .update();
    }

    void finish(long id, String status, int missing, int deactivated) {
        jdbc.sql("""
                        UPDATE reconciliation
                        SET status = :status, finished_at = now(),
                            books_missing = :missing, books_deactivated = :deactivated
                        WHERE id = :id AND status = 'RUNNING'
                        """)
                .param("status", status)
                .param("missing", missing)
                .param("deactivated", deactivated)
                .param("id", id)
                .update();
    }
}
