package io.github.rogeriojss.erpsync.sync.ingestion;

import io.github.rogeriojss.erpsync.sync.catalog.BookWriter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class BlockApplier {

    private final BookWriter books;
    private final SyncRunRepository runs;

    BlockApplier(BookWriter books, SyncRunRepository runs) {
        this.books = books;
        this.runs = runs;
    }

    @Transactional
    void apply(BookBlock block) {
        books.saveNewerVersions(block.books());
        runs.registerAppliedBlock(block.runId(), block.number());
    }
}
