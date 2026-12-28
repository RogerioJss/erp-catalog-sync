package io.github.rogeriojss.erpsync.sync.query;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

interface BookViewRepository extends Repository<BookView, String> {

    Optional<BookView> findById(String sku);

    Page<BookView> findByActiveTrueAndTitleContainingIgnoreCase(String title, Pageable pageable);
}
