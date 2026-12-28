package io.github.rogeriojss.erpsync.simulator.catalog;

import java.math.BigDecimal;
import java.time.Instant;

public record Book(String sku, String title, String author, BigDecimal price, int stock, Instant updatedAt) {

    Book withPriceAndStock(BigDecimal newPrice, int newStock, Instant changedAt) {
        return new Book(sku, title, author, newPrice, newStock, changedAt);
    }

    Book withoutPrice() {
        return new Book(sku, title, author, null, stock, updatedAt);
    }
}
