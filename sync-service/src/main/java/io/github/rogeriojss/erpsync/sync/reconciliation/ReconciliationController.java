package io.github.rogeriojss.erpsync.sync.reconciliation;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/admin/reconciliations")
class ReconciliationController {

    record StartedReconciliation(long id) {
    }

    private final Reconciliation reconciliation;

    ReconciliationController(Reconciliation reconciliation) {
        this.reconciliation = reconciliation;
    }

    @PostMapping
    StartedReconciliation run() {
        return reconciliation.run()
                .map(StartedReconciliation::new)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "Another reconciliation is in progress"));
    }
}
