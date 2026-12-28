package io.github.rogeriojss.erpsync.sync.erp;

import io.github.rogeriojss.erpsync.sync.catalog.Book;
import java.util.List;

public record ErpPage(List<Book> items, String nextCursor) {
}
