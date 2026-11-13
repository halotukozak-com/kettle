---
phase: 153-warn-zero-01-zero-compiler-warnings-and-kotest-in-place-of-j
plan: 1
subsystem: build
tags: [warnings, guard, allWarningsAsErrors, Werror]
requirements: [WARN-ZERO-01]
status: complete (CI confirmation pending)
completed: 2026-11-12
---

# Phase 153 Plan 01: warning guard Summary

Warnings stay at zero because the build now fails on any Kotlin or Scala compiler warning.

## Measurement

Command: `./gradlew compileKotlin compileTestKotlin compileTestFixturesKotlin compileScala compileTestScala --rerun-tasks --continue --console=plain` (plus `--warning-mode all` for the Gradle check).

| | Kotlin `w:` | Scala `[Warn]` | Gradle deprecation |
|---|---|---|---|
| Before | 0 | 1 | 0 |
| After (after `clean`) | 0 | 0 | 0 |

The one leftover was `kettle-runtime/src/test/scala/dev/kettle/runtime/ConversionsTest.scala:60:40` ("Discarded non-Unit value of type object kotlin.Unit"). A bare `Unit`-typed parameter is not an implicit-conversion site: scalac value-discards the argument, so the test did not exercise `kotlinUnitToScala`. The helper now takes `Unit | Int`, which makes the conversion fire; all 9 ConversionsTest cases pass.

`--rerun-tasks` alone does not recompile Scala: Zinc keeps its own analysis, so a re-measure needs `clean`. Scala `[Warn]` has a capital W; a grep for `warning` misses it.

## Guard

Root `build.gradle.kts`, `subprojects` block (one place for all modules):
- `KotlinCompilationTask` sets `compilerOptions.allWarningsAsErrors = true`, skipped when `-PkotlinVersion` pins an older compiler line (matrix legs).
- `ScalaCompile` gets `-Werror` appended to `additionalParameters` (supported by Scala 3.3 LTS and later).

Verified by temporary files (removed): an unnecessary safe call in kettle-util failed with `warnings found and -Werror specified`; a pure expression in statement position in kettle-runtime failed with `No warnings can be incurred under -Werror`.

## Not covered

- `kettle-mill-plugin` and `kettle-sbt-plugin` Scala sources are not compiled by Gradle, so the guard does not reach them.
- The Scala `-Werror` guard was exercised on the default Scala version only; the LTS and other matrix legs were not compiled locally. A newer scalac that adds a warning would fail that leg.
- `examples/` are separate builds and are not covered.
- ci.yml is untouched.
