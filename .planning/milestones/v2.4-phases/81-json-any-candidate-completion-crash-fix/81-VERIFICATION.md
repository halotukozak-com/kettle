---
phase: 81-json-any-candidate-completion-crash-fix
verified: 2026-10-12T18:15:49Z
status: passed
score: 6/6 must-haves verified
---

# Phase 81: JSON Any-Candidate-Completion Crash Fix Verification Report

**Phase Goal:** `json(WsMessage$Companion)` resolves without the "any-candidate-forces-completion" crash,
unblocking the non-inline `http4k-format-jackson` alternative to the already-working inline path.
**Verified:** 2026-10-12T18:15:49Z
**Status:** PASSED
**Re-verification:** No — initial independent verification

## Goal Achievement

### Observable Truths (per the 6-point verification charter)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | All four gate commands pass on both Scala legs (3.9.0 default, 3.3.8) with the claimed assertion strings | ✓ VERIFIED | Fresh `--rerun` runs below, all green, all strings matched byte-for-byte |
| 2 | Production code change (`withCompanionHandle`) exists and is wired into `mapTopLevelClass` | ✓ VERIFIED | `KotlinToScala3Mapper.kt:338` defines it, `:499` wires it |
| 3 | The two extra bug fixes (fieldForwarders wiring, dispatch-sibling-ctor-matching) are real in current code | ✓ VERIFIED | Both present and match commit descriptions |
| 4 | REQUIREMENTS.md shows JSONCOMPLETION-01 complete, traceability table shows Complete | ✓ VERIFIED | Confirmed by direct grep |
| 5 | No regression in nearest-neighbor consumer proof tests | ✓ VERIFIED | Arrow/RequestBody/Http4k proof suites all green, default leg |
| 6 | FEATURE_PARITY.md at HEAD has the new companion row and no old Known-gaps bullet | ✓ VERIFIED | Confirmed via `git show HEAD:docs/FEATURE_PARITY.md` |

**Score:** 6/6 verified

### 1. Fresh test re-runs, both Scala legs

All four commands were re-run fresh (`--rerun`, bypassing Gradle's build cache/UP-TO-DATE/FROM-CACHE
shortcuts) on both legs. All passed; all claimed assertion strings reproduced verbatim from the real JUnit
XML output (not just source-code string literals):

**Default leg (3.9.0):**
- `:kettle-testkit:test --tests "*JsonCompletionConsumerProofTest*" --tests "*CompanionFixtureTest*"` — 10
  tests, 0 failures. `TEST-...JsonCompletionConsumerProofTest.xml` contains exactly:
  `SUCCEEDED: ws=true|body=true`, `SUCCEEDED: ws={"a":1}`, `SUCCEEDED: body={"a":1}`,
  `SUCCEEDED: control:POST|ContentType(...)`. `CompanionFixtureTest`'s Witness test asserts (and passed)
  `"took:true|took-string:s|witness-tag"` (confirmed by reading the test source's `assertEquals` and the
  PASSED status; this record is written to a custom evidence sink, not JUnit system-out, so the literal
  string was confirmed by source inspection plus a passing assertion rather than XML grep).
- `:kettle-tasty-emitter:test --tests "*CompanionHandleShapeAcceptanceTest*"` — 4 tests, 0 failures.
- `:kettle-mapper:test --tests "*CompanionHandleMappingTest*"` — 7 tests, 0 failures. (Note: 81-03-SUMMARY.md's
  narrative text says "8 tests"; the actual test class has 7 `@Test` methods and the JUnit XML reports
  `tests="7"`. Minor, cosmetic discrepancy in the SUMMARY's prose — does not affect correctness, coverage, or
  the gate verdict.)

