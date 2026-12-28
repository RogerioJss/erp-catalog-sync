package io.github.rogeriojss.erpsync.sync;

import io.github.rogeriojss.erpsync.sync.catalog.Book;
import java.math.BigDecimal;
import java.time.Instant;

public final class Books {

    public static final Instant NOON = Instant.parse("2026-01-10T12:00:00.123Z");

    private Books() {
    }

    public static Book book(String sku, String price, Instant updatedAt) {
        return new Book(sku, "O mapa de vidro", "Clara Prado", new BigDecimal(price), 7, updatedAt);
    }

    public static Book bookWithoutPrice(String sku, Instant updatedAt) {
        return new Book(sku, "O mapa de vidro", "Clara Prado", null, 7, updatedAt);
    }
}
