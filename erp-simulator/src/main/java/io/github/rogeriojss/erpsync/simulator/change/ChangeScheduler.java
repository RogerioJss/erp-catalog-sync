package io.github.rogeriojss.erpsync.simulator.change;

import io.github.rogeriojss.erpsync.simulator.SimulatorProperties;
import io.github.rogeriojss.erpsync.simulator.catalog.BookStore;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class ChangeScheduler {

    private final BookStore store;
    private final SimulatorProperties properties;

    ChangeScheduler(BookStore store, SimulatorProperties properties) {
        this.store = store;
        this.properties = properties;
    }

    @Scheduled(
            initialDelayString = "${simulator.change-interval}",
            fixedDelayString = "${simulator.change-interval}")
    void changeBooks() {
        store.changeRandomBooks(properties.changesPerTick());
    }
}
