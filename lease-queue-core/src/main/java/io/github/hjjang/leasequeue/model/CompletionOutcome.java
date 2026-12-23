package io.github.hjjang.leasequeue.model;

/**
 * 완료 보고의 결과.
 * 잔여 수는 따로 집계한 값이 아니라 배치 멤버 집합의 크기에서 파생된 값이다.
 *
 * @author hjjang
 */
public record CompletionOutcome(boolean accepted, long remaining, boolean sealed) {

    /** 점유 기한이 지나 소유권이 넘어간 뒤의 뒤늦은 완료 보고. */
    public static CompletionOutcome ownershipLost() {
        return new CompletionOutcome(false, -1L, false);
    }

    /** 배치의 마지막 항목을 닫았고, 마감 후처리를 수행할 권한을 얻은 상태. */
    public boolean shouldRunBatchFinalizer() {
        return sealed;
    }
}
