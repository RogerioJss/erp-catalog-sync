package io.github.rogeriojss.erpsync.sync.ingestion;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class SyncScheduler {

    private final CatalogSync sync;

    SyncScheduler(CatalogSync sync) {
        this.sync = sync;
    }

    @Scheduled(initialDelayString = "${sync.initial-delay}", fixedDelayString = "${sync.interval}")
    void syncCatalog() {
        sync.run();
    }
}
