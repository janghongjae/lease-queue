package io.github.hjjang.leasequeue;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Redis 한 대를 전체 테스트가 함께 쓰고, 테스트마다 비운다.
 *
 * <p>컨테이너를 테스트 클래스 단위로 띄우면 매번 매핑 포트가 바뀌므로 한 번만 띄워 재사용한다.
 *
 * @author hjjang
 */
public abstract class AbstractRedisTest {

    private static final GenericContainer<?> REDIS;
    private static final LettuceConnectionFactory CONNECTION_FACTORY;

    static {
        REDIS = new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);
        REDIS.start();
        CONNECTION_FACTORY = new LettuceConnectionFactory(
                new RedisStandaloneConfiguration(REDIS.getHost(), REDIS.getMappedPort(6379)));
        CONNECTION_FACTORY.afterPropertiesSet();
    }

    protected StringRedisTemplate redis;
    protected LeaseQueueOptions options;
    protected RedisLeaseQueue queue;

    @BeforeEach
    void setUpRedis() {
        redis = new StringRedisTemplate(CONNECTION_FACTORY);
        redis.execute((RedisCallback<Void>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
        options = new LeaseQueueOptions();
        queue = new RedisLeaseQueue(redis, options);
    }
}
