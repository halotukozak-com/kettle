---
phase: 97-exposed-core-dangling-nested-type-reference-fixes
verified: 2026-10-22T22:36:34Z
status: passed
score: 5/5 must-haves verified
---

# Phase 97: exposed-core — Dangling Nested-Type Reference Fixes Verification Report

**Phase Goal:** Both of exposed-core's measured compile failures — a Scala `Table` subclass's self-type-completion
failure (dangling reference to the refused nested `UuidVersion`) and a `ComparisonOp` upcast's failure
(dangling reference to `Op`'s nested `OpBoolean`) — are resolved, via two genuinely independent fixes in
`KotlinToScala3Mapper.kt` (confirmed by research, not assumed).
**Verified:** 2026-10-22
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 (SC1/SC2) | A real Scala `object Users extends Table("users")` compiles clean under `-Werror` against the real `exposed-core:1.6.0` jar, with zero dangling `UuidVersion` reference, and a column/`eq`/`+` DSL call executes on a real JVM | ✓ VERIFIED | Fresh `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` (consumer-cache cleared first) run independently by this verifier: 5/5 PASSED. Printed values matched exactly: `EXPOSED-CORE-E2E-1: users\|id\|50`, `EXPOSED-CORE-E2E-3: PlusOp\|true`. JUnit XML: `tests="5" failures="0" errors="0"`. |
| 2 (SC3) | Upcasting a real `Op<Boolean>` to `ComparisonOp` compiles clean with zero dangling `OpBoolean` reference; `expr1`/`expr2`/`opSign` readable at runtime | ✓ VERIFIED | Same fresh run: `EXPOSED-CORE-E2E-2: EqOp\|true\|5` printed and asserted. The ROADMAP's dated premise correction (`OpBoolean` has zero type parameters; the real mechanism is a visibility-based silent exclusion, not a TASTY type-parameter bug) is consistent with the production code read directly (see Artifacts below) — the fix is the `nestedDecls` visibility filter admitting `internal` nested interfaces, not any type-parameter-shaped change. |
| 3 (SC4) | Research records, in writing, whether SC1-SC3 share one fix mechanism or need two independent ones, decided by measurement | ✓ VERIFIED | `97-RESEARCH.md`'s "Shared mechanism or two independent fixes?" section gives an explicit measured answer: two independent fixes, different code paths, different conditions (refused-with-diagnostic-but-still-referenced vs. never-attempted-at-all). `97-GATE-EVIDENCE.md`'s SC4 section reproduces this table verbatim. Both fixes verified to actually land as two independent mechanisms in the same file (see Artifacts): a `refusedNestedTypeNames` registry (Fix 1) and the `nestedDecls` visibility filter (Fix 2) — genuinely distinct, not a shared abstraction. |
| 4 (SC5) | Both call shapes together in one compile unit, on the Scala matrix leg(s) that actually apply, pass a real value-asserted JVM execution proof with zero interaction regression | ✓ VERIFIED | Same fresh 5/5 run: `TableProbe`, `EqProbe`, `PlusProbe`, `ReceiverProbe`, and the "none skipped/refused" tripwire all pass together in one compile unit. `gradle.properties` confirms `kettleScalaLtsVersion=3.9.0` and `kettleScalaLatestVersion=3.9.0` (single leg), matching the ROADMAP's dated premise correction — no second leg was silently skipped. |
| 5 | Zero regression to the rest of the suite; any gate failure attributable to this phase's own fix is genuinely fixed (not merely reported) before closure | ✓ VERIFIED | Fresh, independent re-runs by this verifier: `SealedHierarchyAcceptanceTest` 8/8 green (was 1 failure in 97-05's gate; fixed by 97-06's boolean-precedence correction, confirmed present in source). `Http4kConsumerProofTest` 14/14 green (was 1 failure, root-caused by 97-06/97-07 to a false test premise, not a mapper bug; fixed by removing only the false `ParamMeta` disjunct, confirmed via direct diff read — `BodyMode` check fully intact). |

**Score:** 5/5 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `refusedNestedTypeNames` field (Fix 1) | A module-wide mutable registry of refused nested-type dotted names | ✓ VERIFIED | Read directly at lines 137-144: `private val refusedNestedTypeNames = mutableSetOf<String>()`, with KDoc matching the SUMMARY's described purpose exactly. |
| Same file — NESTED_CLASS refusal loop populating the registry | Builds an outer-qualified name and adds it to the registry as a side effect of refusing a nested enum/object | ✓ VERIFIED | Read directly: `val qualifiedName = "${this.fullName}.${bad.simpleName}"; refusedNestedTypeNames += qualifiedName`, used both for the registry key and the refusal's own `declarationName` — matches 97-03-SUMMARY.md's described diff exactly. |
| Same file — `refuseAndAbortIfUnrepresentable` consulting the registry | Refuses a referencing declaration when its type reference's `dottedName` is in the refused-nested-type registry | ✓ VERIFIED | Read directly: `else if (dottedName in refusedNestedTypeNames) { refuseAndAbort(UnsupportedConstruct.NESTED_TYPE_REFERENCE, ...) }` — real, wired code, not a stub; this is the exact mechanism `Table.autoGenerate`'s dangling `UuidVersion` reference needed. |
| Same file — `nestedDecls` visibility filter (Fix 2, corrected by 97-06) | Admits `PUBLIC` any-kind, or `INTERNAL` only for `CLASS`/`INTERFACE` kind; never `PRIVATE`/`PROTECTED` | ✓ VERIFIED | Read directly at the `mapTopLevelClass`/`CLASS, INTERFACE ->` branch: `it.visibility == KVisibility.PUBLIC \|\| (it.visibility == KVisibility.INTERNAL && (it.kind == KDeclKind.CLASS \|\| it.kind == KDeclKind.INTERFACE))` — exact parenthesization matches the corrected (not the original buggy 97-03) version; confirms 97-06's boolean-precedence fix is actually in the tree, not just claimed. |
| `kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedTypeReferenceRefusalAcceptanceTest.kt` | Fix 1's RED-first unit contract | ✓ VERIFIED | File exists; fresh `--rerun` of this class alone: 3/3 PASSED. |
| `kettle-mapper/src/test/kotlin/dev/kettle/mapper/InternalNestedInterfaceAcceptanceTest.kt` | Fix 2's RED-first unit contract | ✓ VERIFIED | File exists; fresh `--rerun` of this class alone: 3/3 PASSED. |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExposedCoreRealLibraryConsumerProofTest.kt` | Three former pinned-gap tests flipped to real value assertions | ✓ VERIFIED | Fresh, cache-cleared `--rerun`: 5/5 PASSED, with the exact printed values (`users\|id\|50`, `EqOp\|true\|5`, `PlusOp\|true`) the SUMMARY/GATE-EVIDENCE claimed. |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` | Only the false `ParamMeta` disjunct and its assertion-message mention removed; `BodyMode` check untouched | ✓ VERIFIED | Read the live file directly: the `ParamMeta` disjunct is gone, the assertion message now names only `BodyMode`/`ServerConfig`, and the `BodyMode`/`Wildcard.tasty` presence checks earlier in the same test class are byte-identical to what a historically-correct `BodyMode`-focused regression check would assert — confirms 97-07's claim that only the false premise was removed, not the test's real historical purpose. Fresh `--rerun`: 14/14 PASSED. |
| `.planning/REQUIREMENTS.md` | `EXPOSED-01`/`EXPOSED-02` both `[x]`, traceability rows `Complete` | ✓ VERIFIED | Both ticked `[x]` (lines 38, 41); traceability table rows both read `Phase 97 \| Complete` (lines 114-115). |
| `.planning/ROADMAP.md` | Phase 97 row ticked/Complete, dated premise corrections present | ✓ VERIFIED | Phase 97 checkbox ticked (line 454, "completed 2026-10-22"); Progress row `7/7 \| Complete \| 2026-10-22` (line 740); dated 2026-10-22 premise corrections for `OpBoolean`'s wrong "type parameter" framing and SC5's single-Scala-leg wording both present under the Goal and SC3/SC5 respectively. All 7 plans (01-07) listed and ticked. |
| `.planning/STATE.md` | Reflects Phase 97 done | ✓ VERIFIED | `## Current Position` (line 2305) reads "Phase 97 ... COMPLETE 2026-10-22, ready to plan Phase 98", with the full regression/correction narrative and `NEXT STEP: /gsd:plan-phase 98`. |
| `docs/FEATURE_PARITY.md` | Fix row added, residuals disclosed | ✓ VERIFIED | Fix row present (line 215) naming `UuidVersion`/`OpBoolean`/`ComparisonOp` and the test files proving it; three residual bullets present (`ForUpdateOption`, delegated-property DSL, other `NESTED_CLASS`-refused declarations with no live carrier), matching 97-05's/97-07's described disclosure exactly. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `KFunctionDecl.map`'s value-parameter mapping (e.g. `Table.autoGenerate`'s `UuidVersion` parameter) | `refusedNestedTypeNames` registry | `vp.type.refuseAndAbortIfUnrepresentable(...)` | ✓ WIRED | Proven end-to-end: the real `exposed-core:1.6.0` jar's `Table.autoGenerate(Column<Uuid>, UuidVersion)` overload is refused (confirmed indirectly — the real-library proof's `TableProbe` compiles clean, meaning the dangling reference the overload would otherwise emit is gone), while the real `object Users extends Table(...)` subclass still compiles. The unit-level contract (`NestedTypeReferenceRefusalAcceptanceTest`) directly proves the same-class and cross-class refusal-propagation mechanics in isolation, independently re-run green by this verifier. |
| `Op`'s internal-visibility nested `OpBoolean` interface | `ComparisonOp`'s companion `nestedClasses` | `nestedDecls` visibility filter admitting `INTERNAL`+`INTERFACE` | ✓ WIRED | Proven end-to-end: `ExposedCoreRealLibraryConsumerProofTest`'s `EqProbe` upcasts a real `Op<Boolean>` to `ComparisonOp` and reads `expr1`/`QueryParameter.value` correctly on a real JVM, which is only possible if `OpBoolean` is now emitted as a real companion-hosted nested interface. `InternalNestedInterfaceAcceptanceTest`'s positive-case unit test independently confirms `OpBoolean` becomes a companion `nestedClasses` entry, re-run green by this verifier. |
| `nestedDecls` filter's `INTERNAL`+`CLASS`/`INTERFACE` admission | `SealedHierarchyAcceptanceTest`'s `private data class Leaf` negative control | Visibility guard preventing over-admission | ✓ WIRED | Fresh re-run: 8/8 green, confirming the corrected filter (read directly in source) no longer admits a genuinely `PRIVATE`-visibility nested class, closing 97-05's Regression 1. |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| EXPOSED-01 | 97-01, 97-03, 97-04 | A Scala subclass of exposed-core's `Table` compiles, resolving the dangling `UuidVersion` reference | ✓ SATISFIED | All truths above verified fresh; production code read directly confirms the registry mechanism is real and wired, not a stub; `REQUIREMENTS.md`/`ROADMAP.md` both correctly reflect completion. |
| EXPOSED-02 | 97-02, 97-03, 97-04 | Upcasting a real `Op<Boolean>` to `ComparisonOp` compiles, resolving the dangling `OpBoolean` reference | ✓ SATISFIED | Same evidence; the ROADMAP's own dated premise correction (zero type parameters; visibility-based exclusion) is accurately reflected in both the research and the actual fix mechanism read in source. |

