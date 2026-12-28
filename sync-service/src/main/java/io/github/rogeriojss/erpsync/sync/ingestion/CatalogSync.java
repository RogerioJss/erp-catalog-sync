package io.github.rogeriojss.erpsync.sync.ingestion;

import io.github.rogeriojss.erpsync.sync.SyncProperties;
import io.github.rogeriojss.erpsync.sync.erp.ErpClient;
import io.github.rogeriojss.erpsync.sync.erp.ErpPage;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class CatalogSync {

    private static final Logger log = LoggerFactory.getLogger(CatalogSync.class);

    private final ErpClient erp;
    private final BlockPublisher publisher;
    private final SyncRunRepository runs;
    private final RunFinisher finisher;
    private final SyncProperties properties;

    CatalogSync(
            ErpClient erp,
            BlockPublisher publisher,
            SyncRunRepository runs,
            RunFinisher finisher,
            SyncProperties properties) {
        this.erp = erp;
        this.publisher = publisher;
        this.runs = runs;
        this.finisher = finisher;
        this.properties = properties;
    }

    Optional<Long> run() {
        if (runs.failStalledRuns(properties.stalledAfter()) > 0) {
            log.warn("A stalled run was marked as failed");
        }
        Instant changedSince = runs.lastCompletedReadUntil().orElse(null);
        Optional<Long> runId = runs.startIfNoneIsRunning(changedSince);
        runId.ifPresentOrElse(
                id -> readAndPublishOrFail(id, changedSince),
                () -> log.info("Another run is in progress, skipping this one"));
        return runId;
    }

    private void readAndPublishOrFail(long runId, Instant changedSince) {
        try {
            readAndPublish(runId, changedSince);
        } catch (RuntimeException e) {
            runs.fail(runId);
            log.error("Run {} failed, the next one starts again from {}", runId, changedSince, e);
        }
    }

    private void readAndPublish(long runId, Instant changedSince) {
        Instant readUntil = changedSince;
        String cursor = null;
        int blocks = 0;
        int books = 0;
        do {
            ErpPage page = erp.fetchPage(changedSince, cursor);
            if (!page.items().isEmpty()) {
                blocks++;
                books += page.items().size();
                publisher.publish(new BookBlock(runId, blocks, page.items()));
                readUntil = page.items().getLast().updatedAt();
            }
            cursor = page.nextCursor();
        } while (cursor != null);

        runs.finishReading(runId, blocks, readUntil);
        log.info("Run {} read {} books in {} blocks, changed since {}", runId, books, blocks, changedSince);
        finisher.finishIfAllBlocksApplied(runId);
    }
}
