package io.github.rogeriojss.erpsync.sync.ingestion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
class BlockListener {

    private static final Logger log = LoggerFactory.getLogger(BlockListener.class);

    private final BlockProcessor processor;
    private final SyncRunRepository runs;

    BlockListener(BlockProcessor processor, SyncRunRepository runs) {
        this.processor = processor;
        this.runs = runs;
    }

    @RabbitListener(queues = BlockQueueConfig.BLOCK_QUEUE)
    void receive(BookBlock block) {
        try {
            processor.process(block);
        } catch (RuntimeException e) {
            runs.fail(block.runId());
            throw new AmqpRejectAndDontRequeueException(
                    "Block %d of run %d failed after all retries".formatted(block.number(), block.runId()), e);
        }
        if (runs.completeIfAllBlocksApplied(block.runId())) {
            log.info("Run {} completed", block.runId());
        }
    }
}
