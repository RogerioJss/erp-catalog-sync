package io.github.rogeriojss.erpsync.sync;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.rogeriojss.erpsync.sync.catalog.Book;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

public class FakeErp {

    private record Answer(int status, String body, Runnable before) {

        Answer(int status, String body) {
            this(status, body, () -> { });
        }
    }

    private final HttpServer server;
    private final Queue<Answer> answers = new ConcurrentLinkedQueue<>();
    private final List<String> queries = new CopyOnWriteArrayList<>();

    FakeErp() {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/api/books", this::answer);
        server.start();
    }

    String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    void reset() {
        answers.clear();
        queries.clear();
    }

    public void willReturnPage(String nextCursor, Book... books) {
        willReturnPageAfter(() -> { }, nextCursor, books);
    }

    public void willReturnPageAfter(Runnable before, String nextCursor, Book... books) {
        String items = List.of(books).stream().map(FakeErp::json).collect(Collectors.joining(","));
        String cursor = nextCursor == null ? "null" : "\"" + nextCursor + "\"";
        answers.add(new Answer(200, "{\"items\":[" + items + "],\"nextCursor\":" + cursor + "}", before));
    }

    public void willReturn(String json) {
        answers.add(new Answer(200, json));
    }

    public void willFail(int times) {
        for (int i = 0; i < times; i++) {
            answers.add(new Answer(500, "{}"));
        }
    }

    public void willRefuse() {
        answers.add(new Answer(400, "{}"));
    }

    public List<String> queries() {
        return queries;
    }

    private void answer(HttpExchange exchange) throws IOException {
        queries.add(exchange.getRequestURI().getQuery());
        Answer answer = answers.remove();
        answer.before().run();
        byte[] body = answer.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(answer.status(), body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private static String json(Book book) {
        return """
                {"sku":"%s","title":"%s","author":"%s","price":%s,"stock":%d,"updatedAt":"%s"}
                """.formatted(book.sku(), book.title(), book.author(), book.price(), book.stock(), book.updatedAt());
    }
}
