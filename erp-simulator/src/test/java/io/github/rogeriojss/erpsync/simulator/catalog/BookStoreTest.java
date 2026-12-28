package io.github.rogeriojss.erpsync.simulator.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.rogeriojss.erpsync.simulator.SimulatorProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BookStoreTest {

    private static final int CATALOG_SIZE = 50;
    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");

    private final BookStore store = newStore();

    @Test
    void readsEveryBookExactlyOnceAcrossPages() {
        List<String> skus = readAllFrom(null, 7);

        assertThat(skus).hasSize(CATALOG_SIZE).doesNotHaveDuplicates();
    }

    @Test
    void returnsOnlyBooksChangedSinceTheGivenInstant() {
        List<String> changed = skusOf(store.changeRandomBooks(5));

        List<String> found = readAllFrom(BookCursor.startingAt(NOW), 7);

        assertThat(found).containsExactlyInAnyOrderElementsOf(changed);
    }

    @Test
    void doesNotSkipBooksThatShareTheSameTimestamp() {
        store.changeRandomBooks(CATALOG_SIZE);

        List<String> skus = readAllFrom(BookCursor.startingAt(NOW), 7);

        assertThat(skus).hasSize(CATALOG_SIZE).doesNotHaveDuplicates();
    }

    @Test
    void doesNotSkipBooksWhenTheCatalogChangesBetweenPages() {
        BookPage firstPage = store.findPage(null, 10, Set.of());
        store.changeRandomBooks(20);

        List<String> skus = new ArrayList<>(skusOf(firstPage.items()));
        skus.addAll(readAllFrom(BookCursor.decode(firstPage.nextCursor()), 10));

        assertThat(Set.copyOf(skus)).hasSize(CATALOG_SIZE);
    }

    @Test
    void keepsOnlyTheLatestVersionOfAChangedBook() {
        List<Book> changed = store.changeRandomBooks(5);

        List<Book> found = store.findPage(null, CATALOG_SIZE, Set.of()).items();

        assertThat(found).hasSize(CATALOG_SIZE).containsAll(changed);
        assertThat(skusOf(found)).doesNotHaveDuplicates();
    }

    @Test
    void canChangeABookWithoutMovingItsDate() {
        List<Book> changed = store.changeRandomBooks(5, true);

        assertThat(readAllFrom(BookCursor.startingAt(NOW), 7)).isEmpty();
        assertThat(store.findPage(null, CATALOG_SIZE, Set.of()).items()).hasSize(CATALOG_SIZE).containsAll(changed);
    }

    @Test
    void hidesOmittedBooksWithoutShrinkingThePage() {
        Set<String> omitted = Set.copyOf(skusOf(store.findPage(null, 3, Set.of()).items()));

        BookPage page = store.findPage(null, 10, omitted);

        assertThat(skusOf(page.items())).hasSize(10).doesNotContainAnyElementsOf(omitted);
    }

    @Test
    void generatesTheSameCatalogForTheSameSeed() {
        assertThat(newStore().findPage(null, CATALOG_SIZE, Set.of()))
                .isEqualTo(store.findPage(null, CATALOG_SIZE, Set.of()));
    }

    private static BookStore newStore() {
        SimulatorProperties properties = new SimulatorProperties(CATALOG_SIZE, 42, 0, Duration.ofHours(1));
        return new BookStore(properties, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private List<String> readAllFrom(BookCursor start, int size) {
        List<String> skus = new ArrayList<>();
        BookPage page = store.findPage(start, size, Set.of());
        skus.addAll(skusOf(page.items()));
        while (page.nextCursor() != null) {
            page = store.findPage(BookCursor.decode(page.nextCursor()), size, Set.of());
            skus.addAll(skusOf(page.items()));
        }
        return skus;
    }

    private static List<String> skusOf(List<Book> books) {
        return books.stream().map(Book::sku).toList();
    }
}
