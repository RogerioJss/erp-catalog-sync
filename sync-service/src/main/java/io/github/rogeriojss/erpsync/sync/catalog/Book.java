package io.github.rogeriojss.erpsync.sync.catalog;

import java.math.BigDecimal;
import java.time.Instant;

public record Book(String sku, String title, String author, BigDecimal price, int stock, Instant updatedAt) {
}
