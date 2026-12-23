package io.github.hjjang.leasequeue.demo;

import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 이 인스턴스가 처리한 항목을 기록해, 두 인스턴스가 실제로 나눠 가졌는지 눈으로 확인하게 한다.
 *
 * @author hjjang
 */
@Component
public class DemoCompletionLog {

    private final Set<String> completed = ConcurrentHashMap.newKeySet();

    public void record(String taskId) {
        completed.add(taskId);
    }

    public int count() {
        return completed.size();
    }
}
