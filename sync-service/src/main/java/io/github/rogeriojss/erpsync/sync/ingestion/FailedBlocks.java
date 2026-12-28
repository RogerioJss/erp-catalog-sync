package io.github.rogeriojss.erpsync.sync.ingestion;

import com.rabbitmq.client.GetResponse;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.stereotype.Component;

@Component
class FailedBlocks {

    static final String REASON_HEADER = "failure-reason";

    private final RabbitTemplate rabbit;

    FailedBlocks(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    void add(BookBlock block, Exception failure) {
        String reason = NestedExceptionUtils.getMostSpecificCause(failure).getMessage();
        rabbit.convertAndSend(BlockQueueConfig.FAILED_BLOCK_QUEUE, block, message -> {
            message.getMessageProperties().setHeader(REASON_HEADER, reason);
            return message;
        });
    }

    int replay() {
        return rabbit.execute(channel -> {
            long waiting = channel.messageCount(BlockQueueConfig.FAILED_BLOCK_QUEUE);
            int replayed = 0;
            while (replayed < waiting) {
                GetResponse message = channel.basicGet(BlockQueueConfig.FAILED_BLOCK_QUEUE, false);
                if (message == null) {
                    break;
                }
                channel.basicPublish("", BlockQueueConfig.BLOCK_QUEUE, message.getProps(), message.getBody());
                channel.basicAck(message.getEnvelope().getDeliveryTag(), false);
                replayed++;
            }
            return replayed;
        });
    }
}
