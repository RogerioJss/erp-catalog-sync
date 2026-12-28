package io.github.rogeriojss.erpsync.sync.query;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class HistoryController {

    private final SyncRunViewRepository runs;
    private final ReconciliationViewRepository reconciliations;

    HistoryController(SyncRunViewRepository runs, ReconciliationViewRepository reconciliations) {
        this.runs = runs;
        this.reconciliations = reconciliations;
    }

    @GetMapping("/sync-runs")
    List<SyncRunView> latestRuns() {
        return runs.findTop20ByOrderByIdDesc();
    }

    @GetMapping("/reconciliations")
    List<ReconciliationView> latestReconciliations() {
        return reconciliations.findTop20ByOrderByIdDesc();
    }
}
