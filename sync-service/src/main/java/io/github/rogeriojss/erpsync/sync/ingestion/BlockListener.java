package io.github.rogeriojss.erpsync.sync.ingestion;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
class BlockListener {

    private final BlockProcessor processor;
    private final SyncRunRepository runs;
    private final RunFinisher finisher;

    BlockListener(BlockProcessor processor, SyncRunRepository runs, RunFinisher finisher) {
        this.processor = processor;
        this.runs = runs;
        this.finisher = finisher;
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
        finisher.finishIfAllBlocksApplied(block.runId());
    }
}
