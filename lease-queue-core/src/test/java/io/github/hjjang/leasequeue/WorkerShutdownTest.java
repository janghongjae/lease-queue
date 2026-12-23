package io.github.hjjang.leasequeue;

import io.github.hjjang.leasequeue.consumer.LeaseQueueWorker;
import io.github.hjjang.leasequeue.model.TaskRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 롤링 배포를 견디는지 — 인스턴스를 내렸다 올리는 동안 항목이 사라지지 않아야 한다.
 *
 * @author hjjang
 */
class WorkerShutdownTest extends AbstractRedisTest {

    private static final int TASK_COUNT = 200;

    @Test
    @DisplayName("처리 도중 인스턴스를 내려도 유실 없이 대기열로 돌아간다")
    void shutdownReturnsUnprocessedTasks() throws Exception {
        options.setIdlePollInterval(Duration.ofMillis(20));
        options.setClaimBatchSize(16);
        enqueueTasks("b1");

        Set<String> processed = ConcurrentHashMap.newKeySet();
        CountDownLatch started = new CountDownLatch(10);

        LeaseQueueWorker worker = new LeaseQueueWorker(queue, options, "q", "pod-1",
                task -> {
                    processed.add(task.taskId());
                    started.countDown();
                    Thread.sleep(2);
                },
                (queueName, batchId) -> { });
        worker.start();
        assertThat(started.await(10, TimeUnit.SECONDS)).isTrue();
        worker.close();

        long pending = queue.pendingCount("q");
        assertThat(queue.inFlightCount("q")).isZero();
        assertThat(processed.size() + pending).isEqualTo(TASK_COUNT);
        assertThat(queue.remainingCount("q", "b1")).isEqualTo(pending);
    }

    @Test
    @DisplayName("내렸다 올린 인스턴스가 중단 지점부터 이어받아 배치를 끝낸다")
    void restartedWorkerResumesFromWhereItStopped() throws Exception {
        options.setIdlePollInterval(Duration.ofMillis(20));
        options.setClaimBatchSize(16);
        enqueueTasks("b2");

        Set<String> processed = ConcurrentHashMap.newKeySet();
        AtomicInteger sealCount = new AtomicInteger();
        CountDownLatch firstPass = new CountDownLatch(10);

        LeaseQueueWorker leaving = newWorker("pod-1", processed, sealCount, firstPass);
        leaving.start();
        assertThat(firstPass.await(10, TimeUnit.SECONDS)).isTrue();
        leaving.close();

        CountDownLatch finished = new CountDownLatch(1);
        LeaseQueueWorker joining = new LeaseQueueWorker(queue, options, "q", "pod-2",
                task -> processed.add(task.taskId()),
                (queueName, batchId) -> {
                    sealCount.incrementAndGet();
                    finished.countDown();
                });
        joining.start();
        assertThat(finished.await(30, TimeUnit.SECONDS)).isTrue();
        joining.close();

        assertThat(processed).hasSize(TASK_COUNT);
        assertThat(sealCount.get()).isEqualTo(1);
        assertThat(queue.pendingCount("q")).isZero();
        assertThat(queue.inFlightCount("q")).isZero();
    }

    @Test
    @DisplayName("처리에 실패한 항목은 대기열로 돌아가 다시 처리된다")
    void failedTaskIsRetried() throws Exception {
        options.setIdlePollInterval(Duration.ofMillis(20));
        queue.enqueue("q", "b3", List.of(new TaskRequest("t1", "")));

        AtomicInteger attempts = new AtomicInteger();
        CountDownLatch succeeded = new CountDownLatch(1);
        LeaseQueueWorker worker = new LeaseQueueWorker(queue, options, "q", "pod-1",
                task -> {
                    if (attempts.incrementAndGet() == 1) {
                        throw new IllegalStateException("처리 실패 재현");
                    }
                    succeeded.countDown();
                },
                (queueName, batchId) -> { });
        worker.start();
        assertThat(succeeded.await(10, TimeUnit.SECONDS)).isTrue();
        worker.close();

        assertThat(attempts.get()).isEqualTo(2);
        assertThat(queue.remainingCount("q", "b3")).isZero();
    }

    private LeaseQueueWorker newWorker(String owner, Set<String> processed,
                                       AtomicInteger sealCount, CountDownLatch progress) {
        return new LeaseQueueWorker(queue, options, "q", owner,
                task -> {
                    processed.add(task.taskId());
                    progress.countDown();
                    Thread.sleep(2);
                },
                (queueName, batchId) -> sealCount.incrementAndGet());
    }

    private void enqueueTasks(String batchId) {
        List<TaskRequest> tasks = new ArrayList<>(TASK_COUNT);
        for (int i = 0; i < TASK_COUNT; i++) {
            tasks.add(new TaskRequest("t-" + i, ""));
        }
        queue.enqueue("q", batchId, tasks);
    }
}
