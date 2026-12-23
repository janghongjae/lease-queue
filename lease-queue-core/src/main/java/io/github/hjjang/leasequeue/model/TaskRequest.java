package io.github.hjjang.leasequeue.model;

/**
 * 대기열에 넣을 항목.
 * 항목 ID는 호출자가 정하며, 같은 ID로 다시 들어온 항목은 적재되지 않는다.
 *
 * @author hjjang
 */
public record TaskRequest(String taskId, String payload) {

    public TaskRequest {
        if (taskId == null || taskId.isEmpty()) {
            throw new IllegalArgumentException("[lease-queue] 항목 ID가 비어 있습니다.");
        }
        if (payload == null) {
            payload = "";
        }
    }
}
