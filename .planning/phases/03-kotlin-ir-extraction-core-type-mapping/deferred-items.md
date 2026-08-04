# Deferred Items — Phase 03

Items discovered during plan execution that are out of scope for the current plan (pre-existing,
unrelated to the plan's own changes) and therefore not auto-fixed.

## 03-02: `:kettle-tasty-emitter:test` flaky under `./gradlew build --continue`

- **Found during:** 03-02 Task 2 overall verification (`./gradlew build --continue`)
- **Symptom:** `Execution failed for task ':kettle-tasty-emitter:test' ... java.nio.file.NoSuchFileException:
  .../kettle-tasty-emitter/build/test-results/test/binary/in-progress-results-generic.bin`
- **Scope:** `kettle-tasty-emitter` is Phase 2 code; nothing in 03-02 touches it. Not caused by
  `KotlinDecls.kt`/`Scala3Tree.kt`.
- **Confirmed transient:** `./gradlew :kettle-tasty-emitter:test` run in isolation passes cleanly
  (all `StdlibSymbolsTest` cases green, `BUILD SUCCESSFUL`). Only reproduces as part of a
  multi-module `build --continue` run, consistent with a Gradle parallel-test-execution race writing
  the binary test-results file, not a code defect.
- **Action:** none taken — out of scope per plan execution rules. If this recurs across future plans,
  it may warrant disabling test-task parallelism or filing a Gradle-version issue.
