package io.github.hjjang.leasequeue.consumer;

import io.github.hjjang.leasequeue.model.LeasedTask;

/**
 * 선점한 항목 하나를 처리하는 지점.
 *
 * <p>예외를 던지면 그 항목은 대기열 앞으로 되돌아가 다른 인스턴스가 이어받는다.
 * 같은 항목이 두 번 처리될 수 있으므로 구현은 멱등이어야 한다.
 *
 * @author hjjang
 */
@FunctionalInterface
public interface TaskHandler {

    void handle(LeasedTask task) throws Exception;
}
