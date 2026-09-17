---
phase: 36-per-unit-derivation-robustness
verified: 2026-09-12T20:45:00Z
status: passed
score: 5/5 must-haves verified
---

# Phase 36: Per-Unit Derivation Robustness Verification Report

**Phase Goal:** `DerivedJarAssembler.assembleFromModule`'s emit loop isolates each unit's derivation failure
instead of aborting the whole jar, so a future engine gap degrades to a graceful, located skip rather than a
total derivation failure.
**Verified:** 2026-09-12T20:45:00Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (from 36-01-PLAN.md / 36-02-PLAN.md `must_haves.truths`)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `DerivedJarAssembler.assemble` returns normally when one unit's emission throws, instead of propagating the exception | ✓ VERIFIED | `DerivedJarAssembler.kt:147-160` wraps `Scala3TastyEmitter().writeTo(...)` in a per-iteration `try { } catch (e: RuntimeException)`. Re-ran `./gradlew :kettle-consumer:test --tests PerUnitEmissionRobustnessTest --rerun-tasks` live: all 4 tests pass fresh (23/23 tasks executed, not cached), including `a throwing unit is recorded as a located skip instead of aborting the whole jar`. |
| 2 | The throwing unit is named in `DerivedJar.skipped` as a located, `"kettle: "`-prefixed message | ✓ VERIFIED | Live JUnit XML re-run shows `the emission-failure skip message names the unit and the causing exception` PASS. `evidence/36-01-green-after-fix.txt:82` records the real observed string: `kettle: kettle.robustness.LensInjector emission failed (IllegalArgumentException: type-parameter reference 'T999' has no enclosing class to qualify it); unit skipped from the derived jar`. |
| 3 | Every non-throwing unit in the same module still gets its `.tasty` written into the completed derived jar | ✓ VERIFIED | Live re-run: `the other units still derive into the completed jar despite the throwing unit` PASSED. Test asserts `GoodOne/Two/Three.tasty` present, `LensInjector.tasty` absent, `LensInjector.class` (COPY-FIRST) still ships. |
| 4 | A regression test compiles a real N-good + 1-throwing fixture jar in-process and drives the REAL `DerivedJarAssembler.assemble` to prove all three | ✓ VERIFIED (with documented, sanctioned trigger substitution) | `PerUnitEmissionRobustnessTest.kt` uses kctfork to compile real Kotlin source in-process (bare kotlinc, `compilerPluginRegistrars = emptyList()`), zips a real jar, calls `DerivedJarAssembler.assemble(...)` (never the private `assembleFromModule` — confirmed by grep, zero references). The throwing unit's trigger was changed from a natural `LensInjector`-shaped Kotlin source to a forged `@kotlin.Metadata` dangling type-parameter-id bound, because kettle-mapper's own Phase 31 `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse already intercepts every real LensInjector-shaped source before it reaches the emitter (measured in the preserved `evidence/36-01-red-before-fix-v1-lens01-superseded.txt`). This is the CONTEXT.md-sanctioned fallback, documented in the test's own KDoc, 36-01-SUMMARY.md, and STATE.md — verified as a real, non-mocked reach of the identical throw site (`Scala3TreePickler.typeRef`'s `requireNotNull(owner)`) and identical `IllegalArgumentException` shape, not a shortcut. |
| 5 | The regression test fails loudly (not silently) once the LENS-01 trigger is fixed in Phase 37 | ✓ VERIFIED (structural design proof; functional confirmation is necessarily deferred to Phase 37) | The test's `skipped.isNotEmpty()`-family assertions (`assertEquals(1, result.skipped.size, ...)`, `assertFalse(out.contains("LensInjector.tasty"))`) have no conditional skip/ignore around them — if the synthetic trigger stops throwing, these assertions fail hard, not silently. A verbatim STALENESS MARKER is present in the test class KDoc and cross-referenced in `36-GATE-EVIDENCE.md` SC3 and `STATE.md` Blockers/Concerns, explicitly instructing Phase 37 to re-point the trigger rather than delete the assertions. This can only be functionally exercised once Phase 37 lands; no gap is being hidden today. |

**Score:** 5/5 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-consumer/build.gradle.kts` | kctfork test-scope dep + 4g test heap | ✓ VERIFIED | `testImplementation(libs.kctfork.core)` (1 occurrence), `maxHeapSize = "4g"` (1 occurrence), plus test-scope `kotlin.metadata.jvm`/`asm`/`asm-tree` (documented Rule-3 additions). `forbiddenConsumerArtifacts` denylist untouched (still exactly the 5 `gradle-*` entries). |
| `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt` | ROBUST-01 regression proof over real `assemble()` | ✓ VERIFIED | 273 lines, 4 `@Test` methods, STALENESS MARKER present, drives `DerivedJarAssembler.assemble(` exclusively (grep confirms zero `assembleFromModule` references). |
| `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` | per-unit try/catch around `Scala3TastyEmitter().writeTo` | ✓ VERIFIED | `catch (e: RuntimeException)` is per-iteration (inside `for (unit in mapped.units)`), not around the loop. No `catch (e: Throwable)` / `catch (e: Exception)` anywhere in the file. |
| `evidence/36-01-red-before-fix.txt` | verbatim RED proof | ✓ VERIFIED | Contains 3 real `FAILED` test lines + `BUILD FAILED`, stack traces show `IllegalArgumentException: type-parameter reference 'T999' has no enclosing class to qualify it` propagating out of `assemble(...)`. |
| `evidence/36-01-green-after-fix.txt` | verbatim GREEN proof | ✓ VERIFIED | Contains `BUILD SUCCESSFUL` and the real observed skip message quoted verbatim. |
| `evidence/36-02-gate-kettle-consumer.txt` | verbatim `:kettle-consumer:check` output | ✓ VERIFIED | Contains `BUILD SUCCESSFUL`, 24/24 fresh (`--rerun-tasks`). Independently re-ran live: `BUILD SUCCESSFUL in 20s, 24 actionable tasks: 24 executed`. |
| `evidence/36-02-gate-kettle-testkit.txt` | verbatim `:kettle-testkit:test` output | ✓ VERIFIED | Contains `BUILD SUCCESSFUL`, 223 PASSED / 0 FAILED. |
| `evidence/36-02-frozen-boundary.txt` | git-measured frozen-boundary proof | ✓ VERIFIED | Contains `(empty above == frozen boundary honored)` and the real `catch (e: RuntimeException)` production diff. Independently re-ran `git status --porcelain` against the 5 frozen engine modules live: zero output. |
| `.planning/phases/36-per-unit-derivation-robustness/36-GATE-EVIDENCE.md` | four SC verdicts citing evidence | ✓ VERIFIED | 271 lines, exactly 4 `## Verdict: PASS` lines, `evidence/36-0` cited 7+ times, quotes the real RED/GREEN strings verbatim, records the Phase 37 staleness handoff. |
| `.planning/REQUIREMENTS.md` | ROBUST-01 ticked | ✓ VERIFIED | `- [x] **ROBUST-01**:` present exactly once; traceability table row `| ROBUST-01 | Phase 36 | Validated |`. All other v1.5 requirements remain `[ ]`. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|----|--------|---------|
| `DerivedJarAssembler.kt` step-4 emit loop | `DerivedJar.skipped` (step-7 construction) | local `emissionFailures` list concatenated at the `DerivedJar(...)` call site | ✓ WIRED | `return DerivedJar(outJar, emissionFailures + report.runtimeBacking.skipped, ...)` at line 185 — pattern matches exactly, `report.runtimeBacking.skipped` itself is never mutated. |
| `PerUnitEmissionRobustnessTest.kt` | `DerivedJarAssembler.assemble` | real production entry point, never the private `assembleFromModule` | ✓ WIRED | `derive()` helper calls `DerivedJarAssembler.assemble(plainJar = ..., classpath = ..., workRoot = ..., outJar = ...)`; grep confirms zero occurrences of `assembleFromModule` in the test file. |
| `36-GATE-EVIDENCE.md` | `evidence/` | every quoted number/line cites a committed evidence file | ✓ WIRED | 7 `evidence/36-0*` citations across the four SC sections plus the evidence index table. |
| `.planning/REQUIREMENTS.md` | `.planning/ROADMAP.md` | ROBUST-01 ticked and Phase 36 checkbox ticked in the same commit | ✓ WIRED | Both edits land in the single commit `c86f877` (`git show --stat` confirms `.planning/REQUIREMENTS.md` and `.planning/ROADMAP.md` both changed in that commit). |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| ROBUST-01 | 36-01, 36-02 | `DerivedJarAssembler.assembleFromModule`'s emit loop isolates each unit's derivation failure with a per-unit `try/catch` — one throwing unit is recorded as a located skip and derivation of the rest continues | ✓ SATISFIED | Per-unit `try/catch(RuntimeException)` present and live-tested; ticked `[x]`/Validated in REQUIREMENTS.md; four PASS verdicts in 36-GATE-EVIDENCE.md. |

