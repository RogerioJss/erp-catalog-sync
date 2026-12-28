package io.github.rogeriojss.erpsync.simulator.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BookCursorTest {

    @Test
    void survivesEncodingAndDecoding() {
        BookCursor cursor = new BookCursor(Instant.parse("2026-01-10T12:00:00.123Z"), "BK-000042");

        assertThat(BookCursor.decode(cursor.encode())).isEqualTo(cursor);
    }

    @ParameterizedTest
    @ValueSource(strings = {"***", "c2VtLXNlcGFyYWRvcg", "bm90LWEtZGF0ZXxCSy0wMDAwMDE"})
    void rejectsTokensItDidNotCreate(String token) {
        assertThatThrownBy(() -> BookCursor.decode(token)).isInstanceOf(InvalidCursorException.class);
    }
}
