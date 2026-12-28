package io.github.rogeriojss.erpsync.sync.ingestion;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
class BlockQueueConfig {

    static final String BLOCK_QUEUE = "catalog.book-blocks";
    static final String FAILED_BLOCK_QUEUE = "catalog.book-blocks.failed";

    @Bean
    Queue blockQueue() {
        return QueueBuilder.durable(BLOCK_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(FAILED_BLOCK_QUEUE)
                .build();
    }

    @Bean
    Queue failedBlockQueue() {
        return QueueBuilder.durable(FAILED_BLOCK_QUEUE).build();
    }

    @Bean
    MessageConverter messageConverter(JsonMapper jsonMapper) {
        return new JacksonJsonMessageConverter(jsonMapper);
    }
}
