---
gsd_state_version: 1.0
milestone: v1.0
milestone_name: milestone
status: verifying
stopped_at: Completed 10-06-PLAN.md
last_updated: "2026-08-28T19:03:12.000Z"
progress:
  total_phases: 10
  completed_phases: 10
  total_plans: 68
  completed_plans: 68
  percent: 100
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-08-01)

**Core value:** A Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac` resolves and
typechecks it directly from the generated TASTY — no Java-interop fallback needed. **Current focus:** Phase 3 (Kotlin IR
Extraction & Core Type Mapping) — complete and formally verified passed. Phase 4 (Data Classes & Enums) — the 5-plan
gap-closure round (04-09..04-13) is now COMPLETE; 04-09 (measurement-only, freezes ClassFileFacts + RuntimeContract)
executed 2026-08-20; 04-10 (shared JVM bytecode infrastructure: JvmDescriptors/RuntimeBackingSpec/ClassFileEditor)
executed 2026-08-20; 04-11 (case-class runtime backing: real Point$/Point JVM bytecode) executed 2026-08-20; 04-12
(enum runtime backing: real Color$/Color JVM bytecode, RuntimeContract.missingFrom now empty for Point+Color
together) executed 2026-08-20; 04-13 (real-scalac compile-and-execute round trip for Point and Color, closing
DATA-01/DATA-02 in REQUIREMENTS.md) executed 2026-08-24. Phase 5 (Sealed Hierarchies) is now COMPLETE as of
05-06 (2026-08-25), which closed SEALED-01/SEALED-02/SEALED-03 in REQUIREMENTS.md with real-Kotlin-through-
real-pipeline acceptance tests against real scalac on both matrix legs. Recommended next step: re-run
`/gsd:verify-work` (or a fresh phase-goal verifier) against `04-VERIFICATION.md`'s original two success
criteria before formally advancing past Phase 4, and similarly verify Phase 5 against its own success
criteria before formally advancing to Phase 6 (Extension Functions & Objects).

## Current Position

Phase: 4 of 8 (Data Classes & Enums) — 8 originally-planned plans executed (04-01..04-08), plus a 5-plan
gap-closure round (04-09..04-13) planned 2026-08-20 to close DATA-01/DATA-02 runtime backing
(04-VERIFICATION.md found `KettleClassFileWriter.emptyClass()` hard-codes zero methods/fields for every
emitted class). 04-09 (measurement-only: ClassFileFacts + RuntimeContract, zero production bytecode)
executed 2026-08-20 — see 04-09-SUMMARY.md. 04-10 (shared JVM bytecode infrastructure: JvmDescriptors
erasure table, RuntimeBackingSpec + .kettle-backing sidecar, ClassFileEditor ASM primitives) executed
2026-08-20 — see 04-10-SUMMARY.md. 04-11 (case-class runtime backing: real Point$/Point JVM bytecode,
proven by direct reflection through the real pipeline) executed 2026-08-20 — see 04-11-SUMMARY.md.
04-12 (enum runtime backing: real Color$/Color JVM bytecode, proven by direct reflection through the
real pipeline, RuntimeContract.missingFrom now empty for Point+Color together) executed 2026-08-20 —
see 04-12-SUMMARY.md. 04-13 (real-scalac compile-and-execute round trip: a real Scala 3 consumer of
Point and of Color, compiled by real scalac against Kettle's real emitted output, EXECUTED on a real
JVM via ScalaOracle.invokeObjectMethod, every individually-checked operation returning the correct
value on both matrix legs) executed 2026-08-24 — see 04-13-SUMMARY.md. DATA-01/DATA-02 are now `[x]`
Complete in REQUIREMENTS.md. Phase 4's gap-closure round is complete; recommend re-running
`/gsd:verify-work` against `04-VERIFICATION.md`'s two success criteria before formally closing the
phase.
Plan: 03-01..03-10 executed and confirmed (SUMMARY.md present for each); 04-01 executed and confirmed
(04-01-SUMMARY.md present, both wave-1 plan's tasks complete on both matrix legs); 04-02 executed and confirmed
(04-02-SUMMARY.md present); 04-03 executed and confirmed (04-03-SUMMARY.md present, whole `:kettle-compiler-plugin:test`
module green including PluginRegistrarTest unedited); 04-05 executed and confirmed (04-05-SUMMARY.md present, both
tasks green on the whole `:kettle-mapper:test` module); 04-04 executed and confirmed (04-04-SUMMARY.md present,
whole `:kettle-tasty-emitter:test` module green on both matrix legs, ClassPickler.kt zero-line diff); 04-07
executed and confirmed (04-07-SUMMARY.md present, Mirror.Product surface plus real-Kotlin-through-real-pipeline
DATA-01 acceptance); 04-06 executed and confirmed 2026-08-19 (04-06-SUMMARY.md present, enum-root and
enum-companion TASTY pickling plus a real-scalac exhaustivity proof); 04-08 executed and confirmed 2026-08-19
(04-08-SUMMARY.md present, real-Kotlin-through-real-pipeline DATA-02 acceptance for enums, both matrix legs
green); 04-09 not yet planned (see Blockers)
Status: Phase 3 complete and verified (03-VERIFICATION.md: passed, 5/5 truths, 2026-08-15T21:17Z). 04-01 (case-class
and enum TASTY ground truth) executed 2026-08-17 after five prior interrupted attempts — see 04-01-SUMMARY.md.
`CaseClassGroundTruthTest`/`EnumGroundTruthTest` both pass in full on `-PscalaTestVersion=3.8.4` and `=3.3.8`; two
shared-test-instrument bugs in `AstDecoder`/`TastyDump` (present since 03-01, only surfaced by real case-class/enum
TASTY) were fixed along the way. 04-02 (Scala 3 target-model case-class/enum shape) executed 2026-08-16 — see
04-02-SUMMARY.md. `kettle-model` and `kettle-mapper` both build and test green against the extended model.
`kettle-compiler-plugin`'s previously-blocking compile break (IrModuleExtractor.kt isNullable) has since been fixed
(commit 2fc552d, out of scope for 04-01/04-02). 04-05 (data-class case-class synthesis + enum synthesis in
`KotlinToScala3Mapper`) executed 2026-08-17 across several session-limit interruptions — see 04-05-SUMMARY.md.
`CaseClassSynthesis`/`EnumSynthesis` both proven by 9 behavior tests apiece (`DataClassMappingTest`,
`EnumMappingTest`); whole `:kettle-mapper:test` module green (54 tests, 0 failures); `DATA-01`/`DATA-02` deliberately
left `[ ]` Pending per the plan's own scope (model values only, no TASTY emission yet). 04-03 (Kotlin data-class/
enum-class IR extraction) executed 2026-08-17 across two session-limit interruptions — see 04-03-SUMMARY.md.
`IrModuleExtractor` no longer throws on `ClassKind.ENUM_CLASS`, extracts `isData`/`primaryConstructorParams`/
`enumEntries` from real IR, and excludes Kotlin's synthesized data-class/enum members using the measured
`IrDeclarationOrigin` ground truth (`GENERATED_DATA_CLASS_MEMBER`/`DEFINED`) frozen in `DataClassIrOriginTest`; whole
`:kettle-compiler-plugin:test` module green (including `PluginRegistrarTest`, unedited); `DATA-01`/`DATA-02`
deliberately left `[ ]` Pending per the plan's own scope. 04-04 (case-class TASTY shape: constructor value
parameters, case-accessor PARAM fields flagged CASEaccessor, the CASE flag, owner-qualified `Mirror.Product` and
applied `Array[Color]` type references) resumed and completed 2026-08-17 after a session-limit interruption left its
production code committed but unverified (`66d37b7`, wip) — see 04-04-SUMMARY.md. `CaseClassShapeAcceptanceTest` (6
tests, both matrix legs) proves a hand-built case class typechecks, is callable, destructures, and correctly rejects
an undeclared member; `Scala3TreePicklerTest` grew 12 new tests and had 2 stale throw-based tests repaired;
`ClassPickler.kt` stayed a zero-line diff and `GOLDEN_BOX_ASTS` stayed byte-identical; `DATA-01` deliberately left
`[ ]` Pending per the plan's own scope (hand-built fixtures only — 04-07/04-09 close it for real). 04-07 (Mirror.Product
surface plus DATA-01 pipeline acceptance) executed 2026-08-17 — see 04-07-SUMMARY.md; surfaced the Phase 4 planning
gap now tracked as a Blocker below. 04-06 (enum root/companion TASTY pickling: `ENUM|SEALED|ABSTRACT` flags,
`scala.reflect.Enum` parent, `@Child` annotations, companion case `val`s, `MirroredMonoType`, `values`/`valueOf`/
`fromOrdinal`/`ordinal` scaffolding) resumed and completed 2026-08-19 after three prior interruptions (one machine
sleep landed the flag/annotation production code as `wip` commit `1d68652`, a session-limit interruption, and a
second machine sleep) — see 04-06-SUMMARY.md. Real-scalac `EnumShapeAcceptanceTest` (6 tests, both matrix legs)
proves a hand-built enum typechecks, its companion scaffolding is callable, and — the plan's core payoff — an
exhaustive match compiles clean under `-Werror` while a non-exhaustive one is genuinely diagnosed
(`E029 Pattern Match Exhaustivity Warning`). TDD surfaced one real defect in the already-landed `wip` annotation
code: `@Child`'s case reference must be a `TERMREF` in `TYPEAPPLY` type-argument position
(`APPLY(TYPEAPPLY(SELECTin(NEW(tycon), <init>), TERMREF <case>))`, i.e. `new Child[Red.type]`), not a flat
term-level `ANNOTATION(tycon, TERMREF)` pair — the flat form typechecks but crashes real dotc's own
`Annotation.Child.unapply` exhaustivity extractor with `scala.MatchError`; fixed and reverified on both matrix
legs. `ClassPickler.kt` stayed a zero-line diff; `GOLDEN_BOX_ASTS` and the new `SOLO_PRE_ENUM_ASTS` both stayed
byte-identical. `DATA-02` deliberately left `[ ]` Pending per the plan's own scope (hand-built fixtures only —
04-08/04-09 close it for real). 04-08 (real-Kotlin-through-real-pipeline DATA-02 acceptance for enums)
executed 2026-08-19, resuming after a machine-sleep interruption that had left `SimpleEnumAcceptanceTest.kt`
as an uncommitted, never-run draft (`wip` commit `b79e18d`) — see 04-08-SUMMARY.md. `SimpleEnumAcceptanceTest`
(9 tests) and `EnumClassCaseAcceptanceTest` (7 tests) both green on both matrix legs: real Kotlin enums
(parameterless, with constructor arguments, and with per-entry anonymous-body overrides) compile through the
real plugin into TASTY a real scalac resolves, typechecks, and genuinely enforces exhaustivity for (the
non-exhaustive-match diagnostic fired correctly for a Kotlin-derived enum, mirroring 04-06's hand-built
finding — no gap to carry into 04-09). Running these tests for the first time against real scalac surfaced
one real bug in already-landed 04-03 production code: `IrModuleExtractor` excluded Kotlin's synthesized enum
statics (`values`/`valueOf`/`entries`) from `IrSimpleFunction` extraction only, but `entries` is actually an
`IrProperty` (`val entries: EnumEntries<T>`), so it leaked into `KClassDecl.properties` and the mapper
reported a spurious diagnostic for every real Kotlin enum; fixed and reverified on both matrix legs. `DATA-02`
deliberately still left `[ ]` Pending per this plan's own scope — TYPECHECKING only, not runtime; the
04-09..04-13 gap-closure round closes it for real. Wave-1 of Phase 4 (04-01, 04-02) is fully complete;
04-03 through 04-08 (waves 2-4) are also complete — all 8 originally-planned Phase 4 plans executed.
04-09 (measurement-only: `ClassFileFacts`, an ASM-backed test instrument, plus `RuntimeContract.REQUIRED`/
`missingFrom()` frozen from a real scalac compile against real Kettle TASTY output) executed 2026-08-20 —
see 04-09-SUMMARY.md. Confirms the gap is real and non-empty today (`Point$`/`Color$` are 0-method,
0-field carriers); zero production code touched; `DATA-01`/`DATA-02` deliberately still `[ ]` Pending —
only 04-13 may close them. 04-10 (shared JVM bytecode infrastructure, `gap_closure: true`, zero
case-class/enum-specific bytecode generated) executed 2026-08-20 — see 04-10-SUMMARY.md. `JvmDescriptors`
(Scala3TypeRef -> exact JVM descriptor/internal name), `RuntimeBackingSpec` + the `.kettle-backing`
sidecar (case-class/enum semantics carried from IR-generation time to post-compile time via
`Scala3TastyEmitter.writeTo`), and `ClassFileEditor` (ASM `augment()`/`moduleClass()` with
`COMPUTE_FRAMES`, proven on a real JVM including a branching `tableswitch` method) all landed with the
whole `:kettle-tasty-emitter:test` module green on both matrix legs; ASM import confined to
`ClassFileEditor.kt` (grep-verified); `ClassPickler.kt`/`CompanionClassWriter.kt` both zero-line diff;
`DATA-01`/`DATA-02` deliberately still `[ ]` Pending — only 04-13 may close them. 04-11 (case-class
runtime backing) executed 2026-08-20 — see 04-11-SUMMARY.md. `CaseClassRuntimeBacking.moduleClass()`
builds a real `Point$` (`MODULE$`, `apply`/`unapply`/`toString`/`fromProduct`+bridge, implementing
`scala.deriving.Mirror$Product`/`Serializable`); `CaseClassRuntimeBacking.apply()` augments kotlinc's
real `Point.class` with `x`/`y`/`_1`/`_2`/`copy`/`canEqual`/`productArity`/`productPrefix`/
`productElement`/`productElementName`/`productIterator`/`productElementNames`, implementing
`scala.Product`/`Serializable`, enforcing a descriptor-safety rule that reads accessor/constructor
descriptors from the REAL class file (never the sidecar) and returns `Skipped(reason)` on mismatch;
`RuntimeBackingPass` (new) is the sidecar-driven post-compile step, wired into `TastyAttributionPass.run`
BEFORE its own TASTY-attribution walk (an ASM round trip drops the TASTY/Scala attributes otherwise); a
real Kotlin `data class Point` compiled through the real kotlinc + Kettle plugin now EXECUTES correctly
on a real JVM (`DataClassRuntimeBackingTest`) — `apply`/`_1`/`_2`/`x`/`productArity`/`productElement`/
`productElementName`/`productPrefix`/`canEqual`/`copy`/`unapply` all proven by real reflective
invocation, not byte inspection. `RuntimeContract.missingFrom()` was down to exactly the 7
`Color$`-owned entries after 04-11 (enum backing was 04-12's job); no `kettle/sample/Point`-owned entry
remained missing. `RuntimeContractGroundTruthTest` (04-09) updated accordingly per that plan's own
`<verification>` item 5, rather than deleted. 04-12 (enum runtime backing) executed 2026-08-20 — see
04-12-SUMMARY.md. `EnumRuntimeBacking.moduleClass()` builds a real `Color$` (`MODULE$`, case-aliasing
`RED`/`GREEN`/`BLUE` fields assigned in `<clinit>` to kotlinc's own real enum constants,
`values`/`valueOf`/`fromOrdinal`/`ordinal`+bridge, implementing `scala.deriving.Mirror$Sum`/
`Serializable`); `EnumRuntimeBacking.apply()` augments kotlinc's real `Color.class` with
`canEqual`/`productArity`/`productElement`/`productPrefix`, implementing `scala.Product`/
`scala.reflect.Enum` (`productPrefix` delegates to `java.lang.Enum`'s own final `name()` — `scala.Product`'s
DEFAULT `productPrefix` silently returns `""`, a real correctness gap the plan's own review flagged and
this implementation avoids). `ClassFileEditor.Emitter` gained `appendToClinit` so `moduleClass()` can
assign extra static fields right after `MODULE$` is constructed. `RuntimeBackingPass`'s `ENUM` branch
now performs real backing (was 04-11's explicit not-implemented skip), symmetric with `CASE_CLASS`. A
real Kotlin `enum class Color { RED, GREEN, BLUE }` compiled through the real kotlinc + Kettle plugin now
EXECUTES correctly on a real JVM (`EnumRuntimeBackingTest`, kettle-compiler-plugin). `RuntimeContract.missingFrom()`
is now EMPTY for Point+Color compiled together — the whole gap `04-VERIFICATION.md` found is closed at
the reflection-execution level. `RuntimeContractGroundTruthTest` updated again (the two Color-owned
"still missing"/"empty carrier" assertions now assert the opposite). Parameterized-enum runtime
execution remains explicitly untouched (`Scala3EnumCase` carries no per-case accessor data). `DATA-01`/
`DATA-02` deliberately still `[ ]` Pending — only 04-13 may close them. 04-13 remains to be executed
before Phase 4 can close. Last activity: 2026-08-20 — 04-12 executed.

Phase 4 has since closed for real (see the RESOLVED Blockers/Concerns entry below — 04-13 executed
2026-08-24, DATA-01/DATA-02 are `[x]` Complete). Phase 5 (Sealed Hierarchies) is now underway. 05-01
(measurement-only: SealedGroundTruthTest.kt, freezing SEALED_TRAIT_ROOT_FLAG_TAGS,
SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS, INTERMEDIATE_SEALED_FLAG_TAGS, CLASS_CHILD_ARGUMENT_TAGS,
OBJECT_CHILD_ARGUMENT_TAGS against real scalac 3.3.8/3.8.4) executed 2026-08-25 — see 05-01-SUMMARY.md.
Zero production code touched; `SEALED-01`/`SEALED-02`/`SEALED-03` deliberately remain `[ ]` Pending per
this plan's own scope — only 05-06 may close them. Ran in parallel (Wave 1, different files, no conflict)
alongside 05-02 (KotlinDecls sealed-hierarchy model changes).

05-02 (KotlinDecls + IrModuleExtractor sealed-hierarchy reading) executed 2026-08-25 — see
05-02-SUMMARY.md. `KSealedSubclass` and `KClassDecl.isSealed`/`sealedSubclasses` landed in kettle-model as
pure additive, validated fields; `IrModuleExtractor` now reads `irClass.modality == Modality.SEALED` and
`irClass.sealedSubclasses` directly (no hand-built discovery pass), proven complete and order-independent
by a real 3-file kotlinc compilation on the FIRST run — zero deviation from 05-RESEARCH.md Pattern 1. A
Kotlin `sealed class` now extracts `isAbstract = true`. `SEALED-01`/`SEALED-02`/`SEALED-03` deliberately
remain `[ ]` Pending per this plan's own scope — only 05-06 may close them. Ran in parallel (Wave 1,
different files, no conflict) alongside 05-01.

05-03 (sealed-hierarchy pickler: Scala3Annotation's two new @Child argument shapes, Scala3TreePickler's
childArgument() branch, and the settled SEALED-before-TRAIT flag order) executed 2026-08-25 — see
05-03-SUMMARY.md. `Scala3Annotation` gained `typeArgument` (class-shaped @Child) and
`termArgumentPackage`+`termArgumentName` (top-level object-shaped @Child), additive alongside the
unchanged Phase 4 `termArgumentOwner` shape. `pickleClass()`'s flags block reordered to `CASE, ENUM,
SEALED, TRAIT, ABSTRACT` per 05-01's measurement, with `GOLDEN_BOX_ASTS`/`SOLO_PRE_ENUM_ASTS` and a frozen
pre-change enum-`@Child` byte constant proving zero change to any already-emitted shape. `ClassPickler.kt`
stayed zero-diff. `SealedShapeAcceptanceTest` (6 tests, both matrix legs) proves real scalac accepts and
genuinely exhaustiveness-checks a sealed trait, a sealed ABSTRACT CLASS root, and a top-level object child
— zero deviation from 05-RESEARCH.md Pitfall 1's predicted class-child `TYPEREF` shape. One Rule-1 deviation:
Expr needed a second child (`Neg`) since Scala 3 has no syntactically valid "zero branch" `match { }` to
diagnose. `SEALED-01`/`SEALED-02`/`SEALED-03` deliberately remain `[ ]` Pending per this plan's own scope —
only 05-06 (real Kotlin source) may close them. Depended on 05-01 (Wave 2).

05-05 (Wave 3, hand-built-fixture rung of SEALED-03: nested/multi-level sealed hierarchy exhaustiveness)
executed 2026-08-25 — see 05-05-SUMMARY.md. `NestedSealedExhaustivenessAcceptanceTest` (8 tests, both matrix
legs) proves real scalac descends into an intermediate sealed node's own `@Child` list at every level of a
hand-built, Kettle-emitted multi-level hierarchy: a root-level match covering only the intermediate node is
exhaustive; a root-level match that EXPANDS the intermediate node into its own leaves (never mentioning the
intermediate node's own type) is exhaustive — the load-bearing proof that scalac read the intermediate
node's OWN `@Child` list two levels up from the root — with the same match minus one leaf genuinely
diagnosed; the intermediate node is separately exhaustiveness-checked in its own right; and the same descent
holds three levels deep (`kettle.emitted.deep`: `L1`/`L2`/`L3`/`XLeaf`/`YLeaf`/`ZLeaf`), directly verifying
PITFALLS.md Pitfall 4's warning that `sealed` is not transitive. A real, informational diagnostic-wording
difference was measured between scalac 3.3.8 (`Pattern Match Exhaustivity Error`, single `1 error found`
line) and 3.8.4 (`Pattern Match Exhaustivity Warning` plus `No warnings can be incurred under -Werror`, both
`1 warning found` and `1 error found` lines) for the identical fixture — same `E029` code and message body,
neither test's assertion depends on the exact wording. Zero deviations; zero production code touched. Ran in
parallel (Wave 3, different files — this plan touches only `kettle-tasty-emitter` test sources) alongside
05-04 (the sealed-hierarchy mapper, `kettle-mapper`), which was mid-execution in the same working tree;
05-04's in-progress changes were confirmed untouched by both of this plan's task commits.
`SEALED-01`/`SEALED-02`/`SEALED-03` deliberately remain `[ ]` Pending per this plan's own scope — only 05-06
(real Kotlin source) may close them. Depended on 05-03.

05-04 (Wave 3, the sealed-hierarchy mapper) executed 2026-08-25 — see 05-04-SUMMARY.md. New
`SealedHierarchySynthesis` (mirrors `EnumSynthesis`) provides `childAnnotations()`/`unrepresentableReason()`;
`KotlinToScala3Mapper.mapClassDef` wires `isSealed`/`isAbstract`/`annotations` uniformly for a sealed root
AND an intermediate sealed node with no root-detection logic anywhere (proven by a `Root`->`Nested`->`Leaf`
test). `mapObjectDef` now reads `decl.superClass` so an object sealed subtype of a sealed CLASS keeps that
class as its Scala 3 parent instead of always defaulting to `java.lang.Object` — no `kettle-tasty-emitter`
change needed (`Scala3TreePickler.moduleClass()` already honours `classParent`). One Rule-2 deviation,
explicitly called out by this plan's own orchestrator note: `unrepresentableReason` was extended with an
optional `childMappingFailureReason` lambda so a TOP-LEVEL sealed child that itself fails to map (bad
superClass/superInterfaces/ctorParams/type parameters, missing from the module, or non-public) also
refuses to seal, closing a real, reachable gap the plan-checker flagged rather than merely documenting it
as accepted risk. 15 new tests in `SealedMappingTest.kt`; whole `:kettle-mapper:test` module green (74
tests), plus `:kettle-model:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test` all green.
`SEALED-01`/`SEALED-02`/`SEALED-03` deliberately remain `[ ]` Pending per this plan's own scope — only
05-06 (real Kotlin source) may close them. Ran in parallel (Wave 3, different files — this plan touches
only `kettle-mapper`) alongside 05-05 (`kettle-tasty-emitter` test sources only). Depended on 05-02/05-03.

05-06 (Wave 4, the real-pipeline sealed-hierarchy acceptance round, depends_on 05-04/05-05) executed
2026-08-25 — see 05-06-SUMMARY.md. Three new acceptance test classes (`SealedHierarchyAcceptanceTest`,
`MultiFileSealedHierarchyAcceptanceTest`, `NestedSealedHierarchyAcceptanceTest`; 19 tests total) drive real
Kotlin `sealed interface`/`sealed class`/object-subtype/nested-refuse-to-seal fixtures, a 3-/4-file
multi-file discovery fixture, and a real two-level (`Nested`/`NestedChild`/leaves) hierarchy fixture, all
through a real kotlinc with the real Kettle plugin attached, into TASTY a real scalac 3.3.8/3.8.4 resolves,
typechecks, and genuinely exhaustiveness-checks at every level. Zero production code was touched — SEALED-01/
02/03 close purely on the strength of 05-02/05-03/05-04's already-landed production code, exercised here
end-to-end with genuine Kotlin source for the first time. One test-fixture correction: the "intermediate node
does not claim its parent's other child" assertion measured an `[E030] Match case Unreachable` WARNING (not a
hard error) on both matrix legs, so the assertion was switched to compile under `-Werror`, matching every
other negative assertion's own idiom. The full downstream gate
(`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test
:kettle-gradle-plugin:test`) passed green on both matrix legs, plus `:kettle-model:checkModelPurity`, before
`SEALED-01`/`SEALED-02`/`SEALED-03` were marked `[x]` Complete in REQUIREMENTS.md — the only plan in Phase 5
permitted to do so. Phase 5 (Sealed Hierarchies) is now fully complete (05-01..05-06, 6/6 plans).

07-01 (Wave 1 of Phase 7, Method-Body IR Translation) executed 2026-08-27 — see 07-01-SUMMARY.md. Two new
real-pipeline acceptance test classes, `MethodBodyAcceptanceTest` (BODY-01, 5 tests) and
`WhenOverSealedAcceptanceTest` (BODY-02, 6 tests), promote 07-RESEARCH.md's discarded
`ResearchBodylessExperimentTest`/`ResearchWhenOverSealedBodylessExperimentTest` experiments into permanent
CI-matrix coverage. A real Kotlin `Calc.classify` method with `if`/`else if`/`else` control flow and an
intra-class call, compiled through a real kotlinc with the real `KettlePluginRegistrar` attached, is
typechecked by real scalac under `-Werror` and EXECUTES on a real JVM returning exactly
`positive|zero|negative:-3`; a real Kotlin `Describer.describe` method whose body is a `when` over a real
Kotlin sealed hierarchy (`Shape`/`Circle`/`Square`) EXECUTES returning `circle:1.5|square:2.0`, and a Scala 3
consumer's own exhaustive `match` over that same hierarchy compiles clean under `-Werror` while the same
match minus one branch is genuinely diagnosed `E029`. Both classes carry negative controls; both matrix legs
(3.3.8/3.8.4) passed on the first execution attempt with zero fixture corrections needed. Zero production
code touched — `git diff --stat` across both task commits shows exactly the two new test files, confirming
07-RESEARCH.md's central finding (a body-less `DEFDEF` already satisfies BODY-01/02) by direct measurement
rather than by inference. `BODY-01`/`BODY-02` deliberately remain `[ ]` Pending in REQUIREMENTS.md — only
`07-02-PLAN.md` Task 2 may tick them, per this project's established multi-plan-requirements bookkeeping
discipline. `07-02-PLAN.md` (Wave 2, depends on 07-01) remains to be executed: `Scala3DefDef` KDoc
correction plus the requirements-bookkeeping closure.

07-02 (Wave 2 of Phase 7, closing plan) executed 2026-08-27 — see 07-02-SUMMARY.md. `Scala3DefDef`'s KDoc no
longer promises "Bodies arrive in Phase 7"; it now states the measured finding (a body-less `DEFDEF` already
satisfies BODY-01/BODY-02 in full for ordinary instance/companion methods) plus both boundary conditions
(`inline` members, FUTURE-01; Kettle's own `Ext$package$`/module-facade `MODULE$` runtime gap, a carried-forward
Phase 8 risk) — comment-only diff, no `body` field added, no expression/statement IR translator built anywhere.
The full five-module downstream gate ran green on both matrix legs (3.3.8/3.8.4) plus `kettle-model:checkModelPurity`
BEFORE `BODY-01`/`BODY-02` were marked `[x]` Complete in REQUIREMENTS.md — the only plan in Phase 7 permitted to
do so, mirroring 04-13/05-06/06-06's closing discipline. Phase 7 (Method-Body IR Translation) is now fully
complete (07-01..07-02, 2/2 plans).

Phase 8 (Arrow Real-World Validation) is now underway, planned as 11 plans across 8 waves (see
08-CONTEXT.md/08-RESEARCH.md/08-VALIDATION.md). 08-02 (Wave 1, measurement-only) executed 2026-08-27 — see
08-02-SUMMARY.md. `FacadeJvmGroundTruthTest` (5 tests, both matrix legs) measures against the real pinned
kotlinc the exact JVM facade class names and static-method descriptors 08-05's `INVOKESTATIC`/
`INVOKEVIRTUAL` forwarding bodies must target: plain top-level-function facades (`TopsKt`), `@file:JvmName`
renaming, `@file:JvmMultifileClass`+`@file:JvmName` (the real `arrow/core/Either.kt` shape — confirmed the
FACADE class itself carries the public static forwarders, not only a part class), extension-function
receiver-as-parameter-0 descriptors, and `object Solo`'s `Solo.class`/`INSTANCE` shape. Two real
measurements corrected this plan's own prior expectations (MEASUREMENT wins, per the plan's explicit rule):
multifile part-class names carry a trailing `Kt` (`EitherKt__EitherAKt`, not `EitherKt__EitherA`), and
`Solo$.class` already exists in `KettleCompilation`'s output today as KETTLE's own empty placeholder (0
methods, 0 fields) rather than something kotlinc authors or that must not exist — a materially better fact
for 08-05, which now knows to AUGMENT that already-existing class rather than create it. Zero production
code touched. `ARROW-01` deliberately left `[ ]` Pending per this plan's own measurement-only scope — only a
later closing plan in Phase 8 may mark it complete. Ran in parallel (Wave 1, disjoint files) alongside
08-01/08-03.

08-01 (Wave 1, the load-bearing fixture plan every other Phase 8 plan depends on) executed 2026-08-27 — see
08-01-SUMMARY.md. Vendored a pinned, byte-identical, JVM-only subset of REAL arrow-core 2.2.3 source (28
files: `Either`/`Option`/`Ior`, the `raise` package they import directly, plus the full
`NonEmptyList`/`NonEmptySet`/`Iterable`/`map`/`arrow-atomic`/`arrow-exception-utils` closure their real
`zipOrAccumulate`/typed-errors surface forces in) under
`kettle-compiler-plugin/src/test/resources/arrow/`, with provenance and all three 08-RESEARCH.md Open
Questions resolved in `ARROW-PIN.md`. `KettleCompilation.compileFiles`/`KettleEmittedClasspath.fromFiles`
added additively (inline-string `compile()` path untouched) and auto-detect vendored Kotlin-Multiplatform
`expect`/`actual` fragments by content to pass `-Xmulti-platform`/`-Xcommon-sources` automatically.
**Deviation, flagged prominently for 08-04's planner:** compiling the vendored subset through the REAL,
full Kettle pipeline (not just kotlinc) surfaced two previously-unknown crashes — `IrModuleExtractor` hard
`throw`ing on `ClassKind.ANNOTATION_CLASS`/`ENUM_ENTRY`/Kotlin `value class` declarations (aborting
extraction of every OTHER declaration in the same file), and a top-level extension property with its own
type parameter (`arrow.atomic.Atomic.kt`'s `var <T> Atomic<T>.value: T`) crashing `Scala3TreePickler` with
an internal "type-parameter reference has no enclosing class" error. Both are now narrow, additive-only
extraction-time SKIPS (`extractClass` returns `null`; `IrProperty.hasExtensionReceiver()` filters), NOT the
general diagnosable unsupported-feature registry — that remains 08-04's job, which should now assume these
three cases already skip silently rather than crash. One regression test (`IrModuleExtractorTest.kt`) was
updated to match the new skip-and-continue behavior instead of the old hard-throw it asserted. `ArrowSourceFixture`/`ArrowSourceFixtureTest` (3 tests, both matrix legs) prove the vendored subset compiles
under a real kotlinc from disk AND reaches Kettle's own IR extractor (a real `Either` `KClassDecl` with
`isSealed == true`). Full `:kettle-compiler-plugin:test` suite green on both matrix legs. `ARROW-02`
deliberately left `[ ]` Pending — this plan proves the fixture and harness exist, not that Kettle
"successfully processes" Arrow's surface in ARROW-02's full sense; only a later closing plan (likely 08-11,
which lists all three ARROW IDs together) may mark it complete. Ran in parallel (Wave 1, disjoint files)
alongside 08-02/08-03.

08-03 (Wave 1, measurement-only) executed 2026-08-27 — see 08-03-SUMMARY.md. `ArrowShapeGroundTruthTest`
(4 tests, both matrix legs) freezes the TASTY shapes real Arrow source forces Kettle to emit for the first
time: a signature-position applied generic type (recursive), a method-level DEFDEF type parameter (plain,
bounded, and combined with an extension receiver), nested-class TYPEDEF placement inside the outer class's
own TEMPLATE, and a `@Child` argument naming a nested child. Confirmed both applied-generics and
method-type-param discriminators land as GO with NO new pickler code needed — `appliedType()` and
`constructorLevelTypeParam` already produce the right shapes; 08-06 needs only mapper-gate changes. Nested
classes land as GO-WITH-CAVEAT: the single most important fact is that a nested class's TYPEDEF (plus its
own companion pair) lives entirely inside the outer's own `.tasty` file (`Scala3SourceUnit` unchanged, only
`Scala3ClassDef` needs a new recursive field), but a cross-file reference to a class-nested type needs a
`SELECTtpt` type-projection shape Kettle's pickler has never written — the plan's SUMMARY recommends 08-07
instead model Arrow-shaped nested case classes as companion-object members, reusing the already-proven
`ownerModuleTypeRef` machinery. One Rule-1 deviation: fixed two real bugs in the shared `AstDecoder` test
instrument (`TYPELAMBDAtype`/`POLYtype`/`METHODtype`'s `TypesNames` pairing, and `PARAMtype`'s bare-Nat
content) that corrupted decoding of any fixture whose body calls a generic class's own constructor —
exactly Arrow's own `case class Left[+A](value: A) extends Either[A, Nothing]` shape — undiscovered until
this plan because no prior fixture (Phase 3-7) ever exercised it; whole `:kettle-tasty-emitter:test` module
(275+ tests) verified green on both matrix legs after the fix. Zero production code (`src/main/`) touched.
`ARROW-02` deliberately left `[ ]` Pending per this plan's own measurement-only scope. Ran in parallel
(Wave 1, `kettle-tasty-emitter` only) alongside 08-01/08-02.

08-07 (nested classes: `Either.Left`/`Right`, `Ior.Left`/`Right`/`Both` as companion-object members) executed
2026-08-28 after a genuine checkpoint-and-revision cycle — see 08-07-SUMMARY.md. `Scala3ObjectDef.nestedClasses`/
`nestedObjects` model a nested case class entirely inside its outer's own companion (ONE `.tasty` file, zero new
pickler node kinds), reusing the already-proven owner-qualified `TYPEREF -> THIS -> TYPEREF <owner>$ ->
TERMREFpkg` shape instead of an unmeasured `SELECTtpt` projection. `NestedSubtypeAcceptanceTest` (real Kotlin,
real scalac, real JVM execution, real exhaustiveness) is the direct prerequisite 08-08 needed for `Either`/`Ior`.
`ARROW-01`/`02`/`03` deliberately remain `[ ]` Pending — only 08-11 may tick ARROW IDs.

08-08 (Wave 6, Either/Option/Ior real-world acceptance) executed 2026-08-28 — see 08-08-SUMMARY.md. Real vendored
`arrow-core` 2.2.3 source, through the real Kettle pipeline into TASTY a real scalac accepts, now EXECUTES on a
real JVM for all three ARROW-02 named types: `Either.Left`/`Right`, `Option`'s `None`/`Some`, `Ior`'s
`Left`/`Right`/`Both` — each constructed, exhaustiveness-matched (positive AND negative controls), and executed
with exact runtime values, 19 tests total across `ArrowOptionAcceptanceTest`/`ArrowEitherAcceptanceTest`/
`ArrowIorAcceptanceTest`, both matrix legs. `ArrowEmittedClasspath` caches the vendored Arrow compile once per
JVM for reuse by 08-09/08-10/08-11. Two real production bugs were found and fixed, both surfaced by this plan's
own exhaustive-match tests: (1) Kotlin function-typed members (`map`/`fold`/`flatMap`/...) pickled as an
unresolvable `kotlin.FunctionN` TASTY reference that crashed real scalac's `MissingType` the moment ANY consumer
forced full class completion, not only a direct call to the poisoned member — fixed via a new
`UnsupportedConstruct.KOTLIN_FUNCTION_TYPE` registry refusal; (2) a Kotlin `object` subtype of a real class
hierarchy (`None : Option()`) crashed with `java.lang.VerifyError` because Kettle's module-facade class always
extended plain `Object` — fixed by having `ClassFileEditor.moduleClass`/`ModuleFacadeRuntimeBacking` read the
real parent `.class` file for an accessible constructor and extend it when confirmed, degrading safely to
`Object` otherwise. Full downstream gate (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
`kettle-compiler-plugin`) green on both matrix legs after both fixes. `ARROW-02` verdict: sealed-hierarchy
execution and generics-with-variance are closed by this plan; extension functions and higher-order members
remain open for 08-09. `ARROW-02`/`ARROW-03` deliberately remain `[ ]` Pending — only 08-11 may tick ARROW IDs.

08-10 (parallel wave, real Gradle dependency resolution) executed 2026-08-28 — see 08-10-SUMMARY.md.
`ScalaConsumerDependencyTest` is the only test in the repo that puts a real, Gradle-built, packaged Kotlin
jar on a real scalac classpath — typechecked under `-Werror`, EXECUTED on a real JVM returning exactly
`"3/-4|7|point"`, with a genuine no-Java-interop-fallback negative control (same consumer, same jar, `.tasty`
entries stripped, fails to compile). `KettleSampleProject` gained `Library.kt` (case class `Point`, extension
function `manhattan()`, top-level `describe()`) additively. Full five-module downstream gate green both
legs. Ran in parallel with 08-08 in the same checkout; a THIRD occurrence of the concurrent-gradle-build
hazard first documented at 08-05 required waiting for 08-08 to reach a stable, committed state before a
clean re-run — see the Blockers/Concerns entry below. `ARROW-01` remains `[ ]` Pending — only 08-11 may tick
ARROW IDs.

08-09 (Wave 7, extension-function acceptance and whole-module coverage ratchet) executed 2026-08-28 — see
08-09-SUMMARY.md. `ArrowExtensionFunctionAcceptanceTest` (6 tests, both matrix legs): a REAL Arrow extension
function (`Either.kt`'s `fun <A> A.right(): Either<Nothing, A>`, the `@file:JvmMultifileClass` facade) called
with Scala 3 dot-syntax and EXECUTED on a real JVM (`7.right().toString == "Either.Right(7)"`,
`"boom".left().toString == "Either.Left(boom)"`), exercising 08-02's facade naming, 08-05's `MODULE$`
forwarder, and 08-06's method-level type parameters together — the clause 08-08 explicitly left open. A
genuine wrong-receiver-type negative control (`Either<A, Either<A,B>>.flatten()` rejects an
`Either[Nothing, Int]` receiver), a registry-refusal proof (`Either.flatMap` refused via
`KOTLIN_FUNCTION_TYPE`), and EXT-02's same-name clause measured rather than assumed: a real same-named pair
(`Either.flatten`/`Option.flatten`) survives unrefused, but real Arrow's bare top-level (never
object-wrapped) extension style cannot engage Scala 3's SIP-54 multi-source resolution
(`ExtensionAmbiguityAcceptanceTest`'s own prior measured finding), so EXT-02's dual-import claim stays proven
only by that permanent synthetic fixture, not additionally by real Arrow — documented with evidence, not
left unexplored. `ArrowModuleCompileSmokeTest` (5 tests, both matrix legs): whole-module non-abort proof;
every warning is a categorised, located registry entry; zero leaked `.kettle-backing` sidecars;
`arrow.core.raise` compiled by kotlinc and — measured, correcting this plan's own draft assumption —
PARTIALLY emitted to TASTY (plain declarations like the bare `Raise` interface survive; every function-typed
DSL member is refused with a located warning). `ARROW-COVERAGE-BASELINE.md` commits the measured ratchet:
29 emitted `.tasty` files, 241 unsupported-construct warnings (239 Kotlin function type, 2 sealed hierarchy
with an unemittable child, every other of 19 categories at 0) — Kotlin-lambda-parameter representability is
the single largest lever on real-world Arrow coverage, the phase's honest answer to "how far is Kettle from
full Arrow support." Full downstream gate green both legs (`BUILD SUCCESSFUL in 6m 28s` / `5m 28s`);
`:kettle-compiler-plugin:test` standalone wall-clock measured at 4m 42s (3.3.8) / 5m 39s (3.8.4) — longer
than earlier phases but not yet impractical, with a concrete mitigation (tag Arrow tests into a separate
Gradle task) recorded for if it grows further. `ARROW-02`/`ARROW-03` deliberately remain `[ ]` Pending — only
08-11 may tick ARROW IDs.

Phase 8 (Arrow Real-World Validation) closed as fully complete (11/11 plans, 08-11 committed). Phase 9
(Configurable Scala & Kotlin Versions) is now underway, 4 plans across 4 fully sequential waves (see
09-CONTEXT.md/09-RESEARCH.md/09-VALIDATION.md). 09-01 (wave 1) executed 2026-08-28 — see 09-01-SUMMARY.md.
`gradle.properties` now declares `kettleScalaLtsVersion=3.3.8`/`kettleScalaLatestVersion=3.8.4`, the single
source of truth readable from both settings scope (which 09-02's `pluginManagement` block needs) and every
`build.gradle.kts`'s project scope — a version catalog is explicitly unreachable from settings files.
`gradle/libs.versions.toml` gained an independent `tastyCore = "3.8.4"` key and `tasty-core`'s `version.ref`
now points at it instead of the test-matrix `scala3Latest`, so a test-matrix bump can never again silently
change what Kettle's own production pickler code compiles against. All four modules'
(`kettle-testkit`/`kettle-tasty-emitter`/`kettle-compiler-plugin`/`kettle-gradle-plugin`) `scalaTestVersion`
accessors now fall back to `kettleScalaLatestVersion` via `findProperty`, with an explicit `error()` if
neither a `-P` override nor the `gradle.properties` default is set; `scala3Latest`/`scala3Lts` are deleted
entirely from the catalog — grep-verified zero Scala 3 test-matrix version literals remain in any `.kts`/
`.toml` file. Both matrix legs (`-PscalaTestVersion=3.3.8`/`=3.8.4`) built fully green via `./gradlew build
--continue`, plus `:kettle-model:checkModelPurity`. `VERSCFG-01` deliberately remains `[ ]` Pending in
REQUIREMENTS.md per this plan's own scope and the project's established closing-plan discipline — only
09-04 may tick it.

09-02 (`pluginManagement`/settings-scope `kotlinVersion` wiring, wave 2, depends on 09-01) executed
2026-08-28 — see 09-02-SUMMARY.md. `gradle.properties` gained `kettleKotlinVersion=2.4.0`, the single Kotlin
version knob for all four consumption roles (KGP, `kotlin-compiler`, `kotlin-gradle-plugin-api`,
`kettle.kotlinVersion`). `settings.gradle.kts`'s `pluginManagement { plugins { id("org.jetbrains.kotlin.jvm")
version kotlinVersion } }` reads `providers.gradleProperty("kotlinVersion").orElse(providers.gradleProperty(
"kettleKotlinVersion")).get()` — Gradle's documented plugins-via-properties pattern, required because a
`plugins {}` block cannot read `findProperty()`, with the default living in `gradle.properties` rather than
the catalog because catalogs are unreachable from settings scope. All seven `plugins {}` blocks (root + six
subprojects) switched from `alias(libs.plugins.kotlin.jvm)` to version-free `id("org.jetbrains.kotlin.jvm")`.
`kettle-compiler-plugin`'s `kotlin-compiler` and `kettle-gradle-plugin`'s `kotlin-gradle-plugin-api` (both
still `compileOnly`, INFRA-04) plus `kettle-gradle-plugin`'s `kettle.kotlinVersion` system property (feeding
`KettleSampleProject`'s GradleRunner fixture) now read a shared `kotlinVersion` accessor mirroring the
`scalaTestVersion` idiom. `gradle/libs.versions.toml` lost the `kotlin` version, `kotlin-compiler`/
`kotlin-gradle-plugin-api` libraries, and the entire `[plugins]` table — grep-verified zero Kotlin version
literals remain in any `.kts`/`.toml` file outside `gradle.properties`. Verified: `kotlin-stdlib:2.4.0`
resolved from the property; both matrix legs (`-PscalaTestVersion=3.3.8`/`=3.8.4`) built fully green;
`-PkotlinVersion=2.4.0` override proven live end-to-end including a real GradleRunner functional-test run;
`:kettle-model:checkModelPurity` and `kettle-compiler-plugin:dependencies --configuration runtimeClasspath`
confirm no `kotlin-compiler` leak. `git diff --stat` showed exactly the 10 files in this plan's own
`files_modified` list; README.md/ci.yml/`src/` all zero-diff. `VERSCFG-02` deliberately remains `[ ]` Pending
in REQUIREMENTS.md — only 09-04 may tick it.

09-03 (CI matrix generation + version echo, wave 3, depends on 09-02) executed 2026-08-28 — see
09-03-SUMMARY.md. New `printResolvedVersions` root Gradle task prints the Kotlin/Scala versions a build
actually resolved, including `kettleKotlinGradlePluginStdlib` (the kotlin-stdlib version on `:kettle-model`'s
`compileClasspath` — the only observable proof `settings.gradle.kts`'s `pluginManagement` override took
effect). `.github/workflows/ci.yml`'s `matrix` job now generates the Scala 3 matrix from
`kettleScalaLtsVersion`/`kettleScalaLatestVersion` in `gradle.properties` via `GITHUB_OUTPUT`/`fromJson`,
replacing the literal YAML array; the stale "Assert pinned versions" step (asserting `libs.versions.toml`
still pinned `kotlin`/`scala3Lts`/`scala3Latest`, false since 09-01/09-02) is replaced by a guard asserting
the opposite invariant — no Kotlin/Scala test-matrix version literal outside `gradle.properties` (`tastyCore`
excepted) — plus a step proving the requested Kotlin version reaches both the dependency graph and the
applied Gradle plugin. README.md and `docs/tasty-version-target.md` repointed at `gradle.properties`. One
architectural deviation, load-bearing for any later plan touching cross-project Gradle version resolution:
Gradle 9.6.1 under this repo's `org.gradle.parallel=true` rejects ANY resolution of a configuration not owned
by the currently-executing task's own project ("Resolution of the configuration ... was attempted without an
exclusive lock"), whether attempted eagerly at configuration time or lazily inside a task action — the plan's
literal `Provider`-based design as written crashes. Fixed via a real cross-project TASK dependency instead: a
helper task OWNED BY `:kettle-model` resolves its own `compileClasspath` (safe, its own project lock) and
writes the version to a file; `printResolvedVersions` depends on it and reads the file. A second Rule-1 fix:
`kettle-tasty-emitter/build.gradle.kts`'s pre-existing `tasty-core` dependency comment embedded the literal
`3.8.4` (tastyCore's own independent pin, not a test-matrix literal) and tripped the new anti-hardcode guard
verbatim; reworded to reference `gradle/libs.versions.toml` instead. Both matrix legs (`-PscalaTestVersion=3.3.8`/
`=3.8.4`) ran via `./gradlew build --continue`; every module except `:kettle-compiler-plugin:test` was green —
that module had 11 pre-existing failures from concurrent, uncommitted FIDELITY-07 work-in-progress present in
the working tree throughout this plan's execution (`ArrowEitherAcceptanceTest`/`ArrowExtensionFunctionAcceptanceTest`/
`Scala3TypeMapping.kt` modified, a new untracked `FunctionTypeAcceptanceTest.kt`), none of which are in this
plan's `files_modified` list — logged to
`.planning/phases/09-configurable-scala-kotlin-versions/deferred-items.md`, not fixed here (see also the
Blockers/Concerns entry below). `VERSCFG-03` deliberately remains `[ ]` Pending in REQUIREMENTS.md — only
09-04 may tick it. 09-04 (wave 4, closing plan, depends on 09-03) remains to be executed next.

09-04 (wave 4, closing plan of Phase 9, depends on 09-01/09-02/09-03) executed 2026-08-28 — see 09-04-SUMMARY.md.
The deferred Phase 6 EXT-02 SIP-54 floor decision was revisited for real: a new, shared, unit-tested
`dev.kettle.testkit.ScalaVersions.atLeast`/`parse` (`kettle-testkit`) replaces the private, ad-hoc, untested
lexicographic comparison `ExtensionAmbiguityAcceptanceTest.currentScalaHasSip54()` previously used, proven by
10 test cases including the exact 3.3.8/3.4.0 boundary and the two-digit-minor lexicographic trap (3.10.0,
which "3.10.0" < "3.4.0" as strings gets wrong). `currentScalaHasSip54()` now delegates to it directly, and a
new unconditional test (`the SIP-54 gate is decided by the resolved Scala version, not a hardcoded floor`)
runs and asserts on BOTH matrix legs, so a future regression that re-hardcodes the floor fails immediately
rather than by an unnoticed SKIPPED count. Verified: 2 passed/3 skipped on `-PscalaTestVersion=3.3.8`, 5
passed/0 skipped on `=3.8.4`. `docs/version-configuration.md` (new) records every version knob, why `tastyCore`
is deliberately not one, `printResolvedVersions` usage, the sourced `3.LTS`/`3.NEXT` negative finding (checked
against scala-lang.org's download page, `scala3`'s own `RELEASES.md`, and scala-cli's using-directive docs —
no positive evidence anywhere in the Scala/Coursier/Gradle toolchain), and both the LTS-floor and
Kotlin-version bump procedures including the kctfork 0.13.0 ceiling. The full six-module downstream gate
(`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-compiler-plugin`/`kettle-gradle-plugin`/
`kettle-testkit` tests, two full `./gradlew build --continue` invocations, and `checkModelPurity`) passed
green on both `-PscalaTestVersion=3.3.8` and `=3.8.4` BEFORE `VERSCFG-01`/`02`/`03`/`04` were marked `[x]`
Complete in REQUIREMENTS.md — the only plan in Phase 9 permitted to do so, mirroring 04-13/05-06/06-06/07-02/
08-11's closing discipline. The `:kettle-compiler-plugin:test` failures 09-03's own summary logged as
pre-existing FIDELITY-07 work-in-progress noise did not recur here (that work had since landed and been fixed,
per REQUIREMENTS.md's FIDELITY-07 RESOLVED entry) — the whole module was green on both legs with zero
deferred items. Phase 9 (Configurable Scala & Kotlin Versions) is now fully complete (09-01..09-04, 4/4 plans).

Phase 10 (Context Receivers & Mirror Support) is now underway, planned as 6 plans (10-01..10-06; see
10-CONTEXT.md/10-RESEARCH.md/10-VALIDATION.md). 10-01 (MIRROR-01's dedicated acceptance-test plan) executed
2026-08-28 — see 10-01-SUMMARY.md. `MirrorAcceptanceTest.kt` (new, `kettle-compiler-plugin`, 9 tests, both
matrix legs) proves `scala.deriving.Mirror` already works for Kettle-emitted types with ZERO Kettle-side
production code: `Mirror.Product` for a monomorphic (`Point`) AND a GENERIC (`Wrapper<T>`) data class, real
field values read via `Tuple.fromProductTyped`; `Mirror.Sum` for a flat (`Shape`) AND a NESTED two-level
(`Nested`/`NestedChild`/`LeafA`/`LeafB`/`OtherChild`) sealed hierarchy, at both the root and the intermediate
node, real `m.ordinal(...)` dispatch — directly CONFIRMING 10-RESEARCH.md Open Question 2 (nested-hierarchy
`Mirror.Sum`) by measurement rather than analogy; and a `given Show[Point] = Show.derived`-shaped derivation
(the only achievable equivalent of a `derives` clause for a Kotlin-sourced type) executed alongside a
genuinely `derives`-clause-native `NativePoint` control compiled in the same run, both producing
identically-shaped output. One measured, non-bug correction across all three `Mirror.Sum` tests: Kettle's
internal `sealedChildren` list order is consistently REVERSED from Kotlin source declaration order (already
independently documented by `examples/arrow-showcase/scala-consumer/Main.scala`'s own comment on this exact
point) — expected label/ordinal constants were corrected to the real measured values (`Square,Circle|1,0` /
`OtherChild,NestedChild|1,0` / `LeafB,LeafA|1,0`), each still an EXACT match proving `Mirror.Sum`'s own
self-consistency contract, not a weakened assertion. Two real Scala 3 compiler quirks (unrelated to Kettle,
reproducible against any type) were also fixed in the plan's own draft consumer snippets: a path-dependent-
type proxy-widening `[E007]` on `.toList.map(_.toString)` (fixed via `.productIterator.map(_.toString).toList`)
and an `[E197]` "duplicated at each inline site" warning on an anonymous class inside an `inline def` under
`-Werror` (suppressed via `@nowarn`). `git diff --stat -- '*/src/main/*'` was empty across all three of
10-01's task commits — MIRROR-01's central claim (no new Kettle production code needed) is proven by the diff,
not merely asserted. Whole `:kettle-compiler-plugin:test` module green on both matrix legs. `MIRROR-01`
deliberately remains `[ ]` Pending in REQUIREMENTS.md — only 10-06 (this phase's closing plan) may tick it.
10-02 (Wave 2, CTXREC-01's two ground-truth freezes) executed 2026-08-28 — see 10-02-SUMMARY.md.
`ContextParameterIrProbeTest` (new, `kettle-compiler-plugin`, 6 tests) freezes the real Kotlin IR shape of a
`context(name: Type)` parameter against the pinned `kotlin-compiler:2.4.0`: it compiles with NO extra
compiler flag, its resolved IR name is `"logger"` (a plain Scala-legal identifier, unlike EXT-01's
`<this>`), and it sits at index 0 — strictly before `ExtensionReceiver` and `Regular` parameters — with
multi-context source order preserved and a negative control confirming `Context` is a genuinely distinct
IR kind. `ContextParameterGroundTruthTest` (new, `kettle-tasty-emitter`, 5 tests, both matrix legs) freezes
real scalac's `using`-clause TASTY shape: a single GIVEN-flagged `PARAM` with no separator for
`def f(using x: T): R`; `PARAM SPLITCLAUSE PARAM` (GIVEN only on the first) for
`def f(using x: T)(y: U): R`; `PARAM EMPTYCLAUSE` (Kettle's own always-fully-parenthesized shape, no
`SPLITCLAUSE`) for `def f(using x: T)(): R`; and the literal `Logger ?=> String` context-function-VALUE
form measured as structurally DIFFERENT (a PARAM-less DEFDEF) — confirming the orchestrator's locked
`using`-clause encoding decision by measurement, not merely by prose. **The headline result — the
GO/NO-GO 10-RESEARCH.md never checked:** `extension (using logger: Logger)(b: Box) def described: Int`
measures as `[PARAM(GIVEN), SPLITCLAUSE, PARAM]` on BOTH 3.3.8 and 3.8.4, exactly the ordering Kettle's
existing `defDef()` clause machinery already produces — `EXTENSION_WITH_USING_IS_REPRODUCIBLE = true`, a
confirmed **GO** for 10-03/10-04's context-parameter + extension-receiver combination (no mapper refusal
path needed). Every measured value across both test classes matched 10-RESEARCH.md's prior expectation on
the FIRST run on both matrix legs — zero drift corrections. `git diff --stat -- '*/src/main/*'` was empty
across both of 10-02's task commits. `CTXREC-01` deliberately remains `[ ]` Pending in REQUIREMENTS.md —
only 10-06 may tick it. 10-03 (Wave 3, the pickler change) executed 2026-08-28 — see 10-03-SUMMARY.md.
`KFunctionDecl.contextParameters`/`Scala3DefDef.contextParams` added as pure additive fields mirroring
`extensionReceiver`/`receiverParam`'s own collision invariants; `Scala3TreePickler.defDef()` now writes a
leading `contextClause`/`contextSplitClause` BEFORE `receiverClause` (load-bearing name-table intern order),
with `GIVEN` written inside each context `PARAM`'s own body — every emitted tag sequence asserted for
EQUALITY against 10-02's frozen `ContextParameterGroundTruthTest` constants, `GOLDEN_BOX_ASTS`/
`SOLO_PRE_ENUM_ASTS` unchanged, `ClassPickler.kt` zero-line diff. The context+extension-receiver combination
IS implemented (10-02's GO verdict), proven by a dedicated pickler test asserting the full five-tag
`[PARAM(GIVEN), SPLITCLAUSE, PARAM, SPLITCLAUSE, PARAM]` shape with `EXTENSION` last.
`ContextClauseShapeAcceptanceTest` (new, `kettle-tasty-emitter`, 5 tests, both matrix legs) proves against
real, pinned scalac that a Kettle-emitted contextual method resolves via implicit `given`, explicit
`greet(using l)()`, and a mixed clause, that two context parameters both resolve, and — the negative
control — that the same call genuinely fails without a `given` in scope; no version-conditional test was
needed, every test passed unmodified on both 3.3.8 and 3.8.4 on the first run. One Rule-3 fix: the hand-built
`Logger` marker trait needed an explicit `traitParents = listOf(Scala3TypeRef.OBJECT)` (03-08's already-
measured trait requirement), which the fixture had simply omitted. `CTXREC-01` deliberately remains `[ ]`
Pending in REQUIREMENTS.md — only 10-06 may tick it. 10-04 (Wave 4, the mapper/extractor change) executed
2026-08-28 — see 10-04-SUMMARY.md. `IrModuleExtractor.extractFunction` now reads `IrParameterKind.Context`
parameters directly into `KFunctionDecl.contextParameters` (real IR name verbatim, no synthesis needed);
`KotlinToScala3Mapper.mapFunction` threads `contextParams` into `Scala3DefDef`, gated by the same
`PLAIN_IDENTIFIER`/collision-refusal machinery every other parameter already gets. The context+extension-
receiver combination is MAPPED, not refused (10-02's GO verdict, zero refusal logic added). A new
`IrProperty.hasContextParameters()` filter skips a contextual property getter rather than emitting it with
the wrong arity — confirmed LIVE coverage: Kotlin 2.4.0 accepts a context parameter on a property getter.
Both matrix legs pass the full five-module downstream gate. `CTXREC-01` deliberately remains `[ ]` Pending —
only 10-06 may tick it.

10-05 (Wave 5, runtime-backing descriptor fix + real-pipeline CTXREC-01 execution proof) executed 2026-08-28
— see 10-05-SUMMARY.md. `RuntimeBackingSpec.facadeForwarders()`'s descriptor formula now prepends
`contextParams` types ahead of `receiverParam`/`params`, matching the measured kotlinc erasure order (5 new
unit tests, exact-string assertions). `ContextParameterAcceptanceTest` (new, `kettle-compiler-plugin`, 8
tests, both matrix legs) proves CTXREC-01 at real-pipeline evidentiary bar: a top-level (module-facade-
forwarded) context-parameter function EXECUTES via implicit `given` and explicit `using`, a two-context-
parameter clause executes, a class-member (non-forwarded) contextual function executes, the zero-own-
parameter clause shape executes, the context+extension-receiver combination executes (MAPPED per 10-04's
verdict), and a genuine negative control fails to compile. 10-RESEARCH.md Open Question 1 is CONFIRMED, not
falsified: the predicted one-line descriptor change was sufficient on the first run on both matrix legs — no
`NoSuchMethodError`, no `javap` diagnosis needed. Full five-module downstream gate green on
`-PscalaTestVersion=3.8.4`. `CTXREC-01` deliberately remains `[ ]` Pending — only 10-06 may tick it.

10-06 (Wave 6, the closing plan of Phase 10, depends on 10-01..10-05) executed 2026-08-28 — see 10-06-SUMMARY.md.
The full two-leg gate ran BEFORE any requirement tick, per this project's established closing-plan discipline:
`./gradlew build --continue -PscalaTestVersion=3.3.8` (BUILD SUCCESSFUL in 6m 3s), `=3.8.4` (BUILD SUCCESSFUL in
33s, cached from the identical 3.3.8-leg inputs), and `:kettle-model:checkModelPurity` (BUILD SUCCESSFUL) all
exited 0, and all six new Phase 10 test classes were individually confirmed genuinely executing (non-zero test
counts, not "no tests found"): `MirrorAcceptanceTest` (9), `ContextParameterIrProbeTest` (6),
`ContextParameterAcceptanceTest` (8), `ContextParameterGroundTruthTest` (5), `ContextClauseShapeAcceptanceTest`
(5), `ContextParameterMappingTest` (7). `FEATURE-PARITY.md`'s Phase 10 section was rewritten (header, all six
table rows, three new explanatory paragraphs), row 7 of the raw-interop pain-points table flipped to Complete,
the summary paragraph corrected, and a new dated footer line added; `UnsupportedFeature.kt`'s
`CONTEXT_RECEIVER_OR_RAISE` label was corrected from the deprecated "context receiver / Raise DSL" to
"unrepresentable context/Raise construct" (with a KDoc explaining context parameters are now represented) — a
Rule-3 fix was needed and applied the same task: `ArrowModuleCompileSmokeTest`'s "arrow coverage does not
regress" test compares `ARROW-COVERAGE-BASELINE.md`'s row labels against the live enum label set, so the
baseline file's matching row was updated too. **10-RESEARCH.md's three Open Questions, all CONFIRMED (not
falsified):** (1) `RuntimeBackingSpec.facadeForwarders()` needed exactly the predicted one-line descriptor
change, verified by 10-05's real-pipeline execution with zero `NoSuchMethodError`/`AbstractMethodError`; (2)
`scala.deriving.Mirror.Sum` holds for a NESTED (multi-level) Kettle-emitted sealed hierarchy, directly measured
by 10-01 at both the root and the intermediate node (with one non-bug correction: Kettle's internal
`sealedChildren` list order is consistently reversed from Kotlin source declaration order, an already
self-consistent `Mirror.Sum` contract, not a gap); (3) CTXREC-01 targets the `using`-clause encoding, not the
literal `Foo ?=> R` context-function-VALUE encoding — locked at planning time and confirmed correct by
measurement (10-02's `ContextParameterGroundTruthTest`: both encodings erase to the identical JVM descriptor
and support identical caller syntax, so the cheaper `using` form was chosen with no caller-visible cost).
`CTXREC-01`, `MIRROR-01` and `PARITY-01` are now `[x]` Complete in REQUIREMENTS.md — 10-06 is the only plan in
Phase 10 permitted to tick them, mirroring 04-13/05-06/06-06/07-02/08-11/09-04's closing discipline. `ROADMAP.md`'s
Phase 10 entry is now `[x]` with all six plans listed and the Progress table reading `6/6 | Complete |
2026-08-28`. Phase 10 (Context Parameters & Mirror Support) is now fully complete (10-01..10-06, 6/6 plans) —
all 10 phases of the v1.0 milestone are now complete.

Progress: [██████████] 100% — 68 of 68 known plans complete (Phase 1: 5/5, Phase 2: 5/5, Phase 3: 10/10, Phase
4: 13/13 including the 04-09..04-13 gap-closure round, Phase 5: 6/6, Phase 6: 6/6, Phase 7: 2/2, Phase 8:
11/11, Phase 9: 4/4, Phase 10: 6/6) — Phase 10 (Context Parameters & Mirror Support) is fully complete, and
with it, all 10 phases of the v1.0 milestone.

## Performance Metrics

**Velocity:**

- Total plans completed: 15
- Average duration: 20.3min
- Total execution time: 5.08 hours

**By Phase:**

| Phase | Plans | Total  | Avg/Plan |
|-------|-------|--------|----------|
| 01    | 5     | 98min  | 19.6min  |
| 02    | 5     | 105min | 21.0min  |
| 03    | 5     | 103min | 20.6min  |

**Recent Trend:**

- Last 5 plans: 03-03 (30min, 2 tasks, 4 files), 03-04 (26min, 2 tasks, 11 files), 03-06 (22min, 2 tasks, 5 files),
  03-07 (15min, 2 tasks, 15 files), 03-08 (17min, 2 tasks, 7 files)
- Trend: steady (03-08 proved TYPE-02..05 from real Kotlin source through a real kotlinc-plus-scalac pipeline on both
  matrix legs: 5 Rule-1/Rule-3 fixes surfaced by running real acceptance tests — a trait-parents mapper bug an
  interface-hierarchy fixture exposed against real scalac Erasure, a missing tasty-query test dependency, illegal `[]`
  characters in Kotlin test names, a workingDir/output-directory mismatch that hid kotlinc's own native class output,
  and one of the plan's own acceptance-criteria premises (TopsKt must reject) proven factually wrong by real Java
  interop and replaced with a true discriminator; no architectural changes. Phase 3 now has real-compiler evidence
  closing TYPE-02..05 — only 03-09/03-10 remain, to close TYPE-01 via a real Gradle build)

*Updated after each plan completion*
| Phase 01 P04 | 20min | 2 tasks | 3 files | | Phase 01 P03 | 30min | 2 tasks | 2 files | | Phase
01-foundation-test-harness P05 | 20min | 2 tasks | 2 files | | Phase 02 P01 | 25min | 3 tasks | 7 files | | Phase 02
P03 | 20min | 2 tasks | 4 files | | Phase 02 P02 | 20min | 3 tasks | 7 files | | Phase 02 P04 | 20min | 2 tasks | 4
files | | Phase 02 P05 | 20min | 2 tasks | 5 files | | Phase 03 P02 | 12min | 2 tasks | 4 files | | Phase 03 P01 |
20min | 2 tasks | 5 files | | Phase 03 P03 | 30min | 2 tasks | 4 files | | Phase 03 P04 | 26min | 2 tasks | 11 files | |
Phase 03 P06 | 22min | 2 tasks | 5 files | | Phase 03 P07 | 15min | 2 tasks | 15 files | | Phase 03 P08 | 17min | 2
tasks | 7 files | | Phase 03 P09 | 10min | 2 tasks | 7 files | | Phase 03 P10 | 25min | 2 tasks | 7 files |
| Phase 04 P02 | 45min | 2 tasks | 5 files |
| Phase 04-data-classes-enums P01 | 70min | 2 tasks | 4 files |
| Phase 04 P05 | 77min | 2 tasks | 5 files |
| Phase 04-data-classes-enums P03 | 77min | 2 tasks | 3 files |
| Phase 04-data-classes-enums P04 | 25min | 3 tasks | 4 files |
| Phase 04-data-classes-enums P06 | 55min | 3 tasks | 3 files |
| Phase 04-data-classes-enums P08 | 20min | 2 tasks | 4 files |
| Phase 04 P09 | 35min | 3 tasks | 8 files |
| Phase 04 P10 | 20min | 3 tasks | 8 files |
| Phase 04-data-classes-enums P11 | 35 | 3 tasks | 9 files |
| Phase 04 P12 | 25min | 3 tasks | 7 files |
| Phase 04 P13 | 35 | 3 tasks | 4 files |
| Phase 05 P01 | 35min | 2 tasks | 1 files |
| Phase 05 P02 | 30min | 2 tasks | 4 files |
| Phase 05-sealed-hierarchies P03 | 70min | 3 tasks | 5 files |
| Phase 05-sealed-hierarchies P05 | 30min | 2 tasks | 1 files |
| Phase 05 P04 | 45min | 2 tasks | 3 files |
| Phase 05 P06 | 45 | 3 tasks | 4 files |
| Phase 06 P02 | 42min | 2 tasks | 4 files |
| Phase 06-extension-functions-objects P01 | 35min | 3 tasks | 2 files |
| Phase 06 P05 | 20min | 2 tasks | 2 files |
| Phase 06 P04 | 45min | 2 tasks | 2 files |
| Phase 06-extension-functions-objects P03 | 35min | 2 tasks | 3 files |
| Phase 06 P06 | 55min | 3 tasks | 3 files |
| Phase 07 P01 | 25min | 2 tasks | 2 files |
| Phase 07-method-body-ir-translation P02 | 15min | 2 tasks | 3 files |
| Phase 08-arrow-real-world-validation P02 | 25min | 2 tasks | 2 files |
| Phase 08 P03 | 95min | 4 tasks | 2 files |
| Phase 08 P06 | 91min | 5 tasks | 21 files |
| Phase 08-arrow-real-world-validation P08 | 110min | 5 tasks | 9 files |
| Phase 08-arrow-real-world-validation P10 | 95min | 4 tasks | 3 files |
| Phase 08-arrow-real-world-validation P09 | 140min | 3 tasks | 3 files |
| Phase 09 P01 | 24min | 2 tasks | 6 files |
| Phase 09 P02 | 24min | 2 tasks | 10 files |
| Phase 09 P03 | 45 | 3 tasks | 5 files |
| Phase 09 P04 | 18min | 3 tasks | 6 files |
| Phase 10-context-receivers-mirror-support P01 | 55min | 3 tasks | 1 files |
| Phase 10-context-receivers-mirror-support P02 | 25min | 2 tasks | 2 files |
| Phase 10-context-receivers-mirror-support P03 | 45min | 3 tasks | 7 files |
| Phase 10 P04 | 35min | 2 tasks | 5 files |
| Phase 10-context-receivers-mirror-support P05 | 40min | 3 tasks | 3 files |

## Accumulated Context

### Decisions

Decisions are logged in PROJECT.md Key Decisions table. Recent decisions affecting current work:

- Roadmap: Kotlin compiler plugin ships before Scala 2 reader path (PROJECT.md)
- Roadmap: TASTY emitter (Phase 2) built and proven standalone with hand-built fixtures before Kotlin IR extraction
  (Phase 3) is trusted — no public TASTY writer library exists
- Roadmap: Data classes (Phase 4) ordered before Sealed Hierarchies (Phase 5) as a hard dependency — most real sealed
  subtypes (including Arrow's) are data classes
- Roadmap: Method-body IR translation (Phase 7) placed after all shape-level features so it has realistic target shapes
  to translate into, but before Arrow validation (Phase 8) which needs real logic to run
- [Phase 01]: 01-01: Gradle 9.6.1 requires included-project directories to exist before build files are added; module
  dirs created in Task 1 ahead of Task 2's build files
- [Phase 01]: 01-01: checkModelPurity guard on kettle-model scans compile/runtime/testCompile/testRuntime classpaths and
  is proven to fail on real (including transitive) Scala/TASTY artifacts
- [Phase 01]: 01-02: Task 3 followed strict TDD (RED test confirmed failing, then GREEN implementation) per user
  preference; no plan deviations needed
- [Phase 01]: 01-04: `-Werror` works unmodified on both scala3-compiler 3.3.8 and 3.8.4 for exhaustivity checking; no
  `-Xfatal-warnings` fallback needed
- [Phase 01]: 01-04: Tier-3 round trip shape (compile against extraClasspath, invokeObjectMethod, assertEquals on real
  value) is reusable verbatim by Phase 2+ once real Kettle-emitted TASTY replaces ScalaFixtures.placeholderSources ()
- [Phase 01]: 01-03: `TastyInspector.open(entries)` is the reusable tier-1/2 read-back entry point for Phase 2+ against
  real Kettle-emitted TASTY (no fixture coupling)
- [Phase 01]: 01-03: `List<Path> + Path` is unsafe in Kotlin when appending a single path — `java.nio.file.Path`
  implements `Iterable<Path>` over its own name segments, so `+` silently resolves to Iterable-flattening instead of
  single-element append; always use `list + listOf(path)`
- [Phase 01-foundation-test-harness]: 01-05: CI matrix axis is the Scala 3 test-dependency version (-PscalaTestVersion),
  not a Kotlin/Gradle toolchain axis; both legs verified BUILD SUCCESSFUL locally (16s/18s) before commit
- [Phase 02-tasty-emitter-core]: 02-01: `ScalaOracle.compile`'s `result.output` was always empty (dotc's default
  reporter sources from `scala.Console`, which caches the real `System.out`/`err` before the redirect ever runs); fixed
  by constructing an explicit `ConsoleReporter` with a `PrintWriter` over the captured stream — reusable by Phase 2+
  tests that assert on diagnostic text
- [Phase 02-tasty-emitter-core]: 02-01: "a bare .tasty with no companion .class is invisible to scalac" is NOT
  universal — true on 3.3.8 (LTS floor), false on 3.8.4 (which natively resolves a lone .tasty with no companion class).
  The emitter still always ships a companion .class because 3.3.8 requires it; only the "true on every compiler" framing
  was wrong
- [Phase 02-tasty-emitter-core]: 02-01: scalac 3.8.4 emits a 4th TASTY section, "Attributes", after Comments — absent on
  3.3.8; plans 02-02/02-04 should treat this as read-only awareness, not part of the emitter's own hardcoded write
  target (EMIT-03)
- [Phase 02-tasty-emitter-core]: 02-03: `scala.AnyRef` has no real class symbol in Scala 3 (it's a type alias for
  `java.lang.Object`); `StdlibSymbols` resolves it by aliasing to `ObjectClass` and reports `isAlias = true` rather than
  attempting a direct lookup that would throw
- [Phase 02-tasty-emitter-core]: 02-03: `StdlibSymbols.open` must be given the whole `ScalaOracle.classpathEntries`
  list, not a single library jar — on 3.3.8 the stdlib spans `scala3-library_3` + `scala-library` 2.13, and on 3.8.4
  `scala3-library_3` is an empty shim backed by `org.scala-lang:scala-library`; a truncated classpath resolves
  `scala.Any` but silently fails `scala.Product`, pinned by a regression test
- [Phase 02-tasty-emitter-core]: 02-02: TastyVersionTarget hardcodes MAJOR=28/MINOR=3/EXPERIMENTAL=0 as emitter-owned
  constants, never TastyFormat.MajorVersion ()/MinorVersion () — a permanent test asserts the library's own MinorVersion
  () differs from Kettle's target so the guard cannot go vacuous
- [Phase 02-tasty-emitter-core]: 02-02: NameTableWriter's three name-tag values (UTF8=1, QUALIFIED=2, SIGNED=63) are
  emitter-owned constants because TastyFormat.NameTags has no Java-friendly static forwarder
- [Phase 02-tasty-emitter-core]: 02-02: CompanionClassWriter uses hand-rolled ByteBuffer/ByteArrayOutputStream
  constant-pool parsing instead of adding an ASM dependency, keeping the class-file patch to two appended UTF8 constants
  plus two appended class attributes
- [Phase 02-tasty-emitter-core]: 02-04: TASTY nat encoding writes the continuation bit SET on the terminal byte
  (`0x80 | value`), so small nat-encoded name-table indices numerically collide with real node-tag byte values (e.g.
  index 3 == the `TYPEDEF` tag byte); any differential/structural test over raw ASTs bytes must decode by known grammar
  shape, never by generic byte-range heuristics
- [Phase 02-tasty-emitter-core]: 02-04: dotc's `SHAREDtype` back-reference for a repeated owner type can be replaced by
  writing the referenced `TYPEREF`/`TERMREFpkg` pair out a second time with zero address bookkeeping (`reserveAddr`/
  `fillAddr`); verified accepted by both scalac 3.3.8/3.8.4 and tasty-query 1.8.0 during 02-04 planning and confirmed
  again at execution time
- [Phase 02-tasty-emitter-core]: 02-04: EMIT-01/EMIT-02 are still NOT complete after this plan — `ClassPickler`/
  `TastyEmitter` are proven byte-exact and tasty-query-readable, but the full literal EMIT-01 scope (a real scalac
  compile-and-execute round trip) is 02-05's job; left unchecked in REQUIREMENTS.md deliberately
- [Phase 02]: 02-05: MinimalClassRoundTripTest + TastyHeaderVersionTest prove the full EMIT-01/EMIT-03 real-compiler
  round trip end-to-end on both matrix legs; EMIT-01 and EMIT-03 marked complete in REQUIREMENTS.md for the first time
- [Phase 02]: 02-05: kettle-tasty-emitter:test needs maxHeapSize = "3g" once real-compiler acceptance tests run
  alongside the rest of the module's tests in one JVM fork
- [Phase 03]: 03-02: KotlinDecls.kt (Kotlin-neutral intermediate model) and Scala3Tree.kt (target-shaped Scala 3 tree)
  landed in kettle-model as plain validated data with zero cross-references to each other, the compiler, or
  kettle-tasty-emitter — the fixed contract 03-03/03-04/03-05/03-06 build against in parallel
- [Phase 03]: 03-02: despite TYPE-02/03/04/05 appearing in this plan's frontmatter `requirements` field, they were
  deliberately NOT marked complete in REQUIREMENTS.md — the plan's own objective states it closes none of them (data
  shape only, no extraction/mapping/emission yet). Left `[ ]` Pending for a later plan to close for real.
- [Phase 03]: 03-01: NameTableWriter.objectClass/signedRef are additive-only (separate Key variants, own OBJECTCLASS=23
  constant); ClassPickler.kt has zero-line diff, proving Phase 2 golden bytes stayed frozen
- [Phase 03]: 03-01: AstDecoder decodes any TASTY ASTs section purely from TastyFormat's own grammar-boundary statics
  (firstNatTreeTag/firstASTTreeTag/firstNatASTTreeTag/firstLengthTreeTag), never hardcoded byte ranges - a test-only
  instrument reused by 03-03/03-05
- [Phase 03]: 03-01: all six measured Scala 3 TASTY shapes (trait, class+mixin, variance x3, generic ctor, object,
  companion pair, top-level $package module) are byte-identical between scalac 3.3.8 and 3.8.4, and TYPE-02/03/04/05
  remain deliberately unmarked in REQUIREMENTS.md since this plan pins target shapes but emits no TASTY itself
- [Phase 03]: 03-03: fixed an intern-order bug in the plan's own draft pickler code — a type parameter's own name must
  be interned before its lower/upper bounds (TYPEBOUNDS/TYPEBOUNDStpt), not after; computing the bounds `val` first
  silently shifted every later name-table index off the measured golden sequence with no compile-time signal
- [Phase 03]: 03-03: `Scala3TreePickler` generalizes Phase 2's `ClassPickler` idiom (bottom-up
  buffer/lengthFramed/concat, zero address bookkeeping) to arbitrary type-parameter counts, class+mixin parents, and
  members — every dotc address back-reference (SHAREDtype/SHAREDterm/TYPEREFdirect/TYPEREFsymbol) is replaced by writing
  the referenced node out again by name, confirmed still accepted by real scalac on both matrix legs
- [Phase 03]: 03-03: variance is proven live only by a real-compiler compile/reject matrix
  (COVARIANT/CONTRAVARIANT/INVARIANT x widen/narrow, 6 cells), never by asserting a byte tag is present — reusable
  pattern for any later plan proving a semantic flag was both written and interpreted correctly
- [Phase 03]: 03-03: TYPE-02/TYPE-03 have real-compiler evidence over hand-built `Scala3ClassDef` trees but remain
  deliberately unmarked `[ ]` Pending in REQUIREMENTS.md — closing them for real needs the Kotlin IR extractor (03-04)
  and mapper (03-06) driving the pickler with genuine Kotlin-derived trees, not fixtures
- [Phase 03]: 03-04: KettlePluginRegistrar/CommandLineProcessor + META-INF wiring proven under a real kctfork-driven
  kotlinc; IrModuleExtractor turns IrModuleFragment into KModule with zero compiler types leaking out; INTERFACE kind's
  superClass is unconditionally null (measured: interfaces with no explicit supertype get an implicit kotlin.Any
  class-kind entry that the 03-02 KClassDecl invariant forbids surfacing); TYPE-01..05 remain deliberately unmarked in
  REQUIREMENTS.md per this plan's own objective
- [Phase 03]: 03-06: KotlinToScala3Mapper closes the missing KModule->Scala3SourceUnit link; TYPE-02..05 remain
  deliberately unmarked Pending in REQUIREMENTS.md since nothing is emitted or compiled yet — 03-08 closes them
- [Phase 03]: 03-07: KettleTastyPipeline wires KModule -> KotlinToScala3Mapper -> Scala3TastyEmitter -> disk
  unconditionally into KettleIrGenerationExtension; a real kotlinc compilation now writes .tasty beside .class for all
  five Phase 3 shapes, closing both NOT WIRED key links 03-VERIFICATION.md identified. TYPE-01..05 remain deliberately
  unmarked Pending in REQUIREMENTS.md per this plan's own objective.
- [Phase 03]: 03-07: measured (03-05, reconfirmed) module class files (Solo$/Pair$/Tops$package$) never carry
  TASTY/Scala attributes on either matrix leg -- only the root class file does; Scala3TastyEmitter mirrors this exactly.
- [Phase 03]: 03-07: KotlinToScala3Mapper now reports a diagnostic and skips declarations in Kotlin's default (unnamed)
  package rather than mapping them -- Phase 3 has no measured TASTY shape for the empty package, and without this guard
  a real compilation of trivial default-package Kotlin crashed IrGenerationExtension.generate itself and failed the
  whole Kotlin build once the pipeline started running unconditionally.
- [Phase 03]: 03-08: KotlinToScala3Mapper unconditionally prepends java.lang.Object to a trait's own traitParents (not
  only when it has no interface parent) -- measured against a real scalac, which rejected the old shape with an Erasure
  bad-parents assertion for trait Round : Shape
- [Phase 03]: 03-08: TYPE-02, TYPE-03, TYPE-04, TYPE-05 closed with real-kotlinc-to-real-scalac acceptance evidence on
  both matrix legs (InheritanceAndVarianceAcceptanceTest, TopLevelAndObjectAcceptanceTest); TYPE-01 deliberately still
  Pending for 03-09/03-10's Gradle wiring
- [Phase 03]: 03-09: KettleGradlePlugin implements KotlinCompilerPluginSupportPlugin; registers dev.kettle:
  kettle-compiler-plugin by Maven coordinate, wires outputDir from the compile task's own destinationDirectory, chains
  kettleAttachTasty<Compilation> before classes/jar via dependsOn (not finalizedBy); build-local kettleTestRepo
  publishes kettle-model/kettle-mapper/kettle-tasty-emitter/kettle-compiler-plugin; TYPE-01 remains Pending for 03-10
- [Phase 03]: 03-09: fixed two Kotlin-DSL/compiler bugs in the plan's own literal code samples (PublishingExtension
  configuration block needed org.gradle.kotlin.dsl.configure<T>/create<T> extension functions; KettleGradlePluginTest
  needed explicit .getCompilerPluginId ()/.getPluginArtifact () calls instead of property syntax, since the interface
  declares real fun members not val properties)
- [Phase 03]: 03-10: withPluginClasspath () TestKit injection fails with NoClassDefFoundError on
  KotlinCompilerPluginSupportPlugin (kotlin-gradle-plugin-api is compileOnly) — switched to the fully published route
  (kettle-gradle-plugin publishes its own pluginMaven + dev.kettle marker into build-local kettleTestRepo), exactly the
  fallback the plan itself documented
- [Phase 03]: 03-10: applyToCompilation must never derive a SubpluginOption from that same KotlinCompilation's own
  compile-task output property — Gradle rejects a task's own output feeding its own input at execution-prep time;
  removed OUTPUT_DIR_OPTION and relied on KettleTastyPipeline's existing JVMConfigurationKeys.OUTPUT_DIRECTORY fallback
- [Phase 03]: 03-10: KotlinCompilation.disambiguatedName is unsafe for building Gradle task names — it
  string-concatenates a null disambiguationClassifier into the literal "nullMain" for the plain kotlin ("jvm") plugin's
  single target; task names must be built from disambiguationClassifier.orEmpty () + compilation.name directly
- [Phase 04]: 04-02: Decision A locked - every Kotlin enum entry maps to a Scala 3 simple-case (companion val), never a nested case class, for runtime-representation correctness against Kotlin's one-JVM-class enum bytecode
- [Phase 04]: 04-02: Decision B locked - case-class/enum-ness are flags on Scala3ClassDef/Scala3ObjectDef, not sibling types, keeping kettle-mapper/kettle-tasty-emitter/Phase 5 additive
- [Phase 04]: 04-02: KotlinToScala3Mapper needed one forced ENUM_CLASS diagnostic-only when-branch once KDeclKind.ENUM_CLASS existed (Kotlin exhaustive-when), not a scope expansion - real enum mapping remains 04-05's job
- [Phase 04-data-classes-enums]: 04-01: case-accessor fields are TEMPLATE-level PARAM nodes carrying just CASEaccessor (not a 4-flag body VALDEF); CASE_ACCESSOR_FLAG_TAGS corrected to [CASEaccessor] against real scalac measurement
- [Phase 04-data-classes-enums]: 04-01: 04-RESEARCH.md's arity-0 case-class unapply claim was wrong - Empty()'s unapply still takes one scrutinee PARAM and returns the true.type singleton, not a parameterless Boolean
- [Phase 04-data-classes-enums]: 04-01: AstDecoder.NAME_FIRST was missing BIND/TERMREFin/TYPEREFin/REFINEDtype and lacked signed-literal handling for INTconst et al - both are general shared-test-instrument bugs (present since 03-01), fixed and reusable by all later ground-truth tests
- [Phase 04-data-classes-enums]: 04-05: unapply is always the identity shape (T => T), never Option[T]-wrapping -- Scala 2 stdlib-only convention, never emitted by Kettle
- [Phase 04-data-classes-enums]: 04-05: a companion apply/unapply name collision with a user-declared member keeps the user's definition and reports a diagnostic rather than emitting a duplicate
- [Phase 04-data-classes-enums]: 04-05: every enum entry -- including one with a dropped anonymous-class body override -- becomes a plain companion val per 04-02 Decision A; a body override still produces a diagnostic naming the drop
- [Phase 04-data-classes-enums]: 04-03: IrEnumEntry nodes do not survive past IrGenerationExtension.generate -- backend enum-class lowering rewrites each into a static IrField before compile() returns, so onIrModule test seams must snapshot needed IR shape synchronously inside the callback, not inspect a held IrClass reference afterward
- [Phase 04-data-classes-enums]: 04-04: case-accessor flag set is exactly [CASEaccessor]; owner-qualified refs recurse via TYPEREF-THIS-TYPEREF-TERMREFpkg; applied-type tag is APPLIEDtpt (162); no defDef change needed for case-class companion apply/unapply
- [Phase 04-data-classes-enums]: 04-06: @Child annotation's case reference must be written as a TERMREF in TYPEAPPLY type-argument position (APPLY(TYPEAPPLY(SELECTin(NEW(tycon), <init>), TERMREF <case>))), never a flat term-level ANNOTATION(tycon, TERMREF) pair -- the flat form typechecks but crashes real dotc's Annotation.Child.unapply exhaustivity extractor with scala.MatchError
- [Phase 04-data-classes-enums]: 04-08: EnumClassCaseAcceptanceTest asserts absence of a Kettle-authored State$WAITING.tasty only, not .class -- kotlinc legitimately compiles the per-entry anonymous body override into its own .class independent of Kettle
- [Phase 04-data-classes-enums]: 04-08: fixed IrModuleExtractor -- Kotlin's synthesized enum 'entries' is an IrProperty, not an IrSimpleFunction, so ENUM_SYNTHETIC_NAMES must also filter properties or the mapper reports a spurious kotlin.enums.EnumEntries-not-representable diagnostic on every real enum
- [Phase 04]: 04-09: ClassFileFacts (ASM-backed) and RuntimeContract.REQUIRED/missingFrom() frozen from real scalac + real Kettle-emitted bytecode; proves Point$/Color$ are empty carriers today (0 methods, 0 fields), zero production code touched, DATA-01/DATA-02 remain Pending
- [Phase 04]: 04-09: p match { case Point(x,y) => ... } against Kettle TASTY measured to compile to _1()/_2() calls on some real-pipeline runs and not others with byte-identical source; excluded from RuntimeContract.REQUIRED as an unstable reference, flagged for 04-11 re-measurement once runtime backing lands
- [Phase 04-data-classes-enums]: 04-10: JvmDescriptors/RuntimeBackingSpec/ClassFileEditor landed as shared infrastructure for 04-11/04-12; ASM's getCommonSuperClass never calls super (avoids Class.forName on target-classpath types); augment() idempotency achieved via a pre-pass declared-member set, not post-hoc dedup
- [Phase 04-data-classes-enums]: 04-11: CaseClassRuntimeBacking gives Point$/Point real, executable JVM bytecode (moduleClass + augment root class); descriptor safety rule resolves accessors/ctor against the REAL kotlinc class file, never the sidecar, returning Skipped(reason) on mismatch
- [Phase 04-data-classes-enums]: 04-11: RuntimeBackingPass runs FIRST inside TastyAttributionPass.run, before TASTY attribution, because an ASM ClassReader->ClassWriter round trip drops the TASTY/Scala attributes; sidecars are always deleted whether backed or skipped
- [Phase 04-data-classes-enums]: 04-11: RuntimeContract.missingFrom() is now down to exactly the 7 Color$-owned entries (enum backing is 04-12's job); no kettle/sample/Point-owned entry remains missing; DATA-01/DATA-02 remain [ ] Pending, only 04-13 may close them
- [Phase 04-data-classes-enums]: 04-12: EnumRuntimeBacking gives Color$/Color real, executable JVM bytecode (moduleClass + augment root class); Color$'s case fields alias kotlinc's own real, already-constructed enum constants via GETSTATIC/PUTSTATIC in <clinit> (never NEW'd) since Kettle enum cases are plain companion vals, not per-case anonymous subclasses (04-02 Decision A)
- [Phase 04-data-classes-enums]: 04-12: ClassFileEditor.Emitter.appendToClinit (new) lets moduleClass() defer its own <clinit> RETURN until every registered append has run, so a caller can assign static fields right after MODULE$ is constructed; augment() never consumes these appends, by design
- [Phase 04-data-classes-enums]: 04-12: productPrefix must be explicitly overridden to delegate to java.lang.Enum's own final name() -- scala.Product's DEFAULT productPrefix silently returns "" rather than the case name, a real correctness gap flagged by plan review; ordinal/equals/hashCode are NOT re-emitted since final-inherited methods already satisfy the relevant Scala interfaces under normal JVM dispatch
- [Phase 04-data-classes-enums]: 04-12: RuntimeContract.missingFrom() is now EMPTY for Point+Color together -- the whole gap 04-VERIFICATION.md found is closed at the reflection-execution level; DATA-01/DATA-02 remain [ ] Pending, only 04-13 may close them; parameterized-enum runtime execution remains untouched (Scala3EnumCase carries no per-case accessor data)
- [Phase 04]: 04-13: Task 1's substantive inversion (missingFrom.isEmpty, Point$/Color$ non-empty) had already landed as 04-11/04-12 deviations; this plan only finalized the required KDoc plain-prose + re-invert warning
- [Phase 04]: 04-13: DataClassRuntimeRoundTripTest/EnumRuntimeRoundTripTest compile real, assertion-friendly Scala3 consumers (not RuntimeContract.CONSUMER_SOURCE, which stays owned by 04-09) with real scalac against Kettle output and EXECUTE via ScalaOracle.invokeObjectMethod, proving the third and final evidence rung for DATA-01/DATA-02
- [Phase 04]: 04-13: EnumRuntimeRoundTripTest needed the running test JVM's own kotlin-stdlib jar added to ScalaOracle.invokeObjectMethod's classpath (Color.<clinit> calls kotlin.enums.EnumEntriesKt) -- same fix 04-12 already established, reused verbatim
- [Phase 05]: SEALED_TRAIT_ROOT_FLAG_TAGS confirmed [SEALED, TRAIT] (SEALED precedes TRAIT), SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS confirmed [SEALED, ABSTRACT], CLASS_CHILD_ARGUMENT_TAGS confirmed [TYPEREF, TERMREFpkg], INTERMEDIATE_SEALED_FLAG_TAGS equals the root flag set, and OBJECT_CHILD_ARGUMENT_TAGS confirmed a plain by-name TERMREF (not TERMREFsymbol) -- all five frozen against real scalac 3.3.8/3.8.4 in SealedGroundTruthTest.kt, zero production code touched
- [Phase 05]: 05-02: IrClass.sealedSubclasses found complete for the multi-file fixture on the first run -- no deviation from 05-RESEARCH.md Pattern 1; a Kotlin sealed class now extracts isAbstract=true
- [Phase 05]: 05-02: SEALED-01/02/03 deliberately left [ ] Pending in REQUIREMENTS.md -- this plan produces no TASTY/Scala 3 shape, only 05-06 may tick those boxes
- [Phase 05]: 05-03: flag order VERDICT reordered pickleClass() to CASE, ENUM, SEALED, TRAIT, ABSTRACT (SEALED precedes TRAIT, exactly as 05-01 measured and 05-RESEARCH.md predicted); no already-emitted shape combines TRAIT with any other flag, so GOLDEN_BOX_ASTS/SOLO_PRE_ENUM_ASTS and a frozen pre-change enum-@Child byte constant all stayed byte-identical
- [Phase 05]: 05-03: Scala3Annotation.typeArgument (class-shaped @Child, TYPEREF -> TERMREFpkg) and termArgumentPackage+termArgumentName (top-level object-shaped @Child, TERMREF -> TERMREFpkg) landed additively alongside the unchanged Phase 4 termArgumentOwner shape; Scala3TreePickler.childArgument() branches annotation()'s TYPEAPPLY-position node on all three shapes with the same shared SELECTin/TYPEAPPLY/APPLY scaffolding and intern order
- [Phase 05]: 05-03: both new @Child argument shapes proven accepted by real scalac on both matrix legs with genuinely LIVE exhaustiveness (SealedShapeAcceptanceTest) for a sealed trait, a sealed ABSTRACT CLASS root (not a trait), and a top-level object child -- zero deviation from 05-RESEARCH.md Pitfall 1's predicted TYPEREF class-child shape
- [Phase 05]: 05-03: a case class extending a sealed abstract class parents through the classParent slot itself (e.g. Num's classParent = Expr), distinct from a case class extending a sealed trait (classParent = Object plus a traitParents mixin entry)
- [Phase 05]: 05-03: Scala 3 has no syntactically valid "zero branch" match {} (parser error, not a semantic exhaustivity diagnostic) -- the sealed-abstract-class acceptance fixture needed a second child (Neg) so a real non-exhaustive-but-valid match could be diagnosed; documented as a Rule-1 deviation in 05-03-SUMMARY.md
- [Phase 05]: 05-03: SEALED-01/02/03 deliberately remain [ ] Pending in REQUIREMENTS.md -- hand-built fixtures only, only 05-06 (real Kotlin source) may close them
- [Phase 05]: 05-03: a concurrent process in this working directory repeatedly overwrote several tracked files' on-disk (working-tree only, never committed) content back to an older pre-Phase-5 state mid-execution, including STATE.md/ROADMAP.md/Scala3TreePicklerTest.kt -- restored the files this plan depends on via `git checkout HEAD --` (multiple times) before continuing; flagged for the orchestrator, since something outside git is repeatedly writing stale content into this working directory
- [Phase 05]: 05-04: SealedHierarchySynthesis (mirrors EnumSynthesis) applied uniformly to a sealed root and to an intermediate sealed node via KotlinToScala3Mapper.mapClassDef, with zero root-detection logic anywhere; mapObjectDef now reads decl.superClass so an object sealed subtype of a sealed CLASS keeps that class as its Scala 3 parent (previously always java.lang.Object) -- no kettle-tasty-emitter change needed since Scala3TreePickler.moduleClass() already honours classParent
- [Phase 05]: 05-04: extended unrepresentableReason with an optional childMappingFailureReason lambda so a TOP-LEVEL sealed child that itself fails to map (bad superClass/superInterfaces/ctorParams/type parameters, missing from the module, or non-public) also unseals the hierarchy -- closes a real, reachable plan-checker-flagged gap (a top-level child CAN be reported as a sealed subclass and still fail mapClassDef/mapObjectDef) rather than merely documenting it as accepted risk; the check re-derives success/failure from the child's own declared shape rather than a recursive trial mapping, so it cannot loop through intermediate sealed nodes
- [Phase 05]: 05-04: SEALED-01/02/03 deliberately remain [ ] Pending in REQUIREMENTS.md -- hand-built fixtures only, only 05-06 (real Kotlin source) may close them
- [Phase 05-sealed-hierarchies]: 05-05: root-level match expanding an intermediate sealed node into its own leaves is exhaustive (load-bearing proof scalac reads the intermediate node's OWN @Child list two levels up from the root); same descent proven three levels deep per PITFALLS.md Pitfall 4; SEALED-01/02/03 remain [ ] Pending, only 05-06 may close them
- [Phase 05-sealed-hierarchies]: 05-06: three real-pipeline acceptance test classes (SealedHierarchyAcceptanceTest, MultiFileSealedHierarchyAcceptanceTest, NestedSealedHierarchyAcceptanceTest; 19 tests) drive genuine Kotlin sealed interface/sealed class/object-subtype/nested-refuse-to-seal, multi-file, and multi-level fixtures through the real kotlinc + Kettle plugin + real scalac pipeline on both matrix legs; zero production code touched -- SEALED-01/02/03 close on the strength of 05-02/05-03/05-04's already-landed code
- [Phase 05-sealed-hierarchies]: 05-06: measured (both matrix legs) that a match over an intermediate sealed node with an extra case naming its parent's OTHER child compiles clean without -Werror, reporting only [E030] Match case Unreachable as a WARNING, not a hard error -- the corresponding acceptance test asserts this under -Werror instead
- [Phase 05-sealed-hierarchies]: 05-06: SEALED-01/SEALED-02/SEALED-03 are now [x] Complete in REQUIREMENTS.md, closing Phase 5 (Sealed Hierarchies) at the requirements level -- all 6 Phase 5 plans (05-01..05-06) are executed
- [Phase 05]: 05-06: SEALED-01/02/03 marked Complete in REQUIREMENTS.md against a fully green two-matrix-leg downstream gate; zero production code touched, only real-pipeline acceptance tests added
- [Phase 06]: 06-02: KFunctionDecl.extensionReceiver and Scala3DefDef.receiverParam landed as pure additive, defaulted fields reusing KValueParam/Scala3Param verbatim (no new declaration type, no widened skippedParameterKinds shape) -- matches 06-RESEARCH.md Open Questions item 1; KFunctionDecl.isOutOfScope's definition stayed byte-for-byte unchanged; Scala3DefDef.receiverParam requires hasParamClause=true (a Kotlin-derived extension function is always fully parenthesized); zero edits needed at any existing Phase 3/4/5 construction site across all five modules; EXT-01/EXT-02 deliberately remain [ ] Pending, only 06-06 may close them. Ran in parallel (Wave 1, kettle-model only) alongside 06-01 (kettle-tasty-emitter/kettle-compiler-plugin test-only measurement, no file overlap).
- [Phase 06-extension-functions-objects]: [Phase 06]: 06-01: measurement-only ground truth for extension methods. TASTY shape constants (EXTENSION_MODIFIER_TAG=36, EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS=[PARAM,EMPTYCLAUSE], EXTENSION_WITH_OWN_PARAMS_CLAUSE_TAGS=[PARAM,SPLITCLAUSE,PARAM], PARENS_FREE_EXTENSION_CLAUSE_TAGS=[PARAM]) and IR-receiver constants (MEASURED_EXTENSION_RECEIVER_IR_NAME="<this>", not a plain identifier, index 0) matched 06-RESEARCH.md exactly. MAJOR CORRECTION to 06-RESEARCH.md Pattern 3/Pitfall 5: SIP-54 multi-source extension resolution is architecturally absent below Scala 3.4.0 (confirmed via dotty git history: commit 9464bf0086 first shipped in 3.4.0, never backported to 3.3.x) -- it does NOT work on the project's documented 3.3.8 LTS floor, contradicting the research's HIGH-confidence claim. ExtensionGroundTruthTest now asserts the true, version-conditional behavior on both legs. Flags an unresolved decision for before 06-06: either bump the Scala floor to >=3.4.0 for extension support, or scope EXT-02 to the 3.8.4 leg only. Zero production code touched; EXT-01/EXT-02 remain [ ] Pending. Ran in parallel (Wave 1, kettle-tasty-emitter/kettle-compiler-plugin test-only) alongside 06-02 (kettle-model).
- [Phase 06]: 06-05: mapper-level collision guard kept as defense-in-depth but proven unreachable via KFunctionDecl's own 06-02 construction-time invariant; test rewritten to pin that reality
- [Phase 06]: 06-04: IrModuleExtractor.extractFunction now populates KFunctionDecl.extensionReceiver from the real ExtensionReceiver-kind IrValueParameter instead of routing it into skippedParameterKinds (which is now narrowed to Context only); receiverName() reuses Kotlin's raw IR name (measured "<this>") only when it is a legal Scala identifier, else falls back to RECEIVER_BASE_NAME="self" with trailing underscores appended until collision-free against the function's own value parameters. Proven against real kotlinc for top-level, object-member and class-member extension functions alike; DispatchReceiver stays unconditionally ignored (already correct per 06-01's measurement). EXT-01/EXT-02 deliberately remain [ ] Pending -- only 06-06 may close them. Ran in parallel (Wave 2, kettle-compiler-plugin only) alongside 06-03 (kettle-tasty-emitter) and 06-05 (kettle-mapper), both landed with zero file overlap.
- [Phase 06-extension-functions-objects]: 06-03: Scala3TreePickler.defDef() emits the receiver PARAM clause, conditional SPLITCLAUSE, and trailing EXTENSION byte per 06-01's frozen constants; ClassPickler.kt zero-diff, GOLDEN_BOX_ASTS/SOLO_PRE_ENUM_ASTS byte-identical. ExtensionShapeAcceptanceTest (5 tests, both matrix legs) proves real scalac resolves a Kettle-emitted extension method via dot-syntax, genuinely rejects the untagged negative control, and resolves same-named extensions on different receivers per the true per-version-measured SIP-54 capability (rejection on 3.3.8, success on 3.8.4). EXT-01/EXT-02 remain [ ] Pending -- only 06-06 may close them.
- [Phase 06]: 06-06: EXT-01/EXT-02 closed via real-Kotlin-through-real-pipeline acceptance tests (ExtensionAcceptanceTest, ExtensionAmbiguityAcceptanceTest); full 5-module gate green on both matrix legs plus checkModelPurity before ticking; EXT-02's core ambiguity-resolution assertions scoped to the 3.8.4 leg only per the RESOLVED STATE.md decision, with documented JUnit5 Assumption skips (not silent) on 3.3.8; a Rule-1 fixture fix found that SIP-54 multi-source resolution requires explicit per-container imports, not a single wildcard import flattening two bare top-level same-named extensions
- [Phase 07]: 07-01: MethodBodyAcceptanceTest/WhenOverSealedAcceptanceTest promote 07-RESEARCH.md's real-execution experiments into permanent CI-matrix acceptance evidence for BODY-01/BODY-02; both matrix legs (3.3.8/3.8.4) passed on the first run with zero fixture corrections, confirming a body-less DEFDEF already satisfies both requirements -- no expression/statement IR-to-TASTY body translator was built, per 07-RESEARCH.md's explicit anti-pattern guidance. Zero production code touched. BODY-01/BODY-02 deliberately remain [ ] Pending -- only 07-02 Task 2 may close them.
- [Phase 07-method-body-ir-translation]: 07-02: BODY-01/BODY-02 closed purely via documentation correction (Scala3DefDef KDoc) and requirements bookkeeping -- no body field was added and no expression/statement IR translator was built anywhere, matching 07-01's already-landed real-pipeline evidence. — The full five-module downstream gate (kettle-model, kettle-mapper, kettle-tasty-emitter, kettle-compiler-plugin, kettle-gradle-plugin) ran green on both matrix legs (3.3.8/3.8.4) plus kettle-model:checkModelPurity BEFORE the checkboxes moved, following the same closing discipline as 04-13/05-06/06-06. Phase 7 (Method-Body IR Translation) is now fully complete, 2/2 plans.
- [Phase 08-arrow-real-world-validation]: FacadeJvmGroundTruthTest measurement corrected two of the plan's own prior expectations: multifile part-class names carry a trailing "Kt" (EitherKt__EitherAKt, not EitherKt__EitherA), and Solo$.class already exists in KettleCompilation's output as Kettle's own empty placeholder (0 methods, 0 fields), not something kotlinc authors or that must not exist. — Per the plan's own explicit rule ("if a measurement contradicts this plan's expectation, the MEASUREMENT wins"); constants and assertions were corrected to the real kotlinc output rather than the fixture bent to match the original expectation. 08-05 now knows to AUGMENT the already-existing Solo$ placeholder rather than create it, and to target the Kt-suffixed part-class names if it ever needs one directly.
- [Phase ?]: 08-05 (Module-Facade Runtime Backing / MODULE$ fix) complete: every Kotlin object/$package facade now gets real MODULE$ + thin-forwarder bytecode via ClassFileEditor.moduleClass(), targeting the real kotlinc host class 08-02 measured. ExtensionRuntimeRoundTripTest is the first test in this repo to EXECUTE a generated top-level/extension/object function, not just typecheck it. Both matrix legs green (46 tasks, 0 FAILED each). Lesson: never run two full downstream gates concurrently against the same checkout. ARROW-01/03 remain Pending, only 08-11 ticks ARROW IDs.
- [Phase 08]: 08-06: RuntimeBackingSpec.facadeForwarders drops the typeParams filter (decision a) rather than keeping it with skip-recording (decision b) -- erasure was already computable via JvmDescriptors, generalized to applied types; proven by GenericSignatureAcceptanceTest's generic-extension-function execution test
- [Phase 08]: 08-06: a method-owned type-parameter self-reference needs genuine TASTY address back-referencing (TYPEREFdirect, no by-name form exists per TastyFormat's own grammar) -- implemented as a narrow, DEFDEF-scoped, fully-contained Picked/Patch/resolvePatches mechanism in Scala3TreePickler, resolved once at pickle()'s own top level; proven not to disturb any other shape (GOLDEN_BOX_ASTS byte-identical)
- [Phase 08-arrow-real-world-validation]: 08-06 (applied generics + method-level type parameters) complete: Scala3TypeMapping.toScala3/unrepresentableReason widened so an ordinary applied type maps recursively (including through BUILTINS, fixing a real toScala3 argument-dropping bug) and only a genuinely higher-kinded reference stays refused; KotlinToScala3Mapper.mapFunction maps a function's own type parameters for every routing. Real-scalac ground-truth spikes found a method-owned type-parameter self-reference has no by-name TASTY form at all, unlike a class type parameter -- a small, narrow, DEFDEF-scoped address-patching mechanism was added to Scala3TreePickler (proven not to disturb GOLDEN_BOX_ASTS or any other pre-existing shape). Task 5's full downstream gate against the REAL, un-curated vendored Arrow subset (ArrowSourceFixtureTest, blocked since 08-01) surfaced and fixed three further real bugs no hand-built fixture exercised: classParentApply's hardcoded owner=null (broke a class extending an applied parent referencing its own type parameter -- arrow.atomic.Atomic's real shape), a generic data class's synthesized companion apply/unapply never declaring their own type parameters (broke Option.Some<out T>), and a type-parameter bound referencing a sibling type parameter (broke Atomic.update's real <V, U: V, R>). Measured the vendored Arrow subset: 36 .tasty files emitted, 47 UnsupportedFeature warnings (nested-class type reference=36, nested class=8, sealed hierarchy with an unemittable child=3 -- all pre-existing, already-known 08-07 scope, zero APPLIED_GENERIC_TYPE/METHOD_TYPE_PARAMETER warnings remaining). Full five-module downstream gate green on both matrix legs (3.3.8: BUILD SUCCESSFUL 4m54s, 3.8.4: BUILD SUCCESSFUL 4m58s, 46 tasks, 0 FAILED each, both confirmed by real blocking waits). ARROW-02/ARROW-03 deliberately remain [ ] Pending in REQUIREMENTS.md -- only 08-11 ticks ARROW IDs, per ROADMAP.md's own explicit statement and 08-01/08-03/08-04/08-05's established precedent.

- [Phase 08-arrow-real-world-validation]: 08-07 CHECKPOINT RESOLVED (2026-08-27, plan revision): nested Arrow-shaped case classes (`Either.Left/Right`, `Ior.Left/Right/Both`) will be modelled as members of the outer class's COMPANION OBJECT (`Scala3ObjectDef.nestedClasses` + `nestedObjects`), NOT as class-body-nested members of `Scala3ClassDef`. This adopts 08-03-SUMMARY.md's own explicit recommendation verbatim and rejects the class-owner/`SELECTtpt` path 08-07-PLAN.md originally described. Rationale: (1) a cross-file reference to a class-BODY-nested type needs a `SELECTtpt` type projection Kettle's pickler has never written, and 08-03 measured only its signature-position form -- the `@Child` argument's fresh, non-back-referenced byte form was never observed (dotc emitted a `SHAREDtype` back-reference), so building it would mean writing unmeasured bytes; (2) a Kotlin nested class WITHOUT `inner` is a static member, whose semantically correct Scala 3 equivalent IS a companion-object member; (3) every reference then reuses the already-proven `ownerReference`/`ownerModuleTypeRef` chain (`TYPEREF <name> -> THIS -> TYPEREF <owner>$ -> TERMREFpkg <pkg>`) that `Mirror.Product` and enum case-vals already exercise, so ZERO new pickler node kinds and no `ownerIsObject` discriminator are needed; (4) Scala's own flatname for a class nested in `object Either` is `Either$Left` -- byte-identical to kotlinc's real nested-class JVM name -- so runtime backing lines up against real Kotlin `.class` files with no name translation beyond `$`-joining. Two consequences the revision had to add that the original plan did not anticipate: each nested case class needs its OWN companion inside the outer companion (the measured `TYPEDEF(Inner), VALDEF(Inner), TYPEDEF(Inner$)` triple), and the mapper must SYNTHESIZE the outer companion when Kotlin declares none. `Scala3TreePickler.typeRef`'s type-parameter branch also has to qualify a nested class's own type parameters through the owner chain rather than the hardcoded package form -- still composition of existing writers, still zero new tags. A stop-and-escalate condition replaces the old NO-GO branch: if any new pickler node kind proves unavoidable, execution stops with a CHECKPOINT rather than reintroducing the SELECTtpt path. 08-07 remains `autonomous: false`.
- [Phase ?]: 08-07 (Nested Classes) complete after a genuine checkpoint-and-revision cycle: public nested case classes (Either.Left/Right, Ior.Left/Right/Both) now emittable as companion-object members, zero new pickler node kinds, reusing already-proven ownerReference/ownerModuleTypeRef machinery instead of an unmeasured SELECTtpt shape. Both matrix legs green, Phase 5 sealed-suite regression canary 19/19 pass. ARROW-01/02/03 remain Pending, only 08-11 ticks ARROW IDs.
- [Phase 08-arrow-real-world-validation]: 08-08 fixed two real production bugs discovered by its own exhaustive-match tests against real vendored Arrow source, rather than working around them: Kotlin function-typed members (map/fold/flatMap/...) were pickling as an unresolvable kotlin.FunctionN TASTY reference that crashed real scalac's MissingType the moment any consumer forced full class completion (not only a direct call); fixed via a new UnsupportedConstruct.KOTLIN_FUNCTION_TYPE registry refusal. A Kotlin object subtype of a real class hierarchy (arrow.core.None : Option()) crashed with java.lang.VerifyError because its Kettle-synthesized module-facade class always extended plain Object; fixed by having ClassFileEditor.moduleClass/ModuleFacadeRuntimeBacking read the real parent .class file for an accessible constructor and extend it when confirmed, degrading safely to Object otherwise. — Both bugs directly blocked this plan's own explicit must-have material (Option's None and Some, and Either/Ior's subtypes, all required to be constructed, pattern-matched AND EXECUTED, not just typechecked) -- deferring them would have silently weakened the plan's central payoff. Both fixes are narrow, additive, and proven not to disturb any pre-existing test in kettle-mapper/kettle-tasty-emitter.
- [Phase 08-arrow-real-world-validation]: 08-10 (real Gradle-built JAR on a real scalac classpath, ARROW-01 evidence) complete: ScalaConsumerDependencyTest is the only test in the repo that puts a real, Gradle-built, packaged Kotlin jar on a real scalac classpath -- typechecked under -Werror, EXECUTED on a real JVM returning exactly "3/-4|7|point", with a genuine no-Java-interop-fallback negative control (same consumer, same jar, .tasty entries stripped, fails to compile). KettleSampleProject gained Library.kt (case class Point, extension function manhattan(), top-level describe()) additively -- TYPE-01's existing KettleGradlePluginFunctionalTest keeps passing unmodified. Deviation: skipped the plan's literal "version = 0.1.0" instruction (would have broken KettleGradlePluginFunctionalTest's hardcoded build/libs/kettle-sample.jar assertion); kept archivesName explicit but no version bump, jarFile() globs for the jar either way. Full five-module downstream gate green on both matrix legs (46 tasks, 0 FAILED each). ARROW-01 remains Pending, only 08-11 ticks ARROW IDs. — Setting an explicit project version in the generated sample project would rename the jar (kettle-sample-0.1.0.jar) and break the pre-existing KettleGradlePluginFunctionalTest test's hardcoded build/libs/kettle-sample.jar path, which this same plan's own Task 2 acceptance criteria required to keep passing -- real, already-verified test behavior overrides the plan's literal text (Rule 1). jarFile() globs for the single jar under build/libs so it stays correct regardless.
- [Phase 8]: Phase 8 (Arrow Real-World Validation) closed via 08-11: ARROW-01/02/03 all ticked Complete with real-pipeline evidence, both matrix legs green. — Two new v1.x requirements discovered and tracked: FIDELITY-07 (Kotlin function types -> Scala 3 function types, 239/241 measured refusals -- the dominant real-Arrow representability gap) and FIDELITY-08 (Kotlin typealias preservation, currently silently un-extracted). Neither blocks ARROW-01/02/03's own literal wording, so both were ticked while tracking the gaps honestly rather than softening the requirement text.
- [Phase 09]: gradle.properties is the single source of truth for kettleScalaLtsVersion/kettleScalaLatestVersion (a version catalog is unreachable from settings scope); tasty-core split into its own independent tastyCore catalog pin so the test-matrix version can no longer silently change Kettle's own production dependency.
- [Phase 09]: Kotlin Gradle Plugin version declared in settings.gradle.kts pluginManagement (not a plugins{} literal), driven by kettleKotlinVersion in gradle.properties; -PkotlinVersion overrides all four Kotlin-version consumption sites together
- [Phase 09]: printResolvedVersions resolves :kettle-model's kotlin-stdlib version via a helper task owned by :kettle-model (writes to a file) rather than direct cross-project Configuration access -- Gradle 9.6.1 under org.gradle.parallel=true rejects cross-project configuration resolution outright, at both configuration and execution time
- [Phase 09]: CI's anti-hardcode guard excepts only tastyCore's own independent pin; kettle-tasty-emitter/build.gradle.kts's dependency comment was reworded to stop embedding the literal 3.8.4 so it doesn't trip the guard
- [Phase 09]: ScalaVersions.parse throws IllegalArgumentException on a malformed version string rather than degrading to 0.0, so a broken oracle configuration fails loudly instead of silently skipping tests for the wrong reason
- [Phase 09]: 3.LTS/3.NEXT are documented as a permanent negative finding, not implemented as resolvable version coordinates -- verified against three independent sources with no positive evidence anywhere in the Scala/Coursier/Gradle toolchain
- [Phase 09]: VERSCFG-01..04 ticked only after the full six-module downstream gate plus two full ./gradlew build invocations passed green on both -PscalaTestVersion=3.3.8 and =3.8.4 matrix legs
- [Phase 10-context-receivers-mirror-support]: 10-01: MirrorAcceptanceTest.kt proves Mirror.Product/Mirror.Sum/derives-equivalent derivation against real Kettle-emitted TASTY with zero production code; confirmed by direct measurement (not analogy) that Mirror.Sum holds for a nested sealed hierarchy, closing 10-RESEARCH.md Open Question 2; Kettle's sealedChildren list order is reversed from Kotlin source declaration order (measured across all three Sum tests)
- [Phase 10-context-receivers-mirror-support]: 10-02: ContextParameterIrProbeTest/ContextParameterGroundTruthTest freeze CTXREC-01's two ground truths as permanent CI tests -- real IrParameterKind.Context IR name ("logger", plain-identifier, index 0, Context < ExtensionReceiver < Regular) and real scalac using-clause TASTY shape (GIVEN-flagged PARAM, SPLITCLAUSE rules). Locked using-clause encoding decision confirmed by measurement (the ?=> alternative measured structurally heavier). GO/NO-GO verdict for extension+using: GO -- extension (using logger: Logger)(b: Box) def described: Int measures as [PARAM(GIVEN), SPLITCLAUSE, PARAM] on both matrix legs, exactly the ordering Kettle's existing defDef() clause machinery already produces, so 10-04's mapper needs no refusal path for the context+extension-receiver combination. Zero drift from 10-RESEARCH.md's expectations; zero production code touched.
- [Phase 10]: Context+extension-receiver combination is mapped, not refused (10-02 GO verdict); contextual property getters skipped, confirmed live coverage since Kotlin 2.4.0 accepts the construct
- [Phase 10-context-receivers-mirror-support]: 10-04: IrModuleExtractor reads IrParameterKind.Context into KFunctionDecl.contextParameters using the real IR name verbatim (no synthesis needed, unlike ExtensionReceiver's <this>); KotlinToScala3Mapper.mapFunction threads contextParams through the same PLAIN_IDENTIFIER/collision-refusal machinery every other parameter gets; the context+extension-receiver combination is mapped, not refused, per 10-02's GO verdict; a new IrProperty.hasContextParameters() filter skips a contextual property getter, confirmed live coverage (Kotlin 2.4.0 accepts a context parameter on a getter).
- [Phase 10-context-receivers-mirror-support]: 10-05: RuntimeBackingSpec.facadeForwarders() descriptor formula now prepends contextParams types ahead of receiverParam/params, matching kotlinc's measured erasure order; 10-RESEARCH.md Open Question 1 CONFIRMED (not falsified) -- the predicted one-line change was sufficient, verified by ContextParameterAcceptanceTest's real kotlinc-through-real-scalac-through-real-JVM execution on both matrix legs with zero NoSuchMethodError, no javap diagnosis needed; the context+extension-receiver combination executes correctly (MAPPED per 10-04), proven by real execution not just typechecking.

### Pending Todos

None yet.

### Blockers/Concerns

- Phase 3 is complete — 03-01..03-10 all executed and confirmed. TYPE-01..05 are all Complete in REQUIREMENTS.md as of
  03-10 (03-08 closed TYPE-02..05; 03-10 closed TYPE-01 with a real GradleRunner build on both matrix legs). Per 03-10's
  own `<output>` directive, run `/gsd:verify-work` against `03-VERIFICATION.md`'s five truths before formally closing
  the phase.
- Bookkeeping hazard confirmed real: every phase-3 PLAN.md (03-01..03-08) and 03-VERIFICATION.md was untracked in git
  until 2026-08-05 — earlier sessions committed only SUMMARY files. Verify `git status .planning/` is clean after any
  planning session.
- RESOLVED (2026-08-25): Phase 5 (Sealed Hierarchies) is COMPLETE. All 6 plans (05-01..05-06) executed.
  `SEALED-01`/`SEALED-02`/`SEALED-03` are `[x]` Complete in REQUIREMENTS.md as of 05-06 (see 05-06-SUMMARY.md)
  — real Kotlin `sealed interface`/`sealed class`/object-subtype/nested-hierarchy fixtures, compiled by a
  real kotlinc with the real Kettle plugin attached, into TASTY a real scalac 3.3.8/3.8.4 resolves,
  typechecks, and genuinely exhaustiveness-checks at every level, plus the full downstream gate green on both
  matrix legs. Recommended next step: re-run `/gsd:verify-work` (or a fresh phase-goal verifier) against
  Phase 5's own success criteria before formally advancing to Phase 6 (Extension Functions & Objects), the
  same discipline the Phase 4 gap-closure round established.
- Historical note (superseded by the RESOLVED entry above, kept for context): Phase 5 (Sealed Hierarchies)'s
  two-pass whole-module analysis design had no prior art for this exact cross-language combination —
  05-RESEARCH.md/05-01/05-02 addressed this directly: Kotlin's own K2 frontend
  (`FirSealedClassInheritorsProcessor`) already performs the whole-module two-pass analysis before
  `IrGenerationExtension.generate` runs, so Kettle simply reads `IrClass.sealedSubclasses` rather than
  building its own discovery pass — proven complete and order-independent by real multi-file kotlinc
  compilations in 05-02 and again, end-to-end, in 05-06.
- Phase 7 (Method-Body IR Translation): largest, least-scoped item in the whole feature set — likely needs its own
  scoping pass during planning to bound the realistic control-flow subset for v1
- Nullable-type target (`T | Null` vs plain type, FIDELITY-03 in v2) needs an explicit decision before any phase's
  mapping touches nullable types in practice
- RESOLVED (commit 2fc552d, prior session): kettle-compiler-plugin's IrModuleExtractor.kt isNullable compile break is
  fixed. `compileKotlin`/`compileTestKotlin` now succeed across every module — the full
  `:kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test` downstream gate is no longer blocked.
- RESOLVED (2026-08-20): the Phase 4 planning gap discovered during 04-07 execution (2026-08-17) is closed —
  04-09..04-13-PLAN.md now exist (`docs(phase-04)` commit `07d6c65`), a 5-plan gap-closure round for
  DATA-01/DATA-02 runtime backing. 04-09 (measurement-only), 04-10 (shared infrastructure), 04-11
  (case-class runtime backing), and 04-12 (enum runtime backing) are executed; only 04-13 remains.
- RESOLVED (2026-08-24): Phase 4's gap-closure round (04-09..04-13) is COMPLETE. `DATA-01`/`DATA-02` are `[x]`
  Complete in REQUIREMENTS.md as of 04-13 (see 04-13-SUMMARY.md) — a real Scala 3 consumer of `Point` and
  `Color`, compiled by real `scalac` against Kettle's real emitted output, EXECUTES correctly on a real JVM
  (`DataClassRuntimeRoundTripTest`/`EnumRuntimeRoundTripTest`), both matrix legs, plus the whole downstream
  gate and `:kettle-gradle-plugin:test`. **Recommended next step: re-run `/gsd:verify-work` (or a fresh
  phase-goal verifier) against `04-VERIFICATION.md`'s original two success criteria before formally closing
  Phase 4** — `04-VERIFICATION.md` predates the gap-closure round and its criteria should be re-checked
  against the now-complete state, not assumed satisfied purely because the two requirements are ticked.
- Historical note (superseded by the RESOLVED entry above, kept for context): the gap-closure round in
  progress (04-09..04-13) originally read "DATA-01/DATA-02 are still NOT closeable — do NOT let a
  verifier tick either requirement or the Phase 4 checkbox until 04-13 executes." 04-09 froze the measurement
  ground truth: `RuntimeContract.REQUIRED` (21 real-scalac-measured JVM members) and `RuntimeContract.missingFrom()`
  prove Kettle's emitted `Point$`/`Color$` are still 0-method, 0-field carriers today, exactly the defect
  `04-VERIFICATION.md` named in `KettleClassFileWriter.emptyClass()`. A real, reproducible instability was also
  found and documented (not fixed, out of 04-09's scope): `p match { case Point(x, y) => ... }` compiled against
  Kettle's current TASTY sometimes emits `_1()/_2()` calls and sometimes doesn't, across byte-identical repeated
  real-pipeline compiles — flagged for 04-11's attention once real method bodies land. 04-10 (2026-08-20) landed
  `JvmDescriptors`/`RuntimeBackingSpec` + `.kettle-backing` sidecar/`ClassFileEditor` as shared infrastructure —
  zero case-class/enum-specific bytecode generated yet. 04-11 (2026-08-20) drove `RuntimeContract.missingFrom()`
  down to exactly the 7 `kettle/sample/Color$`-owned entries: `CaseClassRuntimeBacking` gives `Point$`/`Point`
  real, executable JVM bytecode (proven by real reflective invocation through the real kotlinc + Kettle plugin
  pipeline, `DataClassRuntimeBackingTest`), and `RuntimeBackingPass` wires it into `TastyAttributionPass.run`
  ahead of TASTY attribution. The `_1`/`_2` pattern-match instability flagged above was NOT re-triggered or
  resolved by this — `_1`/`_2` are now real, correct methods, but `RuntimeContractGroundTruthTest`'s frozen
  contract (which already excludes them) still passes unchanged. 04-12 (2026-08-20) drove the remaining 7
  `Color$`-owned entries to empty using the identical infrastructure: `EnumRuntimeBacking` gives `Color$`/`Color`
  real, executable JVM bytecode (proven by real reflective invocation through the real kotlinc + Kettle plugin
  pipeline, `EnumRuntimeBackingTest`), and `RuntimeBackingPass`'s `ENUM` branch is now symmetric with
  `CASE_CLASS`. `RuntimeContract.missingFrom()` is now EMPTY for Point+Color compiled together — the whole gap
  `04-VERIFICATION.md` found is closed at the reflection-execution level. Only 04-13 (a real Scala 3 consumer
  compiled and executed against this output) may tick DATA-01/DATA-02. 04-13 has since executed (2026-08-24)
  and DATA-01/DATA-02 are now `[x]` Complete — see the RESOLVED entry above.

- Phase 6 (Extension Functions & Objects): 06-02 (KFunctionDecl.extensionReceiver / Scala3DefDef.receiverParam
  additive model fields) executed 2026-08-26 — see 06-02-SUMMARY.md. Both fields default to null and reuse
  their sibling value-parameter types verbatim; the whole five-module downstream gate
  (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test
  :kettle-gradle-plugin:test`) plus `:kettle-model:checkModelPurity` passed green with zero edits to any
  existing construction site. `EXT-01`/`EXT-02` deliberately remain `[ ]` Pending in REQUIREMENTS.md — only
  06-06 may close them. Ran in parallel (Wave 1, different files — this plan touches only `kettle-model`)
  alongside 06-01 (`kettle-tasty-emitter`/`kettle-compiler-plugin` test-only TASTY ground-truth measurement).
