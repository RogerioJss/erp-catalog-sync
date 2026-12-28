package io.github.rogeriojss.erpsync.sync.ingestion;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/failed-blocks")
class FailedBlockController {

    record ReplayResult(int replayed) {
    }

    private final FailedBlocks failedBlocks;

    FailedBlockController(FailedBlocks failedBlocks) {
        this.failedBlocks = failedBlocks;
    }

    @PostMapping("/replay")
    ReplayResult replay() {
        return new ReplayResult(failedBlocks.replay());
    }
}