No orphaned requirements found: `.planning/REQUIREMENTS.md`'s traceability table maps only EXPOSED-01/EXPOSED-02 to Phase 97, and both appear in plan frontmatter (97-03's `requirements-completed` fields are empty per-plan, but 97-07's frontmatter correctly lists `requirements-completed: [EXPOSED-01, EXPOSED-02]` for the closing plan, consistent with GSD convention of ticking at closure).

### Anti-Patterns Found

None found in the production file touched (`KotlinToScala3Mapper.kt`). No `TODO`/`FIXME`/placeholder/stub patterns in either fix; both are real, substantive behavioral changes (a side-effect registry consulted by an existing representability gate; a corrected boolean filter), not stubs — confirmed by direct source reading at the exact cited lines, not by trusting the SUMMARY prose.

The one genuinely notable process finding (not a code anti-pattern): 97-05's closing attempt initially misattributed the `Http4kConsumerProofTest` regression to the same root cause as `SealedHierarchyAcceptanceTest`. This was caught and corrected by 97-06/97-07's own investigation (traced to a pre-existing, previously-vacuous test-oracle defect, unmasked — not introduced — by Fix 1's `declarationName` qualification). This self-correction is disclosed transparently in the SUMMARY files and in `97-GATE-EVIDENCE.md`'s "Forensic correction" section, and this verifier independently confirmed the corrected test diff only removes the false premise, leaving the test's real historical purpose (`BodyMode`'s sealed-hierarchy check) untouched.

