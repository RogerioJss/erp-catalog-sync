package io.github.rogeriojss.erpsync.sync.ingestion;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/admin/sync-runs")
class SyncRunController {

    record StartedRun(long id) {
    }

    private final CatalogSync sync;

    SyncRunController(CatalogSync sync) {
        this.sync = sync;
    }

    @PostMapping
    StartedRun run() {
        return sync.run()
                .map(StartedRun::new)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Another run is in progress"));
    }
}
