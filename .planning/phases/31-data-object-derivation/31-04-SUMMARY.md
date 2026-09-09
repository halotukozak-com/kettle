---
phase: 31-data-object-derivation
plan: 04
subsystem: engine
tags: [kotlin, scala3, tasty, sealed-hierarchy, data-object, kettle-model, kettle-mapper, kettle-tasty-emitter]

# Dependency graph
requires:
  - phase: 31-03
    provides: "the relaxed kettle-model require guards (data object legal) and the top-level-sibling SC2 green path"
provides:
  - "a nested sealed-hierarchy-child object/data object (http4k's own BodyMode.Memory/.Stream shape) derives to a real, executable Scala 3 singleton hosted on the parent's companion"
  - "a measured, written verdict (31-NESTED-OBJECT-VERDICT.md) recording native dotc TASTY ground truth for both plain-object and case-object nested-singleton variants"
  - "the 08-07 nested-object exclusion narrowed by exactly one case (sealed-hierarchy child), pinned by 8 mapper tests including 3 negative/narrowness cases"
  - "kettle-tasty-emitter emits and runtime-backs a standalone nested module (no case-class-companion pairing required)"
affects: [31-05, 31-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Scala3ObjectDef.nestedObjects partition: paired case-class companion (has a nestedClasses sibling, always carries a GENUINE apply) vs standalone nested singleton (no sibling, no genuine apply) -- discriminator keys off Scala3DefDef.operatorAlias == null, not mere method name, because an operator-alias forwarder (get/invoke -> apply) can produce a same-named but non-synthesized member"
    - "owner-qualified TERM @Child annotation for a nested object child, reusing the same Scala3TypeMapping.ownerQualified dot-chain the nested-class (TYPE) @Child branch already uses"
    - "standalone nested module pickling/runtime-backing as a straight generalisation of the existing paired nested-case-class VALDEF+TYPEDEF+MODULE_FACADE machinery, appended after the paired entries so existing ordering/bytes never move"

key-files:
  created:
    - .planning/phases/31-data-object-derivation/31-NESTED-OBJECT-VERDICT.md
    - .planning/phases/31-data-object-derivation/evidence/31-04-native-scala-nested-object.txt
    - .planning/phases/31-data-object-derivation/evidence/31-04-native-scala-nested-case-object.txt
    - .planning/phases/31-data-object-derivation/evidence/31-04-nested-green-scala-3.8.4.txt
    - .planning/phases/31-data-object-derivation/evidence/31-04-http4k-post-nested-scala-3.8.4.txt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedObjectSealedChildTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt

key-decisions:
  - "Emitted shape is a PLAIN nested Scala 3 object, never a case object -- measured against real dotc for both variants; case-ness buys nothing for exhaustiveness (the @Child TERM-argument shape is identical in both dumps) and would add a second, unmeasured emitter surface (CASE flag + Product/Serializable/Singleton parents + 6 synthesized methods) in a phase already forced into one unplanned emitter touch. Deferred to v1.5, spec recorded in the verdict's own measured delta."
  - "The nestedObjects/nestedClasses pairing invariant discriminates a standalone singleton from an orphaned companion by Scala3DefDef.operatorAlias == null on any 'apply'-named method, not by method name alone -- a real false positive was found and fixed mid-plan: BodyMode.Memory/.Stream each declare operator fun invoke(InputStream), which FIDELITY-02's operator-alias mechanism forwards to a method literally named 'apply'."
  - "kettle-tasty-emitter/src/main is edited under 31-CONTEXT's own conditional authorization plus ROADMAP's v1.4 cross-cutting unfrozen-engine-modules rule -- flagged explicitly in the verdict document, not silently absorbed."

patterns-established:
  - "Ground-truth-before-code: two throwaway scalac + TastyPrinter compiles (Body3/Body4) measured the target shape before any production code was written, mirroring this project's v1.1/v1.2/v1.3/Phase-30 precedent."

requirements-completed: []  # DATAOBJ-01/DATAOBJ-02 are ticked exclusively by 31-06 per this plan's own frontmatter note

# Metrics
duration: 45min (this session; Task 1 was completed and committed by a prior, stalled session)
completed: 2026-09-10
---

# Phase 31 Plan 04: Nested Sealed-Child Object Derivation Summary

**A Kotlin `object`/`data object` declared inside a sealed parent's class body (http4k's real `BodyMode.Memory`/`.Stream` shape) now derives to a real, JVM-executable Scala 3 singleton hosted on the parent's companion, with the hierarchy staying `sealed` and exhaustive — closing the "nested" half of ROADMAP Phase 31 SC2/SC3.**

