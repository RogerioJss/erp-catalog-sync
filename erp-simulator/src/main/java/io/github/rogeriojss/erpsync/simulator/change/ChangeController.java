package io.github.rogeriojss.erpsync.simulator.change;

import io.github.rogeriojss.erpsync.simulator.catalog.Book;
import io.github.rogeriojss.erpsync.simulator.catalog.BookStore;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/changes")
class ChangeController {

    private final BookStore store;

    ChangeController(BookStore store) {
        this.store = store;
    }

    @PostMapping
    List<Book> change(
            @RequestParam(defaultValue = "10") @Min(1) @Max(1000) int amount,
            @RequestParam(defaultValue = "false") boolean keepDate) {
        return store.changeRandomBooks(amount, keepDate);
    }
}
