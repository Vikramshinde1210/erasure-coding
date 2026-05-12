package com.demo.erasure_coding.model;

import java.util.List;
 
public record ErasureResult(
        String originalData,
        int dataShards,
        int parityShards,
        List<ShardInfo> shards,
        String storageOverhead
) {
    public record ShardInfo(int index, String type, String hexContent, boolean present) {}
}