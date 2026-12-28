package io.github.rogeriojss.erpsync.sync.ingestion;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class SyncRunRepository {

    private final JdbcClient jdbc;

    SyncRunRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<Instant> lastCompletedReadUntil() {
        return jdbc.sql("""
                        SELECT read_until FROM sync_run
                        WHERE status = 'COMPLETED' AND read_until IS NOT NULL
                        ORDER BY read_until DESC
                        LIMIT 1
                        """)
                .query((row, index) -> row.getObject("read_until", OffsetDateTime.class).toInstant())
                .optional();
    }

    Optional<Long> startIfNoneIsRunning(Instant changedSince) {
        return jdbc.sql("""
                        INSERT INTO sync_run (status, changed_since) VALUES ('RUNNING', :changedSince)
                        ON CONFLICT DO NOTHING
                        RETURNING id
                        """)
                .param("changedSince", toUtc(changedSince))
                .query(Long.class)
                .optional();
    }

    int failStalledRuns(Duration stalledAfter) {
        return jdbc.sql("""
                        UPDATE sync_run SET status = 'FAILED', finished_at = now()
                        WHERE status = 'RUNNING'
                          AND now() - make_interval(secs => :stalledSeconds) > GREATEST(
                              started_at,
                              (SELECT max(applied_at) FROM sync_run_block WHERE run_id = sync_run.id))
                        """)
                .param("stalledSeconds", stalledAfter.toSeconds())
                .update();
    }

    void finishReading(long runId, int blocksTotal, Instant readUntil) {
        jdbc.sql("UPDATE sync_run SET blocks_total = :blocksTotal, read_until = :readUntil WHERE id = :runId")
                .param("blocksTotal", blocksTotal)
                .param("readUntil", toUtc(readUntil))
                .param("runId", runId)
                .update();
    }

    void registerAppliedBlock(long runId, int blockNumber) {
        jdbc.sql("""
                        INSERT INTO sync_run_block (run_id, block_number) VALUES (:runId, :blockNumber)
                        ON CONFLICT DO NOTHING
                        """)
                .param("runId", runId)
                .param("blockNumber", blockNumber)
                .update();
    }

    Optional<Duration> completeIfAllBlocksApplied(long runId) {
        return jdbc.sql("""
                        UPDATE sync_run SET status = 'COMPLETED', finished_at = now()
                        WHERE id = :runId
                          AND status = 'RUNNING'
                          AND blocks_total = (SELECT count(*) FROM sync_run_block WHERE run_id = :runId)
                        RETURNING EXTRACT(EPOCH FROM finished_at - started_at) * 1000
                        """)
                .param("runId", runId)
                .query(Long.class)
                .optional()
                .map(Duration::ofMillis);
    }

    double secondsSinceLastCompletedRun() {
        return jdbc.sql("""
                        SELECT EXTRACT(EPOCH FROM now() - finished_at) FROM sync_run
                        WHERE status = 'COMPLETED'
                        ORDER BY finished_at DESC
                        LIMIT 1
                        """)
                .query(Double.class)
                .optional()
                .orElse(Double.NaN);
    }

    void fail(long runId) {
        jdbc.sql("UPDATE sync_run SET status = 'FAILED', finished_at = now() WHERE id = :runId AND status = 'RUNNING'")
                .param("runId", runId)
                .update();
    }

    private static OffsetDateTime toUtc(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}
