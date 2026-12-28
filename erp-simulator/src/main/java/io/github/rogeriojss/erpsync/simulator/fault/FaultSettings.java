package io.github.rogeriojss.erpsync.simulator.fault;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Set;

public record FaultSettings(
        @Min(0) @Max(60_000) long delayMillis,
        @Min(0) int failNextRequests,
        Set<String> omittedSkus,
        Set<String> pricelessSkus) {

    static final FaultSettings NONE = new FaultSettings(0, 0, Set.of(), Set.of());

    public FaultSettings {
        omittedSkus = omittedSkus == null ? Set.of() : Set.copyOf(omittedSkus);
        pricelessSkus = pricelessSkus == null ? Set.of() : Set.copyOf(pricelessSkus);
    }

    FaultSettings afterOneFailure() {
        return new FaultSettings(delayMillis, failNextRequests - 1, omittedSkus, pricelessSkus);
    }
}
