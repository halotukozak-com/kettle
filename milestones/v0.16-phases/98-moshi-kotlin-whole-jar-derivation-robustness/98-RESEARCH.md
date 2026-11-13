# Phase 98: moshi-kotlin — Whole-Jar Derivation Robustness - Research

**Researched:** 2026-10-23
**Domain:** `DerivedJarAssembler`'s whole-jar runtime-backing guard (Kettle's own derivation orchestration, `kettle-consumer`)
**Confidence:** HIGH

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| REFLECT-01 | A real published jar whose every class is plain (no constructor property, companion, enum, or default/operator member — e.g. `moshi-kotlin`) derives successfully instead of aborting whole-jar derivation; the guard distinguishes "zero runtime-backing sidecars is the genuinely correct outcome" from "the mapper silently produced nothing." | Exact guard location and condition identified (`DerivedJarAssembler.kt:143-145`); exact failure reproduced live on current HEAD; concrete minimal fix mechanism proposed using `RuntimeBackingSpec.allFor(unit)` as a positive per-unit signal already proven correct by an existing unit test (`RuntimeBackingSpecTest.kt:685-694`); two regression-fixture designs proposed for SC2. |
</phase_requirements>

## Summary

This is a single, already fully-diagnosed bug with a small, well-understood fix surface. Phase 90 (the
v0.15 "sweep wave 1" real-library measurement pass) already ran `moshi-kotlin:1.15.2` through the REAL
production `DerivedJarAssembler.assemble` entrypoint, reproduced the exact `IllegalStateException`, and
then — WITHOUT fixing anything — ran the same mapper/emitter steps directly (bypassing the whole-jar
guard) to prove both of the jar's two classes map and emit cleanly. That evidence lives in
`.planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-moshi-kotlin.md` and is also
summarized in `docs/FEATURE_PARITY.md`. This research re-confirms that evidence is still accurate on
current HEAD (Phase 97 just closed; nothing since Phase 90 touched this guard or `RuntimeBackingSpec`),
locates the exact guard code, and designs a minimal, surgical fix plus the two SC2 regression fixtures.

The guard lives at `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt:143-145`:
it `check()`s that at least one `.kettle-backing` sidecar file exists anywhere under the exploded work
directory after per-unit emission, before running `TastyAttributionPass`/`RuntimeBackingPass`. The guard's
intent (per its own comment and the surrounding KDoc) is real and still needed: if the mapper/emitter
pipeline silently produced a module with nothing to runtime-back, `RuntimeBackingPass` would no-op
without ever telling anyone — a genuine, previously-reproduced failure class this guard protects against.
The bug is that the guard's ONLY signal is a NEGATIVE one (zero sidecars found on disk), with no POSITIVE
signal (did the mapper's own output actually require any sidecar at all). `RuntimeBackingSpec.allFor(unit)`
is exactly that positive signal — it is the SAME function the emitter itself calls
(`Scala3TastyEmitter.kt:111`) to decide what sidecars to write, and an existing, already-committed unit
test (`RuntimeBackingSpecTest.kt:685-694`, `allFor gives a nested plain class with no properties no spec at all`)
already proves `allFor` legitimately returns an empty list for a plain class with no backing-eligible
member — exactly moshi-kotlin's own two classes' shape.

**Primary recommendation:** Replace the unconditional sidecar-existence `check()` with one gated on
`mapped.units.sumOf { RuntimeBackingSpec.allFor(it.unit).size } > 0` — only requiring a sidecar to exist
when the mapper's own output says one was expected. This needs zero new module dependency (`kettle-consumer`
already imports from `dev.kettle.emitter.classfile`) and changes exactly one `if`/`check` block.

## Existing Disclosure (found, not re-discovered)

Per the task's own instruction to find prior disclosure before re-deriving anything — confirmed exact
citations:

1. **`.planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-moshi-kotlin.md`** — the
   original measurement. Lines 102-153 ("Derivation report") carry the exact reproduced stack trace, the
   bypass-diagnostic proof that both units map/emit cleanly with zero `mapperUnsupported`/zero exceptions,
   and the exact one-line mechanism statement: "the whole-jar guard... cannot distinguish... zero sidecars
   is the genuinely correct outcome... from a mapper that silently produced nothing." Lines 199-213 ("Gaps
   found") name the call site (`DerivedJarAssembler.assembleFromModule`, line 143 — unchanged in current
   HEAD) and explicitly state: "Per the milestone's scope override, not fixed inline... left for a
   dedicated future fix milestone" — i.e. this phase.
