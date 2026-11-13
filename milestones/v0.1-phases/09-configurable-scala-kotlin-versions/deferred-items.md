# Deferred items — 09-03

Logged per the executor's scope-boundary rule: out-of-scope failures discovered while running this plan's
own `<verification>` gate, not fixed here.

## `:kettle-compiler-plugin:test` — 11 failures, unrelated to VERSCFG-03

Running the plan's own overall verification (`./gradlew build --continue -PscalaTestVersion=3.3.8`) surfaced
11 `:kettle-compiler-plugin:test` failures, all in `ArrowEitherAcceptanceTest`, `ArrowExtensionFunctionAcceptanceTest`,
`ArrowIorAcceptanceTest`, `ArrowOptionAcceptanceTest`, and a new `FunctionTypeAcceptanceTest`. Every failure is an
`E007 Type Mismatch Error` inside a Scala 3 consumer that cannot resolve `kotlin.jvm.functions.Function1`/
`kotlin.collections.List` — the exact shape of **FIDELITY-07** (Kotlin function types not yet representable in
emitted TASTY), a v1.x requirement already tracked in `.planning/REQUIREMENTS.md`.

These failures are NOT caused by this plan's changes (`build.gradle.kts`, `.github/workflows/ci.yml`, `README.md`,
`docs/tasty-version-target.md`, and the one-line `kettle-tasty-emitter/build.gradle.kts` comment fix). They come
from concurrent, uncommitted work-in-progress present in the working tree at execution time:

```
 M kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowEitherAcceptanceTest.kt
 M kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowExtensionFunctionAcceptanceTest.kt
 M kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
 M kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
?? kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FunctionTypeAcceptanceTest.kt
```

None of these files are in this plan's `files_modified` list, none were touched by any of this plan's three
tasks, and each of this plan's own per-task `<verify>`/`<acceptance_criteria>` commands passed in full (see
09-03-SUMMARY.md). This matches the project's own previously-documented "concurrent gradle build hazard"
(see STATE.md's 08-10/08-08 entries) — another session appears to be mid-flight on FIDELITY-07 in the same
checkout. Not fixed here; left for that in-progress work (or a future FIDELITY-07 plan) to land and commit.
