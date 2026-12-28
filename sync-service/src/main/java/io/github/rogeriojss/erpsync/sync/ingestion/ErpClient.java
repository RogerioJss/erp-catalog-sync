package io.github.rogeriojss.erpsync.sync.ingestion;

import io.github.rogeriojss.erpsync.sync.SyncProperties;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
class ErpClient {

    private final RestClient http;
    private final int pageSize;

    ErpClient(RestClient.Builder builder, SyncProperties properties) {
        this.http = builder.baseUrl(properties.erpUrl()).build();
        this.pageSize = properties.pageSize();
    }

    ErpPage fetchPage(Instant changedSince, String cursor) {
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
