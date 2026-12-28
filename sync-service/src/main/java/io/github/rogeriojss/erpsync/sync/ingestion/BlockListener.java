package io.github.rogeriojss.erpsync.sync.ingestion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
class BlockListener {

    private static final Logger log = LoggerFactory.getLogger(BlockListener.class);

    private final BlockApplier applier;
    private final SyncRunRepository runs;

    BlockListener(BlockApplier applier, SyncRunRepository runs) {
        this.applier = applier;
        this.runs = runs;
    }

    @RabbitListener(queues = BlockQueueConfig.BLOCK_QUEUE)
    void receive(BookBlock block) {
        applier.apply(block);
        if (runs.completeIfAllBlocksApplied(block.runId())) {
            log.info("Run {} completed", block.runId());
        }
    }
}