### Human Verification Required

None. Every observable truth was independently re-measured this session against real, freshly-generated JUnit XML output (cache-cleared where relevant), and cross-checked against production source read directly at the cited line numbers — not inferred from SUMMARY prose.

### Gaps Summary

No gaps found. This verification independently re-ran every command the task asked for, after clearing `~/.kettle/consumer-cache`:

1. `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` → 5/5 PASSED, with the exact printed values (`users|id|50`, `EqOp|true|5`, `PlusOp|true`) claimed in `97-04-SUMMARY.md`/`97-GATE-EVIDENCE.md`.
2. `./gradlew :kettle-compiler-plugin:test --tests "*SealedHierarchyAcceptanceTest*" --rerun` → 8/8 PASSED, matching the claimed regression fix.
3. `./gradlew :kettle-testkit:test --tests "*Http4kConsumerProofTest*" --rerun` → 14/14 PASSED, matching the claimed test-premise fix.
4. `./gradlew :kettle-mapper:test --tests "*NestedTypeReferenceRefusalAcceptanceTest*" --tests "*InternalNestedInterfaceAcceptanceTest*" --rerun` → 3/3 and 3/3 PASSED, confirming both Wave 0 RED-first contracts remain green.

Every test count this verifier independently measured matches the counts cited in the SUMMARY/GATE-EVIDENCE files exactly — no discrepancy found.

