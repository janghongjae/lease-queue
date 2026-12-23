package io.github.hjjang.leasequeue.support;

import java.util.List;

/**
 * 한 대기열이 쓰는 키 묶음.
 *
 * <p>모든 키가 큐 이름을 해시 태그로 공유한다. 클러스터에서도 한 슬롯에 모여,
 * 여러 키를 건드리는 원자 연산을 그대로 쓸 수 있다. 큐 하나가 곧 슬롯 단위다.
 *
 * @author hjjang
 */
public final class LeaseQueueKeys {

    private final String prefix;
    private final String queue;

    public LeaseQueueKeys(String prefix, String queue) {
        this.prefix = prefix;
        this.queue = queue;
    }

    public String queue() {
        return queue;
    }

    /** 처리를 기다리는 항목 ID 목록. */
    public String pending() {
        return base() + ":pending";
    }

    /** 처리중 항목의 점유 기한. 점수가 만료 시각이라 기한이 지난 것만 골라낼 수 있다. */
    public String lease() {
        return base() + ":lease";
    }

    /** 처리중 항목의 소유 인스턴스. */
    public String owner() {
        return base() + ":owner";
    }

    public String payload() {
        return base() + ":payload";
    }

    public String taskBatch() {
        return base() + ":task-batch";
    }

    /** 배치에 남아 있는 항목 집합. 이 집합이 비는 순간이 배치 완료다. */
    public String batchMembers(String batchId) {
        return base() + ":batch:" + batchId + ":members";
    }

    /** 마감 후처리를 단 하나의 인스턴스만 수행하게 하는 선점 키. */
    public String batchSeal(String batchId) {
        return base() + ":batch:" + batchId + ":seal";
    }

    public String ingest(String requestId) {
        return base() + ":ingest:" + requestId;
    }

    /** 대기열·점유 기한·소유자 — 회수와 반환이 함께 건드리는 세 키. */
    public List<String> lifecycleKeys() {
        return List.of(pending(), lease(), owner());
    }

    private String base() {
        return prefix + ":{" + queue + "}";
    }
}
