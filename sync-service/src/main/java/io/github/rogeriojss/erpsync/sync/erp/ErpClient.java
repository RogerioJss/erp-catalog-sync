package io.github.rogeriojss.erpsync.sync.erp;

import io.github.rogeriojss.erpsync.sync.SyncProperties;
import java.time.Instant;
import java.util.Optional;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

@Component
public class ErpClient {

    private final RestClient http;
    private final int pageSize;

    ErpClient(RestClient.Builder builder, SyncProperties properties) {
        this.http = builder.baseUrl(properties.erpUrl()).build();
        this.pageSize = properties.pageSize();
    }

    @Retryable(
            includes = {HttpServerErrorException.class, ResourceAccessException.class},
            maxRetries = 3,
            delayString = "${sync.retry-delay}",
            multiplier = 2)
    public ErpPage fetchPage(Instant changedSince, String cursor) {
        return http.get()
                .uri(uri -> uri.path("/api/books")
                        .queryParam("size", pageSize)
                        .queryParamIfPresent("updatedSince", Optional.ofNullable(changedSince))
                        .queryParamIfPresent("cursor", Optional.ofNullable(cursor))
                        .build())
                .retrieve()
                .body(ErpPage.class);
    }
}
