# Erasure coding demo (Java / Spring Boot)

Small Spring Boot app that encodes text with **Reed–Solomon** erasure coding (Backblaze’s [JavaReedSolomon](https://github.com/Backblaze/JavaReedSolomon)), simulates losing up to `m` shards in a `k+m` layout, and recovers the original message. Includes a REST API and a console demo on startup.

## Visual overview

**4+2 erasure coding:** chunking → parity → simulated node loss → reconstruction from surviving chunks.

![Erasure coding: chunking, parity, node crash, and reconstruction](docs/images/erasure-coding-4plus2-flow.png)

**Erasure coding vs full replication** (storage, tolerance, performance, cost).

![Comparison: erasure coding vs full replication](docs/images/erasure-vs-replication.png)

## Requirements

- **Java 17**
- **Gradle** (wrapper recommended)

## Run

From the project root:

```bash
./gradlew bootRun
```

On Windows:

```bat
gradlew.bat bootRun
```

A `CommandLineRunner` prints a 4+2 encoding/recovery walkthrough, then the app serves HTTP on **port 8080**.

## Why recovery must not use null shards

`ReedSolomon.decodeMissing` expects **every** `shards[i]` to be a non-null `byte[]` of length `shardSize`. For missing shards, use a zero-filled buffer and set `shardPresent[i] = false`. Using `null` causes `NullPointerException` inside the library’s buffer checks.

## REST API

| Method | Path | Body / query |
|--------|------|----------------|
| `POST` | `/api/erasure/encode` | JSON: `message`, `dataShards`, `parityShards` |
| `POST` | `/api/erasure/recover` | JSON: same + `erasedShards` (list of indices) |
| `GET` | `/api/erasure/compare` | Query: `dataSize`, `dataShards`, `parityShards`, `replicationFactor` |

Example encode:

```bash
curl -X POST http://localhost:8080/api/erasure/encode ^
  -H "Content-Type: application/json" ^
  -d "{\"message\": \"Hello, World!\", \"dataShards\": 4, \"parityShards\": 2}"
```

(PowerShell: use `` ` `` for line continuation or a single line.)

## Tests

```bash
./gradlew test
```

## Diagrams and reference

### Shard layout (4+2 Reed–Solomon)

The central structure is a 2D byte array:

```
shards[totalShards][shardSize]

shards[0]  → DATA shard 0   (1/4 of original data)
shards[1]  → DATA shard 1   (2/4 of original data)
shards[2]  → DATA shard 2   (3/4 of original data)
shards[3]  → DATA shard 3   (4/4 of original data)
shards[4]  → PARITY shard 0 (computed by RS algorithm)
shards[5]  → PARITY shard 1 (computed by RS algorithm)
```

### Encode → lose disks → recover (conceptual)

```
   [D0][D1][D2][D3]  ──encode──►  [D0][D1][D2][D3][P0][P1]
                                         │
                    simulate failure     ▼
                                   [__][D1][D2][__][P0][P1]
                                         │
                    decodeMissing        ▼
                                   [D0][D1][D2][D3][P0][P1]
```

`__` = shard treated as missing (`shardPresent[i] = false`); the buffer is still a `byte[shardSize]` (zeros), not `null`.

### Sample console output (demo runner)

```
============================================================
   ERASURE CODING DEMO — Reed-Solomon (4+2 Scheme)
============================================================

📦 Original Message: "Distributed systems need fault tolerance!"
⚙️  Config: ErasureConfig{data=4, parity=2, total=6, overhead=50.0%}

── STEP 1: ENCODING ─────────────────────────────────────
  Shard[0] [DATA]   → 446973747269627574656420...
  Shard[1] [DATA]   → 73797374656d73206e656564...
  Shard[2] [DATA]   → 206661756c7420746f6c6572...
  Shard[3] [DATA]   → 616e636521000000000000...
  Shard[4] [PARITY] → a3f21c8b4e9d0712a5c6...
  Shard[5] [PARITY] → 7f4a9b2e1d8c5f3a6e0b...

── STEP 2: SIMULATING DISK FAILURES ─────────────────────
💥 Lost shards: [0, 3] (2 out of 6 disks failed)

── STEP 3: RECOVERY ─────────────────────────────────────
✅ Recovery SUCCESS!
📨 Recovered: "Distributed systems need fault tolerance!"

── STEP 4: EXCEEDING FAULT TOLERANCE ────────────────────
💥 Lost shards: [0, 1, 2]
❌ Too many failures! Lost 3 shards but can only tolerate 2.

── STEP 5: STORAGE OVERHEAD COMPARISON ──────────────────

=== Storage Overhead Comparison ===
Original Data:       1,073,741,824 bytes

Erasure Coding (4+2):
  Total stored:      1,610,612,736 bytes
  Overhead:          50.0%
  Failure tolerance: 2 disk(s)

Replication (x3):
  Total stored:      3,221,225,472 bytes
  Overhead:          200.0%
  Failure tolerance: 2 disk(s)

Savings with Erasure Coding: 1,610,612,736 bytes (50.0% less storage)
```

### Flow (Mermaid)

```mermaid
flowchart LR
    subgraph encode
        M[Message bytes] --> P[Pad to k × shard size]
        P --> S[Split into k data shards]
        S --> RS[encodeParity]
        RS --> All[k data + m parity]
    end
    subgraph fail
        All --> Drop[Mark up to m shards missing]
    end
    subgraph recover
        Drop --> DM[decodeMissing]
        DM --> OK[Reassemble k data shards]
    end
```

## Stack

- Spring Boot **4.x**, Java **17**
- Reed–Solomon: `com.github.Backblaze:JavaReedSolomon` (via JitPack; see `build.gradle`)
