package io.github.rogeriojss.erpsync.sync.ingestion;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
class BlockPublisher {

    private final RabbitTemplate rabbit;

    BlockPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    void publish(BookBlock block) {
        rabbit.convertAndSend(BlockQueueConfig.BLOCK_QUEUE, block);
    }
}