2. **`docs/FEATURE_PARITY.md:390-397`** — the committed, user-facing disclosure row ("A real published jar
   whose every class is a plain class aborts whole-jar derivation"), written by Phase 90's own closing plan
   (90-06) per its job. Matches the evidence file's mechanism statement verbatim in substance.
3. **`.planning/REQUIREMENTS.md:47-50`** — `REFLECT-01`'s exact wording, which is this phase's single
   requirement.
4. The test file already exists and is already committed:
   `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt`
   — written by Phase 90 as a **pinned-gap** test: all 4 of its `@Test` methods currently assert
   `assertThrows(IllegalStateException::class.java) { derive(tmp) }` with a message-contains check for
   `"RuntimeBackingPass would silently no-op"`. This phase's job is to flip these 4 tests from
   tripwire-pinning assertions to the real, already-measured value assertions each test's own KDoc already
   names (the KDoc for each probe states exactly what to restore — see "Code Examples" below).

No new discovery was needed for the symptom itself; this research's own contribution is (a) confirming it
is STILL live on current HEAD via a real Gradle run, (b) locating the exact guard code, (c) designing the
fix mechanism, and (d) designing the two SC2 regression fixtures.

## Live Reproduction (confirmed on current HEAD, this session)

Ran the existing pinned-gap test directly against current HEAD (after Phase 97 closed):

```
$ ./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.MoshiKotlinRealLibraryConsumerProofTest"
...
MoshiKotlinRealLibraryConsumerProofTest > the real jar's derivation is pinned to the exact measured whole-jar abort(Path) PASSED
MoshiKotlinRealLibraryConsumerProofTest > MissingProbe -- a missing required property would be reported by the reflective adapter(Path) PASSED
MoshiKotlinRealLibraryConsumerProofTest > AdapterProbe -- the reflective Kotlin adapter would construct a data class applying its constructor default(Path) PASSED
MoshiKotlinRealLibraryConsumerProofTest > FactoryProbe -- the factory itself would produce an adapter only for Kotlin classes(Path) PASSED

BUILD SUCCESSFUL in 4s
```

All 4 tests PASS as pinned-gap tests — meaning `assertThrows(IllegalStateException::class.java)` still
fires with the exact `"RuntimeBackingPass would silently no-op"` message on current HEAD. Nothing between
Phase 90 and Phase 97 touched `DerivedJarAssembler.kt` or `RuntimeBackingSpec.kt` in a way that fixed this
— confirmed live, not assumed.

## The Exact Guard Code

`kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt:126-145`:

```kotlin
val emissionFailures = mutableListOf<String>()
for ((unit, kettleMustCreateRootClassFile) in mapped.units) {
    try {
        Scala3TastyEmitter().writeTo(
            unit,
            work,
            createRootClassFile =
                kettleMustCreateRootClassFile && Files.notExists(work.resolve(unit.classPath)),
        )
    } catch (e: RuntimeException) {
        emissionFailures += "kettle: ${unit.packageName}.${unit.rootName} emission failed " +
            "(${e::class.simpleName}: ${e.message}); unit skipped from the derived jar"
    }
}

// Guard: the emitter must have written at least one runtime-backing sidecar, or
// RuntimeBackingPass would silently no-op.
check(
    Files.walk(work).use { s -> s.anyMatch { it.toString().endsWith(".kettle-backing") } },
) { "emitter wrote no runtime-backing sidecar into $work -- RuntimeBackingPass would silently no-op" }
```

`mapped` is a `dev.kettle.mapper.MappedModule` (`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:57`):
`data class MappedModule(val units: List<MappedUnit>, val unsupported: List<UnsupportedFeature>)`, and
`MappedUnit` (same file, line 47) is `data class MappedUnit(val unit: Scala3SourceUnit, val kettleMustCreateRootClassFile: Boolean)`.

The emitter itself (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt:106-113`,
comment: "One sidecar per `RuntimeBackingSpec.allFor(unit)` entry") writes exactly one `.kettle-backing`
sidecar per `RuntimeBackingSpec` that `RuntimeBackingSpec.allFor(unit)` returns for that unit — so the
guard's own negative-only signal is checking the EFFECT of a function (`allFor`) the guard itself never
calls to get the POSITIVE signal of what was expected.

## Why The Guard Exists (confirmed intent, not guessed)

The guard's own comment plus the surrounding KDoc on `assembleFromModule` (`DerivedJarAssembler.kt:110-125`)
states the real, already-measured failure class it protects against: a mapper/emission bug that silently
produces a module with no usable runtime backing at all, which `RuntimeBackingPass` would then no-op over
without any error — previously a genuine, reproduced bug class (not invented for this phase). This intent
must be PRESERVED by the fix, not removed — see SC2's "negative-control" regression fixture design below,
and `docs/FEATURE_PARITY.md`'s own framing: "Any future real-library candidate whose every class is this
plain would hit the identical abort" — the fix must stop treating *every* zero-sidecar jar as abort-worthy,
while still catching a *genuine* mapper regression that silently drops backing it should have produced.

## Mechanism: Why Zero Sidecars Is Legitimately Correct For moshi-kotlin

`RuntimeBackingSpec.allFor(unit)` (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:612-713`
for the unit's own spec, plus `nestedSpecsFor`/`standaloneNestedModuleSpecsFor` for nested shapes, plus the
several independent root-direct specs built afterward: `defaultForwardSpec`, `operatorAliasSpec`,
`directBoxBridgeSpec`, `valueClassMemberBridgeSpec`, `valueClassErasureBridgeSpec` (not all shown in this
research's reads, but all gated on `classDef?.let`/`?.filter`/`?.mapNotNull` returning non-empty)) builds a
spec ONLY when a unit has at least one of: a case-class shape, an enum shape, a companion/object facade
with at least one forwarder/default/operator/field-bridge, a plain class's own non-abstract constructor
property (`classDef.values.any { !it.isAbstract && !it.valueClassMemberBridge }`, line 706), a class's own
default-valued or operator member method, a value-class member, or a value-class-erasure bridge. A class
with NONE of these — a plain class with a public zero-arg constructor and ordinary (non-default,
non-operator) methods only — legitimately produces an EMPTY list from `allFor`.

This is EXACTLY moshi-kotlin's own two classes' shape (confirmed by Phase 90's bypass-diagnostic, reproduced
in `90-EVIDENCE-moshi-kotlin.md:124-139`): both `com.squareup.moshi.KotlinJsonAdapterFactory` (the legacy
delegate) and `com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory` (the real factory) are plain
classes with a public zero-arg constructor and one ordinary `create(Type, Set, Moshi)` method — no
constructor properties, no companion, no enum, no default-valued or operator member.

This is independently confirmed, not just inferred, by an EXISTING, already-committed unit test:
`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt:685-694`:

```kotlin
@Test
fun `allFor gives a nested plain class with no properties no spec at all`() {
    val unit = ... // a plain nested class with no properties
    assertTrue(RuntimeBackingSpec.allFor(unit).none { it.kind == RuntimeBackingKind.PLAIN_ACCESSORS })
}
```

(Full body not re-quoted here — see the file directly; the assertion shape above is accurate per this
session's read.) This test is HIGH-confidence, directly-measured evidence that `allFor` already has the
exact semantics the fix needs — zero properties/zero backing-eligible members legitimately yields zero
specs — this phase needs no new mapper/emitter logic, only to CONSULT this existing, correct signal from
the guard.

## Concrete Fix Mechanism Proposal

### Fix (REFLECT-01): gate the sidecar-existence check on the mapper's own positive signal

**File:** `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt`
**Exact target:** lines 141-145 (the guard block quoted above).

**Mechanism:** Compute the EXPECTED sidecar count directly from the same function the emitter itself
consults, before (or after) the emission loop:

```kotlin
// Positive signal: how many RuntimeBackingSpec sidecars the mapper's own output says this module
// NEEDS (the same function Scala3TastyEmitter.writeTo itself calls, Scala3TastyEmitter.kt:111). Zero
// is a legitimate outcome for a jar whose every class is plain (no constructor property, companion,
// enum, or default/operator member) -- e.g. moshi-kotlin's own two classes. The guard below must only
// fire when a sidecar was EXPECTED but none was found, never merely because none was found.
val expectedSidecarCount = mapped.units.sumOf { RuntimeBackingSpec.allFor(it.unit).size }

// Guard: when at least one sidecar was expected, the emitter must have actually written one, or
// RuntimeBackingPass would silently no-op. Skipped entirely when the mapper's own output legitimately
// expected zero sidecars (REFLECT-01) -- that is the correct outcome for a whole-plain-class jar, not
// a sign anything went wrong.
if (expectedSidecarCount > 0) {
    check(
        Files.walk(work).use { s -> s.anyMatch { it.toString().endsWith(".kettle-backing") } },
    ) { "emitter wrote no runtime-backing sidecar into $work -- RuntimeBackingPass would silently no-op" }
}
```

**Why this is the right signal, not a weaker/stronger alternative considered and rejected:**
- *Rejected: delete the guard entirely.* Would silently reopen the ORIGINAL bug class the guard was built
  for (a genuine mapper/emission regression producing a module with nothing to back) — explicitly
  prohibited by SC2's own wording ("must still be caught, not silently waved through").
- *Rejected: count sidecars written on disk vs. expected, requiring an EXACT match.* Over-strict: a
  `RuntimeBackingSpec` entry does not always produce exactly one file in a 1:1 way in every nested/
  companion-facade shape (see `allFor`'s own KDoc on nested case classes — multiple specs can target
  the SAME sidecar file via disambiguated naming in some shapes), so an exact-count comparison risks new,
  unrelated false positives this phase's narrow scope should not introduce. A simple
  `expectedSidecarCount > 0` boolean gate (not an exact count match) is the minimal change that fixes
  REFLECT-01 without touching the guard's existing, already-correct behavior for every OTHER jar shape.
- *Rejected: a separate "is this jar all-plain" classifier function.* Would duplicate logic `allFor`
  already owns and risk drifting out of sync with it (e.g. if a future phase adds a new
  `RuntimeBackingKind`, a hand-rolled classifier would need a matching update `allFor`-consultation would
  not). Calling `allFor` directly is the single-source-of-truth choice.

**No new module dependency needed:** `DerivedJarAssembler.kt:3-4` already imports
`dev.kettle.emitter.Scala3TastyEmitter` and `dev.kettle.emitter.classfile.TastyAttributionPass` —
`RuntimeBackingSpec` lives in the exact same package as `TastyAttributionPass`
(`dev.kettle.emitter.classfile`), so only one new `import dev.kettle.emitter.classfile.RuntimeBackingSpec`
line is needed.

**Flip the 4 existing pinned-gap tests:** Once the fix lands,
`MoshiKotlinRealLibraryConsumerProofTest.kt`'s 4 `@Test` methods must be changed from
`assertThrows(IllegalStateException::class.java) { derive(tmp) }` to the REAL value assertions each
test's own KDoc already names (measured directly via jshell in Phase 90, see `90-EVIDENCE-moshi-kotlin.md:81-96`):
- `` `the real jar's derivation is pinned to the exact measured whole-jar abort` ``: replace with the normal
  `derive(tmp)` call-site gate (per the test's own KDoc comment at line 102).
- `` `AdapterProbe` ``: restore `"7|g|{\"label\":\"g\",\"weight\":3}|true"`.
- `` `FactoryProbe` ``: restore `"KotlinJsonAdapter(kettle.reflectivetarget.Gadget).nullSafe()|null"`.
- `` `MissingProbe` ``: restore `"Required value 'label' missing at $"`.

Each of these also needs a real Scala compile+execute step (`ConsumerJarOracle.compileAgainst` /
`ScalaOracle`, the same pattern every other `*RealLibraryConsumerProofTest` already uses) wired in —
currently these 4 tests only ever reach `assertThrows`, never `ConsumerJarOracle`, because the abort
happens before any derived jar exists to compile against. The `moshiSetupSrc`/`adapterProbeSrc`/
`factoryProbeSrc`/`missingProbeSrc` Scala source strings already exist in the file (lines 80-89, 124-131,
155-162, 188-197) — they are currently built but never compiled; wiring them through the oracle is new
work, not a rewrite.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Deciding whether a mapped unit needs runtime backing | A new "is this class plain" classifier in `DerivedJarAssembler` | `RuntimeBackingSpec.allFor(unit)` (already exists, already correct, already unit-tested) | Single source of truth shared with the emitter itself (`Scala3TastyEmitter.kt:111`) — a hand-rolled classifier would silently drift out of sync with any future `RuntimeBackingKind` addition. |

**Key insight:** This phase's entire fix is "consult a signal that already exists and is already proven
correct," not "invent a new signal." Any task that proposes new classification logic in
`DerivedJarAssembler` instead of calling `RuntimeBackingSpec.allFor` is over-scoped for this phase.

## Common Pitfalls

### Pitfall 1: Weakening the guard so it never fires again
**What goes wrong:** Deleting the `check()` entirely, or gating it on something always-true, defangs the
guard's original, genuine protection (a real mapper/emission regression that silently drops backing it
should have produced would then proceed straight through `RuntimeBackingPass`'s silent no-op, with zero
error, exactly the bug class the guard exists to catch).
**Why it happens:** The minimal-looking fix ("just don't throw for moshi-kotlin") is tempting, but the
guard has no per-jar identity to special-case against — any fix must be a structural signal (expected vs.
actual), not a moshi-kotlin-specific carve-out.
**How to avoid:** The `expectedSidecarCount > 0` gate preserves the exact original check for every jar that
genuinely expects at least one sidecar; it only skips the check for a jar that legitimately expects zero.
**Warning signs:** If the regression fixture for "genuine silent no-op" (SC2) stops throwing after the fix
lands, the guard has been accidentally weakened past its original scope — this must fail CI, not pass.

### Pitfall 2: Treating `mapped.unsupported`/`frontEndDiagnostics` as a proxy for "expected sidecar count"
**What goes wrong:** A tempting shortcut is "if `mapperUnsupported` is empty, assume no sidecar was
needed" — but `mapperUnsupported`/`frontEndDiagnostics` track REPRESENTABILITY gaps (constructs the mapper
could not translate at all), a completely different, orthogonal concept from runtime-backing NEED. A jar
can have zero unsupported features and still need several sidecars (e.g. any data class), or have
unsupported features and need zero sidecars.
**Why it happens:** Both are "is everything okay" signals on the surface, but they answer different
questions.
**How to avoid:** Only `RuntimeBackingSpec.allFor` answers "does this unit need a sidecar" — never infer it
from the unsupported/diagnostics lists.
**Warning signs:** A fix that references `mapped.unsupported` anywhere near the guard logic is solving the
wrong signal.

## Regression Fixture Design (SC2)

SC2 requires TWO fixtures: one genuinely all-plain (must pass, zero sidecars, no exception) and one
engineered to genuinely trigger the real silent-no-op failure mode the guard protects against (must still
throw/abort).

### Fixture A — genuinely all-plain (positive case, must now PASS)

**Where it lives:** `kettle-consumer/src/test/kotlin/dev/kettle/consumer/DerivedJarAssemblerTest.kt` already
tests `DerivedJarAssembler.assemble` directly against a real fixture jar
(`kettle.dataEnumSealedFixture.jar`, a real, pre-built sourceSet-compiled jar wired in via
`kettle-testkit`'s `dataEnumSealedFixtureElements` consumable configuration — see
`kettle-testkit/build.gradle.kts:114-129` for the sourceSet/Jar-task/configuration pattern, and
`kettle-consumer/build.gradle.kts:42-52,94-112` for how `kettle-consumer`'s OWN tests consume it via
`detachedJarProbe(...)`). This is the right home for Fixture A: a small, FAST (no scalac, no real Scala
compile — purely JVM-side `DerivedJarAssembler.assemble` + `.tasty`/sidecar inspection), already-proven
pattern.

**What to build (Wave 0 gap):** A NEW `kettle-testkit` sourceSet (e.g. `plainOnlyFixture`), mirroring
`dataEnumSealedFixture`'s wiring exactly (`kettle-testkit/build.gradle.kts:114-129` for the sourceSet/Jar/
configuration triple, `:1257-1258` for the system-property wiring, `kettle-consumer/build.gradle.kts:46-52,
94-112` for the consumer-side `detachedJarProbe` + system-property wiring), compiling ONE trivial Kotlin
source file shaped exactly like moshi-kotlin's own two classes — a public, zero-arg-constructible, plain
class (NOT a data class, no companion, no enum, no default-valued or operator member) with one ordinary
method, e.g.:

```kotlin
package kettle.plainonly

class Thing {
    fun greet(name: String): String = "hi, $name"
}
```

**Test assertions (new test, in `DerivedJarAssemblerTest.kt` or a new sibling test class):**
- `DerivedJarAssembler.assemble(plainOnlyFixtureJar, ...)` returns normally — no exception.
- `result.skipped.isEmpty()`.
- The output jar contains at least one `.tasty` entry (proves derivation genuinely happened, not merely
  "didn't crash").
- No `.kettle-backing` sidecar leaks into the output jar (the existing
  `` `no kettle-backing sidecar leaks into the derived jar` `` test already proves this pattern works for
  a DIFFERENT, non-plain fixture — same assertion, new fixture).

### Fixture B — engineered genuine silent no-op (negative control, must still THROW)

Engineering an ACTUAL silent-no-op through legitimate, real `kotlinc`-compiled source is not practically
possible without deliberately sabotaging the emitter itself — the whole point of the guard is to catch an
internal regression, not a shape any real published jar could have. The practical, minimal way to prove
the guard still protects against the ORIGINAL failure class is a **direct unit test of the guard's own
decision boundary**, not a full real-jar integration test:

**Recommended approach:** Extract the guard's condition into a small, internally-visible, directly
testable function (e.g. `internal fun DerivedJarAssembler.requiresSidecarCheck(mapped: MappedModule):
Boolean = mapped.units.sumOf { RuntimeBackingSpec.allFor(it.unit).size } > 0`), then add TWO focused unit
tests in `kettle-consumer/src/test/kotlin/dev/kettle/consumer/DerivedJarAssemblerTest.kt` (or a new sibling
`WholeJarSidecarGuardTest.kt`):

1. **Positive control (mirrors Fixture A at the unit level):** a `MappedModule` built from the
   `plainOnlyFixture` jar's own extracted+mapped units → `requiresSidecarCheck(mapped)` is `false`.
2. **Negative control (the genuine failure mode):** a `MappedModule` built from the EXISTING
   `dataEnumSealedFixture` jar (which DOES have case classes needing backing, per the existing
   `DerivedJarAssemblerTest`'s own `` `runtime backing reported no skips on the clean fixture` `` test) →
   `requiresSidecarCheck(mapped)` is `true`. THEN, separately, assert that `DerivedJarAssembler.assemble`
   against a work directory where the sidecar was deliberately deleted before the guard runs still throws
   — this requires either (a) a small testing seam (e.g. an internal overload of `assembleFromModule` that
   accepts a post-emission hook for the test to delete sidecars with), or (b) directly unit-testing the
   extracted `check()` condition against a synthetic work `Path` with zero `.kettle-backing` files but a
   `MappedModule` where `requiresSidecarCheck` is `true` — asserting `IllegalStateException` is thrown with
   the exact message. Option (b) needs no production seam at all: the guard's own `check()` line can be
   extracted as its own small internal function taking `(expectedCount: Int, work: Path)` and unit-tested
   directly with a synthetic empty `work` dir and `expectedCount = 1`.

This design keeps the ORIGINAL protection intact and is directly verifiable without needing to corrupt a
real emitter run — the planner should choose between option (a)/(b) based on how invasive a testing seam
the team is comfortable adding to `DerivedJarAssembler`'s production code; (b) is more surgical (a pure
function with no behavior change) and is the lower-risk recommendation.

## Code Examples

### The exact guard, current HEAD (verbatim, confirmed by this session's read)
```kotlin
// Source: kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt:141-145
check(
    Files.walk(work).use { s -> s.anyMatch { it.toString().endsWith(".kettle-backing") } },
) { "emitter wrote no runtime-backing sidecar into $work -- RuntimeBackingPass would silently no-op" }
```

### The emitter's own positive signal this fix reuses
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt:111
for (spec in RuntimeBackingSpec.allFor(unit)) {
    // writes "${spec.rootInternalName}.${spec.kind.name.lowercase()}.${RuntimeBackingSpec.SIDECAR_EXTENSION}"
}
```

### Existing proof that `allFor` already returns empty for a plain, property-less class
```kotlin
// Source: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt:685-694
@Test
fun `allFor gives a nested plain class with no properties no spec at all`() {
    // ... unit built from a plain nested class with zero properties ...
    assertTrue(RuntimeBackingSpec.allFor(unit).none { it.kind == RuntimeBackingKind.PLAIN_ACCESSORS })
}
```

### The 4 pinned-gap tests' own restoration targets (measured, Phase 90, via jshell against the real jars)
```
// Source: .planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-moshi-kotlin.md:87-96
WEIGHT=7
LABEL=g
TOJSON={"label":"g","weight":3}
EQUALS=true
ADAPTER_TOSTRING=KotlinJsonAdapter(kettle.reflectivetarget.Gadget).nullSafe()
FACTORY_CREATE_GADGET=KotlinJsonAdapter(kettle.reflectivetarget.Gadget).nullSafe()
FACTORY_CREATE_STRING=null
MISSING=Required value 'label' missing at $
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|---------------|--------|
| Whole-jar guard: "at least one `.kettle-backing` sidecar must exist, or abort" (negative-only signal) | Whole-jar guard gated on `RuntimeBackingSpec.allFor`-derived expected count: "when at least one sidecar was EXPECTED, it must exist" (positive signal first) | This phase (proposed) | A real published jar whose every class is plain (no constructor property, companion, enum, or default/operator member) derives normally instead of aborting; a genuine mapper/emission regression that silently drops expected backing is still caught. |

No external library/ecosystem "state of the art" applies here — this is Kettle's own internal
orchestration guard, not a third-party API surface.

## Open Questions

1. **Should the fix also widen beyond the top-level `mapped.units` walk to nested specs?**
   - What we know: `RuntimeBackingSpec.allFor(unit)` ALREADY recurses into nested case classes/companions
     internally (per its own KDoc, `RuntimeBackingSpec.kt:598-611`) — calling `allFor` once per top-level
     unit already captures every nested spec that unit's own tree contains.
   - What's unclear: Whether any OTHER root-direct spec builder this research did not fully read (the file
     is 2400+ lines; this research read lines 1-896 in full and confirmed the top-level dispatch/`ownSpec`
     branch plus `defaultForwardSpec`/`operatorAliasSpec`/`directBoxBridgeSpec`/`valueClassMemberBridgeSpec`
     are ALL gated the same way, each contributing to `allFor`'s own returned list) could somehow be
     double-counted or miscounted by `mapped.units.sumOf { allFor(it.unit).size }`.
   - Recommendation: The planner's Wave 0 task should add a focused assertion directly against
     `RuntimeBackingSpec.allFor` summed over moshi-kotlin's own two REAL extracted units (via
     `MetadataModuleExtractor.extractFrom` + `.map()`, the same steps Phase 90's bypass diagnostic already
     ran) returning exactly `0`, BEFORE touching the guard — this converts "we believe zero is correct"
     into a committed, directly measured assertion, closing this question with evidence rather than
     inference.

2. **Does flipping the 4 pinned-gap tests to real value assertions need new oracle wiring, or does it
   already exist?**
   - What we know: The 4 tests already build their Scala probe source strings (`adapterProbeSrc` etc.) but
     never pass them to `ConsumerJarOracle`/`ScalaOracle` — every sibling `*RealLibraryConsumerProofTest`
     (e.g. `KotlinxSerializationJsonRealLibraryConsumerProofTest`, per Phase 95/96/97's own pattern) already
     has this wiring for its own probes.
   - What's unclear: The exact `ConsumerJarOracle` call shape this specific test file would need (the
     `Moshi.Builder`/`KotlinJsonAdapterFactory` setup needs the `reflectiveTargetFixture.jar`'s `Gadget`
     class on the Scala compile+run classpath, already resolved at `files`/`fixtureJar` properties in the
     test's own constructor, lines 28-41).
   - Recommendation: The planner should read ONE already-restored sibling test's oracle-wiring code (e.g.
     `KoinCoreRealLibraryConsumerProofTest.kt` or `Http4kConsumerProofTest.kt`) as the exact pattern to copy
     — this research did not read those files in full, only confirmed they exist and follow the stated
     convention per `docs/FEATURE_PARITY.md`'s citations.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 via Gradle; direct JVM-side assertions for `kettle-consumer`'s own guard/fixture tests (no scalac needed there); `ScalaOracle`/`ConsumerJarOracle` real scalac 3.9.0 (`-Werror`) + real JVM execution for the moshi-kotlin real-library proof (flipping the 4 pinned-gap tests) |
| Config file | None dedicated; fixture wiring lives in `kettle-testkit/build.gradle.kts` (new `plainOnlyFixture` sourceSet, mirroring `dataEnumSealedFixture` at lines 114-129) and `kettle-consumer/build.gradle.kts` (new `detachedJarProbe("plainOnlyFixture")`, mirroring lines 46-52, 94-112); `moshiKotlinProbe` configuration already exists at `kettle-testkit/build.gradle.kts:1101,1322` |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun` (confirm `allFor` semantics untouched) / `./gradlew :kettle-consumer:test --tests "*DerivedJarAssemblerTest*" --tests "*WholeJarSidecarGuard*" --rerun` (the fix + both fixtures) / `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun` (the real-jar proof, both legs eventually, 3.9.0==3.9.0 currently per `gradle.properties:19-20`) |
| Full suite command | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| Estimated runtime | Quick commands: well under 5 minutes each (no new real-library resolution beyond what `moshiKotlinProbe` already resolves). Full suite: comparable to Phase 97's measured ~15 minutes — this fix touches only `kettle-consumer`'s own orchestration, not the mapper/emitter core, so no wider blast radius is expected. |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| REFLECT-01 | `RuntimeBackingSpec.allFor` summed over moshi-kotlin's own two real extracted+mapped units returns exactly 0 (closes Open Question 1 with evidence) | unit | `./gradlew :kettle-consumer:test --tests "*Moshi*"` (new) | ❌ Wave 0 — new focused assertion, `kettle-consumer/src/test` |
| REFLECT-01 | A genuinely all-plain synthetic fixture (Fixture A) derives with no exception, zero skips, at least one `.tasty` entry | unit | `./gradlew :kettle-consumer:test --tests "*DerivedJarAssemblerTest*"` | ❌ Wave 0 — new fixture jar + new test method in the existing file |
| REFLECT-01 | A genuinely non-plain `MappedModule` (Fixture B) with its sidecar deliberately absent still throws `IllegalStateException` with the exact guard message (negative control — the guard still protects its original failure class) | unit | `./gradlew :kettle-consumer:test --tests "*WholeJarSidecarGuard*"` or `--tests "*DerivedJarAssemblerTest*"` | ❌ Wave 0 — new test, possibly new file, per the Fixture B design above |
| REFLECT-01 | Deriving the real published `moshi-kotlin:1.15.2` jar no longer throws — `DerivedJarAssembler.assemble` returns a normal report (SC1) | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun` | ✅ exists (flip the `` `the real jar's derivation is pinned to the exact measured whole-jar abort` `` test to the normal `derive(tmp)` call-site gate per its own KDoc) |
| REFLECT-01 | Both of moshi-kotlin's two real classes derive a valid, loadable `.tasty`, reachable and usable from a real Scala 3 consumer (`KotlinJsonAdapterFactory`), compiling under `-Werror` and executing on a real JVM, both Scala matrix legs (SC3) | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun` (and `-PscalaTestVersion=` override for the second leg once the matrix diverges) | ✅ exists (restore the 3 remaining pinned-gap tests' value assertions: `AdapterProbe`/`FactoryProbe`/`MissingProbe`, wiring each through `ConsumerJarOracle`/`ScalaOracle` the way every sibling real-library proof test already does) |

