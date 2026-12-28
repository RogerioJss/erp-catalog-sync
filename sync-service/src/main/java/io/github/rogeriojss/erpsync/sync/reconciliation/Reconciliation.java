package io.github.rogeriojss.erpsync.sync.reconciliation;

import io.github.rogeriojss.erpsync.sync.SyncProperties;
import io.github.rogeriojss.erpsync.sync.catalog.Book;
import io.github.rogeriojss.erpsync.sync.catalog.BookWriter;
import io.github.rogeriojss.erpsync.sync.erp.ErpClient;
import io.github.rogeriojss.erpsync.sync.erp.ErpPage;
import io.github.rogeriojss.erpsync.sync.reconciliation.ReconciliationRepository.Started;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
class Reconciliation {

    private static final Logger log = LoggerFactory.getLogger(Reconciliation.class);

    private final ErpClient erp;
    private final BookWriter books;
    private final ReconciliationRepository reconciliations;
    private final SyncProperties properties;
    private final MeterRegistry metrics;

    Reconciliation(
            ErpClient erp,
            BookWriter books,
            ReconciliationRepository reconciliations,
            SyncProperties properties,
            MeterRegistry metrics) {
        this.erp = erp;
        this.books = books;
        this.reconciliations = reconciliations;
        this.properties = properties;
        this.metrics = metrics;
    }

    Optional<Long> run() {
        reconciliations.failStalled(properties.stalledAfter());
        Optional<Started> started = reconciliations.startIfNoneIsRunning();
        started.ifPresentOrElse(
                this::reconcileOrFail,
                () -> log.info("Another reconciliation is in progress, skipping this one"));
        return started.map(Started::id);
    }

    private void reconcileOrFail(Started reconciliation) {
        try {
            reconciliations.forgetBooksSeenBefore(reconciliation.id());
            correctBooks(reconciliation);
            deactivateMissingBooks(reconciliation);
        } catch (RuntimeException e) {
            finish(reconciliation, "FAILED", 0, 0);
            log.error("Reconciliation {} failed", reconciliation.id(), e);
        }
    }

    private void correctBooks(Started reconciliation) {
        String cursor = null;
        do {
            ErpPage page = erp.fetchPage(null, cursor);
            if (!page.items().isEmpty()) {
                correctPage(reconciliation, page.items());
            }
            cursor = page.nextCursor();
        } while (cursor != null);
    }

    private void correctPage(Started reconciliation, List<Book> page) {
        List<String> skus = page.stream().map(Book::sku).toList();
        try {
            int corrected = books.saveOrCorrect(page, reconciliation.startedAt());
            reconciliations.registerPage(reconciliation.id(), skus, corrected, 0);
        } catch (DataIntegrityViolationException e) {
            correctOneByOne(reconciliation, page, skus);
        }
    }

    private void correctOneByOne(Started reconciliation, List<Book> page, List<String> skus) {
        int corrected = 0;
        int rejected = 0;
        for (Book book : page) {
            try {
                corrected += books.saveOrCorrect(List.of(book), reconciliation.startedAt());
            } catch (DataIntegrityViolationException e) {
                rejected++;
                log.warn("Book {} is invalid in the ERP and was not corrected", book.sku());
            }
        }
        reconciliations.registerPage(reconciliation.id(), skus, corrected, rejected);
    }

    private void deactivateMissingBooks(Started reconciliation) {
        int active = reconciliations.countActiveBooks();
        int missing = reconciliations.countMissingBooks(reconciliation);
        if (missing * 100L > (long) active * properties.reconciliation().maxMissingPercent()) {
            finish(reconciliation, "BLOCKED", missing, 0);
            log.error("Reconciliation {} blocked: {} of {} books are missing in the ERP, none was deactivated",
                    reconciliation.id(), missing, active);
            return;
        }
        int deactivated = reconciliations.deactivateMissingBooks(reconciliation);
        finish(reconciliation, "COMPLETED", missing, deactivated);
        log.info("Reconciliation {} completed, {} books deactivated", reconciliation.id(), deactivated);
    }

    private void finish(Started reconciliation, String status, int missing, int deactivated) {
        reconciliations.finish(reconciliation.id(), status, missing, deactivated);
        metrics.counter("catalog.reconciliations", "status", status).increment();
    }
}
