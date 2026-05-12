package com.demo.erasure_coding.controller;


import com.demo.erasure_coding.model.ErasureConfig;
import com.demo.erasure_coding.model.ErasureResult;
import com.demo.erasure_coding.model.RecoveryResult;
import com.demo.erasure_coding.service.ReedSolomonService;
import org.springframework.web.bind.annotation.*;
 
import java.util.List;
import java.util.Map;
 
/**
 * REST API to demo erasure coding operations.
 *
 * Try these endpoints via curl or Postman:
 *   POST /api/erasure/encode
 *   POST /api/erasure/recover
 *   GET  /api/erasure/compare
 */
@RestController
@RequestMapping("/api/erasure")
public class ErasureCodingController {
 
    private final ReedSolomonService reedSolomonService;
 
    public ErasureCodingController(ReedSolomonService reedSolomonService) {
        this.reedSolomonService = reedSolomonService;
    }
 
    /**
     * Encode a message into erasure-coded shards.
     *
     * POST /api/erasure/encode
     * Body: { "message": "Hello, World!", "dataShards": 4, "parityShards": 2 }
     */
    @PostMapping("/encode")
    public ErasureResult encode(@RequestBody EncodeRequest request) {
        ErasureConfig config = new ErasureConfig(
                request.dataShards() != 0 ? request.dataShards() : 4,
                request.parityShards() != 0 ? request.parityShards() : 2
        );
        return reedSolomonService.encode(request.message(), config);
    }
 
    /**
     * Simulate shard loss and recover original data.
     *
     * POST /api/erasure/recover
     * Body: { "message": "Hello!", "dataShards": 4, "parityShards": 2, "erasedShards": [0, 2] }
     */
    @PostMapping("/recover")
    public RecoveryResult recover(@RequestBody RecoverRequest request) {
        ErasureConfig config = new ErasureConfig(request.dataShards(), request.parityShards());
        return reedSolomonService.recover(request.message(), config, request.erasedShards());
    }
 
    /**
     * Compare storage overhead of erasure coding vs replication.
     *
     * GET /api/erasure/compare?dataSize=1073741824&dataShards=4&parityShards=2&replicationFactor=3
     */
    @GetMapping("/compare")
    public Map<String, String> compare(
            @RequestParam(defaultValue = "1073741824") int dataSize, // 1 GB default
            @RequestParam(defaultValue = "4") int dataShards,
            @RequestParam(defaultValue = "2") int parityShards,
            @RequestParam(defaultValue = "3") int replicationFactor
    ) {
        ErasureConfig config = new ErasureConfig(dataShards, parityShards);
        return Map.of("comparison", reedSolomonService.compareOverhead(dataSize, config, replicationFactor));
    }
 
    // Request DTOs
    record EncodeRequest(String message, int dataShards, int parityShards) {}
    record RecoverRequest(String message, int dataShards, int parityShards, List<Integer> erasedShards) {}
}
 