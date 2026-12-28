package io.github.rogeriojss.erpsync.sync.ingestion;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class CatalogSync {

    private static final Logger log = LoggerFactory.getLogger(CatalogSync.class);

    private final ErpClient erp;
    private final BlockPublisher publisher;
    private final SyncRunRepository runs;

    CatalogSync(ErpClient erp, BlockPublisher publisher, SyncRunRepository runs) {
        this.erp = erp;
        this.publisher = publisher;
        this.runs = runs;
    }

    long run() {
        Instant changedSince = runs.lastCompletedReadUntil().orElse(null);
        long runId = runs.start(changedSince);
        try {
            readAndPublish(runId, changedSince);
        } catch (RuntimeException e) {
            runs.fail(runId);
            log.error("Run {} failed, the next one starts again from {}", runId, changedSince, e);
        }
        return runId;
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
        if (runs.completeIfAllBlocksApplied(runId)) {
            log.info("Run {} completed", runId);
        }
    }
}
