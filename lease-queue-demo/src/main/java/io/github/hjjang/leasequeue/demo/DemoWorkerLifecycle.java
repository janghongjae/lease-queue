package io.github.hjjang.leasequeue.demo;

import io.github.hjjang.leasequeue.LeaseQueue;
import io.github.hjjang.leasequeue.autoconfigure.LeaseQueueProperties;
import io.github.hjjang.leasequeue.consumer.LeaseQueueWorker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

/**
 * 애플리케이션 수명주기에 소비 루프를 묶는다.
 *
 * <p>스프링이 종료 신호를 받으면 {@link #stop()}이 먼저 불리고, 여기서 선점분 반환까지 끝난 뒤에야
 * 컨테이너가 내려간다. 롤링 배포에서 유실이 생기지 않는 지점이다.
 *
 * @author hjjang
 */
@Component
public class DemoWorkerLifecycle implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(DemoWorkerLifecycle.class);

    private final LeaseQueue queue;
    private final LeaseQueueProperties properties;
    private final DemoCompletionLog completionLog;
    private final String instanceId;

    private LeaseQueueWorker worker;
    private volatile boolean running;

    public DemoWorkerLifecycle(LeaseQueue queue, LeaseQueueProperties properties,
                               DemoCompletionLog completionLog) {
        this.queue = queue;
        this.properties = properties;
        this.completionLog = completionLog;
        this.instanceId = System.getenv().getOrDefault("INSTANCE_ID", "local");
    }

    @Override
    public void start() {
        worker = new LeaseQueueWorker(queue, properties, "review", instanceId,
                task -> {
                    // 외부 모델 호출을 대신하는 지연
                    Thread.sleep(ThreadLocalRandom.current().nextInt(20, 80));
                    completionLog.record(task.taskId());
                },
                (queueName, batchId) ->
                        log.info("[demo] 배치 마감 후처리를 수행합니다. batch={}, instance={}", batchId, instanceId));
        worker.start();
        running = true;
    }

    @Override
    public void stop() {
        if (worker != null) {
            worker.close();
        }
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    public String instanceId() {
        return instanceId;
    }
}
