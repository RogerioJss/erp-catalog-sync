package io.github.rogeriojss.erpsync.sync.ingestion;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class RunFinisher {

    private static final Logger log = LoggerFactory.getLogger(RunFinisher.class);

    private final SyncRunRepository runs;
    private final Timer runDuration;

    RunFinisher(SyncRunRepository runs, MeterRegistry metrics) {
        this.runs = runs;
        this.runDuration = metrics.timer("sync.run.duration");
    }

    void finishIfAllBlocksApplied(long runId) {
        runs.completeIfAllBlocksApplied(runId).ifPresent(duration -> {
            runDuration.record(duration);
            log.info("Run {} completed in {} ms", runId, duration.toMillis());
        });
    }
}
