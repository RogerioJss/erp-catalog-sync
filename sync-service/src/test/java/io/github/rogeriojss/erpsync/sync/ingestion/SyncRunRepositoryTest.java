package io.github.rogeriojss.erpsync.sync.ingestion;

import static io.github.rogeriojss.erpsync.sync.Books.NOON;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.rogeriojss.erpsync.sync.IntegrationTest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SyncRunRepositoryTest extends IntegrationTest {

    @Autowired
    private SyncRunRepository runs;

    @Test
    void completesOnlyWhenEveryBlockIsApplied() {
        long runId = start();
        runs.finishReading(runId, 2, NOON);

        runs.registerAppliedBlock(runId, 2);
        assertThat(runs.completeIfAllBlocksApplied(runId)).isEmpty();
        assertThat(runs.lastCompletedReadUntil()).isEmpty();

        runs.registerAppliedBlock(runId, 1);
        assertThat(runs.completeIfAllBlocksApplied(runId)).isPresent();
        assertThat(runs.lastCompletedReadUntil()).contains(NOON);
    }

    @Test
    void doesNotCountARedeliveredBlockTwice() {
        long runId = start();
        runs.finishReading(runId, 2, NOON);

        runs.registerAppliedBlock(runId, 1);
        runs.registerAppliedBlock(runId, 1);

        assertThat(runs.completeIfAllBlocksApplied(runId)).isEmpty();
    }

    @Test
    void doesNotCompleteWhileTheErpIsStillBeingRead() {
        long runId = start();
        runs.registerAppliedBlock(runId, 1);

        assertThat(runs.completeIfAllBlocksApplied(runId)).isEmpty();
    }

    @Test
    void doesNotCompleteAFailedRun() {
        long runId = start();
        runs.finishReading(runId, 1, NOON);
        runs.registerAppliedBlock(runId, 1);
        runs.fail(runId);

        assertThat(runs.completeIfAllBlocksApplied(runId)).isEmpty();
        assertThat(runs.lastCompletedReadUntil()).isEmpty();
    }

    @Test
    void allowsOnlyOneRunAtATimeEvenWhenTwoCopiesStartTogether() throws Exception {
        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < 20; round++) {
                Callable<Optional<Long>> start = () -> runs.startIfNoneIsRunning(null);
                List<Long> started = new ArrayList<>();
                for (Future<Optional<Long>> attempt : threads.invokeAll(List.of(start, start))) {
                    attempt.get().ifPresent(started::add);
                }

                assertThat(started).hasSize(1);
                runs.fail(started.getFirst());
            }
        }
    }

    @Test
    void failsARunThatStoppedMakingProgress() {
        long runId = start();
        runs.registerAppliedBlock(runId, 1);
        moveToThePast(runId, "10 minutes", "4 minutes");

        assertThat(runs.failStalledRuns(Duration.ofMinutes(3))).isEqualTo(1);
        assertThat(runs.startIfNoneIsRunning(null)).isPresent();
    }

    @Test
    void failsARunThatDiedBeforeTheFirstBlock() {
        long runId = start();
        moveToThePast(runId, "4 minutes", "0 minutes");

        assertThat(runs.failStalledRuns(Duration.ofMinutes(3))).isEqualTo(1);
    }

    @Test
    void keepsALongRunThatIsStillMakingProgress() {
        long runId = start();
        runs.registerAppliedBlock(runId, 1);
        moveToThePast(runId, "10 minutes", "1 minute");

        assertThat(runs.failStalledRuns(Duration.ofMinutes(3))).isZero();
    }

    private long start() {
        return runs.startIfNoneIsRunning(null).orElseThrow();
    }

    private void moveToThePast(long runId, String startedAgo, String lastBlockAgo) {
        jdbc.sql("UPDATE sync_run SET started_at = now() - ?::interval WHERE id = ?")
                .params(startedAgo, runId)
                .update();
        jdbc.sql("UPDATE sync_run_block SET applied_at = now() - ?::interval WHERE run_id = ?")
                .params(lastBlockAgo, runId)
                .update();
    }
}
