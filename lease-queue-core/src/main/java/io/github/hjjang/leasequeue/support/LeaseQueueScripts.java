package io.github.hjjang.leasequeue.support;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

/**
 * 대기열 연산 스크립트 묶음.
 *
 * <p>여러 키에 걸친 상태 전이를 한 번의 원자 연산으로 묶기 위해 Lua로 둔다.
 * 자바에서 여러 명령으로 나누면 그 사이에 다른 인스턴스가 끼어들 수 있다.
 *
 * @author hjjang
 */
public final class LeaseQueueScripts {

    public final RedisScript<Long> ingestAcquire = load("ingest-acquire", Long.class);
    public final RedisScript<Long> ingestPromote = load("ingest-promote", Long.class);
    public final RedisScript<Long> ingestAbort = load("ingest-abort", Long.class);
    public final RedisScript<Long> enqueue = load("enqueue", Long.class);
    public final RedisScript<Long> heartbeat = load("heartbeat", Long.class);
    public final RedisScript<Long> release = load("release", Long.class);

    @SuppressWarnings("rawtypes")
    public final RedisScript<List> claim = load("claim", List.class);
    @SuppressWarnings("rawtypes")
    public final RedisScript<List> complete = load("complete", List.class);
    @SuppressWarnings("rawtypes")
    public final RedisScript<List> reclaim = load("reclaim", List.class);

    private static <T> RedisScript<T> load(String name, Class<T> resultType) {
        DefaultRedisScript<T> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("leasequeue/script/" + name + ".lua"));
        script.setResultType(resultType);
        return script;
    }
}
