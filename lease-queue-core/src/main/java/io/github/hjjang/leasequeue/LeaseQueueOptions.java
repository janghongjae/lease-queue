package io.github.hjjang.leasequeue;

import java.time.Duration;

/**
 * 대기열 동작 설정.
 *
 * @author hjjang
 */
public class LeaseQueueOptions {

    private String keyPrefix = "lq";
    private Duration leaseDuration = Duration.ofSeconds(30);
    private Duration heartbeatInterval = Duration.ofSeconds(10);
    private int claimBatchSize = 32;
    private Duration ingestHoldTtl = Duration.ofSeconds(30);
    private Duration ingestRetainTtl = Duration.ofHours(24);
    private Duration batchSealTtl = Duration.ofHours(24);
    private int reclaimBatchSize = 256;
    private Duration reclaimInterval = Duration.ofSeconds(5);
    private Duration shutdownGrace = Duration.ofSeconds(30);
    private Duration idlePollInterval = Duration.ofMillis(500);

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public void setKeyPrefix(String keyPrefix) {
        this.keyPrefix = keyPrefix;
    }

    /** 선점한 항목을 붙들 수 있는 기한. 이 기한이 지나면 다른 인스턴스가 거둬 간다. */
    public Duration getLeaseDuration() {
        return leaseDuration;
    }

    public void setLeaseDuration(Duration leaseDuration) {
        this.leaseDuration = leaseDuration;
    }

    /** 처리가 길어질 때 기한을 연장하는 주기. 기한보다 충분히 짧아야 한다. */
    public Duration getHeartbeatInterval() {
        return heartbeatInterval;
    }

    public void setHeartbeatInterval(Duration heartbeatInterval) {
        this.heartbeatInterval = heartbeatInterval;
    }

    /** 한 번에 선점할 항목 수. 소비는 한 건씩이고 이 값은 내부 버퍼 크기다. */
    public int getClaimBatchSize() {
        return claimBatchSize;
    }

    public void setClaimBatchSize(int claimBatchSize) {
        this.claimBatchSize = claimBatchSize;
    }

    /** 적재 선점 1단계의 짧은 만료. */
    public Duration getIngestHoldTtl() {
        return ingestHoldTtl;
    }

    public void setIngestHoldTtl(Duration ingestHoldTtl) {
        this.ingestHoldTtl = ingestHoldTtl;
    }

    /** 적재 성공 후 중복 요청을 막아 두는 기간. */
    public Duration getIngestRetainTtl() {
        return ingestRetainTtl;
    }

    public void setIngestRetainTtl(Duration ingestRetainTtl) {
        this.ingestRetainTtl = ingestRetainTtl;
    }

    public Duration getBatchSealTtl() {
        return batchSealTtl;
    }

    public void setBatchSealTtl(Duration batchSealTtl) {
        this.batchSealTtl = batchSealTtl;
    }

    public int getReclaimBatchSize() {
        return reclaimBatchSize;
    }

    public void setReclaimBatchSize(int reclaimBatchSize) {
        this.reclaimBatchSize = reclaimBatchSize;
    }

    public Duration getReclaimInterval() {
        return reclaimInterval;
    }

    public void setReclaimInterval(Duration reclaimInterval) {
        this.reclaimInterval = reclaimInterval;
    }

    /** 종료 신호를 받은 뒤 진행 중인 항목이 끝나기를 기다리는 한도. */
    public Duration getShutdownGrace() {
        return shutdownGrace;
    }

    public void setShutdownGrace(Duration shutdownGrace) {
        this.shutdownGrace = shutdownGrace;
    }

    /** 대기열이 비었을 때 다시 들여다보기까지의 간격. */
    public Duration getIdlePollInterval() {
        return idlePollInterval;
    }

    public void setIdlePollInterval(Duration idlePollInterval) {
        this.idlePollInterval = idlePollInterval;
    }
}
