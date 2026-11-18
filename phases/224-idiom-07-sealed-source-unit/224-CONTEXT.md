# Phase 224: Sealed Source Unit - Context

**Gathered:** 2026-11-18 (planning only; nothing executed)
**Requirements:** IDIOM-07 (named in the roadmap entry; not yet listed in REQUIREMENTS.md, add it when the phase starts)
**Depends on:** Phase 203 (see "Ordering" below)

## Goal

`Scala3SourceUnit` stops being a data class with two nullable parts and a runtime `require`. It becomes a sealed interface with one variant per valid shape, so the `requireNotNull`/`checkNotNull`/`!!` calls that unwrap the unit's `objectDef` disappear from production code and the "neither a class nor an object" state cannot be constructed.

## Decisions already made

- User decision 2026-11-17: own phase, after file splits (merged) and phase 203, before explicit API mode.
- Standing rules: plain idiomatic Kotlin, few comments, test-first, one pull request per plan, CI-only checks (no full local suites; compile checks only), pathspec commits, nothing that identifies the planning (phase, plan, requirement ids) in code, commit messages, PR titles or PR bodies. Merge conflicts are cheap, but this phase still follows the strict number order below because it shares files with 203.
- Skills: kotlin-invariant-sealed-hierarchy (split mutually exclusive nullable fields into variants; keep shared fields flat; keep `require` for orthogonal checks), kettle-measurement-first-planning (counts below are measured, re-measure at start).

## Measured starting facts (origin/main f6c5afebb, 2026-11-18, detached worktree, removed afterwards)

Declaration: `kettle-model/src/main/kotlin/halotukozak/kettle/model/scala3/Scala3TreeClasses.kt:297`, a `data class Scala3SourceUnit(packageName: NonEmptyString?, rootName, classDef: Scala3ClassDef? = null, objectDef: Scala3ObjectDef? = null)`. Its `init` has one cross-field `require(classDef != null || objectDef != null)` plus two orthogonal name/package matches (`classDef` and `objectDef` must equal `rootName` and `packageName`; these stay). Derived members: `tastyPath`, `classPath`, `moduleClassPath: String?` (objectDef-derived), `fullName`.

Files that mention the type: 65 `.kt` files, 0 in other languages. Production (9 files): `CompanionSynthesis`, `KotlinToScala3Mapper` (only `MappedUnit(val unit: Scala3SourceUnit, ...)`), `ModuleMapping`, `NestedClassRouting` (kettle-mapper); `Scala3TastyEmitter`, `Scala3TreePickler`, `Scala3MemberPickler` (KDoc only), `RuntimeBackingSpecBuilders.kt` (kettle-tasty-emitter); the declaration. The other `RuntimeBackingSpecBuilders*` files (`Facade`, `Forwarders`, `Nested`) do not mention the unit. Tests (56 files): kettle-tasty-emitter 45, kettle-mapper 6, kettle-compiler-plugin 3 (KDoc only), kettle-model 1, kettle-testkit 1 (comment only). No other module (consumer, plugins, cli) uses it in `src/main`.

Constructions (`Scala3SourceUnit(`): 5 in main = 1 declaration + 4 production calls (`CompanionSynthesis:79` class+object, `ModuleMapping:401` object only, `NestedClassRouting:126` object only, `NestedClassRouting:138` class + nullable companion). Tests: 218 (kettle-model 10, kettle-tasty-emitter 208 = 187 in the package root + 16 `classfile/` + 5 `pickle/`; kettle-mapper, kettle-compiler-plugin and kettle-testkit tests construct none, they only read units produced by the mapper). Shapes among the 218, parsed with a balanced-parenthesis script (positional and named arguments): 99 class only, 78 object only, 40 class and object, 1 uses a variable for both (check by hand). Largest files: `RuntimeBackingSpecTest` 47, `Scala3TreePicklerTest` 41, `AbstractFlagGroundTruthTest` 13, `NestedSealedExhaustivenessAcceptanceTest` 11, 10 in `Scala3TreeTest`.

