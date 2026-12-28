package io.github.rogeriojss.erpsync.sync.query;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "book")
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
class BookView {

    @Id
    private String sku;
    private String title;
    private String author;
    private BigDecimal price;
    private int stock;
    private boolean active;
    private Instant sourceUpdatedAt;
    private Instant syncedAt;
}