**3.3.8 leg (`-PscalaTestVersion=3.3.8`):**
- Same four commands, same results: all green, identical assertion strings
  (`ws=true|body=true`, `ws={"a":1}`, `body={"a":1}`, `control:POST|...`), `CompanionHandleShapeAcceptanceTest`
  4/4, `CompanionHandleMappingTest` 7/7 (this module's tests don't themselves depend on `scalaTestVersion`,
  confirmed unaffected).

### 2. Production code change

`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`:
- Line 338: `private fun Scala3ObjectDef.withCompanionHandle(pkg: String, ownerSimpleName: String, companion: KClassDecl): Scala3ObjectDef` — declares a member-less nested class named after the companion plus a field-backed `Scala3ValDef`, exactly as claimed.
- Line 499: `objectDef = objectDef?.withCompanionHandle(pkg, simpleName, companion)` inside `mapTopLevelClass`'s CLASS/INTERFACE branch — genuinely wired in, not dead code.

### 3. The two/three extra bug fixes

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt:417` —
  `for (forwarder in spec.fieldForwarders)` inside the module-class builder: confirmed present, matching the
  "wired fieldForwarders into CaseClassRuntimeBacking's module class" claim.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt`'s
  `getterSourcedSuperInit`: confirmed the full dispatch-sibling-ctor-matching logic described in commits
  `7d6d92c3` and `5ea3983f` is present in current code — `isKotlinDefaultDispatchCtor`,
  `withTrailingMarkerAndMask`, and the `candidateCtorDescriptors.size > 1 && dispatchCtorDescriptors.isNotEmpty()`
  branch that picks the single non-dispatch candidate whose own parameter list plus a trailing
  `(int, DefaultConstructorMarker)` matches a genuinely-declared dispatch sibling. `git show 7d6d92c3` and
  `git show 5ea3983f` both exist in history with commit messages matching the SUMMARY's narrative exactly.

### 4. Requirements/roadmap bookkeeping

- `.planning/REQUIREMENTS.md`: `- [x] **JSONCOMPLETION-01**: ...` confirmed ticked, with the corrected
  measured-mechanism wording. Traceability table: `| JSONCOMPLETION-01 | Phase 81 | Complete |` confirmed.
- `.planning/ROADMAP.md`: Phase 81 entry shows `[x]`, "Plans: 4/4 plans complete", Progress narrative states
  Phase 81 CLOSED, current phase advanced to Phase 82.

### 5. Regression spot-check

Default leg, fresh `--rerun`: `ArrowConsumerProofTest` (8 tests), `RequestBodyConsumerProofTest` (6 tests),
`Http4kConsumerProofTest` (15 tests) — all 29 tests PASSED, zero failures.

### 6. FEATURE_PARITY.md at HEAD

`git show HEAD:docs/FEATURE_PARITY.md` (deliberately bypassing the working tree, which carries an unrelated,
separately-authored uncommitted edit about `@JvmStatic`/`Kind<F,A>` per the task instructions):
- Line 203: new row present — `A Kotlin companion referenced by its own name (Owner.Companion as a type or a
  value)` citing `JsonCompletionConsumerProofTest`/`CompanionFixtureTest`.
- "Known gaps and limitations found along the way" section (line 265+): no bullet referencing
  `http4k-format-jackson`'s non-inline path, JSON body auto-derivation, or the Companion crash remains —
  confirmed by grep across the whole HEAD blob.

### Anti-Patterns Found

None. No TODO/FIXME/placeholder markers, no stub returns, no console-log-only implementations found in any
of the production files touched by this phase.

### Human Verification Required

None — all six verification points are independently, mechanically confirmed (fresh test execution, source
inspection, git history, file-content grep against HEAD).

### Gaps Summary

No gaps found. One cosmetic discrepancy noted (81-03-SUMMARY.md's prose says "8 tests" for
`CompanionHandleMappingTest` where the actual/XML count is 7) — does not affect scoring, coverage, or the
PASS verdict; flagged for the record only.

---

_Verified: 2026-10-12T18:15:49Z_
_Verifier: Claude (gsd-verifier)_
