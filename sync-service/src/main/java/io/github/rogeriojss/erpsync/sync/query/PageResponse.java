package io.github.rogeriojss.erpsync.sync.query;

import java.util.List;
import org.springframework.data.domain.Page;

record PageResponse<T>(List<T> items, int page, int totalPages, long totalItems) {

    static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getTotalPages(), page.getTotalElements());
    }
}
