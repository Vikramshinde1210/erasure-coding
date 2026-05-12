package com.demo.erasure_coding.model;

import java.util.List;
 
public record RecoveryResult(
        boolean success,
        String recoveredData,
        List<Integer> erasedShards,
        String message
) {}