package com.demo.erasure_coding.service;

import com.backblaze.erasure.ReedSolomon;
import com.demo.erasure_coding.model.ErasureConfig;
import com.demo.erasure_coding.model.ErasureResult;
import com.demo.erasure_coding.model.RecoveryResult;
import org.springframework.stereotype.Service;
 
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
 
/**
 * Core Reed-Solomon erasure coding service.
 *
 * Reed-Solomon works over Galois Field arithmetic. The key idea:
 *   - Split original data into N "data shards"
 *   - Compute M "parity shards" using RS polynomial math
 *   - Any N shards (out of N+M total) can reconstruct original data
 *
 * Storage overhead = M/N  (e.g. 4+2 scheme = 50% overhead vs 200% for 3x replication)
 */
@Service
public class ReedSolomonService {
 
    /**
     * Encode a message string into shards.
     *
     * @param message     plaintext to encode
     * @param config      erasure config (data + parity shards)
     * @return ErasureResult with all shards
     */
    public ErasureResult encode(String message, ErasureConfig config) {
        byte[] data = message.getBytes(StandardCharsets.UTF_8);
 
        // Calculate shard size — must be equal for all shards
        // We pad data to be divisible by dataShards
        int shardSize = (data.length + config.dataShards() - 1) / config.dataShards();
        int paddedLength = shardSize * config.dataShards();
 
        byte[] paddedData = Arrays.copyOf(data, paddedLength); // zero-padded
 
        // Build 2D shard array: [totalShards][shardSize]
        byte[][] shards = new byte[config.totalShards()][shardSize];
 
        // Fill data shards
        for (int i = 0; i < config.dataShards(); i++) {
            System.arraycopy(paddedData, i * shardSize, shards[i], 0, shardSize);
        }
 
        // Parity shards start empty — RS will compute them
        for (int i = config.dataShards(); i < config.totalShards(); i++) {
            shards[i] = new byte[shardSize];
        }
 
        // Run Reed-Solomon encoding
        ReedSolomon rs = ReedSolomon.create(config.dataShards(), config.parityShards());
        rs.encodeParity(shards, 0, shardSize);
 
        // Build response
        List<ErasureResult.ShardInfo> shardInfos = new ArrayList<>();
        HexFormat hex = HexFormat.of();
        for (int i = 0; i < config.totalShards(); i++) {
            String type = i < config.dataShards() ? "DATA" : "PARITY";
            shardInfos.add(new ErasureResult.ShardInfo(i, type, hex.formatHex(shards[i]), true));
        }
 
        String overhead = String.format("%.1f%% (vs %.1f%% for %dx replication)",
                (double) config.parityShards() / config.dataShards() * 100,
                (double) (config.parityShards() + config.dataShards()) / config.dataShards() * 100 - 100,
                config.parityShards() + 1);
 
        return new ErasureResult(message, config.dataShards(), config.parityShards(), shardInfos, overhead);
    }
 
    /**
     * Simulate losing some shards and recover original data.
     *
     * @param message      original message (we re-encode to get shards, then erase some)
     * @param config       erasure config
     * @param erasedShards list of shard indices to "lose" (simulate disk failure)
     * @return RecoveryResult with recovered message
     */
    public RecoveryResult recover(String message, ErasureConfig config, List<Integer> erasedShards) {
        if (erasedShards.size() > config.parityShards()) {
            return new RecoveryResult(false, null, erasedShards,
                    String.format("Too many failures! Lost %d shards but can only tolerate %d.",
                            erasedShards.size(), config.parityShards()));
        }
 
        byte[] data = message.getBytes(StandardCharsets.UTF_8);
        int originalLength = data.length;
 
        int shardSize = (data.length + config.dataShards() - 1) / config.dataShards();
        int paddedLength = shardSize * config.dataShards();
        byte[] paddedData = Arrays.copyOf(data, paddedLength);
 
        byte[][] shards = new byte[config.totalShards()][shardSize];
        for (int i = 0; i < config.dataShards(); i++) {
            System.arraycopy(paddedData, i * shardSize, shards[i], 0, shardSize);
        }
 
        ReedSolomon rs = ReedSolomon.create(config.dataShards(), config.parityShards());
        rs.encodeParity(shards, 0, shardSize);
 
        // Track which shards are present
        boolean[] shardPresent = new boolean[config.totalShards()];
        Arrays.fill(shardPresent, true);
 
        // Simulate erasure: Backblaze ReedSolomon requires a non-null byte[] per index;
        // missing shards are zeroed buffers with shardPresent=false (decodeMissing fills them).
        for (int idx : erasedShards) {
            shards[idx] = new byte[shardSize];
            shardPresent[idx] = false;
        }
 
        // RS decode: reconstruct missing shards
        rs.decodeMissing(shards, shardPresent, 0, shardSize);
 
        // Reassemble original data from data shards
        byte[] recovered = new byte[paddedLength];
        for (int i = 0; i < config.dataShards(); i++) {
            System.arraycopy(shards[i], 0, recovered, i * shardSize, shardSize);
        }
 
        // Trim padding back to original length
        String recoveredMessage = new String(recovered, 0, originalLength, StandardCharsets.UTF_8);
 
        return new RecoveryResult(true, recoveredMessage, erasedShards,
                String.format("Successfully recovered after losing shards: %s", erasedShards));
    }
 
    /**
     * Compare storage overhead: erasure coding vs replication
     */
    public String compareOverhead(int dataSizeBytes, ErasureConfig config, int replicationFactor) {
        double erasureTotalBytes = dataSizeBytes * (1.0 + (double) config.parityShards() / config.dataShards());
        double replicationTotalBytes = (double) dataSizeBytes * replicationFactor;
 
        return String.format("""
                === Storage Overhead Comparison ===
                Original Data:       %,d bytes
                
                Erasure Coding (%d+%d):
                  Total stored:      %,.0f bytes
                  Overhead:          %.1f%%
                  Failure tolerance: %d disk(s)
                
                Replication (x%d):
                  Total stored:      %,.0f bytes
                  Overhead:          %.1f%%
                  Failure tolerance: %d disk(s)
                
                Savings with Erasure Coding: %,.0f bytes (%.1f%% less storage)
                """,
                dataSizeBytes,
                config.dataShards(), config.parityShards(),
                erasureTotalBytes, (erasureTotalBytes / dataSizeBytes - 1) * 100,
                config.parityShards(),
                replicationFactor,
                replicationTotalBytes, (replicationTotalBytes / dataSizeBytes - 1) * 100,
                replicationFactor - 1,
                replicationTotalBytes - erasureTotalBytes,
                (1 - erasureTotalBytes / replicationTotalBytes) * 100
        );
    }
}