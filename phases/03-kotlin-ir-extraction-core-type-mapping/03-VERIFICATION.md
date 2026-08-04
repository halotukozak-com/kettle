---
phase: 03-kotlin-ir-extraction-core-type-mapping
verified: 2026-08-04T16:48:01Z
status: gaps_found
score: 0/5 success criteria verified (all four executed plans individually green, but none close the phase goal)
gaps:
  - truth: "Running a Gradle build on a Kotlin module with the plugin applied produces a .tasty file alongside the normal .class output"
    status: failed
    reason: >
      kettle-gradle-plugin has no implementation at all — src/main/kotlin/dev/kettle/gradle/ contains only
      a .gitkeep. No Gradle plugin class, no task registers the Kettle compiler plugin or an output
      directory. Separately, KettleIrGenerationExtension.generate() calls
      onModuleExtracted(IrModuleExtractor().extract(moduleFragment)) where onModuleExtracted defaults to a
      no-op `{}` lambda — the extracted KModule is discarded, not mapped or emitted. No code path anywhere
      in the repo converts a KModule into bytes and writes them to a .tasty file. grep confirms
      Scala3TreePickler (the only .tasty-producing pickler) is invoked exclusively from
      kettle-tasty-emitter's own test sources — never from kettle-compiler-plugin, kettle-mapper, or
      kettle-gradle-plugin main code.
    artifacts:
      - path: "kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/.gitkeep"
        issue: "Module is an empty stub — no plugin class, no task, no wiring to kotlinc plugin options"
      - path: "kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleIrGenerationExtension.kt"
        issue: "onModuleExtracted defaults to {} (no-op); nothing consumes the extracted KModule for real emission"
    missing:
      - "A Gradle plugin (03-07) that applies the Kotlin compiler plugin by Maven coordinate and configures a .tasty output directory alongside .class output"
      - "A wired consumer (03-07/03-08) that takes IrModuleExtractor's KModule, runs it through the (currently nonexistent) mapper and Scala3TreePickler, and writes the result to disk during a real Gradle build"

  - truth: "A Kotlin class/interface with inheritance appears in emitted TASTY with correct supertype linkage, consumable from Scala 3"
    status: partial
    reason: >
      Only fixture-level evidence exists. Scala3TreePickler correctly pickles hand-built Scala3ClassDef
      trees and ClassShapeAcceptanceTest proves real scalac 3.3.8/3.8.4 accept the output — but nothing
      converts a real Kotlin-derived KClassDecl (produced by IrModuleExtractor from actual Kotlin source)
      into a Scala3ClassDef. kettle-mapper/src/main/kotlin/dev/kettle/mapper/ contains only a .gitkeep.
      The truth as stated in ROADMAP.md is about Kotlin source becoming TASTY, not about a hand-built
      tree becoming TASTY.
    artifacts:
      - path: "kettle-mapper/src/main/kotlin/dev/kettle/mapper/.gitkeep"
        issue: "Module is an empty stub — no KModule -> Scala3Tree mapping code exists"
    missing:
      - "Mapper (referenced in-repo as 03-05/03-06) implementing KModule/KClassDecl -> Scala3SourceUnit/Scala3ClassDef for inheritance"

  - truth: "A Kotlin generic class with in/out variance appears with matching -/+ variance in emitted TASTY"
    status: partial
    reason: >
      Same root cause as the inheritance criterion: IrModuleExtractor correctly captures KVariance.IN/OUT
      from real Kotlin IR (IrModuleExtractorTest), and Scala3TreePickler correctly pickles
      Scala3Variance.COVARIANT/CONTRAVARIANT into TASTY (Scala3TreePickler tests +
      ClassShapeAcceptanceTest's real-compiler variance matrix) — but the two are never connected. No
      mapper exists to turn KVariance into Scala3Variance for a real Kotlin generic class.
    artifacts:
      - path: "kettle-mapper/src/main/kotlin/dev/kettle/mapper/.gitkeep"
        issue: "Module is an empty stub — no KVariance -> Scala3Variance mapping exists"
    missing:
      - "Mapper logic translating KTypeParam/KVariance into Scala3TypeParam/Scala3Variance"

  - truth: "A top-level Kotlin function/property is callable from Scala 3 without an exposed wrapper class"
    status: failed
    reason: >
      Beyond the missing mapper and Gradle wiring, the pickler itself does not yet support this case:
      Scala3TreePickler.pickle() only handles the class half of the model (pickleClass); it does not
      pickle a $package-facade unit for top-level defs, and there is no dedicated test proving that path.
      IrModuleExtractor does read top-level declarations directly off IrFile.declarations
      (IrModuleExtractorTest), but nothing downstream turns that into a $package-facade Scala3SourceUnit
      or pickles/emits it.
    artifacts:
      - path: "kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt"
        issue: "pickle() requires unit.objectDef == null and only implements pickleClass — no top-level-facade/$package emission path exists yet"
      - path: "kettle-mapper/src/main/kotlin/dev/kettle/mapper/.gitkeep"
        issue: "No mapping from KFileDecl top-level functions/properties to a $package-facade Scala3SourceUnit"
    missing:
      - "Pickler support for the $package top-level facade (still referenced as a later 03-05/03-06 scope item)"
      - "Mapper support for top-level KFunctionDecl/KPropertyDecl -> facade shape"
      - "Gradle wiring end to end so the result is callable from a real Scala 3 consumer"

  - truth: "A Kotlin object/companion object appears as a Scala object with correct companion linkage"
    status: failed
    reason: >
      Scala3TreePickler.pickle() explicitly asserts `require(unit.objectDef == null)` — it actively
      rejects any Scala3SourceUnit carrying an object/companion definition. Scala3ObjectDef exists in the
      kettle-model shape (Scala3Tree.kt) but has no pickling implementation at all. IrModuleExtractor does
      capture isCompanion/OBJECT kind from real Kotlin IR (IrModuleExtractorTest), but there is no mapper
      and no pickler path from there to a Scala object/companion `.tasty`.
    artifacts:
      - path: "kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt"
        issue: "require(unit.objectDef == null) — object/companion pickling is not implemented"
      - path: "kettle-mapper/src/main/kotlin/dev/kettle/mapper/.gitkeep"
        issue: "No mapping from KClassDecl(OBJECT)/isCompanion to Scala3ObjectDef"
    missing:
      - "Scala3TreePickler support for Scala3ObjectDef / companion linkage (still unimplemented, currently guarded against)"
      - "Mapper support for KClassDecl(OBJECT, isCompanion) -> Scala3ObjectDef"
---

# Phase 3: Kotlin IR Extraction & Core Type Mapping Verification Report

**Phase Goal:** The full pipeline — Kotlin compiler plugin, IR extraction, mapper, emitter, Gradle wiring — works end-to-end for the cleanest, most mechanical Kotlin constructs.
**Verified:** 2026-08-04T16:48:01Z
**Status:** gaps_found
**Re-verification:** No — initial verification

## Goal Achievement

The phase's own plans are candid about this before verification even starts: every one of 03-01
through 03-04's `<objective>` blocks states outright that it **contributes to** TYPE-01..05 but
**closes none of them**, and each explicitly instructs "leave unchecked in REQUIREMENTS.md." STATE.md
and 03-04-SUMMARY.md independently confirm the same gap. This verification confirms those self-reports
are accurate against the actual codebase — the gap is real, not just documented pessimism.

### Observable Truths (ROADMAP Success Criteria)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | Gradle build with plugin applied produces `.tasty` alongside `.class` | ✗ FAILED | `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/` contains only `.gitkeep`; `KettleIrGenerationExtension.onModuleExtracted` defaults to no-op `{}`; no code anywhere invokes `Scala3TreePickler` outside test sources |
| 2 | Kotlin class/interface with inheritance appears in emitted TASTY, consumable from Scala 3 | ✗ PARTIAL (fixture-only) | `ClassShapeAcceptanceTest` proves the pickler+real-scalac path for **hand-built** `Scala3ClassDef`; `kettle-mapper` is an empty stub, so no real Kotlin source ever reaches that pickler |
| 3 | Generic class with `in`/`out` variance appears with matching `-`/`+` | ✗ PARTIAL (fixture-only) | `IrModuleExtractorTest` proves extraction of `KVariance`; `Scala3TreePicklerTest`/`ClassShapeAcceptanceTest` prove pickling of `Scala3Variance` from hand-built trees; nothing bridges the two |
| 4 | Top-level Kotlin function/property callable from Scala 3 without wrapper | ✗ FAILED | `IrModuleExtractor` reads top-level decls; no mapper, and `Scala3TreePickler` has no `$package`-facade pickling path at all |
| 5 | Kotlin object/companion appears as Scala object with companion linkage | ✗ FAILED | `Scala3TreePickler.pickle()` contains `require(unit.objectDef == null)` — object/companion pickling is explicitly unimplemented; no mapper exists to reach it anyway |

**Score:** 0/5 truths verified (2/5 have partial, fixture-level evidence one layer removed from the real pipeline; 3/5 have no path at all, even for fixtures)

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-tasty-emitter/.../AstDecoder.kt` | Grammar-driven ASTs decoder (03-01) | ✓ VERIFIED | Exists, exported, used by `Scala3ShapeGroundTruthTest`/`Scala3TreePicklerTest` |
| `kettle-tasty-emitter/.../Scala3ShapeGroundTruthTest.kt` | Six locked scalac shapes (03-01) | ✓ VERIFIED | Present, `:kettle-tasty-emitter:test` green |
| `kettle-tasty-emitter/.../NameTableWriter.kt` (objectClass/signedRef) | 03-01 additive API | ✓ VERIFIED | `fun objectClass`/`fun signedRef` present, additive only |
| `kettle-model/.../KotlinDecls.kt` | Kotlin-neutral intermediate model (03-02) | ✓ VERIFIED | 174 lines, exports match, `:kettle-model:test` green |
| `kettle-model/.../Scala3Tree.kt` | Target-shaped Scala 3 tree model (03-02) | ✓ VERIFIED | 206 lines, exports match |
| `kettle-tasty-emitter/.../Scala3TreePickler.kt` | Class-half pickler (03-03) | ✓ VERIFIED (scoped) / ✗ INCOMPLETE for phase goal | 244 lines, class/trait/generics pickling works and is tested; **explicitly rejects `objectDef`, no top-level-facade support** |
| `kettle-tasty-emitter/.../ClassShapeAcceptanceTest.kt` | Real-scalac round trip evidence (03-03) | ✓ VERIFIED (scoped) | Present, exercises hand-built trees only |
| `kettle-compiler-plugin/.../KettlePluginRegistrar.kt` | CompilerPluginRegistrar (03-04) | ✓ VERIFIED | 33 lines, registers `KettleIrGenerationExtension` |
| `kettle-compiler-plugin/.../ir/IrModuleExtractor.kt` | `IrModuleFragment -> KModule` (03-04) | ✓ VERIFIED | 231 lines, `IrModuleExtractorTest` green, no Kotlin-compiler type leaks confirmed by model purity guard |
| `kettle-compiler-plugin/.../KettleIrGenerationExtension.kt` | Plugin hook (03-04) | ✓ VERIFIED (scoped) / ⚠️ ORPHANED for phase goal | Real hook fires exactly once per module (tested), but `onModuleExtracted` result is discarded by default — nothing wires it to emission |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/` | `KModule -> Scala3Tree` mapper | ✗ MISSING | Directory contains only `.gitkeep`; no plan for this exists yet (referenced as "03-05/03-06" in comments) |
| `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/` | Gradle wiring producing `.tasty` in a real build | ✗ MISSING | Directory contains only `.gitkeep`; no plan for this exists yet (referenced as "03-07/03-08" in comments) |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `Scala3TreePickler.kt` | `dev.kettle.model.scala3.Scala3SourceUnit` | `pickle(unit)` | ✓ WIRED (class half only) | Consumes the model correctly for `classDef`; `require`s `objectDef == null` |
| `Scala3TreePickler.kt` | `NameTableWriter` | `names.signedRef`/`utf8`/`qualified` | ✓ WIRED | Confirmed in source |
| `IrModuleExtractor.kt` | `dev.kettle.model.intermediate.KModule` | `extract(moduleFragment)` | ✓ WIRED | Confirmed, tested with real kctfork-driven kotlinc |
| `KettlePluginRegistrar.kt` | `IrGenerationExtension` | `ExtensionStorage.registerExtension` | ✓ WIRED | Confirmed, `KettleCompilation`-based test proves it fires once per module |
| `KettleIrGenerationExtension.kt` | `IrModuleExtractor` | direct call | ✓ WIRED | `IrModuleExtractor().extract(moduleFragment)` called every time |
| **`IrModuleExtractor` output (`KModule`)** | **`Scala3TreePickler` input (`Scala3SourceUnit`)** | **mapper** | **✗ NOT WIRED — mapper does not exist** | No file anywhere converts `KModule`/`KClassDecl` to `Scala3SourceUnit`/`Scala3ClassDef` |
| **`Scala3TreePickler` output (ASTs bytes)** | **on-disk `.tasty` file during a Gradle build** | **Gradle plugin / task** | **✗ NOT WIRED — kettle-gradle-plugin does not exist** | `kettle-gradle-plugin` has zero implementation; no task calls `TastyFileWriter`/`Scala3TreePickler` outside test code |
| `KettleIrGenerationExtension.onModuleExtracted` | real emission pipeline | intended integration seam | ✗ NOT WIRED | Default no-op `{}`; only test code supplies a non-trivial lambda |

This is the crux of the phase's incompleteness: every individual segment of the pipeline
(plugin hook → extractor → intermediate model; pickler → NameTableWriter → TASTY bytes → real-scalac
acceptance) is independently proven and tested. The two links that would join them into one
"Kotlin source in, `.tasty` file out during a real Gradle build" pipeline — **the mapper** and
**the Gradle wiring** — do not exist as code anywhere in the repository.

### Requirements Coverage

| Requirement | Source Plan(s) | Description | Status | Evidence |
|---|---|---|---|---|
| TYPE-01 | 03-04 (declared), also touches 03-01..03 | Plugin hooks `IrGenerationExtension` and emits `.tasty` alongside `.class` in a Gradle build | ✗ BLOCKED | In-process half done (hook fires, extraction works); Gradle/`.tasty`-emission half entirely missing |
| TYPE-02 | 03-01, 03-02, 03-03, 03-04 | Generated TASTY represents classes/interfaces/inheritance | ✗ BLOCKED | Fixture-level pickler evidence only; no mapper bridges real Kotlin IR to the pickler |
| TYPE-03 | 03-01, 03-02, 03-03, 03-04 | Generated TASTY represents generics with correct variance | ✗ BLOCKED | Same as TYPE-02 — extraction and pickling both individually proven, not connected |
| TYPE-04 | 03-02, 03-04 | Generated TASTY represents top-level functions/properties without wrapper | ✗ BLOCKED | No mapper, and pickler itself has no `$package`-facade implementation yet |
| TYPE-05 | 03-02, 03-04 | Generated TASTY represents objects/companions as Scala objects with companion linkage | ✗ BLOCKED | Pickler explicitly `require`s no object/companion input; unimplemented |

REQUIREMENTS.md independently confirms all five are still `[ ]` Pending (checked directly against the
file, not inferred from plans) — matching what every plan's own objective says. No orphaned
requirements: TYPE-01 through TYPE-05 all appear in at least one of the four plans' `requirements`
frontmatter, and REQUIREMENTS.md maps all five to Phase 3 with no additional IDs left unclaimed.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|---|---|---|---|---|
| `kettle-compiler-plugin/.../KettleIrGenerationExtension.kt` | 20 | `onModuleExtracted: (KModule) -> Unit = {}` (no-op default) | 🛑 Blocker (for phase goal, not for 03-04's own scope) | This is the single point where the pipeline is designed to be completed later; today it silently discards every extracted module in a real build |
| `kettle-tasty-emitter/.../Scala3TreePickler.kt` | 33 | `require(unit.objectDef == null)` | 🛑 Blocker (for TYPE-05) | Object/companion pickling is a documented not-yet-implemented path, guarded rather than silently wrong — good defensive design, but confirms the gap |
| `kettle-mapper/`, `kettle-gradle-plugin/` | — | Modules contain only `.gitkeep` | 🛑 Blocker (for TYPE-01/02/03/04/05 and phase Success Criteria 1-5) | No code exists to close any of the five requirements end-to-end |

No stray `TODO`/`FIXME`/placeholder-string anti-patterns were found inside any file actually delivered
by 03-01..03-04 (`IrModuleExtractor.kt`, `KotlinDecls.kt`, `Scala3Tree.kt`, `Scala3TreePickler.kt`,
`KettlePluginRegistrar.kt`, `KettleCommandLineProcessor.kt`) — the one "placeholder" grep hit is an
explanatory code comment about Kotlin IR's implicit `Any` supertype, not a stub marker. All four
plans' own scoped test suites (`:kettle-model:test`, `:kettle-compiler-plugin:test`,
`:kettle-tasty-emitter:test`) pass cleanly (`-PscalaTestVersion=3.3.8`, exit 0, no failures).

### Human Verification Required

None. The gap is structural and fully verifiable by static inspection: the mapper and Gradle-plugin
modules contain no source files, and `grep` confirms no code path outside test sources ever invokes
`Scala3TreePickler` or writes a `.tasty` file. No amount of manual/visual testing changes this
conclusion — there is nothing to run end-to-end yet.

### Gaps Summary

Phase 3 has NOT achieved its goal. Four plans (03-01 through 03-04) executed cleanly and each is
individually correct and well-tested within its own explicitly-scoped boundary — every one of their
own `<objective>` blocks says so and this verification confirms it against the code, not just the
prose. But the phase goal requires "the full pipeline ... works end-to-end," and two entire pipeline
stages have zero implementation:

1. **The mapper** (`kettle-mapper`, referenced in code comments as future plans "03-05/03-06") — needed
   to turn `IrModuleExtractor`'s `KModule` output into the `Scala3Tree` shapes `Scala3TreePickler`
   consumes. Without it, no real Kotlin source can ever reach the pickler.
2. **The Gradle wiring** (`kettle-gradle-plugin`, referenced as future plans "03-07/03-08") — needed to
   apply the compiler plugin during a real build and write the pickled bytes to a `.tasty` file next to
   `.class` output. Without it, Success Criterion 1 — the most basic observable outcome of this phase —
   cannot be true under any circumstances, regardless of how good the mapper eventually is.

Additionally, `Scala3TreePickler` itself only implements the class/trait/generics half of the target
model (`pickleClass`); it explicitly refuses `Scala3ObjectDef` input (`require(unit.objectDef == null)`)
and has no `$package` top-level-facade path. So even once a mapper exists, Success Criteria 4 and 5
(top-level defs, objects/companions) need pickler work that also hasn't been written yet — this is a
third gap, currently folded into the same "not yet planned" bucket as the mapper in the executors'
own notes but worth calling out separately since it blocks 2 of the 5 success criteria even if a
mapper were dropped in today.

REQUIREMENTS.md already correctly shows all five TYPE-01..05 requirements as Pending — this matches
the codebase exactly. No requirements bookkeeping bug was found here (all four plans' `requirements`
frontmatter fields correctly list only what they contribute to, and none of them prematurely marked
anything complete).

Recommended next step: re-plan Phase 3 to add the mapper plan(s) and the Gradle-wiring plan(s) referenced
throughout 03-02/03-03/03-04's own documentation before attempting to close this phase.

---

_Verified: 2026-08-04T16:48:01Z_
_Verifier: Claude (gsd-verifier)_
