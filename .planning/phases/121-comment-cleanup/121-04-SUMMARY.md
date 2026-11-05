---
phase: 121-comment-cleanup
plan: 04
subsystem: model+emitter
tags: [kotlin, comments, kdoc, kettle-model, kettle-tasty-emitter, tasty-pickler]

# Dependency graph
requires:
  - phase: 121-comment-cleanup
    provides: "121-03's present-tense rewrite of Scala3TreePickler.kt's 15 refactor-history sites (COMMENT-01), which left the 14 citation sites and the class KDoc untouched for this plan"
provides:
  - "Scala3DefDef/Scala3ObjectDef field-reader-split KDoc in Scala3Tree.kt (COMMENT-02)"
  - "Scala3TreePickler.kt class-KDoc proof glossary plus 13 bare (proof: X) pointers, with 5 dangling citations re-pointed at live tastyDumpFixtures folders (COMMENT-03)"
affects: [121-comment-cleanup, 121-05]

# Tech tracking
tech-stack:
  added: []
  patterns: ["(proof: X) citation convention stated once in a class KDoc, referenced by a bare pointer per call site"]

key-files:
  created: []
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt

key-decisions:
  - "Confirmed via a fresh grep (`def\\.[a-zA-Z]+` in Scala3TreePickler.kt) that the pickler reads only name/returnType/typeParams/receiverParam/contextParams/params/hasParamClause/isAbstract/suspendClause (plus derived isExtension) before writing the Scala3DefDef class KDoc, matching the plan's premise exactly -- no field needed to move group."
  - "Named RuntimeBackingSpecBuilders and the runtime-backing fields' real owners in plain backtick text, never as a KDoc [link]: kettle-model cannot resolve a cross-module link into kettle-tasty-emitter, and naming a class in the excluded classfile/ directory is fine while editing it is not."
  - "Kept the Scala3TreePickler glossary literal `(proof: X)` to exactly one occurrence in the file, so it reads as the convention definition and not another instance of the pattern."
requirements-completed: [COMMENT-02, COMMENT-03]

# Metrics
duration: 20min
completed: 2026-11-05
---

# Phase 121 Plan 04: Scala3Tree.kt field-KDoc trim + Scala3TreePickler.kt proof-citation consolidation Summary

**Replaced three repeated "no-op for every existing construction site" field KDocs and one history-laden mechanism re-derivation in Scala3Tree.kt with a single class-level TASTY-shape-vs-runtime-backing map (COMMENT-02), and consolidated Scala3TreePickler.kt's 14 per-call-site ground-truth/acceptance-test citations into one class-KDoc `(proof: X)` glossary plus 13 bare pointers, re-pointing the 5 citations that named classes deleted by commit `e1423f07` at their replacement `tastyDumpFixtures/` folders (COMMENT-03).**

**PLAN_BASE:** `931487b6b4819be1c3e4af7291deac8db9998a85`

## Performance

- **Duration:** ~20 min
- **Started:** 2026-11-05T07:32:45Z (session start)
- **Completed:** 2026-11-05T07:33:00Z (approx, final commit at 2026-11-05T08:32:33+01:00)
- **Tasks:** 2 completed
- **Files modified:** 2

