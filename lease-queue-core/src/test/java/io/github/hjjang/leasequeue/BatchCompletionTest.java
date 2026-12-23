package io.github.hjjang.leasequeue;

import io.github.hjjang.leasequeue.model.CompletionOutcome;
import io.github.hjjang.leasequeue.model.LeasedTask;
import io.github.hjjang.leasequeue.model.TaskRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 완료 판정이 카운터가 아니라 멤버 집합에서 파생된다는 점의 검증.
 *
 * @author hjjang
 */
class BatchCompletionTest extends AbstractRedisTest {

    @Test
    @DisplayName("같은 항목을 두 번 완료해도 잔여 수가 어긋나지 않는다")
    void duplicateCompletionKeepsRemainingConsistent() {
        queue.enqueue("q", "b1", List.of(
                new TaskRequest("t1", ""), new TaskRequest("t2", ""), new TaskRequest("t3", "")));
        List<LeasedTask> leased = queue.claim("q", "owner-a", 3);
        assertThat(leased).hasSize(3);

        CompletionOutcome first = queue.complete("q", "owner-a", "t1", "b1");
        CompletionOutcome again = queue.complete("q", "owner-a", "t1", "b1");

        assertThat(first.remaining()).isEqualTo(2L);
        assertThat(again.remaining()).isEqualTo(2L);
        assertThat(queue.remainingCount("q", "b1")).isEqualTo(2L);
    }

    @Test
    @DisplayName("마지막 항목을 닫은 호출자 하나만 마감 권한을 얻는다")
    void onlyOneCallerSealsTheBatch() {
        queue.enqueue("q", "b2", List.of(new TaskRequest("t1", "")));
        queue.claim("q", "owner-a", 1);

        CompletionOutcome sealing = queue.complete("q", "owner-a", "t1", "b2");
        CompletionOutcome repeated = queue.complete("q", "owner-a", "t1", "b2");

        assertThat(sealing.remaining()).isZero();
        assertThat(sealing.shouldRunBatchFinalizer()).isTrue();
        assertThat(repeated.remaining()).isZero();
        assertThat(repeated.shouldRunBatchFinalizer()).isFalse();
    }

    @Test
    @DisplayName("같은 항목을 중복 적재해도 큐가 부풀지 않는다")
    void reEnqueueOfSameTaskIsIgnored() {
        long first = queue.enqueue("q", "b3", List.of(new TaskRequest("t1", ""), new TaskRequest("t2", "")));
        long second = queue.enqueue("q", "b3", List.of(new TaskRequest("t1", ""), new TaskRequest("t3", "")));

        assertThat(first).isEqualTo(2L);
        assertThat(second).isEqualTo(1L);
        assertThat(queue.pendingCount("q")).isEqualTo(3L);
        assertThat(queue.remainingCount("q", "b3")).isEqualTo(3L);
    }

    @Test
    @DisplayName("점유 기한이 지나 소유권이 넘어가면 뒤늦은 완료 보고는 버린다")
    void lateCompletionAfterOwnershipTransferIsRejected() throws InterruptedException {
        options.setLeaseDuration(Duration.ofMillis(1));
        queue.enqueue("q", "b4", List.of(new TaskRequest("t1", "")));
        queue.claim("q", "owner-a", 1);

        // 기한이 지나 회수된 뒤 다른 인스턴스가 같은 항목을 집어간 상황
        Thread.sleep(50);
        assertThat(queue.reclaimExpired("q")).containsExactly("t1");
        assertThat(queue.claim("q", "owner-b", 1)).hasSize(1);

        CompletionOutcome late = queue.complete("q", "owner-a", "t1", "b4");
        assertThat(late.accepted()).isFalse();
        assertThat(queue.remainingCount("q", "b4")).isEqualTo(1L);
    }
}
