package io.github.rogeriojss.erpsync.sync.ingestion;

import static io.github.rogeriojss.erpsync.sync.Books.NOON;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.rogeriojss.erpsync.sync.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SyncRunRepositoryTest extends IntegrationTest {

    @Autowired
    private SyncRunRepository runs;

    @Test
    void completesOnlyWhenEveryBlockIsApplied() {
        long runId = runs.start(null);
        runs.finishReading(runId, 2, NOON);

        runs.registerAppliedBlock(runId, 2);
        assertThat(runs.completeIfAllBlocksApplied(runId)).isFalse();
        assertThat(runs.lastCompletedReadUntil()).isEmpty();

        runs.registerAppliedBlock(runId, 1);
        assertThat(runs.completeIfAllBlocksApplied(runId)).isTrue();
        assertThat(runs.lastCompletedReadUntil()).contains(NOON);
    }

    @Test
    void doesNotCountARedeliveredBlockTwice() {
        long runId = runs.start(null);
        runs.finishReading(runId, 2, NOON);

        runs.registerAppliedBlock(runId, 1);
        runs.registerAppliedBlock(runId, 1);

        assertThat(runs.completeIfAllBlocksApplied(runId)).isFalse();
    }

    @Test
    void doesNotCompleteWhileTheErpIsStillBeingRead() {
        long runId = runs.start(null);
        runs.registerAppliedBlock(runId, 1);

        assertThat(runs.completeIfAllBlocksApplied(runId)).isFalse();
    }

    @Test
    void doesNotCompleteAFailedRun() {
        long runId = runs.start(null);
        runs.finishReading(runId, 1, NOON);
        runs.registerAppliedBlock(runId, 1);
        runs.fail(runId);

        assertThat(runs.completeIfAllBlocksApplied(runId)).isFalse();
        assertThat(runs.lastCompletedReadUntil()).isEmpty();
    }

    @Test
    void neverMovesBackWhenAnOlderRunCompletesLater() {
        long older = runs.start(null);
        long newer = runs.start(null);
        runs.finishReading(newer, 0, NOON.plusSeconds(60));
        runs.completeIfAllBlocksApplied(newer);

        runs.finishReading(older, 0, NOON);
        runs.completeIfAllBlocksApplied(older);

        assertThat(runs.lastCompletedReadUntil()).contains(NOON.plusSeconds(60));
    }
}
