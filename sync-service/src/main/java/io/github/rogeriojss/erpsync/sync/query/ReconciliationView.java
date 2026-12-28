package io.github.rogeriojss.erpsync.sync.query;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "reconciliation")
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
class ReconciliationView {

    @Id
    private Long id;
    private String status;
    private Instant startedAt;
    private Instant finishedAt;
    private int booksRead;
    private int booksCorrected;
    private int booksRejected;
    private int booksMissing;
    private int booksDeactivated;
}
