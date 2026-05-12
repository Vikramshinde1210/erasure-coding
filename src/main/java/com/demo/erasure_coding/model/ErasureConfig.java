package com.demo.erasure_coding.model;

public record ErasureConfig(int dataShards, int parityShards) {
 
    public int totalShards() {
        return dataShards + parityShards;
    }
 
    @Override
    public String toString() {
        return String.format("ErasureConfig{data=%d, parity=%d, total=%d, overhead=%.1f%%}",
                dataShards, parityShards, totalShards(),
                (double) parityShards / dataShards * 100);
    }
}