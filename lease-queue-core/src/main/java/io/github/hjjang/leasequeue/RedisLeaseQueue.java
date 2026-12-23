package io.github.hjjang.leasequeue;

import io.github.hjjang.leasequeue.model.CompletionOutcome;
import io.github.hjjang.leasequeue.model.IngestGuard;
import io.github.hjjang.leasequeue.model.LeasedTask;
import io.github.hjjang.leasequeue.model.TaskRequest;
import io.github.hjjang.leasequeue.support.LeaseQueueKeys;
import io.github.hjjang.leasequeue.support.LeaseQueueScripts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Redis를 단일 원본으로 두는 {@link LeaseQueue} 구현.
 *
 * @author hjjang
 */
public class RedisLeaseQueue implements LeaseQueue {

    private static final Logger log = LoggerFactory.getLogger(RedisLeaseQueue.class);

    private final StringRedisTemplate redis;
    private final LeaseQueueOptions options;
    private final LeaseQueueScripts scripts = new LeaseQueueScripts();

    public RedisLeaseQueue(StringRedisTemplate redis, LeaseQueueOptions options) {
        this.redis = redis;
        this.options = options;
    }

    @Override
    public IngestGuard beginIngest(String queue, String requestId) {
        String key = keys(queue).ingest(requestId);
        String token = UUID.randomUUID().toString();
        Long acquired = redis.execute(scripts.ingestAcquire, List.of(key),
                token, String.valueOf(options.getIngestHoldTtl().toMillis()));
        return new RedisIngestGuard(key, token, acquired != null && acquired == 1L);
    }

    @Override
    public long enqueue(String queue, String batchId, List<TaskRequest> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            return 0L;
        }
        LeaseQueueKeys k = keys(queue);
        List<String> args = new ArrayList<>(tasks.size() * 2 + 1);
        args.add(batchId);
        for (TaskRequest task : tasks) {
            args.add(task.taskId());
            args.add(task.payload());
        }
        Long added = redis.execute(scripts.enqueue,
                List.of(k.pending(), k.payload(), k.taskBatch(), k.batchMembers(batchId)),
                args.toArray());
        return added == null ? 0L : added;
    }

    @Override
    public List<LeasedTask> claim(String queue, String owner, int max) {
        if (max <= 0) {
            return Collections.emptyList();
        }
        LeaseQueueKeys k = keys(queue);
        long deadline = System.currentTimeMillis() + options.getLeaseDuration().toMillis();
        @SuppressWarnings("unchecked")
        List<String> flat = redis.execute(scripts.claim,
                List.of(k.pending(), k.lease(), k.owner(), k.payload(), k.taskBatch()),
                owner, String.valueOf(max), String.valueOf(deadline));
        if (flat == null || flat.isEmpty()) {
            return Collections.emptyList();
        }
        List<LeasedTask> leased = new ArrayList<>(flat.size() / 3);
        for (int i = 0; i + 2 < flat.size(); i += 3) {
            leased.add(new LeasedTask(flat.get(i), flat.get(i + 1), flat.get(i + 2)));
        }
        return leased;
    }

    @Override
    public long heartbeat(String queue, String owner, Collection<String> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            return 0L;
        }
        LeaseQueueKeys k = keys(queue);
        long deadline = System.currentTimeMillis() + options.getLeaseDuration().toMillis();
        List<String> args = new ArrayList<>(taskIds.size() + 2);
        args.add(owner);
        args.add(String.valueOf(deadline));
        args.addAll(taskIds);
        Long renewed = redis.execute(scripts.heartbeat, List.of(k.lease(), k.owner()), args.toArray());
        return renewed == null ? 0L : renewed;
    }

    @Override
    public CompletionOutcome complete(String queue, String owner, String taskId, String batchId) {
        LeaseQueueKeys k = keys(queue);
        @SuppressWarnings("unchecked")
        List<Long> result = redis.execute(scripts.complete,
                List.of(k.pending(), k.lease(), k.owner(), k.payload(), k.taskBatch(),
                        k.batchMembers(batchId), k.batchSeal(batchId)),
                owner, taskId, String.valueOf(options.getBatchSealTtl().toMillis()));
        if (result == null || result.size() < 3) {
            return CompletionOutcome.ownershipLost();
        }
        boolean accepted = result.get(0) == 1L;
        if (!accepted) {
            log.debug("[lease-queue] 소유권이 넘어간 뒤의 완료 보고를 버립니다. queue={}, task={}", queue, taskId);
            return CompletionOutcome.ownershipLost();
        }
        return new CompletionOutcome(true, result.get(1), result.get(2) == 1L);
    }

    @Override
    public long release(String queue, String owner, Collection<String> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            return 0L;
        }
        LeaseQueueKeys k = keys(queue);
        List<String> args = new ArrayList<>(taskIds.size() + 1);
        args.add(owner);
        args.addAll(taskIds);
        Long released = redis.execute(scripts.release, k.lifecycleKeys(), args.toArray());
        return released == null ? 0L : released;
    }

    @Override
    public List<String> reclaimExpired(String queue) {
        LeaseQueueKeys k = keys(queue);
        @SuppressWarnings("unchecked")
        List<String> reclaimed = redis.execute(scripts.reclaim, k.lifecycleKeys(),
                String.valueOf(System.currentTimeMillis()),
                String.valueOf(options.getReclaimBatchSize()));
        return reclaimed == null ? Collections.emptyList() : reclaimed;
    }

    @Override
    public long pendingCount(String queue) {
        Long size = redis.opsForList().size(keys(queue).pending());
        return size == null ? 0L : size;
    }

    @Override
    public long inFlightCount(String queue) {
        Long size = redis.opsForZSet().zCard(keys(queue).lease());
        return size == null ? 0L : size;
    }

    @Override
    public long remainingCount(String queue, String batchId) {
        Long size = redis.opsForSet().size(keys(queue).batchMembers(batchId));
        return size == null ? 0L : size;
    }

    private LeaseQueueKeys keys(String queue) {
        return new LeaseQueueKeys(options.getKeyPrefix(), queue);
    }

    /**
     * 적재 구간을 감싸는 2단계 선점의 Redis 구현.
     */
    private final class RedisIngestGuard implements IngestGuard {

        private final String key;
        private final String token;
        private final boolean acquired;
        private boolean settled;

        private RedisIngestGuard(String key, String token, boolean acquired) {
            this.key = key;
            this.token = token;
            this.acquired = acquired;
        }

        @Override
        public boolean acquired() {
            return acquired;
        }

        @Override
        public void commit() {
            if (!acquired || settled) {
                return;
            }
            redis.execute(scripts.ingestPromote, List.of(key),
                    token, String.valueOf(options.getIngestRetainTtl().toMillis()));
            settled = true;
        }

        @Override
        public void close() {
            if (!acquired || settled) {
                return;
            }
            // 승격하지 못하고 빠져나간 적재는 실패로 보고 선점을 즉시 되돌린다.
            redis.execute(scripts.ingestAbort, List.of(key), token);
            settled = true;
        }
    }
}