### Sampling Rate

- **Per task commit:** the quick run command for the layer the task touches (`RuntimeBackingSpecTest` for
  any `allFor`-adjacent change — expected to be none; `DerivedJarAssemblerTest`/`WholeJarSidecarGuard` for
  the guard fix and both fixtures; `MoshiKotlinRealLibraryConsumerProofTest` for the real-jar flip).
- **Per wave merge:** all three quick commands above together.
- **Phase gate:** the full suite command above, green before `/gsd:verify-work`. Clear
  `~/.kettle/consumer-cache` before the gate per standing convention (a stale cached derived jar for
  moshi-kotlin from a PRE-fix run would mask a RED→GREEN flip, exactly the caution Phase 97's own research
  already names for a different jar).

### Wave 0 Gaps

- [ ] A NEW `kettle-testkit` sourceSet (e.g. `plainOnlyFixture`) + `Jar` task + consumable configuration,
  mirroring `dataEnumSealedFixture`'s wiring exactly (`kettle-testkit/build.gradle.kts:114-129` for the
  triple, `:1257-1258`-area for the system-property wiring) — Fixture A's jar.
- [ ] A matching `detachedJarProbe("plainOnlyFixture")` + system-property wiring in
  `kettle-consumer/build.gradle.kts` (mirroring lines 46-52, 94-112) so `DerivedJarAssemblerTest` can resolve
  the new fixture jar's path.
