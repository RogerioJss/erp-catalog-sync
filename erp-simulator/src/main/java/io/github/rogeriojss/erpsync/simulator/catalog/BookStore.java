package io.github.rogeriojss.erpsync.simulator.catalog;

import io.github.rogeriojss.erpsync.simulator.SimulatorProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.NavigableMap;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

@Component
public class BookStore {

    private final Clock clock;
    private final Random random;
    private final BookGenerator generator;
    private final List<Book> books;
    private final NavigableMap<BookCursor, Book> booksByCursor = new TreeMap<>();

    public BookStore(SimulatorProperties properties, Clock clock) {
        this.clock = clock;
        this.random = new Random(properties.seed());
        this.generator = new BookGenerator(random);
        this.books = new ArrayList<>(generator.generate(properties.catalogSize(), now()));
        books.forEach(book -> booksByCursor.put(BookCursor.of(book), book));
    }

    synchronized BookPage findPage(BookCursor after, int size, Set<String> omittedSkus) {
        Collection<Book> candidates = after == null
                ? booksByCursor.values()
                : booksByCursor.tailMap(after, false).values();
        List<Book> found = candidates.stream()
                .filter(book -> !omittedSkus.contains(book.sku()))
                .limit(size + 1L)
                .toList();
        if (found.size() <= size) {
            return new BookPage(found, null);
        }
        List<Book> items = found.subList(0, size);
        return new BookPage(items, BookCursor.of(items.getLast()).encode());
    }

    public List<Book> changeRandomBooks(int amount) {
        return changeRandomBooks(amount, false);
    }

    public synchronized List<Book> changeRandomBooks(int amount, boolean keepDate) {
        Instant now = now();
        return random.ints(0, books.size())
                .distinct()
                .limit(Math.min(amount, books.size()))
                .mapToObj(index -> change(index, keepDate ? books.get(index).updatedAt() : now))
                .toList();
    }

    private Book change(int index, Instant changedAt) {
        Book current = books.get(index);
        Book changed = current.withPriceAndStock(generator.price(), generator.stock(), changedAt);
        books.set(index, changed);
        booksByCursor.remove(BookCursor.of(current));
        booksByCursor.put(BookCursor.of(changed), changed);
        return changed;
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }
}
