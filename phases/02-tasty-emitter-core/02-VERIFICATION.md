---
phase: 02-tasty-emitter-core
verified: 2026-08-02T08:10:16Z
status: passed
score: 3/3 must-haves verified
---

# Phase 2: TASTY Emitter Core Verification Report

**Phase Goal:** The TASTY-writing core works and is provable standalone, using hand-built fixtures, before the
Kotlin-reading side needs to be trusted. **Verified:** 2026-08-02T08:10:16Z **Status:** passed **Re-verification:** No —
initial verification

## Goal Achievement

### Observable Truths

Sourced from ROADMAP.md Success Criteria (no `must_haves` at phase level; used as the primary truths, cross-checked
against each plan's own `must_haves.truths`).

| # | Truth                                                                                                                                                                                  | Status   | Evidence                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       |
|---|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|----------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1 | A hand-built minimal class tree model pickles into TASTY bytes that a real Scala 3 compiler accepts as a classpath dependency                                                          | VERIFIED | `ClassPicklerTest` (6 tests, 0 failures) proves byte-exact ASTs-section output; `MinimalClassRoundTripTest` (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/MinimalClassRoundTripTest.kt`) compiles a hand-written `EmittedConsumer` against `TastyEmitter`-produced output under `-Werror` and executes it, asserting `"ok:Bar"` — run live on both matrix legs (default 3.8.4 and `-PscalaTestVersion=3.3.8`), all green. A name-mismatch discriminator test also proves resolution comes from the `.tasty`, not the companion `.class`.                                                                                                                                                                                                                           |
| 2 | Emitted TASTY resolves external stdlib references (`scala.Any`, `scala.Product`, etc.) via read-only `tasty-query` lookup against a real `scala3-library` jar, not hand-encoded shapes | VERIFIED | `StdlibSymbols.kt` (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/StdlibSymbols.kt`) resolves via `context.defn()`/`findTopLevelClass` against a real classpath (`ClasspathLoaders.read`), returning `typeParamCount`/`isTrait` read from the actual symbol, not literals. `ClassPickler.kt` requires `parents: List<ResolvedStdlibRef>` and documents "contains no dotted-name literals for stdlib types on purpose (EMIT-02)" — confirmed by reading the file, only local literals are `"<init>"`, `"Unit"`, `"scala"` (constructor/return-type names, not external links). `StdlibSymbolsTest` (8 tests) passes on both matrix legs, including the negative case (unknown ref throws `StdlibResolutionException`) and the truncated-classpath regression. |
| 3 | The emitter targets one documented, fixed minimum Scala 3 TASTY minor version                                                                                                          | VERIFIED | `TastyVersionTarget.kt` hardcodes `MAJOR=28, MINOR=3, EXPERIMENTAL=0` as Kettle-owned constants, explicitly never sourced from `TastyFormat.MinorVersion()`. `TastyHeaderVersionTest` (4 tests) asserts the emitted header is `28.3-0` regardless of oracle version and diverges from `tasty-core`'s own version — passes on both legs. `docs/tasty-version-target.md` documents the chosen version, the rationale, the pitfall it avoids, and the exact procedure to change it. `README.md` also references the doc.                                                                                                                                                                                                                                                          |

**Score:** 3/3 truths verified

### Required Artifacts

All 22 phase-scoped files exist and meet plan-declared `min_lines` thresholds where specified.

| Artifact                                                                                    | Expected                                           | Status   | Details                                                   |
|---------------------------------------------------------------------------------------------|----------------------------------------------------|----------|-----------------------------------------------------------|
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/QualifiedRef.kt`             | Dotted external reference model                    | VERIFIED | 33 lines, exports `QualifiedRef`                          |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/MinimalClassDef.kt`          | Phase-scoped minimal class tree model              | VERIFIED | 26 lines, exports `MinimalClassDef`                       |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt`              | Read-side .tasty parser                            | VERIFIED | 125 lines (min 70)                                        |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/JavaClassStub.kt`          | In-process javac companion-.class generator        | VERIFIED | 30 lines (min 25)                                         |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyGroundTruthTest.kt`           | Four empirical facts                               | VERIFIED | 105 lines (min 90), 4 tests all pass                      |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyVersionTarget.kt`      | Hardcoded (28,3,0) version target                  | VERIFIED | 21 lines, `const val MINOR: Int = 3` present              |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/NameTableWriter.kt`         | Interning writer for name-table entries            | VERIFIED | 108 lines (min 60)                                        |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyFileWriter.kt`         | Header + UUID + name table + sections              | VERIFIED | 86 lines (min 55)                                         |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionClassWriter.kt` | Adds TASTY/Scala attributes to a class file        | VERIFIED | 116 lines (min 55)                                        |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/ScalaListInterop.kt`        | Kotlin→scala.List bridge                           | VERIFIED | exports `toScalaList`                                     |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/ResolvedStdlibRef.kt`       | Verified external reference shape                  | VERIFIED | exports `ResolvedStdlibRef`, `StdlibResolutionException`  |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/StdlibSymbols.kt`           | tasty-query Context resolver                       | VERIFIED | 85 lines (min 60)                                         |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/stdlib/StdlibSymbolsTest.kt`       | EMIT-02 evidence, both legs + negative case        | VERIFIED | 102 lines (min 60), 8 tests pass both legs                |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/ClassPickler.kt`            | PACKAGE/TYPEDEF/TEMPLATE/APPLY/DEFDEF sequence     | VERIFIED | 125 lines (min 70), no stdlib dotted literals             |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/TastyEmitter.kt`                   | Facade wiring the full pipeline                    | VERIFIED | 67 lines (min 45), exports `TastyEmitter`, `EmittedClass` |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassPicklerTest.kt`               | Byte-exact + differential golden test              | VERIFIED | 195 lines (min 70), 6 tests pass                          |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyEmitterTest.kt`               | End-to-end file emission                           | VERIFIED | 104 lines (min 50), 6 tests pass                          |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/MinimalClassRoundTripTest.kt`      | EMIT-01 acceptance                                 | VERIFIED | 159 lines (min 90), 4 tests pass both legs                |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyHeaderVersionTest.kt`         | EMIT-03 evidence                                   | VERIFIED | 83 lines (min 40), 4 tests pass both legs                 |
| `docs/tasty-version-target.md`                                                              | Documented, fixed TASTY version + change procedure | VERIFIED | contains "28.3-0", full rationale and change procedure    |

### Key Link Verification

`gsd-tools verify key-links` could not parse this repo's PLAN frontmatter format (returned "No must_haves.key_links
found" for all 5 plans despite `key_links` being present) — verified manually by reading source instead.

| From                           | To                                | Via                                                         | Status | Details                                                                                               |
|--------------------------------|-----------------------------------|-------------------------------------------------------------|--------|-------------------------------------------------------------------------------------------------------|
| `TastyFileWriter.kt`           | `TastyVersionTarget`              | header writes `TastyVersionTarget.MAJOR/MINOR/EXPERIMENTAL` | WIRED  | confirmed never references `TastyFormat.MinorVersion()`; `TastyHeaderVersionTest` pins divergence     |
| `ClassPickler.kt`              | `ResolvedStdlibRef`               | parent references taken from resolver, never literal        | WIRED  | `pickle(classDef, parents: List<ResolvedStdlibRef>)`; only local literals are `<init>`/`Unit`/`scala` |
| `TastyEmitter.kt`              | `CompanionClassWriter`            | `writeTo` patches class bytes with the emitted UUID         | WIRED  | `TastyEmitterTest` + `MinimalClassRoundTripTest` both exercise `writeTo` end-to-end                   |
| `MinimalClassRoundTripTest.kt` | `TastyEmitter`                    | `emitter.writeTo` into extraClasspath dir                   | WIRED  | live test run confirms compile-and-execute succeeds                                                   |
| `MinimalClassRoundTripTest.kt` | `ScalaOracle.invokeObjectMethod`  | executes compiled consumer, asserts return value            | WIRED  | `EXPECTED_RESULT = "ok:Bar"` asserted and passing                                                     |
| `MinimalClassRoundTripTest.kt` | TASTY-is-read discriminator       | renamed .tasty/.class pair fails consumer compile           | WIRED  | discriminator test passes, asserts `"is not a member of"` in scalac output                            |
| `TastyHeaderVersionTest.kt`    | `docs/tasty-version-target.md`    | same version triple asserted and documented                 | WIRED  | both state 28.3-0                                                                                     |
| `StdlibSymbols.kt`             | `tastyquery.jdk.ClasspathLoaders` | `ClasspathLoaders.read(paths.toScalaList())`                | WIRED  | present at line 81                                                                                    |
| `StdlibSymbolsTest.kt`         | `ScalaOracle.classpathEntries`    | `StdlibSymbols.open(ScalaOracle.classpathEntries)`          | WIRED  | used in `MinimalClassRoundTripTest.openEmitter()` and `StdlibSymbolsTest`                             |

### Requirements Coverage

| Requirement | Source Plan(s)             | Description                                                                                             | Status    | Evidence                                                                                                           |
|-------------|----------------------------|---------------------------------------------------------------------------------------------------------|-----------|--------------------------------------------------------------------------------------------------------------------|
| EMIT-01     | 02-01, 02-02, 02-04, 02-05 | Pickle a hand-built minimal class tree into valid TASTY a real scalac accepts as a classpath dependency | SATISFIED | `MinimalClassRoundTripTest` live pass on both matrix legs; REQUIREMENTS.md marks Complete                          |
| EMIT-02     | 02-03, 02-04, 02-05        | Resolve external stdlib references via read-only tasty-query lookup, not hand-encoded shapes            | SATISFIED | `StdlibSymbols.kt` + `StdlibSymbolsTest` (8 tests, both legs); `ClassPickler.kt` consumes `ResolvedStdlibRef` only |
| EMIT-03     | 02-01, 02-02, 02-05        | Documented, fixed minimum Scala 3 TASTY minor version                                                   | SATISFIED | `TastyVersionTarget.kt`, `TastyHeaderVersionTest`, `docs/tasty-version-target.md`                                  |

No orphaned requirements: REQUIREMENTS.md maps only EMIT-01/02/03 to Phase 2, and all three are claimed across the five
plans.

### Anti-Patterns Found

| File        | Line  | Pattern                                                                                                                 | Severity | Impact                                                                                                                                                                                                |
|-------------|-------|-------------------------------------------------------------------------------------------------------------------------|----------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| —           | —     | none found (`TODO`/`FIXME`/`placeholder`/empty-return/`println`-only scans all empty across `kettle-tasty-emitter/src`) | —        | —                                                                                                                                                                                                     |
| `README.md` | 82-83 | Status section still reads "Phase 1 complete ... TASTY emitter work starts in Phase 2"                                  | ℹ️ Info   | Stale status line, cosmetic only — the rest of README (toolchain table, verification tiers, TASTY version target section) is accurate and up to date; does not affect the phase goal or any must-have |

### Live Test Execution

Ran the actual module test suite (not just static file checks) to confirm claims hold, not just that files exist:

- `./gradlew :kettle-tasty-emitter:test` (default leg, Scala 3.8.4): all 9 test classes, 0 failures, 0 errors (45 tests
  total: TastyGroundTruthTest 4, CompanionClassWriterTest 4, ClassPicklerTest 6, StdlibSymbolsTest 8,
  TastyHeaderVersionTest 4, TastyEmitterTest 6, NameTableWriterTest 5, TastyFileWriterTest 4, MinimalClassRoundTripTest
    4)
- `./gradlew :kettle-tasty-emitter:test -PscalaTestVersion=3.3.8 --rerun` (LTS floor leg): all tests re-ran and passed,
  including `MinimalClassRoundTripTest`, `TastyHeaderVersionTest`, and `StdlibSymbolsTest`

Both CI matrix legs are proven green, matching the roadmap's "provable standalone" bar.

### Human Verification Required

None. All must-haves for this phase are backed by automated tests executed live during this verification (not merely
inferred from SUMMARY claims), across both CI matrix legs.

### Gaps Summary

No gaps. All three observable truths (ROADMAP Success Criteria), all 20+ plan-declared artifacts, and all key links are
verified present, substantive, and wired. All 5 plans' `requirements` fields collectively cover EMIT-01/02/03, matching
REQUIREMENTS.md's "Complete" status with no orphans. The only finding is a cosmetic stale line in README.md's Status
section (still says "TASTY emitter work starts in Phase 2" though Phase 2 is now complete) — informational only, does
not block goal achievement.

---

*Verified: 2026-08-02T08:10:16Z*
*Verifier: Claude (gsd-verifier)*
