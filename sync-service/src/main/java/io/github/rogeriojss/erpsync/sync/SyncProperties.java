package io.github.rogeriojss.erpsync.sync;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("sync")
public record SyncProperties(
        @NotNull URI erpUrl,
        @Min(1) @Max(1000) int pageSize,
        @NotNull Duration interval,
        @NotNull Duration initialDelay,
        @NotNull Duration retryDelay,
        @NotNull Duration stalledAfter,
        @NotNull @Valid Reconciliation reconciliation) {

    public record Reconciliation(@NotBlank String cron, @Min(0) @Max(100) int maxMissingPercent) {
    }
}
