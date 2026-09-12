# Phase 36: Per-Unit Derivation Robustness - Research

**Researched:** 2026-09-12
**Domain:** Kotlin JVM engineering — internal codebase robustness fix (`kettle-consumer`), no external library adoption
**Confidence:** HIGH (all findings grounded in reading the real, current source of `DerivedJarAssembler.kt`, `Scala3TastyEmitter.kt`, `Scala3TreePickler.kt`, `RuntimeBackingPass.kt`, `TastyAttributionPass.kt`, existing tests, and this project's own prior-phase research docs — no external framework research applies to this phase)

## Summary

This phase adds a per-unit `try/catch` around the single `Scala3TastyEmitter().writeTo(...)` call inside
`DerivedJarAssembler.assembleFromModule`'s step-4 emit loop (`kettle-consumer/src/main/kotlin/dev/kettle/
consumer/DerivedJarAssembler.kt:127-133`), so one throwing unit is recorded as a located skip and every
other unit in the module still derives. The fix is small and entirely local to one file. Three things were
ground-truthed for this research that materially affect how the plan should be written:

1. **`DerivedJar.skipped` is NOT populated by `mapperUnsupported`/`frontEndDiagnostics`** (CONTEXT.md's
   phrasing is imprecise on this point — see Correction below). It is populated by exactly one field:
   `report.runtimeBacking.skipped`, i.e. `RuntimeBackingPass.Report.skipped` — a `List<String>` of
   human-readable, "safe to print in a build log" reason strings, always prefixed `"kettle: "`, printed by
   `ConsumerMain.kt` as `"Kettle: skipped $it"`. The new per-unit emission-failure skip must append into
   this SAME list (or a list merged into it before `DerivedJar` is constructed) using the SAME `"kettle: "`
   message convention, not invent a new field.
2. **The realistic exception surface below `Scala3TastyEmitter().writeTo(...)` is `RuntimeException`,
   not a narrower `IllegalArgumentException`/`IllegalStateException` pair.** Three distinct throw
   mechanisms were found in the emission call graph: Kotlin `require`/`requireNotNull` (→
   `IllegalArgumentException`), Kotlin `error(...)` (→ `IllegalStateException`), and one custom checked-ish
   exception, `StdlibResolutionException`, which extends `RuntimeException` directly (NOT
   `IllegalArgumentException`). A catch clause narrower than `RuntimeException` would silently let a real,
   already-observed failure mode (`StdlibResolutionException`) escape per-unit isolation.
3. **The real, still-open `Lens owner=null` bug (LENS-01) is confirmed as the only presently-reproducible
   real trigger that throws AT EMISSION TIME** (`IllegalArgumentException` from
   `Scala3TreePickler.typeRef`'s `requireNotNull(owner)`, line 1146) — but it will be FIXED by Phase 37,
   which will silently invalidate a regression fixture built around it. The `okhttp3.Handshake`/`Wildcard`/
   `MediaType`/`ByteString` "A1 family" crashes (`scala.MatchError: 162`) are **not usable triggers for this
   phase at all** — they throw inside real `scalac`, reading the TASTY back, never inside Kettle's own
   `Scala3TastyEmitter().writeTo(...)` call, so they are structurally invisible to this phase's catch site.

**Primary recommendation:** catch `RuntimeException` (not `Throwable`, not a narrower pair) around exactly
the `Scala3TastyEmitter().writeTo(...)` call; append a `"kettle: "`-prefixed message identifying the failed
unit and the causing exception into the SAME list that already flows into `DerivedJar.skipped` via
`RuntimeBackingPass.Report.skipped`; and build the regression fixture as a NEW, small, in-process-compiled
Kotlin source (via the project's existing `kctfork` dependency, added fresh to `kettle-consumer`'s test
source set) containing N good declarations plus one `Lens`-shaped declaration reproducing the real, still-
open LENS-01 root cause — with an explicit code comment/TODO pointing at Phase 37 so the fixture's
future obsolescence is a known, tracked fact, not a silent regression-test decay.

## User Constraints (from CONTEXT.md)

### Locked Decisions
- **Skip representation:** Reuse the EXISTING `DerivedJar.skipped: List<String>` field rather than
  inventing a new diagnostic channel.
- **Failure granularity:** Catch around each `Scala3TastyEmitter().writeTo(...)` call (one unit = one
  unopened `try`), not around the whole `for` loop.
- **What to catch:** Claude's discretion during planning/research — needs real measurement of what
  `Scala3TastyEmitter().writeTo(...)` can actually throw before deciding the catch type. Don't catch bare
  `Throwable`/swallow `OutOfMemoryError`-class problems — catch the realistic emission-failure exception
  types actually observed.
- **Regression proof shape:** A real fixture with N good units + 1 deliberately-throwing unit (reusing
  whatever real gap is easiest to construct a minimal synthetic trigger for, OR a synthetic fault-injection
  point if research finds no clean natural trigger) proving: (a) the N good units still derive correctly,
  (b) the bad unit shows up in `skipped`, (c) `assemble(...)` returns normally instead of throwing.

### Claude's Discretion
- Exact skip message format/wording in `skipped: List<String>`.
- Whether the fix needs any change to `MetadataDiagnostic`/`UnsupportedFeature` or stays entirely local to
  `DerivedJarAssembler.kt`.
- Logging/verbosity of a caught-and-skipped unit failure.

### Deferred Ideas (OUT OF SCOPE)
None new for this phase — the six other v1.5 gaps (LENS-01, FBOUND-01, COMPANION-01/02, DEFAULTBRIDGE-01,
VARARG-01, EXAMPLE-02) are already scoped to Phases 37-41; fixing any actual engine bug (Lens,
companion-backing, etc.) this robustness gap used to mask is explicitly OUT of this phase.

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| ROBUST-01 | `DerivedJarAssembler.assembleFromModule`'s emit loop isolates each unit's derivation failure with a per-unit `try/catch` — one throwing unit is recorded as a located skip and derivation of the rest of the jar continues, instead of aborting the whole jar | Exact throw site identified (`Scala3TreePickler.typeRef`'s `requireNotNull(owner)` and siblings); exact catch type recommended (`RuntimeException`); exact skip-list plumbing identified (`RuntimeBackingPass.Report.skipped` → `DerivedJar.skipped`); exact regression-fixture mechanism recommended (in-process `kctfork` compile of a minimal Lens-shaped source) |

## Correction to CONTEXT.md

CONTEXT.md's `<code_context>` section states `DerivedJar.skipped` is "already populated by mapper-level
refusals via `mapperUnsupported`/`frontEndDiagnostics`". **This is not accurate as read from the current
code** — `mapperUnsupported` and `frontEndDiagnostics` are their own SEPARATE fields on `DerivedJar`
(`DerivedJarAssembler.kt:56-57`), never merged into `skipped`. `skipped` is populated by exactly this one
line:

```kotlin
// DerivedJarAssembler.kt:156
return DerivedJar(outJar, report.runtimeBacking.skipped, report, frontEndDiagnostics, mapped.unsupported, mrjarReport)
//                        ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^ the ONLY source of `skipped`
```

`report` is `TastyAttributionPass.Report` (step 6), whose own `runtimeBacking` field is
`RuntimeBackingPass.Report` (step 6 internally runs `RuntimeBackingPass.run(work)` first). So the existing
"sibling located-skip mechanism" this phase should match is specifically `RuntimeBackingPass`'s own
`skippedReasons` accumulation pattern (see Code Examples below), not the mapper's `refuse()`/`mapperUnsupported`
mechanism. Both are real, both degrade gracefully, but they are structurally different — this correction
matters because the planner must decide whether the new per-unit skip is appended to `report.runtimeBacking.skipped`
itself, or collected in a new local list that gets CONCATENATED with `report.runtimeBacking.skipped` when
building the returned `DerivedJar` (recommended — keeps `RuntimeBackingPass` itself, an unrelated
`kettle-tasty-emitter` component, completely untouched, honoring the phase's frozen-boundary expectation
that only `kettle-consumer` changes).

## Architecture / The Code This Phase Touches

### Current control flow (`DerivedJarAssembler.kt`)

```kotlin
// step 4, lines 127-133 -- the exact site to change
for (unit in mapped.units) {
    Scala3TastyEmitter().writeTo(
        unit.unit,
        work,
        createRootClassFile = unit.kettleMustCreateRootClassFile && Files.notExists(work.resolve(unit.unit.classPath)),
    )
}

// step 6, line 143
val report = TastyAttributionPass.run(work)   // report.runtimeBacking.skipped already exists

// step 7 return, line 156
return DerivedJar(outJar, report.runtimeBacking.skipped, report, frontEndDiagnostics, mapped.unsupported, mrjarReport)
```

`DerivedJar.skipped` is documented (`DerivedJarAssembler.kt:41-43`) as meaning specifically "a runtime-
backing forwarder could not be verified against the real class" — this phase's new entries widen that
meaning to also cover "the emitter itself threw pickling this unit," which is a legitimate, compatible
widening (both are "this unit did not make it into a fully-formed derived jar, here's why"), not a
redefinition.

### Recommended shape of the fix

```kotlin
// step 4 (new) -- one unopened try per unit, collecting into a local list
val emissionFailures = mutableListOf<String>()
for (unit in mapped.units) {
    try {
        Scala3TastyEmitter().writeTo(
            unit.unit,
            work,
            createRootClassFile = unit.kettleMustCreateRootClassFile && Files.notExists(work.resolve(unit.unit.classPath)),
        )
    } catch (e: RuntimeException) {
        emissionFailures += "kettle: ${unit.unit.packageName}.${unit.unit.rootName} emission failed " +
            "(${e::class.simpleName}: ${e.message}); unit skipped from the derived jar"
    }
}
```

```kotlin
// step 7 return (new) -- concatenate, don't replace; keeps RuntimeBackingPass itself untouched
return DerivedJar(
    outJar,
    emissionFailures + report.runtimeBacking.skipped,
    report,
    frontEndDiagnostics,
    mapped.unsupported,
    mrjarReport,
)
```

`unit.unit.packageName` / `unit.unit.rootName` (`Scala3SourceUnit`, `kettle-model/src/main/kotlin/dev/kettle/
model/scala3/Scala3Tree.kt:739-741`) give a stable, always-present identity for the message — no need to
touch `Scala3SourceUnit` itself.

**Why `RuntimeException`, not `IllegalArgumentException`/`IllegalStateException`:** three distinct throw
mechanisms were found in the real call graph beneath `writeTo` (all measured by reading the actual source,
not assumed):

| Mechanism | Kotlin construct | Resulting exception | Where observed |
|---|---|---|---|
| Missing/invalid owner-qualification for a type-param reference | `requireNotNull(owner) { ... }` | `IllegalArgumentException` | `Scala3TreePickler.typeRef`, line 1146 — the real LENS-01 root cause |
| Unsupported applied type-param reference (HKT) | `require(!(...)) { ... }` | `IllegalArgumentException` | `Scala3TreePickler.requireSupportedReference`, line 1241 |
| Unresolvable label patch during DEFDEF assembly | `requireNotNull(picked.labels[...]) { ... }` | `IllegalArgumentException` | `Scala3TreePickler.kt`, line 1314 |
| Unsupported constant-pool tag while patching a class file | `error("unsupported constant pool tag $tag")` | `IllegalStateException` | `CompanionClassWriter.kt:66` (reachable via `addTastyAttributes`, called from `writeTo`'s root-class-file branch) |
| A stdlib type reference cannot be resolved against the given classpath | custom exception class | `StdlibResolutionException extends RuntimeException` (NOT `IllegalArgumentException`) | `dev.kettle.emitter.stdlib.ResolvedStdlibRef.kt:29-37`, thrown from `StdlibSymbols.kt:29,33` |

A catch clause of only `IllegalArgumentException` (or `IllegalArgumentException | IllegalStateException`)
would compile and pass the LENS-01-based fixture, but would silently let `StdlibResolutionException`
propagate uncaught — reintroducing exactly the whole-jar-abort failure mode this phase exists to close, for
a real, already-named exception class in the same module. `RuntimeException` is the narrowest supertype
that covers all three real mechanisms without also catching `Error`-class problems
(`OutOfMemoryError`/`StackOverflowError`), which CONTEXT.md explicitly says must stay uncaught.

### Why the A1-family crashes (`Handshake`/`Wildcard`/`MediaType`/`ByteString`) are NOT usable triggers here

Per `.planning/research/post-v1.4-candidates.md` Thread 2b's own correction note (re-confirmed by reading
`Scala3TreePickler.kt` directly): the A1 tag-confusion family throws `scala.MatchError: 162` inside real
**dotc's own unpickler**, when `scalac` later reads the `.tasty` bytes back — i.e. downstream of this
phase's own module boundary entirely, after the derived jar has already been written and handed to a
consumer's build. Kettle's own `Scala3TastyEmitter().writeTo(...)` call never throws for these cases; it
writes syntactically well-formed (if semantically wrong-tag) TASTY successfully. So none of the four A1
manifestations are catchable at this phase's catch site — they are irrelevant to this phase's regression
fixture, confirming CONTEXT.md's framing that LENS-01 (and only LENS-01) is the real, currently-open,
emission-time-throwing gap.

## Regression Fixture: Investigation and Recommendation

### The constraint

CONTEXT.md requires the fixture to prove, via the REAL production pipeline (`DerivedJarAssembler.assemble`,
not a hand-built `KModule`/`Scala3SourceUnit` bypass — matching this project's own "real fixture, real
re-run" convention from Phases 30-33): N good units still derive, the bad unit appears in `skipped`, and
`assemble(...)` returns normally. It also needs SOME deliberately-throwing trigger, and flags that the only
real one found (LENS-01) will be fixed by Phase 37 — so the fixture must either use a synthetic seam, or be
built so its future staleness is visible/tracked rather than silent.

### Two candidate approaches measured

**A. Extend the existing Gradle fixture-source-set convention** (what `dataEnumSealedFixture`,
`extContextFixture`, `signedFixture`, `mrjarFixture` all do — a dedicated Kotlin source set in
`kettle-testkit`, packaged by a `Jar` task, exposed via a `configurations.create(...) { isCanBeConsumed =
true }` "elements" configuration, wired into `kettle-consumer/build.gradle.kts` as a new resolvable
configuration plus a new `-Dkettle.<name>.jar=...` system property, per `kettle-consumer/build.gradle.kts:
28-105`). This is the project's dominant convention for "a real, once-compiled-at-build-time fixture jar."
**Cost:** touches two `build.gradle.kts` files, adds a new committed Kotlin source file, adds a new Gradle
configuration/task/artifact — heavier than this phase's fix itself, for a fixture that Phase 37 will make
non-triggering (the fixture would still compile and derive fine after LENS-01 is fixed, it would just stop
proving the isolation path — a silent, not loud, staleness).

**B. In-process compile via `kctfork`, then feed the real `DerivedJarAssembler.assemble(...)`.** The
project ALREADY uses `dev.zacsweers.kctfork:core:0.13.0` (`libs.versions.toml:42,54`) for exactly this
"compile a small Kotlin snippet in-process, run it through the real pipeline" pattern —
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt` is a full, working
harness for it (uses `KotlinCompilation()`, `inheritClassPath = true`, writes real `.class` files under
`outputDirectory`). `kettle-consumer` does NOT currently depend on `kctfork` (only `kettle-metadata-frontend`,
`kettle-model`, and `kettle-compiler-plugin` do today), but adding a `testImplementation(libs.kctfork.core)`
line is a one-line, test-scope-only build.gradle.kts change — much lighter than approach A, and does not
touch `kettle-testkit` at all. The existing `KettleCompilation` harness is specific to the COMPILER-PLUGIN
extraction path (`KettlePluginRegistrar`'s `onModuleExtracted` callback, an IR-time hook) — `kettle-consumer`
needs the METADATA-FRONTEND path instead (`MetadataModuleExtractor.extractFrom(plainJar, classpath)`, reading
an already-compiled jar's `kotlin-metadata-jvm` metadata), so this phase cannot reuse `KettleCompilation`
directly; it needs a small new test-only helper that: (1) runs a bare `KotlinCompilation()` (no Kettle
plugin registrar at all — this phase must NOT touch `kettle-compiler-plugin`) over the small Lens-shaped
source, (2) zips the resulting `outputDirectory` into a plain jar (the project already has this exact
"walk a directory, sort entries, zip deterministically" pattern inlined in `DerivedJarAssembler.
writeJarDeterministically`, lines 159-181 — reusable as a model, not as shared code, to keep the test
self-contained), (3) feeds that jar into `DerivedJarAssembler.assemble(...)` exactly like every existing
`kettle-consumer` test does.

### Recommendation: **B**, with an explicit staleness note

Approach B is recommended: lighter, self-contained inside `kettle-consumer/src/test`, needs no
`kettle-testkit`/build-graph changes, and exercises the REAL production pipeline end-to-end exactly like
`SealedRefusalTest.kt` already does (see Code Examples below for that test's own "mutate a real jar, feed
the real assembler" convention, which this fixture should mirror in spirit even though it needs a freshly-
compiled jar rather than a mutilated existing one). The Kotlin source to compile should be the SMALLEST
possible reproduction of the real LENS-01 shape confirmed in `Scala3TreePickler.typeRef` — e.g.:

```kotlin
// good unit(s) -- ordinary, unrelated to the trigger
class GoodOne(val x: Int)
class GoodTwo(val y: String)

// the deliberately-throwing unit -- reproduces the real, still-open LENS-01 shape
// (org.http4k.lens.LensInjector's own real signature, minimized):
// a method type parameter whose bound references an ENCLOSING class type parameter.
class LensInjector<IN, OUT> {
    fun <R : OUT> invoke(extract: (IN) -> R): R = TODO()
}
```

Write an explicit code comment on the test AND on the fixture source itself: **"This fixture's trigger is
LENS-01 (still open as of Phase 36). Phase 37 fixes LENS-01, which will make `LensInjector` compile and
emit cleanly — at that point this fixture will assert `skipped.isEmpty()` was expected to be false and FAIL
LOUDLY (not silently stop proving anything), which is the correct, visible signal to replace the trigger
shape with a still-open gap or a synthetic fault-injection seam."** This converts the "goes stale" risk
CONTEXT.md flagged into a loud, actionable test failure rather than a silent one — the test will assert
`result.skipped.isNotEmpty()` AND that exactly one of the N+1 units is missing/skipped, so if LENS-01 stops
throwing, that assertion breaks immediately in Phase 37's own regression run, not silently.

## Existing Test Patterns to Extend (`kettle-consumer/src/test`)

`DerivedJarAssemblerTest.kt` and `SealedRefusalTest.kt` are the two directly relevant precedents:

- **Fixture access convention:** a real jar path read from a JVM system property, injected by the Gradle
  test task via `inputs.files(...)` + `-Dkettle.<name>.jar=...` (`DerivedJarAssemblerTest.kt:21-24`,
  mirrored by `SealedRefusalTest.kt:33-37`). The recommended kctfork-based fixture does NOT need this —
  it compiles the jar fresh inside the `@Test` method itself (no new system property, no Gradle wiring).
- **Assertion convention:** always call the real `DerivedJarAssembler.assemble(plainJar, classpath,
  workRoot, outJar)` (never the private `assembleFromModule`), then assert on the returned `DerivedJar`'s
  fields directly — `result.skipped`, `result.mapperUnsupported`, `result.frontEndDiagnostics`,
  `Files.exists(result.jar)`. New tests for ROBUST-01 should follow this exact shape: one test asserting
  `result.skipped` contains exactly one entry naming the bad unit, one test asserting every good unit's
  `.tasty`/`.class` entries ARE present in `result.jar`, one test asserting `assemble(...)` returns
  normally (no exception) — i.e. the test method itself completing without an uncaught exception already
  proves this; JUnit needs no special assertion for "did not throw."
  - `@TempDir tmp: Path` for `workRoot`/`outJar`, every existing test's convention
      (`DerivedJarAssemblerTest.kt:47-48`, `SealedRefusalTest.kt:76-77`).
- **"Mutate a real jar, feed the real assembler" precedent:** `SealedRefusalTest.kt`'s `mutilatedJar(...)`
  helper (lines 48-72) — copies an existing fixture jar with one entry deliberately omitted, to force a
  located, non-fatal front-end/mapper refusal, then asserts the real assembler surfaces it via
  `result.mapperUnsupported` "without aborting the whole assembly" (`SealedRefusalTest.kt:217-247`). This
  is the closest existing precedent to what ROBUST-01 needs, one layer up the pipeline (mapper-level, not
  emission-level) — same "degrade gracefully, assert the surfaced skip, assert the jar still completes"
  shape this phase's own new test(s) should copy.
- **Determinism precedent:** `DeterministicAssemblyTest.kt` exists and re-runs `assemble(...)` twice,
  asserting byte-identical output — worth a quick read during planning if the new per-unit skip ordering
  needs to stay deterministic (skip messages should likely be emitted in `mapped.units` iteration order,
  which is itself already the front-end's stable declaration order, per this project's existing DJAR-03
  determinism guarantee referenced in `DerivedJarAssembler.kt`'s class KDoc).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Compiling a tiny Kotlin snippet to real bytecode inside a JUnit test | A hand-rolled `ProcessBuilder` invoking `kotlinc` | `dev.zacsweers.kctfork:core:0.13.0` (`KotlinCompilation()`), already a pinned, project-wide dependency (`libs.versions.toml:42,54`) | In-process, no external process/toolchain dependency, already proven working in `KettleCompilation.kt`; a hand-rolled subprocess invocation would need to resolve `kotlinc` itself, is slower, and duplicates infrastructure the project already has |
| Zipping a fresh output directory into a jar for the fixture | A new shared jar-writing utility class | Copy the existing `writeJarDeterministically`-style inline pattern (`DerivedJarAssembler.kt:159-181`) directly into the test, OR use `java.util.zip.ZipOutputStream` inline exactly as `SealedRefusalTest.kt`'s `mutilatedJar` already does (lines 61-70) | The project already has two independent, working inline examples of this exact "walk dir/entries, sort, zip" pattern; a shared utility is unnecessary generalization for a one-off test fixture |

**Key insight:** every piece of infrastructure this phase's regression fixture needs already exists
somewhere in the codebase (kctfork compilation, deterministic zipping) — the fixture is an assembly of
already-proven parts, not new machinery.

## Common Pitfalls

### Pitfall 1: Catching too narrowly and silently reopening the whole-jar-abort failure mode
**What goes wrong:** Catching only `IllegalArgumentException` (the LENS-01 exception type) makes the
LENS-01-based regression fixture pass, but `StdlibResolutionException` (a real, separately-named
`RuntimeException` subtype in the same emission call graph) still propagates uncaught, aborting the whole
`assemble(...)` call exactly as before.
**Why it happens:** The most visible, most-discussed trigger (LENS-01) has exactly one exception type, and
it is tempting to catch exactly that type and stop.
**How to avoid:** Catch `RuntimeException` (this research's recommendation), verified against the full set
of throw sites enumerated above, not just the one the regression fixture happens to exercise.
**Warning signs:** A catch clause listing specific exception CLASSES (`IllegalArgumentException`,
`IllegalStateException`) rather than a shared, sufficiently-broad SUPERCLASS.

### Pitfall 2: Merging the new skip list INTO `RuntimeBackingPass.Report` itself
**What goes wrong:** Threading the new per-unit emission-failure messages through
`RuntimeBackingPass.Report.skipped` (e.g. by passing them as a parameter into `TastyAttributionPass.run`)
touches `kettle-tasty-emitter/src/main`, violating this phase's frozen-boundary expectation
(`kettle-consumer` only).
**Why it happens:** `report.runtimeBacking.skipped` is the CURRENT sole source of `DerivedJar.skipped`, so
it is tempting to feed the new messages into that exact field to avoid a "two lists concatenated" shape.
**How to avoid:** Keep the new failures in a local list inside `DerivedJarAssembler.assembleFromModule`
and concatenate at the `DerivedJar(...)` construction call site (step 7) — `kettle-tasty-emitter` stays
byte-for-byte unchanged, exactly as the phase boundary requires.
**Warning signs:** Any edit touching a file under `kettle-tasty-emitter/src/main`.

### Pitfall 3: Regression fixture silently stops proving anything once LENS-01 is fixed (Phase 37)
**What goes wrong:** If the fixture only asserts "assemble does not throw" and "the good units are present,"
it will keep passing after Phase 37 fixes LENS-01 — but it will no longer be exercising the catch branch at
all (the `LensInjector` unit will simply emit successfully), so the test silently degrades from "proves
per-unit isolation" to "proves nothing about isolation."
**Why it happens:** The most natural assertions (no exception, good units present) are true whether or not
the catch branch actually fired.
**How to avoid:** Additionally assert `result.skipped.isNotEmpty()` AND that the skip message names the
`LensInjector`-shaped unit specifically — this assertion WILL fail the moment LENS-01 stops throwing,
surfacing the staleness loudly in Phase 37's own regression run rather than leaving a quietly-neutered test.
**Warning signs:** A test with no assertion at all on `result.skipped`'s contents/size.

### Pitfall 4: Reordering or non-determinism in the new skip messages
**What goes wrong:** If the new emission-failure catch appends to a `mutableListOf` in a way that races or
depends on iteration order that itself isn't already deterministic, `DerivedJar.skipped`'s ordering (and
hence anything hashing/comparing it, e.g. `DeterministicAssemblyTest.kt`) could vary run to run.
**Why it happens:** `for (unit in mapped.units)` is already a plain sequential loop (no parallelism), so
this is a low-risk pitfall in practice — flagged because DJAR-03's determinism guarantee is a load-bearing
project invariant (`DerivedJarAssembler.kt`'s own class KDoc) worth an explicit verification, not an
assumption.
**How to avoid:** Keep the emit loop sequential (already true — no change needed), and note in the plan
that `DeterministicAssemblyTest.kt`'s existing double-run-byte-identical assertion is itself sufficient
regression coverage for this pitfall — no NEW determinism test needed, just confirm the existing one still
passes.

## Code Examples

### The exact throw site the LENS-01-shaped fixture must trigger
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:1123-1148
private fun typeRef(
    ref: Scala3TypeRef,
    owner: Scala3ClassDef?,
    semantic: Boolean = false,
): ByteArray {
    requireSupportedReference(ref)
    if (ref.isApplied) return appliedType(ref, owner, semantic)
    val refOwner = ref.owner
    if (refOwner != null) { /* ... */ }
    if (!ref.isTypeParamRef) { /* ... */ }
    val enclosing =
        requireNotNull(owner) {
            "type-parameter reference '${ref.simpleName}' has no enclosing class to qualify it"
        }
    // ...
}
```

### The existing sibling located-skip mechanism to match in tone (`RuntimeBackingPass`)
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt:18-24,51-52
object RuntimeBackingPass {
    data class Report(
        val backed: List<Path> = emptyList(),
        val skipped: List<String> = emptyList(),
    )
    // ...
    if (spec.kind != RuntimeBackingKind.MODULE_FACADE && !Files.exists(rootClassFile)) {
        skippedReasons += "kettle: ${spec.rootInternalName}.class not found; runtime backing skipped"
    }
}
```

### How a skip is surfaced to a real consumer (message-format precedent)
```kotlin
// Source: kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt:32
derived.skipped.forEach { println("Kettle: skipped $it") }
```

### The "mutate/build a real jar, feed the real assembler, assert graceful degradation" test precedent
```kotlin
// Source: kettle-consumer/src/test/kotlin/dev/kettle/consumer/SealedRefusalTest.kt:217-247 (abridged)
@Test
fun `the real assembler surfaces the refusal via mapperUnsupported without aborting the whole assembly`(
    @TempDir tmp: Path,
) {
    val mutilated = mutilatedJar(tmp.resolve("mutilated.jar"), omittedEntry)
    val result = DerivedJarAssembler.assemble(
        plainJar = mutilated, classpath = listOf(kotlinStdlibJar), workRoot = tmp, outJar = tmp.resolve("derived.jar"),
    )
    val sealedRefusals = result.mapperUnsupported.filter { it.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE }
    assertEquals(1, sealedRefusals.size, /* ... */)
    assertTrue(Files.exists(result.jar), "expected assembly to succeed (never abort) and produce a derived jar at ${result.jar}")
}
```

### The in-process compilation harness to adapt (needs a metadata-frontend-path variant, not this exact class)
```kotlin
// Source: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt:37-51
object KettleCompilation {
    fun compile(vararg sources: Pair<String, String>, /* ... */): KettleCompilationResult =
        run(sources.map { (name, text) -> SourceFile.kotlin(name, text) }, /* ... */)
    // uses KotlinCompilation(), compilerPluginRegistrars, inheritClassPath = true
}
```
Phase 36's own fixture helper needs the SAME `KotlinCompilation()`/`inheritClassPath = true` shape but with
`compilerPluginRegistrars = emptyList()` (no Kettle plugin at all — this phase must not touch
`kettle-compiler-plugin`), reading the resulting `outputDirectory` and zipping it into a plain jar for
`MetadataModuleExtractor`/`DerivedJarAssembler` to consume, exactly as every other `kettle-consumer` test
already does with a pre-built fixture jar.

## State of the Art

Not applicable in the conventional sense (no external framework/library version drift here) — the one
relevant "state of the art" fact is internal: the A1 tag-confusion family (the ORIGINAL motivating crash
for this phase, per `post-v1.4-candidates.md` Thread 1: "this is *why* the Phase 30/31 findings were
whole-jar-fatal before this phase's fix") was fixed in v1.4 Phase 34.1. That fix does NOT reduce this
phase's own scope or urgency — Thread 1 and Thread 2b are explicit that the per-unit `try/catch` is "a
separate small robustness fix, still open," independently valuable as a future-gap de-risking measure
regardless of which specific gaps are currently open.

## Open Questions

1. **Should the new skip messages be prefixed identically to `RuntimeBackingPass`'s `"kettle: "` convention,
   or carry an additional marker distinguishing "emission failure" from "runtime-backing skip"?**
   - What we know: `ConsumerMain.kt` prints every entry uniformly as `"Kettle: skipped $it"` regardless of
     source — a caller cannot currently distinguish an emission-time skip from a runtime-backing skip except
     by reading the message text itself.
   - What's unclear: whether a future consumer (e.g. a build-tool plugin surfacing skip counts/categories)
     needs a structured distinction, or whether text-convention parity (matching `"kettle: <thing> ... ;
     ... skipped"`) is sufficient for this phase.
   - Recommendation: text-convention parity is sufficient for ROBUST-01's stated scope (CONTEXT.md
     explicitly leaves "exact skip message format/wording" to Claude's discretion, and explicitly says
     "Claude's Discretion: whether the fix needs any change to `MetadataDiagnostic`/`UnsupportedFeature` or
     stays entirely local to `DerivedJarAssembler.kt`" — leaning local/textual is the smaller, safer change).

2. **Does adding `testImplementation(libs.kctfork.core)` to `kettle-consumer/build.gradle.kts` need a
   `checkConsumerPurity`-style guard update?**
   - What we know: `kettle-consumer-support/build.gradle.kts` has a `checkConsumerPurity`-equivalent task
     failing the build if any build-tool (Gradle) API artifact is resolved; `kettle-metadata-frontend` has
     its own `checkFrontendPurity` excluding `kctfork` from a different purity scan.
   - What's unclear: whether `kettle-consumer/build.gradle.kts` has its own analogous purity-check task that
     enumerates allowed/excluded test dependencies, which a new `kctfork` test dependency might need adding
     to an allowlist for.
   - Recommendation: the planner should grep `kettle-consumer/build.gradle.kts` for any `check*Purity`-named
     task before finalizing the fixture-dependency plan step; not found during this research pass, but this
     research did not exhaustively read that entire build file end-to-end.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (JUnit Platform), via `tasks.test { useJUnitPlatform() }` (`kettle-consumer/build.gradle.kts:93-94`) |
| Config file | `kettle-consumer/build.gradle.kts` (no separate JUnit config file) |
| Quick run command | `./gradlew :kettle-consumer:test --tests "dev.kettle.consumer.DerivedJarAssemblerTest"` (and the new test class once named) |
| Full suite command | `./gradlew :kettle-consumer:test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|--------------|
| ROBUST-01 | A throwing unit is caught per-unit, recorded as a located skip, never aborts the whole jar | unit/integration (real `assemble()`, in-process-compiled fixture) | `./gradlew :kettle-consumer:test --tests "dev.kettle.consumer.*"` | ❌ Wave 0 — new test class needed |
| ROBUST-01 | Every other unit in the same module still derives successfully despite the throwing unit | integration (asserts `result.jar` contains every good unit's `.tasty`/`.class`) | `./gradlew :kettle-consumer:test --tests "dev.kettle.consumer.*"` | ❌ Wave 0 — same new test class |
| ROBUST-01 | Full `kettle-consumer` suite (and consuming modules) passes with zero regressions | full suite | `./gradlew :kettle-consumer:test :kettle-testkit:test` (kettle-testkit is the only module with a DIRECT `project(":kettle-consumer")` test dependency; `kettle-gradle-plugin`/`kettle-sbt-plugin`/`kettle-mill-plugin` consume `kettle-consumer` only as a resolved coordinate/tool artifact, not a compile-time source dependency — see Consuming Modules below) | ✅ existing suites |

### Consuming Modules (success criterion 4's "any consuming module" scope)
Measured by reading every module's build file for `kettle-consumer` references (Gradle `project(...)`, sbt
`libraryDependencies`, Mill `build.mill`):

| Module | Dependency shape | In scope for "zero regressions" re-run? |
|---|---|---|
| `kettle-testkit` | `testImplementation(project(":kettle-consumer"))` — a real, direct SOURCE test dependency (`kettle-testkit/build.gradle.kts:636`) | **Yes** — recompiles/relinks against `kettle-consumer`'s new code every run; run `:kettle-testkit:test` |
| `kettle-gradle-plugin` | Resolves `dev.kettle:kettle-consumer:$version` as a runtime TOOL artifact (`kettleConsumerTool` configuration, `kettle-gradle-plugin/build.gradle.kts:179`) + references the coordinate in its own published POM (line 198) — not a compile-time project dependency | Lower priority — only affected if the PUBLISHED artifact changes shape; this phase's change is source-internal to `DerivedJarAssembler`, no public API/POM shape change, so a re-run is a sanity check, not expected to catch anything new |
| `kettle-sbt-plugin` | Deliberately does NOT depend on `kettle-consumer` directly — only `kettle-consumer-support`, plus the coordinate carried as a `ModuleID` VALUE (`kettle-sbt-plugin/build.sbt:39-42`) | Same as above — lower priority, sanity-only |
| `kettle-mill-plugin` | References `kettle-consumer`'s coordinate in `build.mill` the same way the gradle/sbt plugins do (tool/coordinate reference, not a compile dependency) | Same as above — lower priority, sanity-only |
| `kettle-consumer-support` | No dependency on `kettle-consumer` at all (parallel/sibling module, mirrors its purity-check pattern only) | Not in scope |

**Conclusion for the plan:** the one module that MUST be re-run as part of "zero regressions" is
`kettle-testkit` (`:kettle-testkit:test`) — it has a real compile-time test dependency on `kettle-consumer`.
The three build-tool plugins reference `kettle-consumer` only as a published coordinate/tool artifact, not a
source dependency, so they are unaffected by an internal, non-API-shape-changing fix like this one; a full
local publish + plugin-level re-run is NOT required by this phase's own frozen-boundary/scope, though
nothing prevents the planner from adding it as an extra-safety verification step if time allows.

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-consumer:test --tests "dev.kettle.consumer.DerivedJarAssemblerTest" --tests "dev.kettle.consumer.<NewRobustnessTestClass>"`
- **Per wave merge:** `./gradlew :kettle-consumer:test :kettle-testkit:test`
- **Phase gate:** `./gradlew :kettle-consumer:test :kettle-testkit:test` green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt` (or similar
      name) — covers REQ ROBUST-01's three success criteria (located skip, other units survive, `assemble`
      returns normally); needs the new in-process-kctfork-compile-then-zip test helper described above.
- [ ] `testImplementation(libs.kctfork.core)` added to `kettle-consumer/build.gradle.kts` (new test-scope
      dependency; check for a `check*Purity`-style task first, per Open Question 2).
- [ ] No new production-side test infra needed — `DerivedJarAssembler.kt`'s own change is the smallest part
      of this phase; the fixture-compilation helper is the only genuinely new piece of test infrastructure.

## Sources

### Primary (HIGH confidence — direct source reads, this session)
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` (full file) — emit loop, `DerivedJar` shape, `skipped` provenance
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt` (full file) — `writeTo`'s call graph
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (targeted reads: lines 590-630, 1100-1270, 1310-1320) — the exact LENS-01 throw site (`requireNotNull(owner)`, line 1146) and every other `require`/`requireNotNull` in the pickler
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` (full file) — `Report.skipped`'s shape and message convention
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionPass.kt` (full file) — confirms `report.runtimeBacking` plumbing
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/ResolvedStdlibRef.kt` — `StdlibResolutionException` definition (extends `RuntimeException` directly)
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt:32` — the `"Kettle: skipped $it"` print convention
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/DerivedJarAssemblerTest.kt`, `SealedRefusalTest.kt` (full files) — existing test patterns/conventions to extend
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt` (full file) — the project's existing `kctfork` in-process-compilation harness precedent
- `gradle/libs.versions.toml` — `kctfork = "0.13.0"`, `dev.zacsweers.kctfork:core`
- `kettle-consumer/build.gradle.kts`, `kettle-testkit/build.gradle.kts`, `kettle-gradle-plugin/build.gradle.kts`, `kettle-sbt-plugin/build.sbt`, `kettle-mill-plugin/build.mill`, `kettle-consumer-support/build.gradle.kts` — consuming-module dependency-shape survey (grep + targeted reads)
- `.planning/phases/36-per-unit-derivation-robustness/36-CONTEXT.md`, `.planning/REQUIREMENTS.md`, `.planning/STATE.md` — upstream scope/constraints

### Secondary (MEDIUM confidence)
- `.planning/research/post-v1.4-candidates.md` (Threads 1, 2, 2b) — root-cause narrative for LENS-01 and why the A1 family is structurally out of scope for this phase's catch site; cross-checked directly against the real `Scala3TreePickler.kt` source (agrees) rather than taken at face value

### Tertiary (LOW confidence)
None — no WebSearch/Context7 lookups were needed or performed; this phase's domain is entirely this
project's own internal Kotlin source, not an external library/framework whose documentation could drift.

## Metadata

**Confidence breakdown:**
- Standard stack: N/A — no external library adoption; the one dependency touched (`kctfork`) is already
  pinned project-wide and its exact version/usage was read directly, not searched
- Architecture: HIGH — the exact throw site, exact skip-list plumbing, and exact frozen-boundary shape were
  all confirmed by reading the real current source, not inferred
- Pitfalls: HIGH — each pitfall (narrow catch, boundary violation, stale fixture, ordering) is grounded in a
  specific, cited line of real source or a specific, cited project convention (DJAR-03)

**Research date:** 2026-09-12
**Valid until:** Until Phase 37 lands (LENS-01 fix) — at which point the recommended regression fixture's
trigger shape becomes stale by design (see Pitfall 3) and must be revisited; otherwise stable (no external
version drift risk for this phase's domain).
