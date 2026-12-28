package io.github.rogeriojss.erpsync.sync;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

@SpringBootTest(properties = {
        "sync.initial-delay=1h",
        "sync.retry-delay=200ms",
        "sync.reconciliation.cron=-",
        "sync.reconciliation.max-missing-percent=50"
})
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @ServiceConnection
    static final RabbitMQContainer RABBIT = new RabbitMQContainer("rabbitmq:4-management-alpine");

    protected static final FakeErp ERP = new FakeErp();

    static {
        Startables.deepStart(POSTGRES, RABBIT).join();
    }

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected AmqpAdmin queues;

    @DynamicPropertySource
    static void erpUrl(DynamicPropertyRegistry registry) {
        registry.add("sync.erp-url", ERP::url);
    }

    @BeforeEach
    void startClean() {
        ERP.reset();
        jdbc.sql("TRUNCATE book, sync_run, sync_run_block, reconciliation, reconciliation_seen_book").update();
        queues.purgeQueue("catalog.book-blocks");
        queues.purgeQueue("catalog.book-blocks.failed");
    }

    protected long countBooks() {
        return jdbc.sql("SELECT count(*) FROM book").query(Long.class).single();
    }
}
