package io.github.rogeriojss.erpsync.simulator.catalog;

import java.util.List;

public record BookPage(List<Book> items, String nextCursor) {
}
