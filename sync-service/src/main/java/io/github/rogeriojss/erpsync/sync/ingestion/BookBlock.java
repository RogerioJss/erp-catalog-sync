package io.github.rogeriojss.erpsync.sync.ingestion;

import io.github.rogeriojss.erpsync.sync.catalog.Book;
import java.util.List;

record BookBlock(long runId, int number, List<Book> books) {
}
