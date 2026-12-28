package io.github.rogeriojss.erpsync.sync.query;

import java.util.List;
import org.springframework.data.repository.Repository;

interface ReconciliationViewRepository extends Repository<ReconciliationView, Long> {

    List<ReconciliationView> findTop20ByOrderByIdDesc();
}
