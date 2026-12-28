package io.github.rogeriojss.erpsync.sync.query;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "sync_run")
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
class SyncRunView {

    @Id
    private Long id;
    private String status;
    private Instant changedSince;
    private Instant readUntil;
    private Integer blocksTotal;
    private Instant startedAt;
    private Instant finishedAt;
}
