# 218-03 measurements: batch jars per process

Harness: `java -cp <kettle-consumer main runtime classpath> halotukozak.kettle.consumer.ConsumerMain`, cold JVM per process, fresh output directory per run (no derived-jar cache), Apple M2 Pro, OpenJDK 21. Inputs: arrow-annotations, arrow-atomic, arrow-core (2.2.3). Classpath roots for every run: kotlin-stdlib 2.5.0-Beta2 plus the three Arrow jars. Script: `$SCRATCH/b03/bench.py` (modes `single` = three processes, `batch` = one `--batch` process). Implementation measured: commit e214c4017 (deriveBatch, sequential jobs, own work root per job, existing `DerivedJarAssembler.assemble`).

Load average (1 min) was 4.5 to 5.0 during all runs (earlier 218-01 figure was taken at 40 to 110).

| set | three processes, 3 runs (s) | median | one batch process, 3 runs (s) | median |
|---|---|---|---|---|
| 1 | 1.732, 1.642, 1.612 | 1.642 | 0.934, 0.930, 1.156 | 0.934 |
| 2 | 1.700, 1.556, 1.580 | 1.580 | 0.928, 0.919, 0.923 | 0.923 |
| 3 | 1.539, 1.642, 1.690 | 1.642 | 1.061, 0.932, 0.937 | 0.937 |

Median of medians: three processes 1.642 s (spread of the three medians 0.062 s), batch 0.934 s (spread 0.014 s). Saving 1.642 - 0.934 = 0.708 s (43 percent; 218-01 had 0.82 s, 45 percent, at high load).

Byte identity: all three batch outputs equal the single-jar outputs (SHA-256 prefixes 70394ad04784d418, bf93aa1441fc5eb0, d13c58bb006088ab, pairwise identical). `ConsumerMainBatchTest` (3 tests) green, `ConsumerMainTest` green.

## Gate arithmetic

Required: saving at least 0.82 s within the spread of three repeated medians (0.062 s). Best case 0.708 + 0.062 = 0.770 s < 0.82 s. Gate NOT met by 0.05 to 0.11 s. The relative saving (43 percent against 45 percent) reproduces; the absolute figure shrank because the 0.82 s was measured inflated by load.

## Decision

REJECT per the gate as written; production changes reverted (the tree equals origin/main). Implementation kept only as unpushed commits e89053008 (stub + red tests) and e214c4017 (implementation) in the worktree branch history, followed by two reverts, so an owner override can cherry-pick them.

sbt and Mill real-launcher tests, the Gradle per-process number and the docs were not run (they only apply to an accepted batch).