## Performance

- **Duration:** ~45 min this session (Task 1 was already committed by a prior session; Tasks 2-3 completed and committed here)
- **Task 1 committed:** 2026-09-10T00:10:27+02:00 (prior session, verified sound)
- **Task 2 committed:** 2026-09-10T00:38:01+02:00
- **Task 3 committed:** 2026-09-10T00:53:38+02:00
- **Tasks:** 3/3 completed
- **Files modified:** 6 source files (3 `src/main`, 2 `src/test`, 1 new `src/test`), plus 5 evidence files created/updated and 1 verdict doc (Task 1)

## Accomplishments

- `31-NESTED-OBJECT-VERDICT.md`: measured native dotc TASTY ground truth for both a plain nested `object` and a `case object` under a sealed parent (`Body3`/`Body4`, real `scala3-compiler_3:3.8.4` + real `TastyPrinter`), establishing the emitted shape (plain `object`) and the exact three-layer fix (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`) with file:line citations.
- `kettle-model`: `Scala3ObjectDef.init`'s `nestedObjects`/`nestedClasses` pairing invariant narrowed from a blanket "every entry must pair" rule to an explicit partition — standalone nested singleton (DATAOBJ-01's new shape) vs. paired case-class companion (pre-existing shape) — discriminated by absence of a *genuine* synthesized `apply` (`operatorAlias == null`), not by method name alone.
- `kettle-mapper`: `KotlinToScala3Mapper.mapTopLevelClass` routes a nested sealed-hierarchy-child `object`/`data object` through the existing `mapObjectDef`, with an owner-qualified `jvmFacadeInternalName` (`kettle/dataobj/Body2$Mem`), into the parent's companion `nestedObjects`; `SealedHierarchySynthesis.childAnnotations` builds an owner-qualified TERM `@Child` argument for such a child instead of the package-qualified top-level form.
- `kettle-tasty-emitter`: `Scala3TreePickler.moduleClass` emits each standalone `nestedObjects` entry as a plain `VALDEF`+`TYPEDEF` module pair (never `CASE`), appended after the paired entries; `RuntimeBackingSpec` gained `standaloneNestedModuleSpecsFor`, yielding a real `MODULE_FACADE` spec so the singleton has a genuine `MODULE$` at JVM execution time.
- `DataObjectFixtureTest`'s previously-RED nested method now PASSES: real scalac `-Werror` exhaustive match over `Body2.Mem`/`Body2.Str`, real JVM execution returning `"mem|str"`.
- A real, measured false positive was found and fixed mid-plan: deriving real `org.http4k:http4k-core:6.58.0.0` revealed that `BodyMode.Memory`/`.Stream`'s own `operator fun invoke(InputStream)` (a genuine business method) gets forwarded by FIDELITY-02's operator-alias mechanism to a Scala method literally named `"apply"` — indistinguishable by name from `CaseClassSynthesis`'s own synthesized `apply`. Fixed by keying the discriminator off `Scala3DefDef.operatorAlias == null`.

## Task Commits

1. **Task 1: Ground-truth the target TASTY shape against real dotc, and write 31-NESTED-OBJECT-VERDICT.md** — `a66e8f1` (docs) — completed by a prior, stalled session; verified sound and complete in this session (all 8 required verdict sections present, both native dumps non-empty with real `TYPEDEF`/`VALDEF` output, no source file changed).
2. **Task 2: kettle-model + kettle-mapper — route a nested sealed-child object through the parent's companion** — `3153147` (feat)
3. **Task 3: kettle-tasty-emitter — pickle and runtime-back a standalone nested module; nested SC2 goes green at rung 3** — `cc2cc94` (feat)

_No separate plan-metadata commit was made prior to this SUMMARY; this file plus STATE.md/ROADMAP.md/REQUIREMENTS.md updates are committed together as the closing "docs" commit below._

## Files Created/Modified

- `.planning/phases/31-data-object-derivation/31-NESTED-OBJECT-VERDICT.md` — the measured verdict (Task 1, prior session)
- `.planning/phases/31-data-object-derivation/evidence/31-04-native-scala-nested-object.txt` / `-case-object.txt` — real `TastyPrinter` dumps (Task 1)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — narrowed `Scala3ObjectDef.init` pairing invariant + extended KDoc
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt` — updated the now-intentionally-relaxed invariant test; added standalone-singleton, orphaned-companion, operator-alias-false-positive, dotted-name, and duplicate-name coverage
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — nested sealed-child object routing, owner-qualified JVM facade name, `childIsEmittable`/companion-synthesis extension
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt` — owner-qualified TERM `@Child` for dotted (nested) object children
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedObjectSealedChildTest.kt` — new, 8 tests (positive route x2, `@Child` shape, diagnostic absence, 3 negative/narrowness cases, no-synthesized-members)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `moduleClass` emits standalone `nestedObjects` entries after paired ones
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — new `standaloneNestedModuleSpecsFor` yielding a `MODULE_FACADE` spec per standalone nested singleton
- `.planning/phases/31-data-object-derivation/evidence/31-04-nested-green-scala-3.8.4.txt` / `31-04-http4k-post-nested-scala-3.8.4.txt` — Task 3's rung-3 evidence
- `.gitignore` — ignored pre-existing, unrelated Metals/Bloop IDE caches found untracked under `examples/consumer-showcase/`

## Native dotc measurement (verbatim extract, from 31-NESTED-OBJECT-VERDICT.md)

| Aspect | Plain `object` (`Body3`) | `case object` (`Body4`) |
|---|---|---|
| Node sequence | `VALDEF Mem` then `TYPEDEF Mem[ModuleClass]`, no separate bare `TYPEDEF Mem` | identical shape, each node additionally carries `CASE` |
| Module-class flags | `OBJECT` alone | `CASE, OBJECT` |
| `Mem`'s own TEMPLATE parents | one: `extends Body3` | three: `extends Body4`, `Product`, `Serializable`, `Singleton` |
| `@Child` argument shape on the sealed parent | TERM (`TERMREFsymbol`) | identical — `@Child` is unaffected by case-ness |
| Extra case-object machinery | none | `hashCode`/`toString`/`canEqual`/`productArity`/`productPrefix`/`productElement`/`productElementName` (6 synthesized methods) |

## Decisions Made

- **Plain `object`, not `case object`** — four reasons recorded in the verdict: (1) exhaustiveness is identical between the two (measured `@Child` shape is byte-identical), (2) consistency with the existing top-level `data object` → plain-object route, (3) Kotlin's own bytecode already provides `equals`/`hashCode`/`toString`, (4) `case object` would need a second, unmeasured emitter surface in a phase already forced into one unplanned `kettle-tasty-emitter` touch.
- **`operatorAlias == null` as the orphaned-companion discriminator**, not method name alone — a real false positive (http4k's `BodyMode.Memory.invoke`) proved method-name-only discrimination unsound; `CaseClassSynthesis` never sets `operatorAlias` on its own `apply`, while every alias forwarder always does.
- **`kettle-tasty-emitter/src/main` is in scope**, per 31-CONTEXT's conditional clause (representation path genuinely missing downstream, confirmed by Task 1's measurement) and ROADMAP's v1.4 cross-cutting unfrozen-engine-modules rule — flagged explicitly in the verdict, not silently absorbed.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Orphaned-companion discriminator falsely rejected a real operator-alias `apply` forwarder**
- **Found during:** Task 3, running `Http4kConsumerProofTest` against real `org.http4k:http4k-core:6.58.0.0`.
- **Issue:** The prior (uncommitted, partial) Task 2 work discriminated a standalone nested singleton from an orphaned case-class companion by checking whether any method was named `"apply"`. Real http4k's `BodyMode.Memory`/`.Stream` each declare `operator fun invoke(InputStream): Body`, which Kettle's own FIDELITY-02 operator-alias mechanism (`get`/`invoke` → `apply`) forwards to a Scala method literally named `"apply"` — a genuine business method, not case-class synthesis. This threw `IllegalArgumentException` at `Scala3ObjectDef` construction time for `BodyMode`, aborting the whole real-jar derivation at the mapping stage.
- **Fix:** Changed the discriminator to check `Scala3DefDef.operatorAlias == null` on the `"apply"`-named method — `CaseClassSynthesis.companionMembers` never sets `operatorAlias` on its own synthesized `apply`, while an operator-alias forwarder always does. Extended `Scala3ObjectDef.nestedObjects`'s own KDoc with the measured false-positive and the fix rationale.
- **Files modified:** `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`
- **Verification:** Added a regression test (`a nestedObjects entry with an operator-alias apply forwarder is a legitimate standalone singleton, not an orphaned companion`) pinning this exact shape; re-ran `Http4kConsumerProofTest` and confirmed (via a throwaway, never-committed mapper-only probe) that `BodyMode` now maps with 0 mapperUnsupported entries, `classDef.isSealed = true`, 2 real `@Child` annotations, `nestedObjects = [Memory, Stream]`.
- **Committed in:** `cc2cc94` (Task 3 commit)

**2. [Rule 3 - Blocking] Untracked pre-existing IDE caches found alongside this plan's work**
- **Found during:** initial `git status` check before resuming.
- **Issue:** `examples/consumer-showcase/.bloop/`, `.metals/`, `.vscode/`, and `project/.bloop/`/`project/metals.sbt` were untracked, unrelated to this plan's own changes (pre-existing Metals/Bloop IDE tooling artifacts from an earlier session).
- **Fix:** Added them to `.gitignore` rather than leaving them permanently untracked.
- **Files modified:** `.gitignore`
- **Verification:** `git status --porcelain` shows them gone from the untracked set.
- **Committed in:** `3153147` (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (1 bug fix essential to correctness against real-world Kotlin code, 1 blocking/hygiene cleanup unrelated to plan scope).
**Impact on plan:** The operator-alias fix was necessary — without it, the whole real-http4k regression bar (`Http4kConsumerProofTest`) would abort at the mapping stage for a reason unrelated to this plan's own generics-blocker exclusion, masking the plan's actual completion state. No scope creep: both fixes are narrowly targeted at what was found.

## Issues Encountered

**Resuming a stalled prior run:** the harness watchdog had stalled a prior executor mid-Task-2, leaving three files with uncommitted diffs. Each was read carefully against the plan's own Task 2/3 design before continuing:
- `Scala3Tree.kt`'s `Scala3ObjectDef.init` partition rewrite was sound and matched the verdict's own layer-1 finding — kept and extended (with the operator-alias fix above).
- `SealedHierarchySynthesis.kt`'s owner-qualified `@Child` routing was sound and matched the verdict's own layer-3 finding — kept as-is, no changes needed.
- `KotlinToScala3Mapper.kt`'s routing logic (the file the prior run stalled on) was already essentially complete and coherent on inspection — compiled cleanly and passed the whole `kettle-mapper` test suite unchanged. Only the required `NestedObjectSealedChildTest.kt` (Task 2's own deliverable, never written by the prior run) was missing; it was authored fresh in this session.

All three files were verified by actually compiling and running the whole `kettle-model`/`kettle-mapper` test suites (not by inspection alone), per this session's own instruction, before continuing.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- `DataObjectFixtureTest`'s nested case is GREEN at rung 3 (real scalac `-Werror` + real JVM execution returning `"mem|str"`).
- `Http4kConsumerProofTest` remains RED (all 4 methods) — confirmed, via a throwaway mapper-only probe, that this is due EXCLUSIVELY to the separate, pre-existing `fun <R : OUT>` / enclosing-class-type-parameter blocker in `org.http4k.lens.*` units (`LensExtractor`/`LensInjector`/`BiDiLens`), which the mapper does not yet refuse and which crashes the emitter instead — this is explicitly 31-05's job, not touched here. `BodyMode` itself (this plan's own target) was directly measured mapping cleanly: 0 mapperUnsupported entries, `classDef.isSealed = true`, 2 real `@Child` annotations, `nestedObjects = [Memory, Stream]`.
- Ready for 31-05 (the enclosing-class-type-parameter mapper refuse) to unblock `Http4kConsumerProofTest` fully, and for 31-06 (the phase-closing gate document + requirement ticks).

---
*Phase: 31-data-object-derivation*
*Completed: 2026-09-10*

## Self-Check: PASSED

All 11 referenced files confirmed present on disk; all 3 referenced commit hashes (`a66e8f1`, `3153147`, `cc2cc94`) confirmed present in `git log --oneline --all`.