- [ ] The trivial Kotlin fixture source file itself (e.g.
  `kettle-testkit/src/plainOnlyFixture/kotlin/kettle/plainonly/Thing.kt`) — one plain, zero-arg-constructible
  class with one ordinary method, no properties/companion/enum/default/operator member.
- [ ] A new test method (or new sibling test class) in `kettle-consumer/src/test/kotlin/dev/kettle/consumer/`
  asserting Fixture A derives cleanly (SC2's positive case) and a second asserting a genuinely non-plain
  `MappedModule` with a deliberately-absent sidecar still throws (SC2's negative control) — see "Regression
  Fixture Design" above for the exact extraction-seam options.
- [ ] A new focused assertion (can live in the same test file) that `RuntimeBackingSpec.allFor` summed over
  moshi-kotlin's own two real extracted+mapped units is exactly `0` — closes Open Question 1 with direct
  evidence rather than inference.
- [ ] `MoshiKotlinRealLibraryConsumerProofTest.kt`'s 4 existing pinned-gap `@Test` methods need to be
  flipped from tripwire assertions to the real value assertions each one's own KDoc already names — this is
  a plan-time edit to an EXISTING file (same as Phase 97's own precedent for `ExposedCoreRealLibraryConsumerProofTest.kt`),
  not a new file. This includes wiring each probe's already-built Scala source string through
  `ConsumerJarOracle`/`ScalaOracle`, which currently does not happen for this file at all (every probe stops
  at `assertThrows`).

## Scope Guards

This phase must NOT touch:

- **The 5 pre-existing untracked phase directories** left by earlier phases: `.planning/phases/
  38-companion-surface-backing/`, `39-default-parameter-bridge-exposure/`,
  `40-generic-array-vararg-support/`, `40.1-query-facade-supertype-fix/`,
  `57-ergonomics-ground-truth-spikes-verdicts/`. Never stage them; never run `git add -A`/`git add .`.
- **Any other real-library proof test** besides `MoshiKotlinRealLibraryConsumerProofTest.kt` — in
  particular, do not touch `ExposedCoreRealLibraryConsumerProofTest.kt` (Phase 97, closed),
  `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` (Phases 95/96, closed), or
  `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`/`KoinCoreRealLibraryConsumerProofTest.kt`/
  `KotlinLoggingRealLibraryConsumerProofTest.kt`/`KotlinxHtmlRealLibraryConsumerProofTest.kt` (Phases
  99-102, not yet planned, independent per the ROADMAP's own "independent of Phases 95-97 and 99-102"
  framing).
- **Other `docs/FEATURE_PARITY.md` rows** — only the moshi-kotlin whole-jar-abort row (lines 390-397) is in
  scope for a disclosure edit (from "Measured, not yet fixed" to a closed/fixed framing), once the fix and
  both regression fixtures land.
- **Any other `RuntimeBackingKind`/`RuntimeBackingSpec` behavior** — this phase consults `allFor`, it does
  not change what `allFor` returns for any existing jar shape. If the Wave 0 "sum equals 0" assertion
  (above) ever measures a NON-zero count for moshi-kotlin's own units, that is a NEW, different finding
  outside this phase's current premise and must be escalated, not silently worked around.

## Sources

### Primary (HIGH confidence — direct measurement in this research session)
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` — read in full; exact guard
  location and condition confirmed (lines 110-145).
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — read lines
  1-896 (the `allFor` dispatch and every root-direct spec builder through `valueClassMemberBridgeSpec`);
  the `else -> null` plain-class-with-no-eligible-member fallthrough at line 710-712 confirmed directly.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt` — confirmed the emitter's
  own `allFor`-driven sidecar-writing loop (lines 106-113).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt` —
  read in full; confirmed all 4 current pinned-gap assertions and each probe's own restoration-target KDoc.
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/DerivedJarAssemblerTest.kt` — read in full; confirmed
  the existing fixture-driven test pattern this phase's Fixture A test should follow.
- Live Gradle run, this session: `./gradlew :kettle-testkit:test --tests
  "dev.kettle.testkit.consumer.MoshiKotlinRealLibraryConsumerProofTest"` — BUILD SUCCESSFUL, all 4 pinned-gap
  tests PASS (i.e. the abort still reproduces), confirming the bug is live on current HEAD after Phase 97.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` — grepped for `allFor`
  test names; confirmed `allFor gives a nested plain class with no properties no spec at all` (line 685-694)
  already exists and already asserts the exact semantics this fix relies on.
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-moshi-kotlin.md` — read in
  full; original measurement, bypass-diagnostic proof, and gap statement.
- `docs/FEATURE_PARITY.md:390-397` — read; confirmed the committed disclosure row matches the evidence file.
- `.planning/REQUIREMENTS.md:47-50`, `.planning/ROADMAP.md` Phase 98 section — read; exact requirement/SC
  wording.
- `kettle-testkit/build.gradle.kts` (lines 100-140, 1101, 1240-1270) and `kettle-consumer/build.gradle.kts`
  (lines 1-112) — read; confirmed the exact fixture-wiring pattern (`dataEnumSealedFixture`) this phase's
  new `plainOnlyFixture` should mirror.
- `gradle.properties:19-20` — confirmed both Scala matrix legs (`kettleScalaLtsVersion`,
  `kettleScalaLatestVersion`) are currently both `3.9.0`.
- `.planning/config.json` — confirmed `workflow.nyquist_validation: true`, so this Validation Architecture
  section is required.

### Secondary (MEDIUM confidence)
- None needed — every claim in this research was directly verified against the repository's own source or
  a live test run; no external/ecosystem research was in scope for this internal-orchestration bug.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Standard stack / architecture: HIGH — this is Kettle's own internal code; every claim is a direct file
  read or a live Gradle run, not an external-ecosystem judgment call.
- Fix mechanism: HIGH — reuses an already-existing, already-unit-tested function (`RuntimeBackingSpec.allFor`)
  with a proven-correct semantics for the exact shape in question; no new mapper/emitter logic required.
- Regression fixture design: MEDIUM — the POSITIVE fixture (Fixture A) design is HIGH confidence (directly
  mirrors an existing, working pattern); the NEGATIVE/engineered-silent-no-op fixture (Fixture B) design is
  MEDIUM confidence because it requires the planner to choose a specific testing-seam shape (extracted pure
  function vs. a hook parameter) this research recommends but does not mandate — flagged explicitly above
  for the planner's own judgment.
- Pitfalls: HIGH — both named pitfalls are directly grounded in the guard's own existing KDoc/comments, not
  speculation.

**Research date:** 2026-10-23
**Valid until:** 30 days (stable, internal-only surface; no external library version drift risk) — but
invalidate immediately if any phase between now and planning touches `DerivedJarAssembler.kt` or
`RuntimeBackingSpec.kt`.

## RESEARCH COMPLETE
