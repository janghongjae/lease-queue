package io.github.hjjang.leasequeue.model;

/**
 * 적재 구간을 감싸는 2단계 선점.
 *
 * <p>1단계는 짧은 만료로 자리만 잡는다. 적재 도중 프로세스가 죽어도 곧 풀려 재시도를 막지 않는다.
 * 적재가 끝난 뒤 {@link #commit()}으로 긴 유효기간으로 승격해야 중복 적재 차단이 유지된다.
 *
 * <p>{@link AutoCloseable}이므로 try-with-resources를 벗어날 때까지 승격되지 않았으면 선점을 되돌린다.
 *
 * @author hjjang
 */
public interface IngestGuard extends AutoCloseable {

    /** 선점에 성공했는지 여부. 거짓이면 같은 요청이 이미 처리 중이거나 처리된 것이다. */
    boolean acquired();

    /** 적재 성공을 확정하고 긴 유효기간으로 승격한다. */
    void commit();

    @Override
    void close();
}
