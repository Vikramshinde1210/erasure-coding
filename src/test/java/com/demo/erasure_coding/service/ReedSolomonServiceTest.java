package com.demo.erasure_coding.service;

import com.demo.erasure_coding.model.ErasureConfig;
import com.demo.erasure_coding.model.ErasureResult;
import com.demo.erasure_coding.model.RecoveryResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
 
import java.util.List;
 
import static org.assertj.core.api.Assertions.assertThat;
 
class ReedSolomonServiceTest {
 
    private ReedSolomonService service;
 
    @BeforeEach
    void setUp() {
        service = new ReedSolomonService();
    }
 
    @Test
    @DisplayName("Encode produces correct number of shards")
    void encode_producesCorrectShardCount() {
        ErasureConfig config = new ErasureConfig(4, 2);
        ErasureResult result = service.encode("Hello, Erasure Coding!", config);
 
        assertThat(result.shards()).hasSize(6);
        assertThat(result.shards().stream().filter(s -> s.type().equals("DATA"))).hasSize(4);
        assertThat(result.shards().stream().filter(s -> s.type().equals("PARITY"))).hasSize(2);
    }
 
    @Test
    @DisplayName("Recover succeeds when shards lost <= parity count")
    void recover_succeedsWithinTolerance() {
        ErasureConfig config = new ErasureConfig(4, 2);
        String original = "Distributed systems are resilient!";
 
        RecoveryResult result = service.recover(original, config, List.of(1, 4));
 
        assertThat(result.success()).isTrue();
        assertThat(result.recoveredData()).isEqualTo(original);
    }
 
    @Test
    @DisplayName("Recover fails when too many shards lost")
    void recover_failsWhenTooManyShardsMissing() {
        ErasureConfig config = new ErasureConfig(4, 2);
        RecoveryResult result = service.recover("Too many failures!", config, List.of(0, 1, 2));
 
        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("Too many failures");
    }
 
    @Test
    @DisplayName("Recovery works losing only parity shards")
    void recover_succeedsLosingOnlyParityShards() {
        ErasureConfig config = new ErasureConfig(4, 2);
        String original = "Only parity shards lost";
 
        RecoveryResult result = service.recover(original, config, List.of(4, 5));
 
        assertThat(result.success()).isTrue();
        assertThat(result.recoveredData()).isEqualTo(original);
    }
 
    @Test
    @DisplayName("Encode works with different shard configurations")
    void encode_worksWith6Plus3Config() {
        ErasureConfig config = new ErasureConfig(6, 3);
        ErasureResult result = service.encode("HDFS-style encoding with 6+3 scheme", config);
 
        assertThat(result.shards()).hasSize(9);
    }
}