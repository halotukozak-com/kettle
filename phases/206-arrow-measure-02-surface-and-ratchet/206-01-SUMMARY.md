---
phase: 206-arrow-measure-02-surface-and-ratchet
plan: 01
subsystem: testkit
tags: [scalac, whole-surface, arrow, measurement]
requirements: [ARROW-02]
key-files:
  created:
    - kettle-testkit/src/main/kotlin/halotukozak/kettle/testkit/DerivedSurfaceScalac.kt
    - kettle-testkit/src/test/kotlin/halotukozak/kettle/testkit/DerivedSurfaceScalacTest.kt
    - kettle-testkit/src/test/kotlin/halotukozak/kettle/testkit/consumer/DerivedSurfaceArrowCoreTest.kt
    - kettle-testkit/src/surfaceFixture/kotlin/kettle/surface/Surface.kt
  modified:
    - kettle-testkit/build.gradle.kts
    - config/ktlint/unparseable.txt
status: complete-pending-merge
---

# Phase 206 Plan 01: DerivedSurfaceScalac Summary

Whole-surface scalac helper in the testkit, PR https://github.com/halotukozak-com/kettle/pull/179 (open, not merged; commit 4e25a111d on branch `test/whole-surface-scalac-helper`).

## What was built

- `DerivedSurfaceScalac.listMembers(derivedJar, classpath)`: every `.tasty` entry of the derived jar is read back with tasty-query; one `SurfaceMember` per public, non-synthetic declaration (classes, constructors, methods, properties, nested classes/objects, type members, facade functions).
- `DerivedSurfaceScalac.check(members, classpath, workDir)`: one reference line per member, compiled `-Werror` via `ScalaOracle`; scalac error blocks parsed into (file, line, code, title, first message line); attributed to one member by line; files split at 200 lines; leftover cascade isolated by recompiling the passing lines and groups of 25. Result type is sealed: `Ok`, `Failed(cause, detail)`, `Unreferenced(reason)`. ok + failed + unreferenced == member count (asserted).
- Reference forms (in the class KDoc): type alias with wildcards for classes; `P.f(???, ...)` (one `???` per parameter of every term clause, so no eta-expansion) for functions/methods; `P.C.apply(???...)` for constructors of concrete top-level classes; plain selection for properties.
- Fixture `surfaceFixture` (plain kotlinc), tests: parser (offline), attribution (offline), whole-fixture green `-Werror` compile (38 members: 32 ok, 0 failed, 6 unreferenced), injected missing member fails alone with `E008 Not Found Error`.
- `DerivedSurfaceArrowCoreTest`: derives the pinned arrow-core census jar (2.3.0), runs the helper, logs per-cause counts, asserts only the accounting identity and non-blank causes (not a gate).

## Measurement: arrow-core 2.3.0 (first run, derived from this branch)

members=919 ok=546 failed=5 unreferenced=368

- failed 5 x `tasty-unreadable`: `arrow.core.Either`, `arrow.core.Ior`, `arrow.core.None`, `arrow.core.Some`, `arrow.core.raise.RaiseAccumulate`. tasty-query throws `ClassCastException: Types$AppliedType cannot be cast to Types$TypeRef` in `TreeUnpickler.readTypeRef` while reading the derived TASTY. Members of these 5 entries are therefore not enumerated, so the 919 undercounts; whether scalac itself loads them is not measured here (existing consumer proofs for Either/Ior/Option show it does).
- unreferenced 290 x overloaded name with same parameter counts as a sibling; 42 x method with context parameters; 11 x constructor of abstract class/trait; 9 x constructor of nested class; 6 x probe could not select the member (E051 ambiguous overload across facades, reclassified from failed).
- Zero scalac failures among the 546 referenced members, after adding the kettle-runtime jar to the classpath (without it, 40+ members failed `Cannot resolve reference to type ...CoroutineSuspended`, a classpath issue, as documented for ArrowConsumerProofTest).

## Verified vs not

Verified: local `./gradlew :kettle-testkit:test --tests '*DerivedSurface*'` green; ktlintCheck green after adding the new file to the repo unparseable list; PR CI `lint` and `build (Scala 3.9.0)` green at time of writing (plugin-on-Kotlin legs still pending when checked).
Not verified: dashboard measurement (plan 04) needs the merge; the merge is the user's step. RED-first evidence: first run of the tests failed to compile with `Unresolved reference 'DerivedSurfaceScalac'`; later red steps were: eta-expansion `_` warnings (-Werror), `Only function types can be followed by _`, constructor `apply` not a member of objects/enums.

## Deviations

- [Rule 3] The plan said the option list would be shared with ArrowConsumerProofTest; that test has no inline option list (it uses `ConsumerJarOracle` defaults, `-Werror`), so `SCALAC_OPTIONS = ["-Werror"]` is its own constant and the proof test is untouched.
- [Rule 2] Listing uses tasty-query (needed for Scala forms) instead of ASM; ASM alone cannot give Scala-form names/arity. Entries tasty-query cannot read become one `tasty-unreadable` failure per entry.
- [Rule 1] Eta-expansion references (`f _`) were replaced by `???`-applied calls (`f(???)`), because `_` is rejected or warns under `-Werror`; overload names with unique parameter counts are referenced, the rest are unreferenced.
- Errors meaning the reference could not select the member (E051, wrong arg count) are reported as unreferenced, not failed, so failures stay real.
- `kettle-testkit/build.gradle.kts` gained the `surfaceFixture` source set/jar/system property; `config/ktlint/unparseable.txt` gained the new main file (repo convention for files using collection literals/destructuring).
- No arrow-failures.json was touched (no dashboard change in this plan).

## Self-Check: PASSED
