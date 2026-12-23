package io.github.hjjang.leasequeue.autoconfigure;

import io.github.hjjang.leasequeue.LeaseQueue;
import io.github.hjjang.leasequeue.RedisLeaseQueue;
import io.github.hjjang.leasequeue.recovery.ExpiredLeaseSweeper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 대기열과 회수기를 등록하는 자동 구성.
 *
 * @author hjjang
 */
@AutoConfiguration(after = RedisAutoConfiguration.class)
@ConditionalOnClass(StringRedisTemplate.class)
@ConditionalOnProperty(prefix = "lease-queue", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(LeaseQueueProperties.class)
public class LeaseQueueAutoConfiguration {

    @Bean
    @ConditionalOnBean(StringRedisTemplate.class)
    @ConditionalOnMissingBean(LeaseQueue.class)
    public LeaseQueue leaseQueue(StringRedisTemplate redisTemplate, LeaseQueueProperties properties) {
        return new RedisLeaseQueue(redisTemplate, properties);
    }

    /**
     * 기동 시 한 번 쓸어 담고, 이후 주기적으로 기한이 지난 점유를 회수한다.
     * 재시작 전에 남아 있던 점유가 먼저 정리되므로 메모리 복원 과정이 따로 필요 없다.
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnBean(LeaseQueue.class)
    @ConditionalOnMissingBean(ExpiredLeaseSweeper.class)
    @ConditionalOnProperty(prefix = "lease-queue", name = "queues")
    public ExpiredLeaseSweeper expiredLeaseSweeper(LeaseQueue leaseQueue, LeaseQueueProperties properties) {
        ExpiredLeaseSweeper sweeper = new ExpiredLeaseSweeper(leaseQueue, properties, properties.getQueues());
        sweeper.start();
        return sweeper;
    }
}