## Accomplishments
- `Scala3DefDef` gained one class-level KDoc naming both readers of its fields: the TASTY-shape group (`name`, `returnType`, `typeParams`, `receiverParam`, `contextParams`, `params`, `hasParamClause`, `isAbstract`, `suspendClause`) read by `Scala3TreePickler.defDef()`, and the runtime-backing group (`jvmOwnerInternalName`, `jvmOwnerIsStatic`, `synthesis`, `valueClassMangledHost`, `jvmMethodName`, `directBridgeReturn`, `directBridgeParamIndices`, `directBridgeReceiver`, `valueClassMemberBridge`) read only by `RuntimeBackingSpecBuilders`, never the pickler.
- The reader split was independently re-confirmed (not assumed from research) with a fresh `grep -oE '\bdef\.[a-zA-Z]+'` against the live pickler before any field KDoc was touched; it matched the plan's expected field list exactly.
- 8 of `Scala3DefDef`'s field KDocs were trimmed to state each field's own meaning once, dropping the repeated "Defaults to `false`/empty, a no-op for every existing construction site" clause (now stated once in the class KDoc) and the dotc `normalizeFlags`/`lacksDefinition` mechanism re-derivation on `isAbstract` (now a pointer to `pickleDefDefRhsPlaceholder`'s own KDoc).
- `Scala3ObjectDef.nestedClasses`'s KDoc now points at `Scala3TreePickler.ownerModuleTypeRef` instead of re-describing the owner-chain mechanism; `nestedObjects`'s KDoc (previously the file's longest single-field KDoc, 22 lines) dropped the rejected-`classParent`-check history and the "no generic-Mirror TASTY shape yet" open-endedness, replaced with a pointer to `Scala3TreePickler.nestedObjectMembers`.
- `Scala3TypeAlias.typeParams`'s stray "keeps the original byte path" phrase was replaced with the concrete TASTY shape it actually produces (plain `TYPEDEF`, no `LAMBDAtpt`).
- `Scala3TreePickler.kt`'s class KDoc gained one glossary paragraph defining the `(proof: X)` convention once (test/fixture/constant kinds it may name) plus a cross-reference to `Scala3DefDef`'s new field-reader-split KDoc.
- All 14 inline citation mentions (13 call sites, one true duplicate at the old line-896 enum-flag-constant KDoc) were rewritten to a single bare `(proof: X)` pointer each, with the repeated preamble wording ("Ground-truth measured (...)", "Tag measured by ...", "Measured (...):", ", measured as ...", "the readback acceptance test (...) confirms", "X measured that...") removed everywhere it appeared.
- The 5 citations naming classes/constants deleted by commit `e1423f07` (`TrailingUsingClauseGroundTruthTest`, `MutablePropertyGroundTruthTest` x2, `GenericTypeAliasGroundTruthTest.GENERIC_ALIAS_TAGS`, `CaseClassGroundTruthTest`) were re-pointed at their live `tastyDumpFixtures/` replacement folders.
- `:kettle-model:test --rerun`: 138 tests, 0 failures, 0 errors, 0 skipped -- identical to Phase 120's gate.
- `:kettle-tasty-emitter:test --rerun`: 731 tests, 0 failures, 0 errors, 0 skipped -- identical to Phase 120's / 121-03's gate.

## Task Commits

1. **Task 1: COMMENT-02 -- Scala3DefDef class KDoc plus trimmed field KDoc; Scala3ObjectDef nested-field KDoc** - `28ae3283` (docs)
2. **Task 2: COMMENT-03 -- class-KDoc proof glossary, 13 bare `(proof: X)` pointers, dangling citations re-pointed** - `ecfa044a` (docs)

No separate plan-metadata commit was made per this plan's own protocol (STATE.md/ROADMAP.md/REQUIREMENTS.md are explicitly out of scope; this SUMMARY.md is committed on its own by the orchestrator/next step).

## Files Created/Modified
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` -- new `Scala3DefDef` class KDoc (TASTY-shape vs runtime-backing field map), 8 trimmed field KDocs, `Scala3ObjectDef.nestedClasses`/`nestedObjects` KDoc rewrites, `Scala3TypeAlias.typeParams` KDoc fix. 51 insertions, 76 deletions, all comment lines.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` -- class-KDoc glossary paragraph, 14 citation-site rewrites (13 distinct pointers after the one true duplicate was consolidated), 5 dangling citations re-pointed at `tastyDumpFixtures/` folders. 39 insertions, 33 deletions, all comment lines.

## How each site was located

Per the plan's own protocol, 121-03 had already shifted every line number in `Scala3TreePickler.kt`. Every one of the 14 Task 2 sites (and the Task 1 `Scala3Tree.kt` sites, which 121-03 did not touch) was located by `grep`-ing its quoted old text or a unique substring from it (e.g. `MutablePropertyGroundTruthTest`, `GENERIC_ALIAS_TAGS`, `ArrowShapeGroundTruthTest`) rather than trusting the plan's stated line numbers, then confirmed with a `Read` of the surrounding context before editing. This matched the plan's expectation exactly: no site was missing, none had moved to a different function, and no quoted old-text string required adjustment to match the live file -- the drift was purely in line numbers, not content, confirming 121-03's own disclosure that COMMENT-03's 14 citations were untouched by its own edits.

## Citation sites: before/after table (COMMENT-03)

| Site | Cited test/constant | Before (preamble + pointer) | After |
|------|---------------------|------------------------------|-------|
| C1 (trailing using clause) | `TrailingUsingClauseGroundTruthTest` (dangling) | "measured directly for this TRAILING position by TrailingUsingClauseGroundTruthTest, not assumed by analogy: TRAILING_USING_NONEMPTY_OWN_CLAUSE_TAGS there is [...]" | "measured separately for this TRAILING position as [...] (proof: tastyDumpFixtures/scala-trailing-using-clause-splitclause-placement)" |
| C2 (class-body var setter) | `MutablePropertyGroundTruthTest` (dangling) | "Ground-truth measured (`MutablePropertyGroundTruthTest`): real scalac pickles a ..." | "Real scalac pickles a ... (proof: tastyDumpFixtures/scala-class-body-mutable-var-setter)" |
| C3 (object pair) | `ObjectShapeAcceptanceTest` | "The proof for this shape is `ObjectShapeAcceptanceTest`, not a golden byte array." | "No golden byte array covers this shape (proof: `ObjectShapeAcceptanceTest`)." |
| C4 (object-body var setter) | `MutablePropertyGroundTruthTest` (dangling, 2nd site) | "real scalac's own measured object-body shape (MutablePropertyGroundTruthTest)" | "real scalac's object-body shape (proof: tastyDumpFixtures/scala-object-body-mutable-var-setter)" |
| C5 (nested case-class triple) | `ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS` | "in the order ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS measured (...)" | "in the order TYPEDEF(Inner), VALDEF(Inner), TYPEDEF(Inner$) (proof: `ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS`)" |
| C6 (enum-case flags) | `EnumGroundTruthTest.ENUM_CASE_VALDEF_FLAG_TAGS` | "Flag order is the measured set (`EnumGroundTruthTest.ENUM_CASE_VALDEF_FLAG_TAGS`): CASE, STATIC, ENUM." | "Flag order: CASE, STATIC, ENUM (proof: `EnumGroundTruthTest.ENUM_CASE_VALDEF_FLAG_TAGS`)." |
| C7 (duplicate pointer, consolidated) | `EnumGroundTruthTest.ENUM_CASE_VALDEF_FLAG_TAGS` (same constant as C6, 11 lines later) | "The measured enum-case VALDEF flag set (`EnumGroundTruthTest.ENUM_CASE_VALDEF_FLAG_TAGS`)." | "The enum-case VALDEF flag set, in the order [enumCaseValDef]'s KDoc gives." (no repeated citation; points at C6 instead) |
| C8 (generic alias) | `GenericTypeAliasGroundTruthTest.GENERIC_ALIAS_TAGS` (dangling constant) | "real scalac's own measured shape (`GenericTypeAliasGroundTruthTest.GENERIC_ALIAS_TAGS`)" | "real scalac's own shape (proof: tastyDumpFixtures/scala-generic-type-alias-lambdatpt)" |
| C9 (ANDtype bound) | `IntersectionBoundShapeAcceptanceTest` | "the readback acceptance test (`IntersectionBoundShapeAcceptanceTest`) confirms real scalac unpickles ..." | "real scalac unpickles ... (proof: `IntersectionBoundShapeAcceptanceTest`)" |
| C10 (applied-type tag) | `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG` | "Tag measured by `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG` as the tag a *declared* result type uses." | "`APPLIEDtpt` is the tag a *declared* result type uses (proof: `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG`)." |
| C11 (Mirror owner prefix) | `EnumGroundTruthTest`'s `Mirror.Sum` KDoc | "Measured (`EnumGroundTruthTest`'s `Mirror.Sum` KDoc): TYPEREF Sum -> ..." | "e.g. TYPEREF Sum -> ... (proof: `EnumGroundTruthTest`'s `Mirror.Sum` KDoc)" |
| C12 (ownerModuleTypeRef) | `ArrowShapeGroundTruthTest.NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME` | "no 'owner is an object' discriminator flag was added anywhere. `ArrowShapeGroundTruthTest.NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME = false` measured that a CLASS owner does NOT reuse this shape -- which is precisely why ..." | "with no 'owner is an object' discriminator flag. A CLASS owner does NOT reuse this shape, so it never routes through here (proof: `ArrowShapeGroundTruthTest.NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME = false`)." |
| C13 (primary-ctor identTpt) | `CaseClassGroundTruthTest` (dangling) | "matching real scalac's own measured, 'surprising' primary-constructor idiosyncrasy -- `CaseClassGroundTruthTest`'s '...' test: '...'" | "even for a plain `Int` -- real scalac's own primary-constructor idiosyncrasy (proof: tastyDumpFixtures/scala-case-class-constructor-params)" |
| C14 (APPLIED_TYPE_TAG const) | `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG` | "... result-type annotation), measured as `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG`." | "... result-type annotation) (proof: `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG`)." |

**Net:** 14 citation mentions at 14 sites -> 13 `(proof: X)` pointers (C7 became a cross-reference to C6 instead of a 13th pointer) + 1 glossary-paragraph literal `(proof: X)` = 14 occurrences of the string `(proof: ` in the file, matching the plan's verify expectation exactly.

## Dangling citations re-pointed (5)

| Dead name | Site | Re-pointed to |
|-----------|------|---------------|
| `TrailingUsingClauseGroundTruthTest` | C1 | `tastyDumpFixtures/scala-trailing-using-clause-splitclause-placement` |
| `MutablePropertyGroundTruthTest` | C2 (class-body) | `tastyDumpFixtures/scala-class-body-mutable-var-setter` |
| `MutablePropertyGroundTruthTest` | C4 (object-body) | `tastyDumpFixtures/scala-object-body-mutable-var-setter` |
| `GENERIC_ALIAS_TAGS` (`GenericTypeAliasGroundTruthTest`) | C8 | `tastyDumpFixtures/scala-generic-type-alias-lambdatpt` |
| `CaseClassGroundTruthTest` | C13 | `tastyDumpFixtures/scala-case-class-constructor-params` |

All 5 target folders were confirmed to exist under `kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/` by the step-16 resolution grep (empty output, no `MISSING` lines).

## Reader-split grep output (Task 1 premise re-confirmation)

```
$ grep -oE '\bdef\.[a-zA-Z]+' kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt | sort -u
def.contextParams
def.hasParamClause
def.isAbstract
def.isExtension
def.name
def.params
def.receiverParam
def.returnType
def.suspendClause
def.typeParams
```
Matches the plan's expected field list exactly; no field needed to move between the TASTY-shape and runtime-backing groups.

## Module test totals (measured, fresh `--rerun`)

| Module | Tests | Failures | Errors | Skipped | Matches Phase 120/121-03 gate |
|--------|-------|----------|--------|---------|-------------------------------|
| `kettle-model` | 138 | 0 | 0 | 0 | Yes (Phase 120 measured 138) |
| `kettle-tasty-emitter` | 731 | 0 | 0 | 0 | Yes (Phase 120 and 121-03 both measured 731) |

## Decisions Made
- Confirmed the pickler's field-read set with a fresh grep before writing any Scala3DefDef KDoc (see "Reader-split grep output" above) rather than trusting the plan's or research's prior measurement -- it matched exactly, so no field moved group and no SUMMARY disclosure of a premise correction was needed beyond what the plan already recorded.
- Named `RuntimeBackingSpecBuilders` in plain backtick text in the new `Scala3DefDef` class KDoc, not as a KDoc `[link]`: `kettle-model` cannot resolve a cross-module link into `kettle-tasty-emitter`, and the plan's own rewriting rule requires naming (not linking) a class in the excluded `classfile/` directory.
- Kept the literal string `` `(proof: X)` `` to exactly one occurrence (the glossary definition itself); every call site uses a real `(proof: <ActualName>)`, confirmed by the step-16 "literal count == 1" acceptance check.

## Deviations from Plan

### Disclosed, not fixed (out of scope)

**1. Pre-existing cosmetic KDoc defect at Scala3TreePickler.kt's `upperBoundTree` KDoc, introduced by 121-03, not this plan**
- **Found during:** Task 2, while reading context around citation site C9 (ANDtype bound)
- **Issue:** The KDoc sentence "An EMPTY [Scala3TypeParam.additionalUpperBounds] writes the single bound's `` \`TYPEREF\` `` alone, never an `` \`ANDtype\` `` wrapper." (committed in `ccfed633`, 121-03's own commit) carries a literal backslash before each backtick (`` \`TYPEREF\` ``) instead of a plain Markdown/KDoc backtick. This renders as literal backslash-backtick text rather than inline code formatting.
- **Why not fixed here:** This line is outside both of this plan's `files_modified` scope items (it is neither a COMMENT-02 Scala3Tree.kt field KDoc nor one of COMMENT-03's 14 citation sites -- it sits in the surrounding KDoc paragraph of the `upperBoundTree` function, a COMMENT-01 site 121-03 already closed). Per the executor's scope-boundary rule, an issue not directly caused by this plan's own edits is disclosed, not fixed, to keep this plan's diff limited to its own stated scope.
- **Recommendation:** A future comment-hygiene pass (or 121-05's closing gate, if it re-reads this file) should strip the two stray backslashes.
- **Verification that this is pre-existing, not introduced by this plan:** `git show 931487b6:.../Scala3TreePickler.kt` (PLAN_BASE) does not contain this exact sentence at all (it differs from the researched pre-121-03 text); `git blame` on the two lines attributes them to commit `ccfed633` ("docs(121-03): state current rules in Scala3TreePickler comments"), authored before this plan started. No edit in this plan touched those two lines.

### Dead-class-name follow-ups outside this phase's edit scope (per the plan's own disclosure requirement)

```
$ grep -rln 'MutablePropertyGroundTruthTest\|TrailingUsingClauseGroundTruthTest\|CaseClassGroundTruthTest' --include='*.kt' kettle-*/src
kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MutablePropertyAcceptanceTest.kt
kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AbstractFlagGroundTruthTest.kt
kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumGroundTruthTest.kt
kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassShapeAcceptanceTest.kt
kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt
```
Of these, the two the plan explicitly called out as follow-ups not to touch this phase are confirmed present and left untouched:
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt` -- inside the excluded `emitter/classfile/` directory.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AbstractFlagGroundTruthTest.kt` -- test source, out of this plan's edit scope.
The other four matches (`MutablePropertyAcceptanceTest.kt`, `EnumGroundTruthTest.kt`, `CaseClassShapeAcceptanceTest.kt`, `Scala3TreePicklerTest.kt`) are test source files that legitimately still define or reference these class names as their own real test classes/doc references (not dangling comment citations in main source), so they are unaffected by this plan's scope and require no action.

---

**Total deviations:** 1 disclosed-not-fixed (pre-existing, out-of-scope cosmetic KDoc defect from 121-03) + 1 required disclosure item (dead-class-name follow-up grep, per the plan's own instruction, not a deviation from the plan).
**Impact on plan:** Neither affects this plan's own comment-only diff or test results. No scope creep; no fix applied outside the plan's two named files.

## Issues Encountered
None that blocked execution. The pre-existing KDoc backslash defect noted above was discovered but is explicitly out of this plan's scope (see Deviations).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- COMMENT-02 and COMMENT-03 are both delivered for their respective files; `Scala3Tree.kt`'s `Scala3DefDef`/`Scala3ObjectDef`/`Scala3TypeAlias` KDoc and `Scala3TreePickler.kt`'s class KDoc + all 14 citation sites are now in their final comment-only form for this milestone.
- Per this plan's own protocol, STATE.md/ROADMAP.md/REQUIREMENTS.md are NOT touched here -- the closing plan 121-05 is responsible for ticking COMMENT-02/COMMENT-03 off once every contributing plan has landed.
- The one disclosed pre-existing cosmetic defect (stray backslash-escaped backticks in `upperBoundTree`'s KDoc, from 121-03) is a candidate for 121-05's closing gate or a future comment-hygiene pass; it does not block closure since it is a rendering-only issue with zero behavior impact and is outside both 121-03's and 121-04's own stated scope.

---
*Phase: 121-comment-cleanup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- `.planning/phases/121-comment-cleanup/121-04-SUMMARY.md` -- being created by this write (verified after write)
- Commit `28ae3283` (Scala3Tree.kt field-KDoc trim) -- FOUND in `git log --oneline --all`
- Commit `ecfa044a` (Scala3TreePickler.kt proof-citation consolidation) -- FOUND in `git log --oneline --all`
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` -- FOUND on disk
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` -- FOUND on disk
- Both files' `PLAN_BASE..HEAD` (or PLAN_BASE..working-tree pre-commit) comment-only diffs printed nothing
- `:kettle-model:test --rerun`: 138 tests, 0 failures, 0 errors -- confirmed from fresh JUnit XML
- `:kettle-tasty-emitter:test --rerun`: 731 tests, 0 failures, 0 errors -- confirmed from fresh JUnit XML
- Step-16 proof-pointer resolution checks (fixture folders + test class/constant names) both printed nothing
- `git diff --name-only PLAN_BASE HEAD -- '*/src/*'` printed exactly the 2 files in `files_modified`
- `git diff --name-only PLAN_BASE HEAD -- .../emitter/classfile .../emitter/asm` printed nothing
