# Phase 114: Early Low-Risk Deduplication - Research

**Researched:** 2026-11-04
**Domain:** Kotlin monorepo (Gradle multi-module) internal refactor — constant/function dedup across modules, test-harness dedup
**Confidence:** HIGH (all three findings re-verified against current file contents, not just the audit's cached line numbers; one real discrepancy between the audit and the current code was found and is called out below)

## Summary

This phase is a pure, zero-behavior-change dedup of three independent, small findings from
`.planning/research/v2.10-cleanup-audit.md`. Two of the three (DEDUP-01, DEDUP-02) are mechanical and
confirmed straightforward. The third (DEDUP-05) is mechanical in volume (30 call sites) but has a real
architectural wrinkle: `kettle-testkit`'s own `build.gradle.kts` records an explicit, deliberate rule that
its **main** source set must stay decoupled from `kettle-consumer` (the module that owns the production
`DerivedJarAssembler`) — only `kettle-testkit`'s **test** source set may depend on `kettle-consumer`. A naive
shared helper placed in `kettle-testkit/src/main` that mentions `DerivedJarAssembler.DerivedJar` by name
would violate that standing invariant. Section "DEDUP-05" below gives a design (a generic helper) that
avoids this.

Also important: re-reading the current code found that the audit's DEDUP-02 claim ("the two bodies differ
only in exactly where the `Name(...)` wrapping happens... genuinely mergeable") is **not fully accurate**.
`MetadataClassExtractor.splitClassName` and `MetadataTypeMapperImpl.splitClassName` have a genuine, documented,
intentional semantic difference (one strips a nested class's simple name down to its bare form, the other
keeps it dot-qualified) — see "DEDUP-02" below for the exact divergence and a design that reconciles it
without behavior change.

**Primary recommendation:** DEDUP-01 — move `OUTER_BASE_NAME` + `outerParamName`/`freshName` verbatim into a
new small file in `kettle-util`. DEDUP-02 — merge into ONE function (the more general, dot-qualified one,
already in `MetadataTypeMapperImpl.kt`) and have `MetadataClassExtractor`'s one call site apply its own extra
`Name.substringAfterLast('.')` post-processing step, preserving today's different outputs exactly. DEDUP-05 —
add a generic (type-parameterized) `deriveWithEvidence`-style helper to `kettle-testkit/src/main`, so it never
names `DerivedJarAssembler` concretely and the main-source-set decoupling rule survives; each of the 30 call
sites keeps its own one-line `derive(tmp)` body (the part that genuinely varies: jar/path literals) but drops
its hand-rolled `runCatching`/report-building/evidence-recording boilerplate.

## User Constraints

No `114-CONTEXT.md` exists for this phase (no `/gsd:discuss-phase` was run). The constraints below come from
`REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` directly.

### Locked Decisions
- Zero behavior change anywhere in this phase — proven via real before/after test re-runs producing
  byte-identical pass/fail/skip counts per touched module, not just a successful compile.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/` and `.../emitter/asm/` are completely
  off-limits (concurrent peer session mid-migration, uncommitted). Do not touch, and flag explicitly rather
  than planning around it quietly if either finding's callers turn out to live there (verified below: they
  do not — DEDUP-01/02/05 have zero call sites in either excluded directory).
- DEDUP-01: `outerParamName`/`OUTER_BASE_NAME` unified into one shared constant + helper function in
  `kettle-util`, used by both front ends.
- DEDUP-02: `splitClassName` merged into one function in one file, called from both sites.
- DEDUP-05: the `derive(tmp)`/`deriveRecording(tmp, baseName)` pattern replaced by one shared, parameterized
  `kettle-testkit` helper, with zero change to any test's observable assertions.

### Claude's Discretion
- Exact file name/location within `kettle-util` for DEDUP-01's shared code.
- Exact file choice (which of the two existing `kettle-metadata-frontend` files, or a third neutral file in
  the same module) for DEDUP-02's merged function.
- Exact shape/signature of DEDUP-05's shared `kettle-testkit` helper, and where in `kettle-testkit` it lives
  (main vs test source set — see the architectural note below, which makes this not fully free discretion:
  main-source-set placement requires a generic, consumer-type-free signature).

### Deferred Ideas (OUT OF SCOPE)
- `CLEANUP-01` (the `fixture(`/`consumerResult(`/`compileConsumer(`/`writeUnits(` helper-name repetition in
  the same `kettle-testkit` test directory) — explicitly deferred to re-measure after DEDUP-05 lands, not
  this phase's scope.
- `DEDUP-03`/`DEDUP-04` (Mirror-surface synthesis / collision-merge-into-companion dedup in
  `ClassDefMapping.kt`) — Phase 116, not this phase.
- Any REFACTOR-*, HELPER-*, COMMENT-* requirement — other phases (115-121).
- `kettle-sbt-plugin`, `kettle-mill-plugin`, `kettle-coroutines-runtime` — no Kotlin source, out of scope for
  the whole v2.10 milestone.

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| DEDUP-01 | Unify `outerParamName`/`OUTER_BASE_NAME` (duplicated in `kettle-compiler-plugin` and `kettle-metadata-frontend`) into one shared constant + helper in `kettle-util` | Confirmed byte-identical bodies at both sites; `kettle-util` location, visibility, and existing file-naming convention all researched below |
| DEDUP-02 | Merge `splitClassName` (duplicated within `kettle-metadata-frontend`) into one function in one file | Confirmed the two bodies are **not** behavior-identical (audit was wrong on this point) — exact divergence documented, plus a concrete reconciliation design that satisfies "one function, zero behavior change" |
| DEDUP-05 | Replace the `derive`/`deriveRecording` pattern (~30 call sites across 4 modules) with one shared, parameterized `kettle-testkit` helper | All 30 current sites re-enumerated and confirmed; the `kettle-testkit` main/test source-set decoupling constraint discovered and a generic-helper design proposed that respects it |

## Architecture Notes (read first — affects all three findings)

### Module dependency graph (confirmed from each module's `build.gradle.kts`)

```
kettle-util            <- no project deps
kettle-model            <- (not read; irrelevant here)
kettle-metadata-frontend  implementation: kettle-model, kettle-util
kettle-mapper             (not read in depth; irrelevant here)
kettle-tasty-emitter      implementation: kettle-model, kettle-util
                          testImplementation: kettle-testkit, kettle-mapper, kettle-metadata-frontend, kettle-consumer
kettle-consumer           implementation: kettle-util, kettle-metadata-frontend, kettle-mapper, kettle-tasty-emitter
                          (deliberately NEVER kettle-testkit — see its own build.gradle.kts comment, quoted below)
kettle-compiler-plugin    implementation: kettle-util, kettle-model, kettle-mapper, kettle-tasty-emitter
                          testImplementation: kettle-testkit, kettle-metadata-frontend, kettle-runtime, kettle-consumer
kettle-testkit            main implementation: kettle-model, tasty-query, asm  (DELIBERATELY NOT kettle-consumer/mapper/tasty-emitter)
                          test implementation: kettle-util, kettle-mapper, kettle-tasty-emitter, kettle-metadata-frontend,
                                                kettle-consumer, kettle-runtime
```

`kettle-consumer/build.gradle.kts` states this explicitly in a comment: *"kettle-consumer is the real,
production home for the derived-jar assembler ... It depends on kettle-metadata-frontend + kettle-mapper +
kettle-tasty-emitter ... never on kettle-testkit, which would invert the dependency direction this module
needs (kettle-testkit's OWN tests depend on kettle-consumer, not vice versa)."*

`kettle-testkit/build.gradle.kts` states, next to its own `testImplementation(project(":kettle-consumer"))`
line: *"TEST SCOPE ONLY: the throwaway derived-jar assembler composes the shipped mapper + emitter +
TastyAttributionPass. kettle-testkit's MAIN source set deliberately still depends on neither — ConsumerJarOracle
stays decoupled from whatever produced the derived jar."*

**Consequence for DEDUP-05:** `DerivedJarAssembler.DerivedJar` (the production result type every one of the
30 `derive(tmp)` bodies returns) is a `kettle-consumer` type. A shared helper that names it concretely cannot
live in `kettle-testkit/src/main` without adding `implementation(project(":kettle-consumer"))` there — which
would contradict this project's own standing, explicitly-commented architecture decision. Any phase-114 plan
that puts the new helper in `kettle-testkit/src/main` MUST either (a) make it generic (no concrete reference
to `DerivedJarAssembler`/`DerivedJar`), or (b) get explicit sign-off to relax the decoupling rule and update
both comments. Recommendation: (a) — see DEDUP-05 below.

**Consequence for DEDUP-01:** No such conflict. `kettle-compiler-plugin` and `kettle-metadata-frontend` BOTH
already have an `implementation(project(":kettle-util"))` dependency (confirmed: `kettle-metadata-frontend`
line 23, `kettle-compiler-plugin`'s shared `kettlePluginMainDeps` helper function). Moving the shared code
into `kettle-util` needs zero new Gradle dependency edits.

### Kotlin dialect note (repo-wide, affects how you read/write code in this phase)

This repo's `build.gradle.kts` files enable experimental Kotlin compiler flags repo-wide:
`-Xcollection-literals` (bracket literal `[...]` for List construction), `-Xcompanion-blocks-and-extensions`
(`companion { ... }` instead of `companion object { ... }`), and `-Xreturn-value-checker=full`. Code you write
in this phase should match: use `[...]` for list literals, `companion { }` for companion blocks, in whichever
module you touch, matching that module's own existing style. `kettle-util` itself already uses this dialect
(`Name.kt`'s `companion { operator fun invoke(...) }`).

## DEDUP-01: `outerParamName` / `OUTER_BASE_NAME`

### Confirmed current locations (re-verified, audit's line numbers were accurate)

**Site A — `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`:**
- Line 94: `const val OUTER_BASE_NAME: String = "outer"` — inside `class IrModuleExtractor { companion { ... } }`
  (the `-Xcompanion-blocks-and-extensions` dialect's `companion { }` block, which is why this reads as a
  plain `const val` rather than `companion object { const val ... }`). **Public** (no visibility modifier) —
  confirmed externally referenced as `IrModuleExtractor.OUTER_BASE_NAME` from test KDoc in
  `InnerClassIrProbeTest.kt`, `InnerClassExtractionTest.kt`.
- Lines 478-482:
  ```kotlin
  private fun outerParamName(takenNames: List<String>): String =
      generateSequence(OUTER_BASE_NAME) { it + "_" }.first {
          it !in
              takenNames
      }
  ```
  (private instance method on `IrModuleExtractor`)
- Call site: line 245, `name = Name(outerParamName(declaredCtorParams.map { it.name.toString() }))`.

**Site B — `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt`:**
- Line 40: `private const val OUTER_BASE_NAME = "outer"` — **file-level private** top-level constant (not a
  class member), with a KDoc comment at line 38 that **already self-documents the duplication**: "mirrors
  `IrModuleExtractor.OUTER_BASE_NAME` exactly."
- Lines 476-479: byte-identical body to Site A:
  ```kotlin
  private fun outerParamName(takenNames: List<String>): String =
      generateSequence(OUTER_BASE_NAME) { it + "_" }.first {
          it !in takenNames
      }
  ```
  (private member function on the extractor's class)
- Call site: line 226, `name = Name(outerParamName(declaredCtorParams.map { it.name.toString() }))`.

**Confirmed: the two bodies are 100% behavior-identical** (modulo cosmetic line-wrapping). Both call
`generateSequence(OUTER_BASE_NAME) { it + "_" }.first { it !in takenNames }` with an identical `"outer"`
literal. This is a genuine, safe "delete one, call the other" merge — no reconciliation needed, unlike
DEDUP-02.

**No third copy exists.** A repo-wide grep for `outerParamName`/`OUTER_BASE_NAME` found only these two
production definitions; all other hits are test/KDoc citations of one or the other. Neither excluded
directory (`emitter/classfile/`, `emitter/asm/`) contains any reference.

### Recommended design

Add a new file `kettle-util/src/main/kotlin/dev/kettle/util/FreshNames.kt` (or similar — `kettle-util`'s
existing convention is one small, focused file per concern, e.g. `Catching.kt`, `Nullable.kt`, `Reason.kt`,
`Name.kt`; a new file matching that granularity, not an addition to an unrelated existing file, fits best):

```kotlin
package dev.kettle.util

/** Kettle's synthesized name for an inner class's folded-in outer-instance constructor parameter, shared by
 *  both Kotlin front ends (IR and metadata). */
const val OUTER_BASE_NAME: String = "outer"

/** The first candidate in the sequence [base], [base]_, [base]__, ... not already present in [takenNames]. */
fun freshName(base: String, takenNames: List<String>): String =
    generateSequence(base) { it + "_" }.first { it !in takenNames }
```

Then each original site becomes a one-line call: `freshName(OUTER_BASE_NAME, takenNames)` (import
`dev.kettle.util.OUTER_BASE_NAME` and `dev.kettle.util.freshName`), with the original `private fun
outerParamName(...)` wrapper deleted from both files (or kept as a 1-line private delegator if the plan
prefers not to touch every call site's spelling — either satisfies "one shared helper used by both", but
deleting the wrapper is the more complete dedup and what the requirement text implies).

Note `IrModuleExtractor`'s own `receiverName` function (lines 465-469, NOT in scope for DEDUP-01) uses the
exact same `generateSequence(base) { it + "_" }.first { it !in takenNames }` shape with a different base
(`RECEIVER_BASE_NAME = "self"`) — the new `freshName(base, takenNames)` helper naturally also fits this
call site. It is not named in DEDUP-01's requirement text and the audit did not flag it, so treat adopting it
there as optional polish, not required — but if the plan does adopt it there too for consistency, note it
explicitly in the phase's gate evidence as an intentional scope extension, not a silent one.

### Call sites to update
1. `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — delete lines 94
   (const) and 478-482 (function body, keep or inline-remove the wrapper), update line 245's call.
2. `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` — delete lines
   38-40 (KDoc + const) and 476-479 (function), update line 226's call, remove the now-redundant
   "mirrors IrModuleExtractor.OUTER_BASE_NAME exactly" KDoc comment (no longer a mirror, it's the same code).

### Modules whose tests must be re-run (before/after gate)
- `kettle-compiler-plugin` (owns `IrModuleExtractor`; covered by `InnerClassIrProbeTest`,
  `InnerClassExtractionTest`, `InnerClassAcceptanceTest`, `InnerClassDifferentialTest`, and the full per-line
  test matrix tasks — this module also runs a multi-Kotlin-version test matrix, see its `build.gradle.kts`)
- `kettle-metadata-frontend` (owns `MetadataClassExtractor`)
- `kettle-util` (new code lands here — currently has **zero test files**; a before/after gate here is
  vacuously trivially green since there's nothing to regress, but `./gradlew :kettle-util:compileKotlin`
  / `:kettle-util:test` should still run to confirm the module still builds)
- `kettle-testkit` (its own `InnerClassConsumerProofTest` references the constant in KDoc only — re-run as
  part of the standing full-suite gate, not because this finding touches it directly)

## DEDUP-02: `splitClassName`

### Confirmed current locations (re-verified — found a real discrepancy vs. the audit)

**Site A — `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt:502-509`:**
```kotlin
private data class SplitClassName(val packageName: Name?, val simpleName: Name)

private fun splitClassName(name: ClassName): SplitClassName {
    val slash = name.lastIndexOf('/')
    val packageName = ifOrNull (slash >= 0) { Name(name.substring(0, slash).replace('/', '.')) }
    val tail = if (slash < 0) name else name.substring(slash + 1)
    return SplitClassName(packageName, Name(tail.substringAfterLast('.')))
}
```
Note the LAST line: `Name(tail.substringAfterLast('.'))` — this **strips** the tail down to only the segment
after the last `.`, i.e. for a nested class whose metadata `ClassName` is `"com/widget/Outer.Companion"`, the
tail is `"Outer.Companion"` and `simpleName` ends up as the BARE `"Companion"`.
Only one call site: line 115, `val (packageName, simpleName) = splitClassName(kmClass.name)`, feeding
`KClassDecl.simpleName`.

The file's own KDoc at lines 492-501 (immediately preceding the function) **explicitly documents this as
intentional, not an accident**:
> "Deliberately not identical to `[MetadataTypeMapperImpl]`'s own private `splitClassName` (a **type
> reference**'s `KTypeRef.simpleName`, which correctly stays dot-qualified, e.g. `"Widget.Companion"` ...) —
> this mirrors `IrModuleExtractor`'s own asymmetric convention ... A nested class's own declaration must carry
> the bare simpleName on itself, not the dot-qualified one."

**Site B — `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt:435-445`:**
```kotlin
private data class SplitClassName(val packageName: Name?, val simpleName: Name)

private fun splitClassName(name: ClassName): SplitClassName {
    val name = Name(name)
    val slash = name.lastIndexOf('/')
    return if (slash < 0) {
        SplitClassName(null, name)
    } else {
        SplitClassName(name.substring(0, slash).replace('/', '.'), name.substring(slash + 1))
    }
}
```
Here the tail (`name.substring(slash + 1)`) is returned **verbatim, still dot-qualified** — no
`substringAfterLast('.')` stripping. For the same `"com/widget/Outer.Companion"` input, `simpleName` would be
the full `"Outer.Companion"`.
Two call sites: line 323 and line 402, both producing a `KTypeRef.simpleName` (a type *reference*, which is
allowed/expected to stay dot-qualified per the KDoc above).

### The discrepancy with the audit

`.planning/research/v2.10-cleanup-audit.md` §3.2 states: *"The two bodies differ only in exactly where the
`Name(...)` wrapping happens (verified by diff, not just name-matching) — genuinely mergeable into one
function in one file, called from both."* This undersells the difference: it is not merely where `Name(...)`
wrapping happens, it is a real behavioral divergence (bare vs. dot-qualified simple name for a nested class),
and the code's OWN KDoc at the point of divergence says so explicitly, in nearly the same words the audit
used to describe the two call sites' *purpose* (type-reference vs. declaration) but without noticing the
output itself differs. **Flag this explicitly in the phase's plan/gate evidence**: DEDUP-02 cannot be a
blind "delete the duplicate" merge; it requires one function whose CALLERS apply different post-processing,
or a function parameterized by the caller's desired shape.

### Recommended design (preserves both current outputs exactly — zero behavior change)

Merge into the MORE GENERAL of the two bodies (`MetadataTypeMapperImpl`'s dot-qualified version), since it is
the one that can derive the OTHER behavior with one extra step, not vice versa. Put it in a neutral,
already-existing top-level-function file in the same module —
`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/JvmSignatureFacts.kt` is the best existing fit:
it already holds small top-level functions operating on metadata name/signature shapes (`KmFunction.jvmName()`,
`KmProperty.fieldName()`, etc.), is neutral w.r.t. both `MetadataClassExtractor` and `MetadataTypeMapperImpl`,
and needs no new file. (Alternative: a brand-new small file, e.g. `ClassNameSplitting.kt`, if the plan prefers
not to mix this in with the KmFunction/KmProperty-specific helpers already there — either is reasonable,
JvmSignatureFacts.kt avoids adding a file.)

```kotlin
// JvmSignatureFacts.kt — add:
internal data class SplitClassName(val packageName: Name?, val simpleName: Name)

/** Splits a metadata [ClassName] (slash-separated package, dot-nested simple name) on its LAST `/`. The
 *  simpleName half stays dot-qualified (e.g. "Widget.Companion") — the right shape for a TYPE REFERENCE.
 *  A caller building a DECLARATION's own bare simpleName (e.g. [KClassDecl.simpleName]) must additionally
 *  call `.simpleName.substringAfterLast('.')` on the result; see [MetadataClassExtractor]'s own call site. */
internal fun splitClassName(name: ClassName): SplitClassName {
    val wrapped = Name(name)
    val slash = wrapped.lastIndexOf('/')
    return if (slash < 0) {
        SplitClassName(null, wrapped)
    } else {
        SplitClassName(wrapped.substring(0, slash).replace('/', '.'), wrapped.substring(slash + 1))
    }
}
```

Then:
- `MetadataTypeMapperImpl.kt` lines 323 and 402: unchanged call shape, just drop the local `private fun
  splitClassName`/`private data class SplitClassName` and import the shared one.
- `MetadataClassExtractor.kt` line 115 becomes:
  ```kotlin
  val split = splitClassName(kmClass.name)
  val packageName = split.packageName
  val simpleName = split.simpleName.substringAfterLast('.')
  ```
  using the EXISTING `kettle-util` extension `Name.substringAfterLast(delimiter: Char, missingDelimiterValue:
  String = this.toString()): Name` (already defined in `kettle-util/src/main/kotlin/dev/kettle/util/Name.kt`,
  already imported transitively via `dev.kettle.util.Name` import this file already has) — this reproduces
  `Name(tail.substringAfterLast('.'))`'s exact current output (confirm with a direct unit comparison or the
  existing extraction tests, since `Name.substringAfterLast` operates on the whole dot-qualified `Name` rather
  than the raw pre-`Name`-wrapped `tail` string — the two should be equivalent since `Name` is `CharSequence
  by value` with no extra normalization, but verify with one quick manual trace or a unit test before trusting
  it, per this project's measurement-first discipline).

This satisfies the literal requirement text ("merged into one function in one file, called from both sites")
while keeping both current outputs byte-identical — no behavior change, despite the audit's own description
being imprecise.

### Call sites to update
1. `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt:115,502-509` —
   remove local `splitClassName`/`SplitClassName`, call shared one + apply `.substringAfterLast('.')`.
2. `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt:323,402,435-445` —
   remove local `splitClassName`/`SplitClassName`, call shared one directly (no extra post-processing).
3. `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/JvmSignatureFacts.kt` (or a new file) — add
   the merged function.

### Modules whose tests must be re-run (before/after gate)
- `kettle-metadata-frontend` only — both duplicate sites and the merged target all live in this one module;
  no other module needs re-running for this finding specifically (though the phase's overall gate will still
  run the full matrix once at the end per DEDUP-05/overall-phase closure).

## DEDUP-05: `derive(tmp)` / `deriveRecording(tmp, baseName)` test-harness pattern

### Confirmed current scope (re-verified via fresh grep, not just the audit's cached list)

`grep -rl "private fun derive(tmp" --include="*.kt" .` returns **exactly 30 files** (matches the audit's
count), across 4 modules:

- **27 files** in `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/`: `ActualTypeAliasConsumerProofTest.kt`,
  `AtomicfuRealLibraryConsumerProofTest.kt`, `CompanionFixtureTest.kt`, `CorruptedClassfileFixtureTest.kt`,
  `DataObjectFixtureTest.kt`, `DefaultBridgeFixtureTest.kt`, `ExposedCoreRealLibraryConsumerProofTest.kt`,
  `FidelityReachProofTest.kt`, `Http4kConsumerProofTest.kt`, `InnerClassConsumerProofTest.kt`,
  `JacksonModuleKotlinRealLibraryConsumerProofTest.kt`, `KoinCoreRealLibraryConsumerProofTest.kt`,
  `KotlinLoggingRealLibraryConsumerProofTest.kt`, `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`,
  `KotlinxDatetimeConsumerProofTest.kt`, `KotlinxDatetimeExpectActualShapesTest.kt`,
  `KotlinxHtmlRealLibraryConsumerProofTest.kt`, `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt`,
  `KtorClientCoreRealLibraryConsumerProofTest.kt`, `MonomorphicActualTypeAliasConsumerProofTest.kt`,
  `MoshiKotlinRealLibraryConsumerProofTest.kt`, `OkHttpConsumerProofTest.kt`, `RequestBodyConsumerProofTest.kt`,
  `RequestBodyFixtureTest.kt`, `SerializationCoreRealLibraryConsumerProofTest.kt`,
  `ValueClassConsumerProofTest.kt`, `VarargFixtureTest.kt` — plus `A1FixtureProofTest.kt`, which has
  `deriveRecording` but (unlike the other 26) no standalone `derive(tmp)` of its own (it is folded straight
  into `deriveRecording`).
- 1 file in `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/`:
  `InterfaceDelegationMetadataPathAcceptanceTest.kt:157` (body spans 157-165; builds `plainJar` itself via
  `compilePlainFixtureJar(tmp, "Delegations.kt", FIXTURE)` first, then calls `assemble`).
- 1 file in `kettle-consumer/src/test/kotlin/dev/kettle/consumer/`: `PerUnitEmissionRobustnessTest.kt:136`.
- 1 file in `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/`: `MutableObjectRuntimeBackingTest.kt:36`.

None are in the excluded `emitter/classfile/`/`emitter/asm/` directories (confirmed by path — all three
non-testkit sites are in each module's OWN test package, not the emitter's excluded production directories).

**`deriveRecording(tmp, baseName)` exists in exactly 6 files**, all in `kettle-testkit`'s consumer test
package, each delegating to a DIFFERENT per-fixture `*Evidence.record(baseName, report)` singleton:
`CompanionFixtureTest.kt` → `CompanionEvidence`, `VarargFixtureTest.kt` → `VarargEvidence`,
`DataObjectFixtureTest.kt` → `DataObjectEvidence`, `A1FixtureProofTest.kt` → `A1Evidence`,
`DefaultBridgeFixtureTest.kt` → `DefaultBridgeEvidence`, and (per the audit, not re-opened in full here)
`Http4kConsumerProofTest.kt` → its own Evidence object. Each `*Evidence` object is a distinct, separately
defined `internal object` file (e.g. `CompanionEvidence.kt`, `VarargEvidence.kt`, ... 9 such objects exist
total in that directory, several — `RequestBodyEvidence`, `CorruptEvidence`, `MultiFileEvidence`,
`QueryFacadeEvidence` — belonging to tests NOT in the `deriveRecording` set, i.e. they use their own
ad-hoc recording without the shared `derive`/`deriveRecording` pair at all; out of this finding's literal
scope but worth a glance if the shared helper's design turns out to generalize further than planned).

### What varies across the 30 sites (confirms the audit's "parameterized" framing)

1. **The `derive(tmp)` body** — always `DerivedJarAssembler.assemble(plainJar = P, classpath = C, workRoot =
   tmp.resolve(W), outJar = tmp.resolve(O))`, varying only in: `P` (sometimes a stored field, sometimes a
   freshly-compiled fixture via a per-module helper like `compileFixtureJar`/`compilePlainFixtureJar`), `C`
   (a `List<Path>`, sometimes `[]`, sometimes `[ConsumerJarOracle.kotlinStdlibJar]`, sometimes a stored
   sibling-jars field), `W`/`O` (literal path-segment strings, one pair per fixture).
2. **The `deriveRecording(tmp, baseName)` wrapper** (6 files) — identical `runCatching { derive(tmp) }` +
   `buildString { ... }` report shape (Scala matrix leg, fixture jar path, success/failure branch with
   `frontEndDiagnostics`/`skipped`/`report.*`/`mapperUnsupported`/derived `.tasty` entry list, or the
   exception's stack trace on failure) + a single varying call `XEvidence.record(baseName, report)` + final
   `outcome.getOrThrow()`. The ONLY per-file variation inside `deriveRecording` itself is: (a) which
   `*Evidence` singleton to call, and (b) one or two report lines naming the module-specific fixture field
   (e.g. `"fixture jar: $companionFixtureJar"`).
3. **`baseName`** — a `String` parameter, already varying per CALL (not per file) — every call site already
   threads a different literal in (e.g. `deriveRecording(tmp, "mixed-mode")`).

### The architectural constraint (repeated from the Architecture Notes section, applied concretely here)

The production `DerivedJarAssembler.DerivedJar` type (`kettle-consumer/src/main/kotlin/dev/kettle/consumer/
DerivedJarAssembler.kt:50-59`) has fields `jar: Path`, `skipped: List<String>`, `report:
TastyAttributionPass.Report`, `frontEndDiagnostics: List<MetadataDiagnostic>`, `mapperUnsupported:
List<UnsupportedFeature>`, `multiReleaseVersionedCopies: MultiReleaseJarSupport.Report`. A shared helper
living in `kettle-testkit/src/main` must not reference this type (or `TastyAttributionPass`,
`MetadataDiagnostic`, `UnsupportedFeature` — all `kettle-consumer`/`kettle-tasty-emitter`/
`kettle-metadata-frontend` types) by name, per the module's own stated decoupling rule.

**Also note a separate, unrelated same-named class**: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/
consumer/DerivedJarAssembler.kt` is a DIFFERENT, OLDER, still-used "throwaway" object in the SAME package
(`dev.kettle.testkit.consumer`), with a DIFFERENT signature (`assemble(plainJar, module: KModule, workRoot,
outJar): DerivedJarResult` — no `classpath` parameter, takes a hand-built `KModule` directly). It is still
referenced by 3 OTHER test files not in the 30-site list (`ConsumerJarProofTest.kt`, `CoreSurfaceProofTest.kt`,
`DerivedJarAssemblyTest.kt`) — those 3 files explicitly do NOT import `dev.kettle.consumer.DerivedJarAssembler`
and instead use this local one. All 30 of DEDUP-05's actual target files DO explicitly `import
dev.kettle.consumer.DerivedJarAssembler` (the real, production one) to disambiguate from this local
same-named class living in the same package. **Do not confuse the two while sweeping** — grepping bare
`DerivedJarAssembler.assemble(` without checking the import will catch false positives among these 3 files.

### Recommended design: a generic helper in `kettle-testkit/src/main`

```kotlin
// kettle-testkit/src/main/kotlin/dev/kettle/testkit/consumer/DeriveWithEvidence.kt (new package,
// dev.kettle.testkit.consumer, mirroring the existing test package's own naming so it reads as "the
// production-side counterpart to the test package it serves" — or dev.kettle.testkit directly, matching
// ScalaOracle/ConsumerJarOracle's flat package; either is reasonable, pick one and stay consistent)
package dev.kettle.testkit.consumer

/**
 * Runs [derive], records a report built from the outcome via [record], then returns the derived value or
 * rethrows. Generic over [D] (the derivation result type) and [E] (the per-call evidence key, usually a
 * baseName String) so this module never needs to depend on whatever produced [D] (e.g. kettle-consumer's
 * DerivedJarAssembler.DerivedJar) -- kettle-testkit's main source set stays decoupled from it, matching this
 * module's own existing ConsumerJarOracle precedent.
 */
fun <D> deriveWithEvidence(
    evidenceKey: String,
    record: (String, String) -> Unit,
    reportOf: (Result<D>) -> String,
    derive: () -> D,
): D {
    val outcome = runCatching(derive)
    record(evidenceKey, reportOf(outcome))
    return outcome.getOrThrow()
}
```

Each of the 6 `deriveRecording` call sites collapses to:
```kotlin
private fun deriveRecording(tmp: Path, baseName: String): DerivedJarAssembler.DerivedJar =
    deriveWithEvidence(
        evidenceKey = baseName,
        record = CompanionEvidence::record,
        reportOf = { outcome -> /* the existing buildString { ... } block, unchanged */ },
        derive = { derive(tmp) },
    )
```
This keeps every test's own report content and every `*Evidence.record` call site's OBSERVABLE behavior
byte-identical (same requirement: "zero change to any test's observable assertions") while deleting the
repeated `runCatching`/rethrow plumbing from all 6 files.

For the 24 remaining plain `derive(tmp)`-only files (no `deriveRecording`), DEDUP-05 does not require touching
them at all beyond what the requirement literally asks — the `derive(tmp)` one-liner itself is not "pattern
duplication" in the sense of repeated LOGIC, it is one call to a shared production function with different
literal arguments; collapsing these further is explicitly out of scope per the deferred `CLEANUP-01` item and
would also require exposing `DerivedJarAssembler` through the same generic lossy boundary, which is possible
but adds complexity this requirement does not ask for. **Open question for the planner**: re-read DEDUP-05's
exact requirement wording ("replaced by one shared, parameterized helper... replacing ~30 near-identical
derive/deriveRecording pairs") — the audit's OWN summary leans toward wanting the simple `derive(tmp)` body
collapsed too, not just `deriveRecording`. If the plan wants that too, the generic helper above can be
widened with a `assemble: () -> D` lambda supplied per call site (still generic, still decoupled) — see
"Wider alternative" below.

### Wider alternative (collapses `derive(tmp)` too, still generic, still decoupled)

If the plan wants EVERY one of the 30 sites touched (not just the 6 `deriveRecording` ones), the per-file
`derive(tmp)` one-liner can ALSO move to a thin local lambda passed into the same generic helper — there is
no way to eliminate the per-fixture `plainJar`/`classpath`/`workRoot`/`outJar` LITERALS (they are genuinely
different data, not duplicated logic), but the boilerplate ceremony around them can still shrink. Concretely:
keep `derive(tmp)` exactly as-is in every file (it is already minimal — a single expression), and only apply
`deriveWithEvidence` where there is an actual `runCatching`/report/record wrapper to eliminate (the 6 files).
This is the recommended, minimal-risk reading of DEDUP-05's requirement text; flag the open question above to
the planner rather than silently picking the wider interpretation.

### Call sites to update (all 30, listed above) plus 1 new file
- New: `kettle-testkit/src/main/kotlin/dev/kettle/testkit/consumer/DeriveWithEvidence.kt` (or equivalent name
  the plan chooses, e.g. `ConsumerProofHarness.kt` matching the audit's own suggested name).
- Edit (the 6 `deriveRecording` files): `CompanionFixtureTest.kt`, `VarargFixtureTest.kt`,
  `DataObjectFixtureTest.kt`, `A1FixtureProofTest.kt`, `DefaultBridgeFixtureTest.kt`, `Http4kConsumerProofTest.kt`.
- Leave unchanged (the other 24 plain-`derive`-only files) unless the plan adopts the wider alternative above.

### Modules whose tests must be re-run (before/after gate)
- `kettle-testkit` (owns 27 of the 30 sites, plus the new shared helper — this is the module whose full test
  suite is the primary before/after gate; it is also the LARGEST/SLOWEST test module in the repo per its
  `build.gradle.kts` real-library probe configurations — budget real wall-clock time for a full rerun)
- `kettle-compiler-plugin` (1 site: `InterfaceDelegationMetadataPathAcceptanceTest.kt` — only if the wider
  alternative touches this file; untouched under the minimal recommendation since it has no `deriveRecording`)
- `kettle-consumer` (1 site: `PerUnitEmissionRobustnessTest.kt` — same conditional note)
- `kettle-tasty-emitter` (1 site: `MutableObjectRuntimeBackingTest.kt` — same conditional note)

Under the recommended minimal design (only the 6 `deriveRecording` files + new helper file touched), only
`kettle-testkit` strictly needs a before/after test re-run for this finding. Still worth a cheap compile check
(`./gradlew :kettle-compiler-plugin:compileTestKotlin :kettle-consumer:compileTestKotlin
:kettle-tasty-emitter:compileTestKotlin`) on the other 3 modules to confirm nothing else broke, since they are
in the same dependency graph as `kettle-testkit`.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Collision-safe fresh-name generation | A new string-suffixing loop per call site | The single `freshName(base, takenNames)` in `kettle-util` (DEDUP-01) | Already proven correct at 2 production sites; a 3rd independent reimplementation (even for `receiverName`) would just add a 3rd copy to dedup later |
| Internal-name splitting | A 3rd bespoke `splitClassName` variant for any future front-end | The merged `splitClassName` in `JvmSignatureFacts.kt` (DEDUP-02), with callers applying their own post-processing for bare-vs-dot-qualified | Keeps ONE parsing of the slash-delimited shape; only the caller-specific shaping differs |
| Evidence-recording + rethrow ceremony around a derivation call | A new `runCatching { } .also { record(...) }` block per fixture test | `deriveWithEvidence` (DEDUP-05) | Already the exact repeated shape across 6 files; a 7th hand-rolled copy defeats the point of this phase |

**Key insight:** every one of these three findings is "the same 10-20 lines, copy-pasted with one or two
literals changed." The single biggest risk in this phase is NOT finding new call sites, it is silently
changing behavior while merging — DEDUP-02 in particular looked like a safe merge in the seeding audit and
is not.

## Common Pitfalls

### Pitfall 1: Trusting the audit's "mergeable" claim without re-reading the KDoc next to the code
**What goes wrong:** DEDUP-02 gets planned/implemented as "delete one copy, call the other," silently
collapsing a nested class's `simpleName` to always be bare (or always dot-qualified), breaking whichever
call site relied on the other shape.
**Why it happens:** The audit document is a snapshot; the code's own KDoc (written by the same project,
closer to the code) is more authoritative and was not fully incorporated into the audit's own conclusion.
**How to avoid:** Use the reconciliation design above (merge the parsing, keep the post-processing difference
at the call site).
**Warning signs:** Any existing test that asserts a nested class's `KClassDecl.simpleName` is bare (e.g.
`"Companion"` not `"Outer.Companion"`) turning red after the merge.

### Pitfall 2: Adding a `kettle-consumer` dependency to `kettle-testkit`'s main source set
**What goes wrong:** DEDUP-05's shared helper is written to reference `DerivedJarAssembler.DerivedJar`
concretely, requiring `implementation(project(":kettle-consumer"))` in `kettle-testkit`'s main config —
silently inverting a dependency direction this project's own build file comments describe as deliberately
avoided.
**Why it happens:** It is the "obvious" non-generic design, and nothing stops the Gradle build from accepting
it (no actual cycle is created, since `kettle-consumer`'s main still doesn't depend on `kettle-testkit`) — so
it will compile and pass tests even though it violates the stated architectural intent.
**How to avoid:** Use the generic `deriveWithEvidence<D>(...)` design; grep for the two "deliberately" comments
quoted in this document before finalizing the helper's signature.
**Warning signs:** A new `implementation(project(":kettle-consumer"))` (or `:kettle-mapper`/`:kettle-tasty-emitter`)
line appearing in `kettle-testkit/build.gradle.kts`'s main `dependencies {}` block (not `testImplementation`).

### Pitfall 3: Confusing the two same-named, same-package `DerivedJarAssembler` classes
**What goes wrong:** A repo-wide grep/sweep for `DerivedJarAssembler` call sites accidentally includes
`ConsumerJarProofTest.kt`, `CoreSurfaceProofTest.kt`, `DerivedJarAssemblyTest.kt` (which use the OLDER,
still-live, differently-shaped local class in `kettle-testkit/src/test/.../consumer/DerivedJarAssembler.kt`),
treating them as DEDUP-05 call sites when they are not.
**Why it happens:** Both classes share the exact same simple name and package; only the `import` line (or its
absence) distinguishes them.
**How to avoid:** Filter any `DerivedJarAssembler` grep by checking for `import dev.kettle.consumer
.DerivedJarAssembler` in the same file, or by the call signature (`classpath = ` parameter present only in
the real one).
**Warning signs:** A "30-site" sweep that actually touches 33+ files, or one that breaks
`ConsumerJarProofTest`/`CoreSurfaceProofTest`/`DerivedJarAssemblyTest` unexpectedly.

### Pitfall 4: Treating a cross-module dedup as a single Gradle module's test gate
**What goes wrong:** DEDUP-01 is verified only by re-running `kettle-compiler-plugin`'s tests, missing a
regression in `kettle-metadata-frontend` (or vice versa), since the finding spans two modules.
**Why it happens:** It is tempting to run the module you edited last.
**How to avoid:** Re-run both `kettle-compiler-plugin` and `kettle-metadata-frontend` for DEDUP-01; both
duplicate-call-sites' owning modules, every time, for any cross-module dedup in this phase.
**Warning signs:** A gate-evidence doc that only quotes one module's test counts for a finding that touched
two modules' source files.

## Code Examples

### Existing `kettle-util` fresh-name shape this phase's DEDUP-01 helper should match (from `Name.kt`)
```kotlin
// Source: kettle-util/src/main/kotlin/dev/kettle/util/Name.kt (existing file, for style reference only)
inline fun Name.substringAfterLast(delimiter: Char, missingDelimiterValue: String = this.toString()): Name =
    mkSafe(this.toString().substringAfterLast(delimiter, missingDelimiterValue))
```
This is the exact existing extension DEDUP-02's reconciliation design reuses at `MetadataClassExtractor`'s
call site — no new `kettle-util` code needed for DEDUP-02, only for DEDUP-01.

### The byte-identical body being merged for DEDUP-01 (confirmed identical at both current sites)
```kotlin
// Source: kettle-compiler-plugin/.../IrModuleExtractor.kt:478-482 AND
//         kettle-metadata-frontend/.../MetadataClassExtractor.kt:476-479 (identical)
private fun outerParamName(takenNames: List<String>): String =
    generateSequence(OUTER_BASE_NAME) { it + "_" }.first {
        it !in takenNames
    }
```

## Open Questions

1. **Does DEDUP-05 mean "collapse `deriveRecording` only" or "collapse every `derive(tmp)` body too"?**
   - What we know: 6 files have real, non-trivial duplicated ceremony (`deriveRecording`); the other 24 have
     only a one-line `derive(tmp)` that differs in its literal arguments, not its logic.
   - What's unclear: the audit's summary sentence ("replacing ~30 near-identical derive/deriveRecording
     pairs") reads as if it wants all 30 touched, but its own body text frames the 6-file `deriveRecording`
     block as the headline duplication and the plain `derive(tmp)` repetition as lower-leverage/structural.
   - Recommendation: plan the minimal (6-file) version as the primary scope satisfying DEDUP-05's literal
     text ("the `derive(tmp)`/`deriveRecording(tmp, baseName)` test-harness pattern... replaced by one shared,
     parameterized helper" — a pattern needs duplicated LOGIC, and only `deriveRecording` has that); treat
     widening to all 30 as a stretch goal only if time/risk budget allows, with its own separate before/after
     gate note.

2. **Where exactly should the three new/changed pieces of code physically live?**
   - What we know: DEDUP-01 has one clearly-correct new-module location (`kettle-util`, new file). DEDUP-02
     has two reasonable existing-file choices (`JvmSignatureFacts.kt` recommended, vs. keeping it in whichever
     of the two original files is chosen). DEDUP-05 has a package-naming choice (`dev.kettle.testkit.consumer`
     vs. flat `dev.kettle.testkit`) that doesn't change behavior either way.
   - What's unclear: none of these affect correctness; they are naming/organization calls.
   - Recommendation: the planner should pick one and state it explicitly in each plan's task description, so
     the executor doesn't have to re-decide mid-implementation.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle's `useJUnitPlatform()` |
| Config file | Per-module `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); no root-level JUnit config file |
| Quick run command | `./gradlew :kettle-util:test :kettle-metadata-frontend:test --tests "*InnerClass*" --tests "*Nested*"` (adjust test-class filters per finding; see per-finding sections above for exact affected test classes) |
| Full suite command | `./gradlew :kettle-util:test :kettle-compiler-plugin:test :kettle-metadata-frontend:test :kettle-testkit:test :kettle-consumer:test :kettle-tasty-emitter:test --continue` (per `kettle-test-authoring` skill's "blanket gates that stop early" warning, always pass `--continue` so a pre-existing failure in one module doesn't hide results in the next) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|-------------|
| DEDUP-01 | Inner-class outer-param name synthesis unaffected after moving to `kettle-util` | unit/acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*InnerClassIrProbeTest*" --tests "*InnerClassExtractionTest*" --tests "*InnerClassAcceptanceTest*" --tests "*InnerClassDifferentialTest*"` | Yes |
| DEDUP-01 | Metadata front-end's equivalent extraction path unaffected | acceptance | `./gradlew :kettle-testkit:test --tests "*InnerClassConsumerProofTest*"` | Yes |
| DEDUP-02 | `KClassDecl.simpleName` stays bare for a nested class after the merge | unit/acceptance | `./gradlew :kettle-metadata-frontend:test` (full module — no single test file is confirmed to target `splitClassName` in isolation; the behavior is exercised indirectly through whole-class extraction tests) | Partial — no dedicated `SplitClassNameTest`; Wave 0 gap below |
| DEDUP-02 | `KTypeRef.simpleName` stays dot-qualified for a type reference after the merge | unit/acceptance | same as above | Partial — same gap |
| DEDUP-05 | `deriveRecording`'s observable report/evidence content is byte-identical after the helper extraction | acceptance | `./gradlew :kettle-testkit:test --tests "*CompanionFixtureTest*" --tests "*VarargFixtureTest*" --tests "*DataObjectFixtureTest*" --tests "*A1FixtureProofTest*" --tests "*DefaultBridgeFixtureTest*" --tests "*Http4kConsumerProofTest*"` | Yes |

### Sampling Rate
- **Per task commit:** the narrowest test-class filter from the table above matching the file(s) just touched.
- **Per wave merge:** the owning module's full `:module:test` run (not just the filtered subset).
- **Phase gate:** the full suite command above, `--continue`, with every module's PASS/FAIL/SKIP count
  captured and diffed against a pre-phase baseline run (capture the baseline BEFORE any DEDUP-0{1,2,5} edit
  lands, per this milestone's own standing "byte-identical pass/fail/skip counts" requirement).

### Wave 0 Gaps
- [ ] No existing test directly isolates `splitClassName`'s two current behaviors (bare vs. dot-qualified).
      Consider adding one small unit test exercising both shapes directly (not required by DEDUP-02's text,
      but would make the "zero behavior change" claim independently verifiable rather than only inferred from
      whole-module extraction tests passing). Flag to the planner as optional, not mandatory.
- [ ] `kettle-util` has zero existing test files; DEDUP-01 adds real logic there for the first time. Consider
      whether this phase should also add the module's first unit test for `freshName`/`OUTER_BASE_NAME`, or
      rely entirely on the two consuming modules' existing acceptance tests as the proof (acceptable given
      "zero new behavior," but the planner should decide and state it, not leave it implicit).
- None for DEDUP-05 — the 6 `deriveRecording` sites already have full acceptance-test coverage exercising the
  exact code path being refactored.

## Sources

### Primary (HIGH confidence — direct file reads of current repo state)
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (lines 75-104, 455-483) — read directly, 2026-11-04
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` (lines 1-45, 465-517) — read directly, 2026-11-04
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt` (lines 420-470) — read directly, 2026-11-04
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/JvmSignatureFacts.kt` (full file) — read directly, 2026-11-04
- `kettle-util/src/main/kotlin/dev/kettle/util/Name.kt` (full file) — read directly, 2026-11-04
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` (full file) — read directly, 2026-11-04
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssembler.kt` (full file, the distinct same-named class) — read directly, 2026-11-04
- `kettle-consumer/build.gradle.kts`, `kettle-testkit/build.gradle.kts`, `kettle-metadata-frontend/build.gradle.kts`, `kettle-compiler-plugin/build.gradle.kts`, `kettle-tasty-emitter/build.gradle.kts` — read directly for dependency-graph confirmation, 2026-11-04
- Repo-wide `grep` sweeps for `outerParamName`/`OUTER_BASE_NAME`, `splitClassName`/`SplitClassName`, `private fun derive(tmp`, `private fun deriveRecording` — run directly, 2026-11-04 (counts: 2/2/30/6 respectively, all confirmed)
- `.claude/skills/kettle-test-authoring/SKILL.md`, `.claude/skills/kettle-kotlin-idiom-helpers/SKILL.md` — read directly, 2026-11-04

### Secondary (MEDIUM confidence)
- `.planning/research/v2.10-cleanup-audit.md` — the seeding audit; used as a starting pointer for all three
  findings, but its DEDUP-02 conclusion was independently found to be imprecise (see above) and should not be
  trusted verbatim for that finding's exact behavior claims.

### Tertiary (LOW confidence)
- None used.

## Metadata

**Confidence breakdown:**
- DEDUP-01: HIGH — both sites read in full, bodies confirmed byte-identical, target module/dependency graph confirmed.
- DEDUP-02: HIGH — both sites read in full; the audit's own claim was found imprecise and the real divergence
  is now documented with a concrete, verified-compatible reconciliation design.
- DEDUP-05: HIGH on scope/count (30 files, 6 deriveRecording, re-grepped fresh), MEDIUM on the exact shared-helper
  shape (a specific generic design is proposed and reasoned through the module's own stated architecture
  constraint, but not itself compiled/run as part of this research — the planner/executor should treat the
  code sketch as a strong starting point, not a pre-verified final signature).

**Research date:** 2026-11-04
**Valid until:** 14 days (this is active-development source code in a fast-moving milestone; re-verify line
numbers before implementing if more than ~1 week elapses, since sibling phases 115-121 touch adjacent files
in the same modules).
