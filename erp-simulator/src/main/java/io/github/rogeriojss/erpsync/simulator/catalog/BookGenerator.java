package io.github.rogeriojss.erpsync.simulator.catalog;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;

class BookGenerator {

    private static final List<String> SUBJECTS =
            List.of("A casa", "O rio", "A cidade", "O mapa", "A viagem", "O jardim", "A biblioteca", "O relógio");
    private static final List<String> COMPLEMENTS =
            List.of("do norte", "sem nome", "de vidro", "das marés", "esquecida", "do último trem", "de papel");
    private static final List<String> FIRST_NAMES =
            List.of("Alice", "Bento", "Clara", "Davi", "Elisa", "Fábio", "Helena", "Ivo");
    private static final List<String> LAST_NAMES =
            List.of("Moraes", "Prado", "Queiroz", "Rezende", "Sampaio", "Teles", "Viana");

    private final RandomGenerator random;

    BookGenerator(RandomGenerator random) {
        this.random = random;
    }

    List<Book> generate(int amount, Instant newest) {
        Instant oldest = newest.minus(Duration.ofSeconds(amount));
        return IntStream.range(0, amount)
                .mapToObj(index -> book(index, oldest.plusSeconds(index)))
                .toList();
    }

    BigDecimal price() {
        return BigDecimal.valueOf(random.nextLong(990, 29_990), 2);
    }

    int stock() {
        return random.nextInt(0, 500);
    }

    private Book book(int index, Instant updatedAt) {
        String title = pick(SUBJECTS) + " " + pick(COMPLEMENTS) + ", vol. " + (index + 1);
        String author = pick(FIRST_NAMES) + " " + pick(LAST_NAMES);
        return new Book("BK-%06d".formatted(index + 1), title, author, price(), stock(), updatedAt);
    }

    private String pick(List<String> options) {
        return options.get(random.nextInt(options.size()));
    }
}