Whole-object `.copy(` on a unit: 3 sites, all in `ModuleMapping` (`unit.copy(objectDef = ...)` at lines 89 and 350, `targetUnit.copy(objectDef = ...)` at 325). Each replaces only `objectDef`, so the skill's flat-fields-plus-variant-owned-fields route works without a generic copy. `MappedUnit.copy(unit = ...)` is a different type and stays.

Unwrap sites of the unit's `objectDef` in production: 6.
- `ModuleMapping.kt:81` `checkNotNull(unit.objectDef)` in `objectDefAt`, `:240` `checkNotNull(unit.objectDef)` after `isFacadeUnit`, `:311` `checkNotNull(targetUnit.objectDef)` after a `companionIndex` lookup.
- `Scala3TastyEmitter.kt:99` `requireNotNull(unit.objectDef)` under `unit.moduleClassPath?.let`.
- `RuntimeBackingSpecBuilders.kt:73` `objectDef!!` (class-less branch) and `:117` `requireNotNull(objectDef)` (enum root branch).

Reads of the unit's parts in production: `ModuleMapping` 10, `RuntimeBackingSpecBuilders` 2, `Scala3TreePickler` 2 (`?.let`, no unwrap), `Scala3TastyEmitter` 2. Read points in tests: 421 lines read `.classDef`/`.objectDef` on a unit (163 of them already unwrap with `shouldNotBeNull()` or `!!`); they stay compiling when the base type keeps nullable accessors (design below), so they are not migrated.

## Roadmap claims that did not hold

- "about 2750 constructions in tests": wrong. The real figure is 218 test constructions (plus 4 production), and 56 test files. 2750 is not reproducible by any grep of `Scala3SourceUnit(`, `classDef =` or `objectDef =` on this tree.
- "so `RuntimeBackingSpec` needs no `requireNotNull`": the claim is right about where the unwraps are but names the wrong file. `RuntimeBackingSpec.kt`, `RuntimeBackingSpecCodec*.kt` and the `Facade`/`Forwarders`/`Nested` builders have no unwrap of the unit. The two unit unwraps are in `RuntimeBackingSpecBuilders.kt` (`!!` at 73, `requireNotNull` at 117). Four more unit unwraps sit outside the spec family (3 in `ModuleMapping`, 1 in `Scala3TastyEmitter`), so the phase removes six, not two.
- "check conflicts with Phase 151 first": checked. Phase 151 is closed (partial, 2026-11-17) and has no plan without a summary, so no open work in the phase touches these files. The real conflict partner is phase 203 (below).

## Design (recommended; decided here so the plans are deterministic)

`sealed interface Scala3SourceUnit` with shared members flat on the interface: `packageName`, `rootName`, `fullName`, `tastyPath`, `classPath`, plus nullable views `classDef: Scala3ClassDef?`, `objectDef: Scala3ObjectDef?` and `moduleClassPath: String?`. Three variants as top-level `data class`es next to it, validating name and package in `init` (orthogonal checks stay): `Scala3ClassUnit(packageName, rootName, classDef)`, `Scala3ObjectUnit(packageName, rootName, objectDef)`, `Scala3ClassAndObjectUnit(packageName, rootName, classDef, objectDef)`. Each variant overrides the views with the narrowest type (for example `Scala3ObjectUnit.objectDef: Scala3ObjectDef` and `classDef: Nothing?`). Result: a `when (unit)` branch or an `is` smart cast gives a non-null part with no assertion, and every existing read of `unit.classDef`/`unit.objectDef` on the base type keeps compiling. The "neither" state has no variant, so its `require` is deleted, and no test for its absence is written.

The mapper already computes this split (`ClassWithCompanion(classDef, objectDef?)` in `NestedClassRouting`, `EnumDecls(classDef, objectDef)` in `CompanionSynthesis`), so the production constructors choose a variant with one `if`/`when` where they now pass a nullable.

