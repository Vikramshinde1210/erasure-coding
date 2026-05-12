package com.demo.erasure_coding;

import com.demo.erasure_coding.model.ErasureConfig;
import com.demo.erasure_coding.model.ErasureResult;
import com.demo.erasure_coding.model.RecoveryResult;
import com.demo.erasure_coding.service.ReedSolomonService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.stereotype.Component;

import java.util.List;

@SpringBootApplication
public class ErasureCodingApplication {

	public static void main(String[] args) {
		SpringApplication.run(ErasureCodingApplication.class, args);
	}

    /**
     * Runs a console demo on application startup showing:
     *   1. Encoding data into shards
     *   2. Simulating disk failures
     *   3. Recovering original data
     *   4. Comparing storage overhead
     */
    @Component
    public static class DemoRunner implements CommandLineRunner {

        private final ReedSolomonService service;

        public DemoRunner(ReedSolomonService service) {
            this.service = service;
        }

        @Override
        public void run(String... args) {
            System.out.println("\n" + "=".repeat(60));
            System.out.println("   ERASURE CODING DEMO — Reed-Solomon (4+2 Scheme)");
            System.out.println("=".repeat(60));

            String message = "Distributed systems need fault tolerance!";
            ErasureConfig config = new ErasureConfig(4, 2);

            System.out.println("\n📦 Original Message: \"" + message + "\"");
            System.out.println("⚙️  Config: " + config);

            // --- Step 1: Encode ---
            System.out.println("\n── STEP 1: ENCODING ─────────────────────────────────");
            ErasureResult result = service.encode(message, config);
            System.out.printf("Split into %d DATA shards + %d PARITY shards:%n",
                    config.dataShards(), config.parityShards());

            for (ErasureResult.ShardInfo shard : result.shards()) {
                System.out.printf("  Shard[%d] %-7s → %s%n",
                        shard.index(), "[" + shard.type() + "]", shard.hexContent());
            }

            // --- Step 2: Simulate loss of shards 0 and 3 ---
            System.out.println("\n── STEP 2: SIMULATING DISK FAILURES ─────────────────");
            List<Integer> lostShards = List.of(0, 3);
            System.out.println("💥 Lost shards: " + lostShards + " (2 out of 6 disks failed)");

            // --- Step 3: Recover ---
            System.out.println("\n── STEP 3: RECOVERY ─────────────────────────────────");
            RecoveryResult recovery = service.recover(message, config, lostShards);
            if (recovery.success()) {
                System.out.println("✅ Recovery SUCCESS!");
                System.out.println("📨 Recovered: \"" + recovery.recoveredData() + "\"");
                System.out.println("   " + recovery.message());
            } else {
                System.out.println("❌ Recovery FAILED: " + recovery.message());
            }

            // --- Step 4: Try too many failures ---
            System.out.println("\n── STEP 4: EXCEEDING FAULT TOLERANCE ────────────────");
            List<Integer> tooManyLost = List.of(0, 1, 2); // 3 failures in a 4+2 scheme
            RecoveryResult failed = service.recover(message, config, tooManyLost);
            System.out.println("💥 Lost shards: " + tooManyLost);
            System.out.println("❌ " + failed.message());

            // --- Step 5: Storage comparison ---
            System.out.println("\n── STEP 5: STORAGE OVERHEAD COMPARISON ──────────────");
            System.out.println(service.compareOverhead(1_073_741_824, config, 3)); // 1GB

            System.out.println("REST API running at http://localhost:8080/api/erasure");
            System.out.println("=".repeat(60) + "\n");
        }
    }
}
