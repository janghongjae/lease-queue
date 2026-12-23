package io.github.hjjang.leasequeue.consumer;

import io.github.hjjang.leasequeue.LeaseQueue;
import io.github.hjjang.leasequeue.LeaseQueueOptions;
import io.github.hjjang.leasequeue.model.CompletionOutcome;
import io.github.hjjang.leasequeue.model.LeasedTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 항목을 한 건씩 소비하는 작업 루프.
 *
 * <p>겉으로는 한 건씩 처리하지만, 버퍼가 빌 때만 여러 건을 한 번에 선점한다.
 * 선점 왕복을 줄이면서도 처리 단위는 한 건으로 유지하기 위한 구조다.
 * 버퍼에 들어 있는 항목도 이미 점유된 상태이므로, 기한 연장 대상은 처리 중인 항목과 버퍼 전체다.
 *
 * @author hjjang
 */
public class LeaseQueueWorker implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(LeaseQueueWorker.class);

    private final LeaseQueue queue;
    private final LeaseQueueOptions options;
    private final String queueName;
    private final String owner;
    private final TaskHandler handler;
    private final BatchFinalizer finalizer;

    private final Deque<LeasedTask> buffer = new ArrayDeque<>();
    private final CountDownLatch terminated = new CountDownLatch(1);

    private volatile boolean accepting = true;
    private volatile LeasedTask current;
    private Thread loop;
    private ScheduledExecutorService heartbeat;

    public LeaseQueueWorker(LeaseQueue queue, LeaseQueueOptions options, String queueName,
                            String owner, TaskHandler handler, BatchFinalizer finalizer) {
        this.queue = queue;
        this.options = options;
        this.queueName = queueName;
        this.owner = owner;
        this.handler = handler;
        this.finalizer = finalizer;
    }

    public void start() {
        heartbeat = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "lease-queue-heartbeat-" + queueName);
            thread.setDaemon(true);
            return thread;
        });
        long interval = options.getHeartbeatInterval().toMillis();
        heartbeat.scheduleAtFixedRate(this::renewLeases, interval, interval, TimeUnit.MILLISECONDS);

        loop = new Thread(this::run, "lease-queue-worker-" + queueName);
        loop.start();
        log.info("[lease-queue] 소비를 시작합니다. queue={}, owner={}", queueName, owner);
    }

    private void run() {
        try {
            while (accepting) {
                LeasedTask task = nextTask();
                if (task == null) {
                    sleepQuietly(options.getIdlePollInterval().toMillis());
                    continue;
                }
                process(task);
            }
        } finally {
            terminated.countDown();
        }
    }

    /** 버퍼가 비었을 때만 한 번에 여러 건을 선점한다. */
    private LeasedTask nextTask() {
        synchronized (buffer) {
            if (buffer.isEmpty()) {
                if (!accepting) {
                    return null;
                }
                buffer.addAll(queue.claim(queueName, owner, options.getClaimBatchSize()));
            }
            LeasedTask task = buffer.poll();
            current = task;
            return task;
        }
    }

    private void process(LeasedTask task) {
        try {
            handler.handle(task);
            CompletionOutcome outcome = queue.complete(queueName, owner, task.taskId(), task.batchId());
            if (outcome.shouldRunBatchFinalizer() && finalizer != null) {
                finalizer.onBatchSealed(queueName, task.batchId());
            }
        } catch (Exception e) {
            log.warn("[lease-queue] 항목 처리에 실패해 대기열로 되돌립니다. queue={}, task={}",
                    queueName, task.taskId(), e);
            queue.release(queueName, owner, List.of(task.taskId()));
        } finally {
            current = null;
        }
    }

    /** 처리 중인 항목과 버퍼에 남은 선점분의 기한을 함께 연장한다. */
    private void renewLeases() {
        try {
            List<String> held = heldTaskIds();
            if (!held.isEmpty()) {
                queue.heartbeat(queueName, owner, held);
            }
        } catch (Exception e) {
            log.warn("[lease-queue] 점유 기한 연장에 실패했습니다. queue={}", queueName, e);
        }
    }

    private List<String> heldTaskIds() {
        List<String> held = new ArrayList<>();
        LeasedTask inProgress = current;
        if (inProgress != null) {
            held.add(inProgress.taskId());
        }
        synchronized (buffer) {
            for (LeasedTask task : buffer) {
                held.add(task.taskId());
            }
        }
        return held;
    }

    /**
     * 종료 절차.
     *
     * <p>① 새 선점을 멈추고 ② 처리 중인 항목이 끝나기를 기다린 뒤
     * ③ 선점했으나 처리하지 못한 항목을 즉시 대기열로 되돌린다.
     * ②에서 마지막 항목이 닫히면 마감 후처리까지 같은 흐름 안에서 끝난다.
     */
    @Override
    public void close() {
        accepting = false;
        if (loop == null) {
            return;
        }
        try {
            if (!terminated.await(options.getShutdownGrace().toMillis(), TimeUnit.MILLISECONDS)) {
                log.warn("[lease-queue] 종료 대기 시간을 넘겨 루프를 중단합니다. queue={}", queueName);
                loop.interrupt();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (heartbeat != null) {
            heartbeat.shutdownNow();
        }
        returnBufferedTasks();
        log.info("[lease-queue] 소비를 멈췄습니다. queue={}, owner={}", queueName, owner);
    }

    private void returnBufferedTasks() {
        List<String> unprocessed;
        synchronized (buffer) {
            unprocessed = buffer.stream().map(LeasedTask::taskId).toList();
            buffer.clear();
        }
        if (unprocessed.isEmpty()) {
            return;
        }
        long released = queue.release(queueName, owner, unprocessed);
        log.info("[lease-queue] 미처리 선점분 {}건을 대기열로 되돌렸습니다. queue={}", released, queueName);
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
