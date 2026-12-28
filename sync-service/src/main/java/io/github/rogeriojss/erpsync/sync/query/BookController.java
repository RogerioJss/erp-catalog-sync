package io.github.rogeriojss.erpsync.sync.query;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/books")
class BookController {

    private final BookViewRepository books;

    BookController(BookViewRepository books) {
        this.books = books;
    }

    @GetMapping
    PageResponse<BookView> search(
            @RequestParam(defaultValue = "") String title,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        PageRequest request = PageRequest.of(page, size, Sort.by("title", "sku"));
        return PageResponse.of(books.findByActiveTrueAndTitleContainingIgnoreCase(title, request));
    }

    @GetMapping("/{sku}")
    BookView find(@PathVariable String sku) {
        return books.findById(sku)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Book not found: " + sku));
    }
}
