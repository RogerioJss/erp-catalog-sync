package io.github.rogeriojss.erpsync.sync.catalog;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record Book(String sku, String title, String author, BigDecimal price, int stock, Instant updatedAt) {

    public Book {
        Objects.requireNonNull(sku, "sku");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }
}
