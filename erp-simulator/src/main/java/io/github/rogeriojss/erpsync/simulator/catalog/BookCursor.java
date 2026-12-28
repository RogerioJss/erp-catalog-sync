package io.github.rogeriojss.erpsync.simulator.catalog;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;

record BookCursor(Instant updatedAt, String sku) implements Comparable<BookCursor> {

    private static final String SEPARATOR = "|";
    private static final Comparator<BookCursor> ORDER =
            Comparator.comparing(BookCursor::updatedAt).thenComparing(BookCursor::sku);

    static BookCursor of(Book book) {
        return new BookCursor(book.updatedAt(), book.sku());
    }

    static BookCursor startingAt(Instant updatedSince) {
        return new BookCursor(updatedSince, "");
    }

    static BookCursor decode(String token) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
            int separator = raw.indexOf(SEPARATOR);
            if (separator < 0) {
                throw new InvalidCursorException(token);
            }
            return new BookCursor(Instant.parse(raw.substring(0, separator)), raw.substring(separator + 1));
        } catch (IllegalArgumentException | DateTimeException e) {
            throw new InvalidCursorException(token);
        }
    }

    String encode() {
        String raw = updatedAt + SEPARATOR + sku;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public int compareTo(BookCursor other) {
        return ORDER.compare(this, other);
    }
}