No orphaned requirements: REQUIREMENTS.md maps only ROBUST-01 to Phase 36, and both plans declare it in frontmatter.

### Anti-Patterns Found

None. Scanned `DerivedJarAssembler.kt` and `PerUnitEmissionRobustnessTest.kt` for `TODO|FIXME|XXX|HACK|PLACEHOLDER` (case-insensitive) — only match is the legitimate prose use of the word "placeholder" describing `MetadataTypeMapper.typeParameterRef`'s real, documented graceful-degradation behavior (a `T<id>`-named value it produces), not a stub marker. No `catch (e: Throwable)` / `catch (e: Exception)` anywhere. No empty handlers or no-op returns introduced.

### Human Verification Required

None. All must-haves are mechanically verifiable via grep/build output, and this verifier independently re-ran (not just read) the live commands:
- `./gradlew :kettle-consumer:test --tests PerUnitEmissionRobustnessTest --rerun-tasks` — 4/4 fresh PASS
- `./gradlew :kettle-consumer:check --rerun-tasks` — BUILD SUCCESSFUL, 24/24 fresh
- `git status --porcelain -- kettle-tasty-emitter kettle-mapper kettle-model kettle-metadata-frontend kettle-compiler-plugin` — empty (frozen boundary independently confirmed)
- `git diff --stat 1ec3880..HEAD -- '*/src/main/*'` — exactly one file changed, `DerivedJarAssembler.kt`

### Gaps Summary

No gaps. The one documented deviation — swapping the regression fixture's trigger from a natural `LensInjector`-shaped Kotlin source to a forged `@kotlin.Metadata` dangling type-parameter-id bound — is exactly the deviation flagged in the verification task as already-known and already-explained (36-01-SUMMARY.md, STATE.md, and the test's own KDoc all document it identically and consistently). Independent verification confirms: (1) the substitution was necessary because kettle-mapper's Phase 31 refuse genuinely intercepts the real construct upstream (preserved in `36-01-red-before-fix-v1-lens01-superseded.txt`); (2) the substitute trigger reaches the identical real throw site and exception shape, through the unmodified production pipeline, with no mocking of `Scala3TastyEmitter`; (3) the fix itself (`DerivedJarAssembler.kt`'s per-unit `try/catch(RuntimeException)`) is implemented exactly as originally planned, unaffected by the fixture substitution; (4) the frozen boundary genuinely held — only `kettle-consumer` changed across the whole phase; (5) all evidence files contain genuine, freshly-reproducible build output, not fabricated or hand-edited text.

---

*Verified: 2026-09-12T20:45:00Z*
*Verifier: Claude (gsd-verifier)*
