package io.github.rogeriojss.erpsync.sync.reconciliation;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class ReconciliationScheduler {

    private final Reconciliation reconciliation;

    ReconciliationScheduler(Reconciliation reconciliation) {
        this.reconciliation = reconciliation;
    }

    @Scheduled(cron = "${sync.reconciliation.cron}", zone = "America/Sao_Paulo")
    void reconcileCatalog() {
        reconciliation.run();
    }
}
