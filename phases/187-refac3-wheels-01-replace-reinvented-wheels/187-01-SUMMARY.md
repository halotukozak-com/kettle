---
phase: 187
plan: 01
requirements: [REFAC3-03]
completed: 2026-11-17
---
# Plan 187-01 summary: wheels census
- Census of functions up to 14 lines in all main sources (loop/fold/StringBuilder/use patterns) plus a grep for hex/chunk/concat/search helpers on origin/main 972abf16a. Five candidates in 187-WHEELS.tsv: 2 equal (hex formatting via `toHexString()`, digest read loop), 3 differs (indexOfBytes, NameTableWriter.concat, KettleKtlint.chunked: no stdlib equivalent).
- No unknown verdicts remain. The characterisation test (known SHA-256 vectors: empty, 256 byte values, 20000 bytes) was written and passed on the old implementation first, then pinned in DerivedJarCacheTest.
- Limits: the search is heuristic (short functions plus name grep), not exhaustive. Engine rows carry wait_flag only where relevant.
