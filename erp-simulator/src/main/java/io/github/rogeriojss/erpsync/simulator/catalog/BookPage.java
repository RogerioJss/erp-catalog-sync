package io.github.rogeriojss.erpsync.simulator.catalog;

import java.util.List;
import java.util.Set;

public record BookPage(List<Book> items, String nextCursor) {

    BookPage withoutPriceFor(Set<String> skus) {
        List<Book> changed = items.stream()
                .map(book -> skus.contains(book.sku()) ? book.withoutPrice() : book)
                .toList();
        return new BookPage(changed, nextCursor);
    }
}
