package io.github.hjjang.leasequeue.consumer;

/**
 * 배치의 마지막 항목이 닫힌 뒤 한 번만 수행할 마감 후처리.
 *
 * <p>여러 인스턴스가 동시에 마지막 항목을 끝내더라도 선점에 성공한 하나만 호출된다.
 *
 * @author hjjang
 */
@FunctionalInterface
public interface BatchFinalizer {

    void onBatchSealed(String queue, String batchId);
}
