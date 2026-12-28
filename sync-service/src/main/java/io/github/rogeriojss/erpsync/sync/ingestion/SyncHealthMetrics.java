package io.github.rogeriojss.erpsync.sync.ingestion;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.stereotype.Component;

@Component
class SyncHealthMetrics implements MeterBinder {

    private final SyncRunRepository runs;
    private final AmqpAdmin queues;

    SyncHealthMetrics(SyncRunRepository runs, AmqpAdmin queues) {
        this.runs = runs;
        this.queues = queues;
    }

    @Override
    public void bindTo(MeterRegistry metrics) {
        Gauge.builder("sync.last.completed.age", runs, SyncRunRepository::secondsSinceLastCompletedRun)
                .baseUnit("seconds")
                .register(metrics);
        Gauge.builder("sync.failed.blocks", queues, SyncHealthMetrics::failedBlocks)
                .register(metrics);
    }

    private static double failedBlocks(AmqpAdmin queues) {
        return queues.getQueueInfo(BlockQueueConfig.FAILED_BLOCK_QUEUE).getMessageCount();
    }
}
