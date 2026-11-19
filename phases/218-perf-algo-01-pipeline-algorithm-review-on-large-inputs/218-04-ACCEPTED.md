# 218-04 accepted entries

- Local cold Gradle, sbt and Mill runs: not run locally (HTTP 429 from the Maven mirrors). Proven by the external-tools workflow run 44620303145 on head f28eea40a: `:kettle-gradle-plugin:test -PexternalLaunchers=true` BUILD SUCCESSFUL, 113 passed, 0 failed, 0 skipped. The run's conclusion is `failure` only because the report-upload step hit the artifact storage quota. Reopen if a launcher test fails on CI or the cold-cache derivation count in the sbt or Mill cache test changes.
- Concurrent Compile/Runtime cache miss: proven by two new tests (PR #238, merged by the user), proof only. `DerivedJarCache.store` already writes a temp file and moves it with ATOMIC_MOVE; 8 writers and 4 readers saw 0 partial reads, two simultaneous derivations were byte-identical. Reopen if `store` stops using temp file plus ATOMIC_MOVE or either test fails.
- Banner and process counts for batching: dropped, the batch change was rejected (see 218-03-ACCEPTED.md).
