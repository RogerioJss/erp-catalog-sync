package io.github.rogeriojss.erpsync.sync.ingestion;

import io.github.rogeriojss.erpsync.sync.catalog.Book;
import io.github.rogeriojss.erpsync.sync.catalog.BookWriter;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Component;

@Component
class BlockProcessor {

    private static final Logger log = LoggerFactory.getLogger(BlockProcessor.class);

    private final BlockApplier applier;
    private final BookWriter books;
    private final SyncRunRepository runs;
    private final FailedBlocks failedBlocks;

    BlockProcessor(BlockApplier applier, BookWriter books, SyncRunRepository runs, FailedBlocks failedBlocks) {
        this.applier = applier;
        this.books = books;
        this.runs = runs;
        this.failedBlocks = failedBlocks;
    }

    @Retryable(maxRetries = 3, delayString = "${sync.retry-delay}", multiplier = 2)
    void process(BookBlock block) {
        try {
            applier.apply(block);
        } catch (DataIntegrityViolationException e) {
            applyOneByOne(block);
        }
    }

    private void applyOneByOne(BookBlock block) {
        for (Book book : block.books()) {
            try {
                books.saveNewerVersions(List.of(book));
            } catch (DataIntegrityViolationException e) {
                log.warn("Book {} of run {} was rejected and sent to the failed queue", book.sku(), block.runId());
                failedBlocks.add(new BookBlock(block.runId(), block.number(), List.of(book)), e);
            }
        }
        runs.registerAppliedBlock(block.runId(), block.number());
    }
}
