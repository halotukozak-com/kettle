# 218-04 summary

Status: complete (verification plan). PERF-03 is not ticked here; it is ticked after the green main run on the merge commit.

- PR #238 (head f28eea40a, merged by the user) adds `ConcurrentSameJarDerivationTest` and a concurrent-store test in `DerivedJarCacheTest`. No production code changed.
- Cold and warm Gradle, sbt and Mill: external-tools run 44620303145, 113 tests passed, 0 failed, 0 skipped (artifact upload failed on quota, unrelated). Local runs were blocked by HTTP 429.
- Gates on the PR: detektTest, ktlintCheck (root task), version-literal lint, leak scan clean; PR CI green.
- No deviations except: ktlintCheck is a root-level task, and the first draft of the concurrent-derivation test compared absolute paths (test bug, fixed).
