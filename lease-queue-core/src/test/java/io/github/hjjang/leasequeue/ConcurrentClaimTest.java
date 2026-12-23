package io.github.hjjang.leasequeue;

import io.github.hjjang.leasequeue.model.CompletionOutcome;
import io.github.hjjang.leasequeue.model.LeasedTask;
import io.github.hjjang.leasequeue.model.TaskRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 여러 인스턴스가 같은 대기열을 동시에 소비할 때의 안전성.
 *
 * <p>선점이 한 번의 원자 연산이라는 점과, 마감 후처리가 한 번만 일어난다는 점을 확인한다.
 *
 * @author hjjang
 */
class ConcurrentClaimTest extends AbstractRedisTest {

    private static final int TASK_COUNT = 1_000;
    private static final int WORKER_COUNT = 8;

    @Test
    @DisplayName("여덟 인스턴스가 천 건을 나눠 가져도 중복 배정이 없고 마감은 한 번만 일어난다")
    void concurrentConsumersNeverOverlap() throws Exception {
        List<TaskRequest> tasks = new ArrayList<>(TASK_COUNT);
        for (int i = 0; i < TASK_COUNT; i++) {
            tasks.add(new TaskRequest("t-" + i, "payload-" + i));
        }
        queue.enqueue("q", "big-batch", tasks);

        Map<String, AtomicInteger> acceptedPerTask = new ConcurrentHashMap<>();
        AtomicInteger sealCount = new AtomicInteger();
        CountDownLatch ready = new CountDownLatch(WORKER_COUNT);
        CountDownLatch go = new CountDownLatch(1);

        ExecutorService pool = Executors.newFixedThreadPool(WORKER_COUNT);
        for (int w = 0; w < WORKER_COUNT; w++) {
            String owner = "owner-" + w;
            pool.submit(() -> {
                ready.countDown();
                go.await();
                while (true) {
                    List<LeasedTask> leased = queue.claim("q", owner, options.getClaimBatchSize());
                    if (leased.isEmpty()) {
                        if (queue.remainingCount("q", "big-batch") == 0L) {
                            return null;
                        }
                        Thread.sleep(5);
                        continue;
                    }
                    for (LeasedTask task : leased) {
                        CompletionOutcome outcome =
                                queue.complete("q", owner, task.taskId(), task.batchId());
                        if (outcome.accepted()) {
                            acceptedPerTask.computeIfAbsent(task.taskId(), id -> new AtomicInteger())
                                    .incrementAndGet();
                        }
                        if (outcome.shouldRunBatchFinalizer()) {
                            sealCount.incrementAndGet();
                        }
                    }
                }
            });
        }

        ready.await(10, TimeUnit.SECONDS);
        go.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();

        assertThat(acceptedPerTask).hasSize(TASK_COUNT);
        assertThat(acceptedPerTask.values()).allSatisfy(count ->
                assertThat(count.get()).isEqualTo(1));
        assertThat(sealCount.get()).isEqualTo(1);
        assertThat(queue.pendingCount("q")).isZero();
        assertThat(queue.inFlightCount("q")).isZero();
        assertThat(queue.remainingCount("q", "big-batch")).isZero();
    }
}
