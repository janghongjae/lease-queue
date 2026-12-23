package io.github.hjjang.leasequeue;

import io.github.hjjang.leasequeue.model.CompletionOutcome;
import io.github.hjjang.leasequeue.model.IngestGuard;
import io.github.hjjang.leasequeue.model.LeasedTask;
import io.github.hjjang.leasequeue.model.TaskRequest;

import java.util.Collection;
import java.util.List;

/**
 * 여러 인스턴스가 공유 저장소 하나를 원본으로 두고 나눠 쓰는 작업 큐.
 *
 * <p>설계 원칙 세 가지를 전제로 한다.
 * <ul>
 *   <li>완료 여부를 상태값으로 추론하지 않고 항목의 존재 여부로만 판단한다.</li>
 *   <li>잔여량은 카운터가 아니라 집합 크기에서 파생한다.</li>
 *   <li>모든 연산은 재실행할 수 있도록 멱등을 전제로 한다.</li>
 * </ul>
 *
 * @author hjjang
 */
public interface LeaseQueue {

    /**
     * 같은 요청이 두 번 적재되지 않도록 적재 구간을 선점한다.
     *
     * @param requestId 요청을 식별하는 값. 재시도해도 같아야 한다.
     */
    IngestGuard beginIngest(String queue, String requestId);

    /**
     * 배치에 속한 항목을 대기열에 넣는다.
     *
     * @return 실제로 새로 들어간 항목 수
     */
    long enqueue(String queue, String batchId, List<TaskRequest> tasks);

    /**
     * 대기 중인 항목을 최대 {@code max}건까지 선점한다.
     * 대기 → 처리중 전이가 한 번의 원자 연산이라 같은 항목이 두 인스턴스에 배정되지 않는다.
     */
    List<LeasedTask> claim(String queue, String owner, int max);

    /** 처리가 길어지는 항목의 점유 기한을 연장한다. */
    long heartbeat(String queue, String owner, Collection<String> taskIds);

    /** 항목 완료를 기록하고 배치 마감 여부를 돌려준다. */
    CompletionOutcome complete(String queue, String owner, String taskId, String batchId);

    /** 선점했으나 처리하지 못한 항목을 대기열 앞으로 되돌린다. */
    long release(String queue, String owner, Collection<String> taskIds);

    /** 기한이 지난 점유를 거둬 대기열로 되돌린다. */
    List<String> reclaimExpired(String queue);

    /** 대기 중인 항목 수. */
    long pendingCount(String queue);

    /** 처리중인 항목 수. */
    long inFlightCount(String queue);

    /** 배치에 남아 있는 항목 수. */
    long remainingCount(String queue, String batchId);
}
