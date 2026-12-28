package io.github.rogeriojss.erpsync.simulator.catalog;

import io.github.rogeriojss.erpsync.simulator.fault.FaultInjector;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/books")
class BookController {

    private final BookStore store;
    private final FaultInjector faults;

    BookController(BookStore store, FaultInjector faults) {
        this.store = store;
        this.faults = faults;
    }

    @GetMapping
    BookPage list(
            @RequestParam(required = false) Instant updatedSince,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "500") @Min(1) @Max(1000) int size) {
        return store.findPage(startingPoint(updatedSince, cursor), size, faults.omittedSkus())
                .withoutPriceFor(faults.pricelessSkus());
    }

    private BookCursor startingPoint(Instant updatedSince, String cursor) {
        if (cursor != null) {
            return BookCursor.decode(cursor);
        }
        return updatedSince == null ? null : BookCursor.startingAt(updatedSince);
    }
}
