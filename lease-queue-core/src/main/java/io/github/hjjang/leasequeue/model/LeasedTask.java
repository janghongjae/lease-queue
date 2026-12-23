package io.github.hjjang.leasequeue.model;

/**
 * 선점에 성공해 소유권과 기한을 얻은 항목.
 * 기한 안에 완료하거나 반환하지 않으면 다른 인스턴스가 거둬 간다.
 *
 * @author hjjang
 */
public record LeasedTask(String taskId, String batchId, String payload) {
}
