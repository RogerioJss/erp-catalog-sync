package io.github.rogeriojss.erpsync.sync.query;

import java.util.List;
import org.springframework.data.repository.Repository;

interface SyncRunViewRepository extends Repository<SyncRunView, Long> {

    List<SyncRunView> findTop20ByOrderByIdDesc();
}
