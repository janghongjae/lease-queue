package io.github.hjjang.leasequeue;

import io.github.hjjang.leasequeue.model.IngestGuard;
import io.github.hjjang.leasequeue.model.TaskRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 적재 선점 2단계 가드의 동작.
 *
 * @author hjjang
 */
class IngestGuardTest extends AbstractRedisTest {

    @Test
    @DisplayName("같은 요청이 두 번 들어오면 두 번째는 선점에 실패한다")
    void secondIngestOfSameRequestIsRejected() {
        try (IngestGuard first = queue.beginIngest("q", "req-1")) {
            assertThat(first.acquired()).isTrue();

            try (IngestGuard second = queue.beginIngest("q", "req-1")) {
                assertThat(second.acquired()).isFalse();
            }
            first.commit();
        }
    }

    @Test
    @DisplayName("승격한 뒤에는 유효기간 동안 같은 요청을 계속 막는다")
    void committedIngestKeepsBlocking() {
        try (IngestGuard guard = queue.beginIngest("q", "req-2")) {
            queue.enqueue("q", "batch-1", List.of(new TaskRequest("t1", "{}")));
            guard.commit();
        }

        try (IngestGuard retry = queue.beginIngest("q", "req-2")) {
            assertThat(retry.acquired()).isFalse();
        }
        assertThat(queue.pendingCount("q")).isEqualTo(1L);
    }

    @Test
    @DisplayName("적재하다 빠져나가면 선점이 즉시 풀려 재시도를 막지 않는다")
    void abortedIngestReleasesImmediately() {
        try (IngestGuard guard = queue.beginIngest("q", "req-3")) {
            assertThat(guard.acquired()).isTrue();
            // commit 없이 빠져나간다 — 적재 도중 실패한 상황
        }

        try (IngestGuard retry = queue.beginIngest("q", "req-3")) {
            assertThat(retry.acquired()).isTrue();
            retry.commit();
        }
    }

    @Test
    @DisplayName("승격 전 선점은 짧은 만료만 갖는다")
    void unpromotedIngestExpiresQuickly() {
        options.setIngestHoldTtl(Duration.ofSeconds(5));
        IngestGuard guard = queue.beginIngest("q", "req-4");
        assertThat(guard.acquired()).isTrue();

        Long ttl = redis.getExpire("lq:{q}:ingest:req-4");
        assertThat(ttl).isNotNull().isLessThanOrEqualTo(5L).isGreaterThan(0L);
    }
}
