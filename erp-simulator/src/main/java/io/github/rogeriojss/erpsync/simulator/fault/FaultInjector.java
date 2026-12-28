package io.github.rogeriojss.erpsync.simulator.fault;

import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Component;

@Component
public class FaultInjector {

    private final AtomicReference<FaultSettings> settings = new AtomicReference<>(FaultSettings.NONE);

    public Set<String> omittedSkus() {
        return settings.get().omittedSkus();
    }

    public Set<String> pricelessSkus() {
        return settings.get().pricelessSkus();
    }

    FaultSettings current() {
        return settings.get();
    }

    void configure(FaultSettings newSettings) {
        settings.set(newSettings);
    }

    void clear() {
        settings.set(FaultSettings.NONE);
    }

    boolean consumeFailure() {
        FaultSettings previous = settings.getAndUpdate(
                current -> current.failNextRequests() > 0 ? current.afterOneFailure() : current);
        return previous.failNextRequests() > 0;
    }
}
