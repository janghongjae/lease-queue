package io.github.hjjang.leasequeue.demo;

import io.github.hjjang.leasequeue.LeaseQueue;
import io.github.hjjang.leasequeue.model.IngestGuard;
import io.github.hjjang.leasequeue.model.TaskRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 배치를 넣고 진행 상태를 들여다보는 데모용 입구.
 *
 * @author hjjang
 */
@RestController
public class DemoController {

    private static final String QUEUE = "review";

    private final LeaseQueue queue;
    private final DemoCompletionLog completionLog;
    private final DemoWorkerLifecycle workerLifecycle;

    public DemoController(LeaseQueue queue, DemoCompletionLog completionLog,
                          DemoWorkerLifecycle workerLifecycle) {
        this.queue = queue;
        this.completionLog = completionLog;
        this.workerLifecycle = workerLifecycle;
    }

    /**
     * 배치를 적재한다.
     * 같은 {@code Idempotency-Key}로 다시 호출하면 적재되지 않는다.
     */
    @PostMapping("/batches")
    public ResponseEntity<Map<String, Object>> submit(
            @RequestParam(name = "size", defaultValue = "500") int size,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {

        String requestId = idempotencyKey != null ? idempotencyKey : UUID.randomUUID().toString();
        String batchId = "batch-" + requestId;

        try (IngestGuard guard = queue.beginIngest(QUEUE, requestId)) {
            if (!guard.acquired()) {
                return ResponseEntity.status(409).body(Map.of(
                        "batchId", batchId,
                        "message", "같은 요청이 이미 적재되었습니다."));
            }
            List<TaskRequest> tasks = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                tasks.add(new TaskRequest(batchId + "-" + i, "{\"seq\":" + i + "}"));
            }
            long added = queue.enqueue(QUEUE, batchId, tasks);
            guard.commit();
            return ResponseEntity.ok(Map.of("batchId", batchId, "enqueued", added));
        }
    }

    @GetMapping("/batches/{batchId}")
    public Map<String, Object> batchStatus(@PathVariable("batchId") String batchId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("batchId", batchId);
        body.put("remaining", queue.remainingCount(QUEUE, batchId));
        return body;
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("instance", workerLifecycle.instanceId());
        body.put("pending", queue.pendingCount(QUEUE));
        body.put("inFlight", queue.inFlightCount(QUEUE));
        body.put("completedHere", completionLog.count());
        return body;
    }
}
