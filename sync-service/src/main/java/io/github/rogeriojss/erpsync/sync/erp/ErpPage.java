package io.github.rogeriojss.erpsync.sync.ingestion;

import io.github.rogeriojss.erpsync.sync.catalog.Book;
import java.util.List;

record ErpPage(List<Book> items, String nextCursor) {
}