- 06-05 (`KotlinToScala3Mapper.mapFunction` threads the extension receiver) executed 2026-08-26 — see
  06-05-SUMMARY.md. `mapFunction` now threads `fn.extensionReceiver` into `Scala3DefDef.receiverParam` for
  all three routings (top-level `$package` facade, class member, object member) through the one shared
  mapping point, in exactly four edits with `Scala3TypeMapping.kt` staying a zero-line diff; generic
  (applied) receiver types and receiver/parameter name collisions are rejected via diagnostics, never
  exceptions; no grouping/dedup pass added, so two same-named extension functions on different receiver
  types survive mapping as independent sibling `Scala3DefDef`s (EXT-02's core requirement). `ExtensionMappingTest`
  (9 tests) is green alongside the whole `:kettle-mapper:test` module (83 tests). One test-design correction:
  the plan's literal collision-guard test described an input `KFunctionDecl`'s own 06-02 construction-time
  invariant already refuses to build, so the test was rewritten to pin that reality (`assertThrows` at the
  `KFunctionDecl` layer) rather than assert a no-op no-throw at the mapper against an unconstructable
  fixture; the mapper's own guard is kept as legitimate defense-in-depth. `EXT-01`/`EXT-02` deliberately
  remain `[ ]` Pending — only 06-06 may close them. Ran in parallel (Wave 2, `kettle-mapper` only) alongside
  06-03 (`kettle-tasty-emitter`) and 06-04 (`kettle-compiler-plugin`), both mid-execution in the same
  working tree; the full five-module downstream gate hit the same `java.io.EOFException` flake documented
  in 06-02-SUMMARY.md (concurrent Gradle daemon contention), while `:kettle-mapper:test` and
  `:kettle-model:test` both ran standalone and passed clean.
- 06-04 (`IrModuleExtractor.extractFunction` populates the extension receiver) executed 2026-08-26 — see
  06-04-SUMMARY.md. `extractFunction` reads the single `ExtensionReceiver`-kind `IrValueParameter` into
  `KFunctionDecl.extensionReceiver`; `skippedParameterKinds` now carries only `Context`; the new
  `receiverName()` helper implements the deterministic, collision-free, legal-Scala-identifier naming
  policy (Kotlin's raw `"<this>"` IR name is never a legal identifier, so it always falls back to
  `RECEIVER_BASE_NAME = "self"`, appending `_` as needed to avoid colliding with the function's own
  parameters). Proven through real kotlinc compilation for top-level, object-member and class-member
  extension functions alike; `DispatchReceiver` stays unconditionally ignored, already correct per 06-01's
  measurement. Whole `:kettle-compiler-plugin:test` module green (19 test classes, `PluginRegistrarTest`
  unedited); the full five-module downstream gate hit the same `java.io.EOFException`/harness-flake pattern
  documented in 06-02-SUMMARY.md (concurrent Gradle daemon contention from parallel 06-03/06-05
  executors), but every individual module's `build/test-results/test/*.xml` showed zero failures/errors
  across every attempt, and a standalone re-run of `:kettle-compiler-plugin:test` after the sibling
  processes finished reported `BUILD SUCCESSFUL`. `EXT-01`/`EXT-02` deliberately remain `[ ]` Pending —
  only 06-06 may close them. Ran in parallel (Wave 2, `kettle-compiler-plugin` only) alongside 06-03
  (`kettle-tasty-emitter`) and 06-05 (`kettle-mapper`), both mid-execution in the same working tree at
  start, both since landed (`ca2aad6`, `f44e1bc`) with zero file overlap confirmed via `git diff --stat`.
- 06-03 (`Scala3TreePickler.defDef()` extension-method pickling plus real-scalac shape acceptance) executed
  2026-08-26 — see 06-03-SUMMARY.md, resumed after a session-limit interruption that had left Task 1
  (`ca2aad6`) committed and Task 2's test file drafted but uncommitted/unverified. `defDef()` now writes
  `PARAM(receiver) [SPLITCLAUSE PARAM*|EMPTYCLAUSE] <returnType> EXTENSION` for an extension method, matching
  06-01's frozen `ExtensionGroundTruthTest` constants exactly; the receiver clause is computed before the own
  clause so its name interns first (mirroring the 03-03 intern-order lesson); `ClassPickler.kt` stayed a
  zero-line diff and `GOLDEN_BOX_ASTS`/`SOLO_PRE_ENUM_ASTS` stayed byte-identical, proving non-extension defs
  are unaffected. `ExtensionShapeAcceptanceTest` (5 tests, `kettle-tasty-emitter`) proved through real scalac
  on both matrix legs that a Kettle-emitted extension method resolves via dot-syntax (zero-arity and
  one-own-param), that the consumer never names the enclosing object (a true dot-syntax discriminator), that
  the untagged negative control (`BoxPlain.doubled`, same shape minus `receiverParam`) is genuinely rejected,
  and that two same-named extensions on different receivers resolve per the TRUE per-version-measured SIP-54
  capability (rejection on 3.3.8, success on 3.8.4) — the same measurement-wins idiom 06-01 already
  established, applied here rather than re-litigated. Draft test required zero changes once verified against
  real scalac. One Gradle test-results-writer harness flake (same class as 06-02/06-04's documented flake) hit
  the first full four-module downstream gate on the 3.3.8 leg; a standalone re-run of
  `:kettle-compiler-plugin:test` confirmed `BUILD SUCCESSFUL`. `EXT-01`/`EXT-02` deliberately remain `[ ]`
  Pending — only 06-06 may close them. Ran in parallel (Wave 2, `kettle-tasty-emitter` only) alongside 06-04
  (`kettle-compiler-plugin`) and 06-05 (`kettle-mapper`), both since landed with zero file overlap. Wave 2 of
  Phase 6 (06-03/06-04/06-05) is now fully complete.
- RESOLVED (2026-08-26, user decision): Phase 6 EXT-02's SIP-54 gap (see history below) is resolved WITHOUT bumping
  the project's documented 3.3.8 LTS floor. Decision: keep 3.3.8 as the floor; scope EXT-02's acceptance criteria to
  the "Next" leg only — i.e. the already-existing `-PscalaTestVersion=3.8.4` matrix leg, which already includes SIP-54
  (landed in 3.4.0). 06-06 should write `ExtensionAmbiguityAcceptanceTest` so it runs/asserts real multi-source
  ambiguity-free resolution ONLY on 3.8.4, and documents the 3.3.8-leg gap as an accepted, permanent limitation for
  EXT-02 specifically (not a regression, not silently skipped — explicitly noted). General configurability of the
  Scala/Kotlin versions Kettle builds/tests against (including symbolic `3.LTS`/`3.NEXT` channel aliases, which would
  let this gap resolve itself automatically once `3.LTS` naturally advances past 3.4.0) is deferred to a new Phase 9
  ("Configurable Scala & Kotlin Versions", appended to ROADMAP.md end-of-milestone, ordered after Phase 8) — not done
  now, not blocking Phase 6.
- RESOLVED (2026-08-26): Phase 6 (Extension Functions & Objects) is COMPLETE. All 6 plans (06-01..06-06)
  executed. 06-06 (`ExtensionAcceptanceTest`, `ExtensionAmbiguityAcceptanceTest`) closed `EXT-01`/`EXT-02` in
  REQUIREMENTS.md — real Kotlin top-level/object-member/class-member extension functions, compiled by a real
  kotlinc with the real Kettle plugin attached, into TASTY a real scalac 3.3.8/3.8.4 resolves via dot-syntax,
  with a genuine negative control (a plain, non-extension function) proving the emitted `EXTENSION` tag is
  load-bearing; two Kettle-emitted same-named extensions on different receiver types import together without
  ambiguity, per the RESOLVED SIP-54 scope decision below (asserted only on the 3.8.4 leg, with a documented
  — never silent — JUnit5 `Assumption` skip on 3.3.8). The full five-module downstream gate plus
  `checkModelPurity` was green on both matrix legs before either checkbox moved. One Rule-1 fixture
  correction: the plan's original `packageLevelFixture` (bare top-level same-named extension functions across
  two files, imported via a single wildcard `import`) does not resolve on ANY Scala 3 version — SIP-54's
  multi-source candidate gathering requires each candidate to come from an explicit import of a NAMED
  container, confirmed via an isolated pure-Scala reproduction; the fixture was redesigned to two per-file
  Kotlin objects with two explicit imports. See 06-06-SUMMARY.md for full detail. Zero production code
  touched by this plan.
  - Historical note (superseded by the RESOLVED entry above, kept for context): SIP-54 multi-source extension
    resolution is architecturally absent on the documented 3.3.8 LTS floor (landed only in Scala 3.4.0, confirmed via
    dotty git history, never backported to 3.3.x). EXT-02 as literally worded cannot be proven on both CI matrix legs
    until a decision is made: bump the minimum Scala 3 floor to >=3.4.0 for extension support, or scope EXT-02's
    acceptance to the 3.8.4 leg only. See 06-01-SUMMARY.md 'Next Phase Readiness' for full detail.

- 08-04 (the reusable "skip with warning, never abort" unsupported-feature registry) executed 2026-08-27 — see
  08-04-SUMMARY.md. `UnsupportedFeature`/`UnsupportedConstruct`/`KSourceLocation` now live in `kettle-model`
  (zero compiler dependencies, `checkModelPurity`-clean); all ~24 of `KotlinToScala3Mapper`'s free-text
  `diagnostics +=` refusal sites now route through `refuse(construct, kind, fullName, reason, location)`, with
  `MappedModule.diagnostics` becoming a computed, backward-compatible rendering of `unsupported`; real Kotlin IR
  source locations (`IrFile.fileEntry.getLineNumber(startOffset) + 1`, guarded against synthetic declarations'
  `UNDEFINED_OFFSET`) now populate every extracted declaration; `KettleTastyPipeline.Report` surfaces
  `unsupported`/`unsupportedByConstruct`, warning-only (zero `CompilerMessageSeverity.ERROR` occurrences).
  `CONTEXT_RECEIVER_OR_RAISE` is proven end-to-end as the concrete mechanism ARROW-02's "excluding Raise" rests
  on. Proven by `UnsupportedFeatureRegistryTest` (10 unit tests, kettle-mapper) and
  `UnsupportedFeatureSkipAcceptanceTest` (3 real-pipeline tests, both matrix legs, kettle-compiler-plugin — a
  module with one supported and one unsupported declaration compiles fully, emits usable TASTY for the
  supported one, and a real Scala 3 consumer under `-Werror` EXECUTES against it returning `"42"`). This
  closing session's own full downstream gate (`kettle-model:test kettle-mapper:test kettle-tasty-emitter:test
  kettle-compiler-plugin:test kettle-gradle-plugin:test`) confirmed `BUILD SUCCESSFUL` on both
  `-PscalaTestVersion=3.3.8` (4m 33s) and `=3.8.4` (3m 49s) with a real blocking wait for the actual exit
  output, 0 `FAILED` occurrences on either leg, after working around a transient Gradle build-cache/HTML-report
  corruption flake (`java.io.EOFException`/`KryoException: Buffer underflow` in
  `GenericHtmlTestReportGenerator`, resolved by clearing `build/test-results`/`build/reports` and re-running
  with `--no-build-cache`) — not a real test failure; see 08-04-SUMMARY.md's Issues Encountered for detail.
  `ARROW-02` deliberately remains `[ ]` Pending in REQUIREMENTS.md — only 08-11 may tick ARROW-01/02/03.
- RESOLVED (2026-08-27, plan revision): 08-07 (nested classes) hit its own autonomous:false CHECKPOINT before any task executed -- ARCHITECTURAL DECISION NEEDED. 08-03-SUMMARY.md's binding verdict for 08-07 is GO-WITH-CAVEAT: the nested-class TYPEDEF placement itself (inside the outer class's own TEMPLATE/.tasty file) is a clean, low-risk GO, but a CROSS-FILE reference to a class-nested type (needed by every @Child argument and every external signature reference to Either.Left/Ior.Both) requires a SELECTtpt type-projection pickler shape Kettle has never written and that 08-03 only partially measured (the @Child argument's non-back-referenced byte form is unmeasured -- only a SHAREDtype back-reference was observed in one fixture). 08-03-SUMMARY.md explicitly recommends 08-07 instead model Arrow-shaped nested case classes as members of the outer's COMPANION OBJECT (Scala3ObjectDef), reusing the already-proven ownerModuleTypeRef machinery, rather than building a brand-new, only-partially-measured SELECTtpt writer. 08-07-PLAN.md's own Task 2(b)/Task 3 text, however, describes implementing the class-body-nested model with a new ownerIsObject=false discriminator that would require exactly the SELECTtpt shape 08-03 warns against building blind -- a real conflict between the plan's literal task text and the ground-truth measurement it is supposed to obey. Adopting the companion-object model instead would change several of 08-07-PLAN.md's own must_haves/acceptance-criteria (nestedClasses would attach to Scala3ObjectDef, not Scala3ClassDef; the TEMPLATE that carries nested TYPEDEFs would be the companion's, not the outer class's) -- a scope change large enough, and specific enough to this plan's own must_haves, that it was escalated as a checkpoint rather than resolved unilaterally, per this plan's explicit autonomous:false design and the executing agent's own instructions to escalate when the gap is too large to fix silently. NO production code was touched; NO task was executed; NO commit was made. **Resolution applied 2026-08-27:** 08-07-PLAN.md was revised in place (frontmatter `files_modified`, `must_haves`, objective, `<interfaces>`, and Tasks 0-6) to implement the companion-object-member placement 08-03 recommends -- `Scala3ObjectDef.nestedClasses`/`nestedObjects` + `Scala3ClassDef.owner`, every reference via the existing `ownerModuleTypeRef` chain, no `ownerIsObject` discriminator, no `SELECTtpt` writer, zero new pickler node kinds (grep-asserted in the acceptance criteria of Tasks 1, 2 and 3). See the matching Decisions entry above for the full rationale and the two consequences the revision added (per-nested-class companion triples; mapper-synthesized outer companion). 08-07 is unblocked and ready to execute; it stays `autonomous: false` so this revision gets a lightweight human confirmation before Tasks 1-6 run.
- RESOLVED (2026-08-28): 08-10's own full-gate verification hit the same concurrent-gradle-build hazard 08-05-SUMMARY.md already documented -- a THIRD occurrence in this project. Running in parallel with 08-08 in the same (non-worktree) checkout, two of 08-10's full-gate attempts on the 3.3.8 leg failed: first with a genuine but out-of-scope failure (08-08's own in-flight ArrowOptionAcceptanceTest mid-fix), then with the exact NoSuchFileException on build/test-results/test/binary/in-progress-results-generic.bin signature of two concurrent Gradle builds writing to the same module's output directory (08-08 had started its own kettle-compiler-plugin:test run for Either/Ior acceptance while 08-10's gate was still running). Resolved by polling until 08-08 reached a fully idle, SUMMARY-committed state, clearing */build/test-results and */build/reports, and re-running solo with --no-build-cache -- both legs then passed cleanly. Standing lesson reinforced: no two full downstream gates should run concurrently against the same shared checkout, even when the two plans' own files_modified lists are disjoint, because the shared build/ output directories are not disjoint.
- 09-03: concurrent uncommitted FIDELITY-07 work-in-progress in the working tree (ArrowEitherAcceptanceTest.kt/ArrowExtensionFunctionAcceptanceTest.kt/Scala3TypeMapping.kt modified, new FunctionTypeAcceptanceTest.kt untracked) causes 11 :kettle-compiler-plugin:test failures on both matrix legs, unrelated to this plan -- see 09-03-SUMMARY.md Deviations and deferred-items.md

## Session Continuity

Last session: 2026-08-28T18:35:51.509Z
Resume file: None
Stopped at: Completed 10-05-PLAN.md