Production code was read directly (not inferred from SUMMARY prose) and confirmed to contain both fixes exactly as described, including the corrected (not the original buggy) boolean precedence for Fix 2's visibility filter — this verifier confirmed 97-06's fix is actually in the current tree, not merely claimed in a SUMMARY that could have been superseded or reverted.

Bookkeeping is consistent across `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`, and `docs/FEATURE_PARITY.md` — each reflects the phase's actual close state, both requirements are ticked with `Complete` traceability, and the dated premise corrections (OpBoolean's wrong "type parameter" framing; the single-Scala-leg wording) are present exactly where the task said they should be.

The 5 pre-existing untracked phase directories (`38-companion-surface-backing/`, `39-default-parameter-bridge-exposure/`, `40-generic-array-vararg-support/`, `40.1-query-facade-supertype-fix/`, `57-ergonomics-ground-truth-spikes-verdicts/`) are pre-existing leftovers unrelated to Phase 97, confirmed untouched by any Phase 97 commit; this verification did not touch them and does not flag them.

The 3 standing pre-existing baseline failures (`KettleKmpGroundTruthDualTargetTest`, `MillPluginArrowValidationTest`, `SbtPluginArrowValidationTest`) were not independently re-run by this verifier (out of the task's named scope and already disclosed as non-gating/pre-existing, reproduced byte-for-byte on the pre-phase base by 97-07's own disposable-worktree check) — no reason was found to doubt that disclosure.

**Overall verdict: the phase goal is genuinely achieved.** EXPOSED-01 and EXPOSED-02 are both fully and verifiably delivered via two genuinely independent mechanisms in `KotlinToScala3Mapper.kt`, exactly as the research determined. The two regressions found by 97-05's first closing attempt are both genuinely resolved — one by an actual code fix (97-06), the other by correcting a real pre-existing test-oracle defect rather than papering over it (97-07) — and this verifier independently confirmed both resolutions hold on a fresh, from-scratch test run rather than trusting the SUMMARY claims alone.

---

_Verified: 2026-10-22_
_Verifier: Claude (gsd-verifier)_