Enum root: `RuntimeBackingSpecBuilders.kt:117` unwraps because an enum root "always has a companion". The type system can say that only through the variant (`Scala3ClassAndObjectUnit`), but `Scala3TreePicklerTest` builds enum roots as class-only units (it pickles them without a companion), so `Scala3ClassUnit` must accept an enum root and no `require` can forbid it. Decision: the enum branch of `allFor` applies to `Scala3ClassAndObjectUnit` only; a class-only unit holding an enum root takes the plain-class path. The mapper never produces that shape (`mapEnumClass` always builds a pair), so no emitted output changes. The plan that makes this change measures it first (RED test on the real mapper output for an enum, plus the existing `EnumShapeAcceptanceTest`) and records that the only changed behaviour is an input the mapper cannot produce, previously an exception.

ModuleMapping: the three `checkNotNull` sites re-read a unit by index after earlier edits, so a captured smart cast would be stale. Task text in plan 01 gives the approach (typed local lists of the variant, or `is`-narrowing inside the same expression); if a site still needs a cast after the rewrite, the plan records it as a named residual in its summary instead of hiding it behind a new helper.

Transitional factory: while the 218 test constructions are migrated across several pull requests, the interface carries a companion `operator fun invoke(packageName, rootName, classDef, objectDef)` that picks the variant (and fails on neither, the current behaviour). It is added in plan 01 and deleted in plan 05, after which no non-variant construction remains. This lets every plan compile and pass on its own.

## Proof used by every plan (behaviour preserving)

- (P1) Emitted bytes unchanged: the pickler stability tests (`OwnerChainPickleStabilityTest`, `Scala3TreePicklerTest`, the sealed/enum/object shape acceptance tests) and the sidecar text tests stay green and unedited apart from construction syntax.
- (P2) Test counts: per module, the number of tests and the pass set before and after are identical (no test deleted or added by migration; plans 01 and 02 add the few new tests named in them).
- (P3) The public model API change is the intended one and nothing else: `javap -public` on `Scala3SourceUnit` and the three variants is recorded in the summary; every other model class listing is identical.
- (P4) CI green on the pull request; no full local suites.

## Ordering and waiting

Phase 203 plans (as of today: 203-01 and 203-02 are the first wave, 203-02 delivered; 203-03, 203-03b, 203-03c, 203-04a, 203-04 and 203-05 are open) touch the same files:
- 203-03: `kettle-model/**`, `kettle-mapper/**`, `RuntimeBackingSpecBuilders*.kt` read points, `kettle-*/src/test/**`. Overlaps plan 224-01 and 224-02 (hard).
- 203-03b: `RuntimeBackingSpec*`, `RuntimeBackingSpecBuilders*.kt`, tests of the spec family. Overlaps 224-02 and the `RuntimeBackingSpecTest` part of 224-04 (hard).
- 203-03c, 203-04a: the other RuntimeBacking passes and their tests (`kettle-*/src/test/**` and emitter `classfile/`). Overlap the `classfile/` test files in 224-04.
- 203-04: `kettle-tasty-emitter/src/main/**/*.kt` (includes `Scala3TastyEmitter`, `Scala3TreePickler`) and all test sources. Overlaps 224-02, 224-03, 224-04.
- 203-05: test sources by glob only.

Decision: phase 224 does not start until 203-03, 203-03b, 203-03c, 203-04a and 203-04 are merged, and by the strict number-order rule of the milestone (and the user's order) it starts after 203-05 is merged too. The one exception that would allow an earlier start (224-01 right after 203-03) is rejected: 224-01 and 224-02 would then both have to be rebased over the 203-03b and 203-04 value-class rewrites of the builders and the pickler. Phase 204's `explicitApi()` plan (204-03) comes after this phase, because it changes visibility of the new sealed types. Re-measure every count in this file on the then-current main before plan 01 starts (value-class rewrites may change test construction text but not their count).

## Out of scope

- Narrowing the 163 test `shouldNotBeNull()`/`!!` reads (they stay valid; they are assertions about mapper output).
- Any behaviour change besides the enum-in-class-only path described above.
- Sealing other model types (candidates stay in the backlog: `unrepresentableConstruct`/`unrepresentableReason`, "nested implies owner non-null").
- Explicit API mode (phase 204).
