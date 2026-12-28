package io.github.rogeriojss.erpsync.simulator;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("simulator")
public record SimulatorProperties(
        @Min(1) int catalogSize,
        long seed,
        @Min(0) int changesPerTick,
        @NotNull Duration changeInterval) {
}
