package io.github.hjjang.leasequeue.autoconfigure;

import io.github.hjjang.leasequeue.LeaseQueueOptions;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code lease-queue.*} 설정.
 *
 * @author hjjang
 */
@ConfigurationProperties(prefix = "lease-queue")
public class LeaseQueueProperties extends LeaseQueueOptions {

    private boolean enabled = true;

    /** 만료 점유 회수 대상 큐 이름. 비워 두면 회수기를 띄우지 않는다. */
    private List<String> queues = new ArrayList<>();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public List<String> getQueues() {
        return queues;
    }

    public void setQueues(List<String> queues) {
        this.queues = queues;
    }
}
