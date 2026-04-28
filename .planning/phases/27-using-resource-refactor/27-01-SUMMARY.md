---
phase: 27-using-resource-refactor
plan: 01
subsystem: plugin
tags: [refactor, resource-management, scala-util-Using]
dependency_graph:
  requires: []
  provides: [CLEAN-RES-01, CLEAN-RES-02, CLEAN-RES-03, CLEAN-RES-04, CLEAN-RES-05, CLEAN-RES-06, CLEAN-RES-07, CLEAN-RES-08]
  affects: [plugin/src/main/scala/kotlininterop]
tech_stack:
  added: [scala.util.Using]
  patterns: [Using.resource bracket pattern]
key_files:
  modified:
    - plugin/src/main/scala/kotlininterop/MetadataReader.scala
    - plugin/src/main/scala/kotlininterop/InlineDecompiler.scala
    - plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala
    - plugin/src/main/scala/kotlininterop/DataClassGenerator.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/main/scala/kotlininterop/SealedClassGenerator.scala
decisions:
  - Used Using.resource (not Using.apply/Try) for direct-value semantics matching try/finally
  - SealedClassGenerator: single outer Using.resource(JarFile) wraps both entry passes
  - Applied .nn to jar.getInputStream(entry) to satisfy Scala 3 null-safety
metrics:
  duration: 5m 24s
  completed: 2026-04-28
  tasks_completed: 7
  files_modified: 6
---

# Phase 27 Plan 01: Using.resource refactor Summary

Pure refactor replacing 12 `try { ... } finally x.close()` resource-management sites with `scala.util.Using.resource` across 6 plugin files, giving proper suppressed-exception semantics at zero behavior change.

## Tasks Completed

| # | Task | Commit | Files |
|---|------|--------|-------|
| 1 | MetadataReader — JarFile + InputStream | 8643f81 | MetadataReader.scala |
| 2 | InlineDecompiler — JarFile + InputStream | 8aaf0dd | InlineDecompiler.scala |
| 3 | BytecodeVerifier — JarFile + InputStream | 52eee6d | BytecodeVerifier.scala |
| 4 | DataClassGenerator — JarFile + InputStream | ac58a9f | DataClassGenerator.scala |
| 5 | GeneratorMain — PrintWriter | 7bb57a2 | GeneratorMain.scala |
| 6 | SealedClassGenerator — JarFile + 2x InputStream | 307ebe7 | SealedClassGenerator.scala |
| 7 | Verification + SUMMARY | (this commit) | 27-01-SUMMARY.md |

## Verification Results

```
grep -rn "finally.*\.close()" plugin/src/main/scala/   → 0 results  ✓
grep -rn "Using.resource" plugin/src/main/scala/       → 12 results ✓
grep -rn "import scala.util.Using" plugin/src/main/scala/ → 6 results ✓
plugin/test:  288 passed, 0 failed                     ✓
runtime/test: 147 passed, 0 failed                     ✓
example/test: 578 passed, 0 failed                     ✓
```

## Decisions Made

- **Using.resource over Using.apply**: `Using.apply` returns `Try[T]` which requires extra unwrapping; `Using.resource` returns `T` directly, matching the existing method signatures exactly.
- **Single outer bracket for SealedClassGenerator**: The method iterates the jar twice (two passes). One `Using.resource(JarFile)` wraps both passes rather than opening/closing the jar between passes.
- **.nn on getInputStream**: `JarFile.getInputStream` is a Java method returning `InputStream | Null` in Scala 3's explicit nulls world; `.nn` asserts non-null (consistent with existing codebase patterns on jar.entries().nextElement().nn).

## Deviations from Plan

None — plan executed exactly as written.

## Self-Check: PASSED

All 6 modified files exist on disk. All 6 task commits (8643f81, 8aaf0dd, 52eee6d, ac58a9f, 7bb57a2, 307ebe7) verified in git log.
