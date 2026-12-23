package io.github.hjjang.leasequeue.recovery;

import io.github.hjjang.leasequeue.LeaseQueue;
import io.github.hjjang.leasequeue.LeaseQueueOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 기한이 지난 점유를 주기적으로 거둬 대기열로 되돌린다.
 *
 * <p>인스턴스가 비정상 종료해 반환 절차를 밟지 못해도 항목이 영구히 묶이지 않는 근거다.
 * 기동 직후에도 한 번 돌려, 재시작 전에 남아 있던 점유를 먼저 정리한다.
 *
 * @author hjjang
 */
public class ExpiredLeaseSweeper implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(ExpiredLeaseSweeper.class);

    private final LeaseQueue queue;
    private final LeaseQueueOptions options;
    private final Collection<String> queueNames;

    private ScheduledExecutorService scheduler;

    public ExpiredLeaseSweeper(LeaseQueue queue, LeaseQueueOptions options, Collection<String> queueNames) {
        this.queue = queue;
        this.options = options;
        this.queueNames = queueNames;
    }

    public void start() {
        sweep();
        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "lease-queue-sweeper");
            thread.setDaemon(true);
            return thread;
        });
        long interval = options.getReclaimInterval().toMillis();
        scheduler.scheduleWithFixedDelay(this::sweep, interval, interval, TimeUnit.MILLISECONDS);
    }

    public void sweep() {
        for (String queueName : queueNames) {
            try {
                List<String> reclaimed = queue.reclaimExpired(queueName);
                if (!reclaimed.isEmpty()) {
                    log.info("[lease-queue] 기한이 지난 점유 {}건을 회수했습니다. queue={}",
                            reclaimed.size(), queueName);
                }
            } catch (Exception e) {
                log.warn("[lease-queue] 점유 회수에 실패했습니다. queue={}", queueName, e);
            }
        }
    }

    @Override
    public void close() {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }
}
