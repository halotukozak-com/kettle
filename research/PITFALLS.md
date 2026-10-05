# Pitfalls Research — Kotlin Multiplatform `expect`/`actual` (JVM-`actual`-only) Support

**Domain:** Adding Kotlin Multiplatform `expect`/`actual` awareness to Kettle's existing two front-ends
(IR-based compiler-plugin, ASM+`@Metadata` consumer-side) — JVM-`actual`-only scope.
**Researched:** 2026-10-05
**Confidence:** HIGH for findings grounded in Kettle's own source code (`IrModuleExtractor.kt`,
`KettleGradlePlugin.kt`, `MetadataReader.kt`) and the documented Kotlin compiler pipeline
(`IrGenerationExtension` vs. `ExpectDeclarationsRemoveLowering` ordering, the `actual`-cannot-repeat-
defaults language rule); MEDIUM for claims resting on WebSearch-verified but not Context7/official-doc-
confirmed specifics (exact lowering-pass name/timing across recent Kotlin versions, `KotlinCompilerPluginSupportPlugin`
real-world precedent); LOW/flagged explicitly where no real KMP fixture has been measured yet — this entire
milestone's central open question.

## Critical Pitfalls

### Pitfall 1: "It resolves away" is TRUE for the consumer path but FALSE for the compiler-plugin path — the single most important asymmetry in this milestone

**What goes wrong:**
The milestone's framing risks a single blanket verdict ("expect/actual resolves away by JVM compile time,
nothing to do") being applied uniformly to BOTH of Kettle's front-ends, when the real answer is split:

- **Consumer-side path** (`kettle-metadata-frontend`, ASM + `kotlin-metadata-jvm` reading an
  ALREADY-PUBLISHED `-jvm.jar`): the hypothesis is **genuinely TRUE**. Kotlin's `expect` declarations
  produce **zero** JVM bytecode and **zero** `@Metadata` trace in a compiled target artifact — only `actual`
  declarations are compiled, and they look like completely ordinary Kotlin JVM declarations to ASM/metadata
  readers. There is real, already-measured corroborating evidence for this in Kettle's own history: both
  `kotlinx-datetime-jvm` (v1.4 Phase 33, `MULTIFILE-01/02`) and `kotlinx-coroutines-core-jvm` (v2.0 Phase
  65+, `COROUTINES-02`) are genuinely Kotlin Multiplatform libraries that make heavy internal use of
  `expect`/`actual`, and BOTH were already consumed successfully through `kettle-consumer`'s existing
  pipeline with **zero** `expect`/`actual`-specific defect ever reported — because the consumer path only
  ever sees the already-resolved `actual` output, never the `expect` declarations themselves.

- **Compiler-plugin path** (`kettle-compiler-plugin`, hooking `IrGenerationExtension` directly into
  `kotlinc`'s own compilation of a multiplatform module's `jvmMain` compilation): the hypothesis is **FALSE**.
  `IrGenerationExtension.generate()` runs on the `IrModuleFragment` produced by `psi2ir`/`fir2ir`, **before**
  the backend lowering pipeline runs. The pass that actually strips `expect`-marked declarations
  (`ExpectDeclarationsRemoveLowering` in `compiler/ir/backend.common`, which removes every IR declaration
  with `isExpect == true`) is a **lowering pass**, not a frontend/IR-generation step — it runs strictly
  AFTER `IrGenerationExtension`s have already executed. This means when Kettle's existing
  `KettleIrGenerationExtension`/`IrModuleExtractor` is pointed at a real KMP module's `jvmMain` compilation
  (which compiles `commonMain` + `jvmMain` together into one `IrModuleFragment` for that target), the
  `IrModuleFragment` it walks **still contains the `expect` declarations side-by-side with their `actual`
  counterparts** — nothing has removed them yet. `IrModuleExtractor.extract` (confirmed by reading
  `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`) currently walks
  `module.files.map { extractFile(it) }` with **no `isExpect`/`isActual` filtering anywhere in the file** —
  a `grep` across the whole module found zero matches for `isExpect`/`isActual`. Pointed at real KMP source
  today, this front-end would indiscriminately extract `expect` declarations as if they were ordinary
  Kotlin declarations — bodies missing/absent, no backing bytecode ever to be generated for them, a class
  of input the mapper/emitter has never been exercised against.

**Why it happens:**
Both front-ends share one mental model in the project's history ("if it reaches `kettle-mapper`, it's real,
emittable Kotlin") because every prior front-end input (compiler-plugin on ordinary single-platform Kotlin,
consumer-side on published jars) never had a declaration shape that exists ONLY at compile time with no
runtime backing. `expect` declarations are exactly that shape, and only the compiler-plugin path can ever
observe them — the consumer path's "jar already compiled" nature makes the question moot there, which is
precisely why this asymmetry is easy to miss if research treats "expect/actual" as one monolithic topic
rather than two front-end-specific questions.

**How to avoid:**
Treat this as two separate, independently falsifiable claims, not one:
1. Consumer path: re-confirm (don't just assume) by pointing `kettle-metadata-frontend` at the real
   `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm` jars already in the repo's test fixtures/examples and
   grep the derived output for any sign of an `expect`-only artifact — there should be none, matching prior
   validated history. This is a cheap confirmation, not a new spike.
2. Compiler-plugin path: build a minimal, real multiplatform Gradle module (`commonMain` with an `expect
   fun`/`expect class`, `jvmMain` with the `actual`), apply Kettle's EXISTING compiler plugin to its
   `jvmMain` compilation unmodified, and dump what `IrModuleExtractor.extract` actually produces. Confirm
   with a real IR dump (`-Xdump-fir`/`-Xphases-to-dump-after=... ` or simply logging
   `moduleFragment.files.flatMap { it.declarations }.map { it.symbol to (it as? IrDeclarationWithVisibility)?.let{} }`
   and checking each declaration's `isExpect`/`isActual` IR flags) whether `expect` declarations are
   present. Given the lowering-pass-ordering analysis above, the expected (and falsifiable) measurement is:
   **YES, they are present** — meaning explicit `isExpect` filtering is NOT optional, it is required
   day-one engineering for the compiler-plugin path, not a "nothing to do" milestone.

**Warning signs:**
Any roadmap draft phase that says "expect/actual: no-op, skip research" without naming WHICH front-end that
claim applies to; any plan that doesn't mention `IrModuleExtractor.kt`'s current lack of `isExpect` handling
by name; a "spike" that only tests the consumer path (cheap, already strongly evidenced) and calls the
whole milestone's foundational question closed.

**Phase to address:**
Ground-truth spike, FIRST phase of the roadmap — mirroring this project's own established precedent
(`CSPIKE-01` for v1.2, `COROUTINES-01` for v2.0): measure the compiler-plugin path's real IR shape against a
real minimal KMP fixture BEFORE writing any `isExpect`-filtering code. **Verdict on whether this needs its
own dedicated phase: YES, explicitly** — the "it just resolves away" framing is TRUE for one front-end and
UNVERIFIED/likely-FALSE for the other; shipping without measuring the compiler-plugin path specifically
would repeat exactly the kind of un-measured assumption this project's own discipline exists to prevent.

---

### Pitfall 2: Default parameter values living on the `expect` side are invisible to the `actual` declaration's own IR — a silent fidelity regression, not a crash

**What goes wrong:**
Kotlin's language rule for `expect`/`actual` is explicit: **an `actual` function/property is not allowed to
repeat a default parameter value already declared on the `expect` side** — the default lives exclusively on
the `expect` declaration, and callers in common code get it substituted at their own call sites during
compilation. Kettle's compiler-plugin front-end currently determines a parameter's "has default" status with
exactly one line, confirmed by reading the real source
(`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:622`):
```kotlin
hasDefault = this.defaultValue != null,
```
This reads `IrValueParameter.defaultValue` directly off whichever `IrFunction` Kettle is currently
extracting. For an `actual fun` whose default value is declared on its `expect` counterpart, this will
almost certainly evaluate to `false` on the `actual` side — meaning Kettle's existing default-argument-bridge
machinery (`DEFARG-01..04`, `DEFAULTBRIDGE-01`, already shipped and real-library-proven against
`kotlinx-datetime`'s `atStartOfDayIn`/`toInstant`) **simply never fires** for this function. The derived
Scala facade will silently require every argument explicitly, even though real Kotlin callers of the
`expect` declaration can omit it. No crash, no refusal-with-warning — just a quietly narrower Scala-callable
surface than the real Kotlin API offers.

**Why it happens:**
Every prior default-argument fixture in Kettle's history (DEFARG-01/02/03, DEFAULTBRIDGE-01) was built
against single-platform Kotlin where the function declaration IS the only declaration — "look at this
function's own IR for its default" was always a correct, sufficient check. `expect`/`actual` breaks that
invariant for the first time: the function Kettle extracts (the `actual`) and the function that carries the
fidelity-relevant metadata (the `expect`) are two DIFFERENT IR declarations, correlated only by Kotlin's own
expect/actual-matching mechanism, which Kettle's extractor has never needed to consult before.

**How to avoid:**
Before writing any expect/actual-specific mapper code, write a tiny real fixture: `expect fun
greet(name: String = "world"): String` in `commonMain`, `actual fun greet(name: String): String = "hello,
$name"` in `jvmMain` (note: the `actual` is REQUIRED to omit the default by the language rule above — this
isn't a contrived edge case, it's the ONLY legal way to write this). Run it through
`IrModuleExtractor.extract` unmodified and confirm `hasDefault` comes back `false` for the `actual`
parameter — this converts the theoretical risk above into a measured one. If confirmed, the IR-level fix
needs to locate the `expect` declaration IR-linked to a given `actual` (the Kotlin IR exposes this via each
`IrFunction`'s own metadata — the `actual`-to-`expect` correspondence is resolvable from the frontend's
`expectForActual`/`findActualForExpect`-style mapping that FIR/IR already computes to perform expect/actual
checking) and pull `defaultValue` presence from THAT declaration instead of (or in addition to) the `actual`
one.

**Warning signs:**
A derived Scala facade for a real multiplatform library function that Kotlin callers invoke with omitted
arguments, but which Scala callers cannot — a regression only visible by testing against a REAL
multiplatform library's REAL usage pattern (a bare fixture with no caller won't surface this; the fixture
needs an actual common-code call site omitting the argument to prove the two languages now disagree on
callability).

**Phase to address:**
Construct-specific phase for `expect`/`actual` default-value fidelity, AFTER the Pitfall 1 ground-truth
spike confirms `expect` declarations are visible in the IR at all. Verification: the fixture above, re-run
with the fix, round-tripped through a real Scala call site that omits the argument.

---

### Pitfall 3: Kotlin Multiplatform Gradle wiring — Kettle's existing `isApplicable` gate is a good start, but is unverified against the specific shapes this milestone introduces

**What goes wrong:**
Reading `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt:38-39` confirms Kettle
ALREADY does the right first-order thing:
```kotlin
override fun isApplicable(kotlinCompilation: KotlinCompilation<*>): Boolean =
    kotlinCompilation.platformType == KotlinPlatformType.jvm
```
This correctly excludes `js`/`native`/`common`(-metadata) compilations — the Kotlin Gradle Plugin calls
`isApplicable` once per `KotlinCompilation` it manages, and `platformType == jvm` is the right filter to
avoid the EXACT real-world mistake JetBrains' own Compose Multiplatform compiler plugin shipped and later
had to patch (commit: "Don't apply Compose compiler plugin to JS and Native compilations" —
`compose-multiplatform@76cccb9`) — i.e., a real, popular multiplatform-aware compiler plugin got this wrong
in production, not a hypothetical risk. So Kettle is already ahead of that specific mistake.

What is **unverified**, because Kettle has never been pointed at a real multiplatform module before, are
three more specific shapes this gate doesn't disambiguate:
1. **Multiple distinct `jvm` targets in one module** (`jvm("desktop")` + `jvm("server")`, a real and
   supported KMP pattern) — both compilations report `platformType == jvm`, both are `isApplicable == true`,
   both independently invoke `applyToCompilation`'s existing per-compilation `destinationDir` wiring. This
   is architecturally plausible to already work (each compilation has its own task-level destination dir),
   but has never been exercised: two jvm targets compiling the SAME `commonMain` `expect` surface against
   TWO DIFFERENT `actual` implementations need two independently-correct `.tasty` outputs, not a
   cache-collision or an accidental single derivation reused for both.
2. **`jvmTest`/other non-`main` jvm-platformType compilations** also pass the `platformType == jvm` filter —
   today (single-platform Kotlin) this is presumably harmless/already handled, but in a KMP module the
   `jvmTest` compilation ALSO compiles `commonTest` (which may itself contain more `expect`/`actual` pairs,
   e.g. test-only platform fakes) through the same unfiltered `IrModuleExtractor` — worth an explicit check
   that test compilations are excluded by SOME existing mechanism (likely yes, via `kotlinCompilation.name`
   or `isTestCompilation`, but confirm against this project's real `applyToCompilation` logic, not assumed).
3. **Interaction ordering with OTHER compiler plugins on the same compilation** (notably
   kotlinx-serialization's FIR/IR plugin, see Pitfall 4) — multiple `IrGenerationExtension`s registered on
   the same `jvmMain` compilation run in an order determined by classpath/registration order, not something
   Kettle controls. A real multiplatform library using BOTH `kotlinx.serialization` and (hypothetically)
   Kettle in the same build could see Kettle's extraction run before OR after serialization's own
   companion-object/serializer synthesis, producing non-deterministic extraction results across Kotlin
   compiler versions.

**Why it happens:**
`isApplicable`/`applyToCompilation` is a per-compilation API, correctly used for the single-target case this
project has run since v1.0 — but "per-compilation" was never previously tested against a module where
MULTIPLE compilations share overlapping `commonMain` source, which is multiplatform's whole point.

**How to avoid:**
Build a real (not synthetic single-file) multiplatform Gradle module fixture with: `commonMain` (one
`expect`), TWO jvm targets (or one jvm target + a `jvmTest` compilation) each with their own `actual`, apply
Kettle's existing Gradle plugin unmodified, and run a real `kotlinc` build — confirm two distinct, correct
`.tasty` outputs land in two distinct destination directories, not one overwriting the other and not a
Gradle task-graph cycle/missing-task-dependency surfacing only under this topology.

**Warning signs:**
Any roadmap phase that treats "Gradle wiring" as already-closed because `platformType == jvm` exists; no
real multi-target KMP Gradle fixture anywhere in the plan's test matrix.

**Phase to address:**
Fold into the same ground-truth spike as Pitfall 1 (same real fixture, same phase) — this is a wiring
question answerable by the SAME minimal KMP module used to answer the IR-shape question, at near-zero
additional cost.

---

### Pitfall 4: `expect class` companion objects collide with Kettle's own companion-object synthesis mechanism

**What goes wrong:**
Kotlin Multiplatform requires that if an `expect class` declares a `companion object`, every `actual`
implementation must ALSO declare a matching `companion object` — and this exact rule has already caused a
real, filed JetBrains compiler bug for other compiler-plugin authors: `KT-59644` ("K2: the companion object
in an `expect` class requires to be explicitly defined for `compileNativeMainKotlinMetadata`") shows this
specific intersection (compiler plugins + expect-class companions) is genuinely fragile even in JetBrains'
own K2 pipeline, not a theoretical concern. Kettle's own companion-handling machinery
(`COMPANION-01`/`COMPANION-02`, shipped v1.5, giving `@JvmField`-hoisted companion constants and
invoke-style/`create(...)` companion factories real classfile backing) was built entirely against
single-platform Kotlin companions. If Kettle's compiler-plugin front-end walks an `expect class`'s
companion (per Pitfall 1, it currently has no filter preventing this) and tries to apply COMPANION-01/02's
backing logic to a companion that exists ONLY on the `expect` side (no compiled backing anywhere, by
definition — see Pitfall 1), the result is undefined: either a crash trying to resolve backing that doesn't
exist, or a derived facade pointing at a companion with no real JVM implementation to forward to.

**Why it happens:**
COMPANION-01/02 was designed around "every companion object Kettle sees corresponds to a real, compiled
companion class with real backing fields/methods" — true for every single-platform Kotlin companion, false
for an `expect class`'s companion specifically.

**How to avoid:**
Once Pitfall 1's `isExpect` filtering excludes `expect`-side declarations entirely from extraction, this
mostly resolves itself (the `expect class`'s own companion is never reached). The residual risk is the
`actual class`'s companion — confirm it round-trips through COMPANION-01/02 unmodified, using a real fixture
with `expect class Foo { companion object { ... } }` / `actual class Foo { actual companion object { ... } }`.

**Warning signs:**
A companion-object test fixture for this milestone that uses only a BARE companion with no interaction with
`expect`/`actual` class-level matching rules — misses the exact shape `KT-59644` shows is fragile.

**Phase to address:**
Construct-specific phase for `expect class`/`actual class` support, AFTER the Pitfall 1 filtering lands —
this pitfall is a consequence of Pitfall 1, not independent of it.

---

### Pitfall 5: Multiplatform-published metadata moves faster than Kettle's already-measured version-skew tolerance window

**What goes wrong:**
`kettle-metadata-frontend`'s `MetadataReader.readMetadataLenient` (confirmed real source,
`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt:49-56`) already wraps
`KotlinClassMetadata.readLenient` in a try/catch, and EXTRACT-04's version-skew tolerance was already
measured against a real two-major-version gap (kotlinc 1.9.25 vs. 2.4.0, CVALID-02). This mechanism is
real and already proven — the residual risk is narrower than "does version skew tolerance exist" (yes) and
closer to "does it cover the SPECIFIC skew profile of multiplatform-published artifacts." Multiplatform
library maintainers (kotlinx-datetime, kotlinx-serialization, Ktor) have historically adopted new Kotlin
compiler versions and new metadata-format features (e.g., definitely-non-null types, context parameters,
newer `KmType`/`KmFunction` flag bits) faster and more aggressively than the median single-platform JVM
library, BECAUSE multiplatform support itself is where JetBrains ships and dogfoods new compiler features
first. This is a real, named risk pattern (MEDIUM confidence — grounded in the general, well-established
JetBrains practice of shipping multiplatform-relevant compiler changes ahead of JVM-only stabilization, not
a specific documented incident), not a new mechanism gap — the existing `readLenient` path is the right
tool, but its real floor/ceiling (which Kotlin metadata versions it tolerates in practice) has only been
measured against ONE specific two-version gap, not against whatever the CURRENT kotlinx-datetime/
kotlinx-serialization/Ktor releases actually ship with today.

**Why it happens:**
EXTRACT-04's version-skew measurement (v1.2, Phase 22) is now several Kotlin minor versions old; the
specific artifacts it was measured against (Arrow) are not multiplatform libraries and don't necessarily
track bleeding-edge Kotlin releases the way kotlinx-* libraries do.

**How to avoid:**
Re-run the EXACT SAME lenient-read probe EXTRACT-04 used, but against the CURRENT published
`-jvm` jars of kotlinx-datetime, kotlinx-serialization-core, and ktor-client-core — confirm
`readMetadataLenient` succeeds (not just `readLenient` not throwing, but the resulting `KotlinClassMetadata`
actually reconstructing a usable `kettle-model` IR) against each, as a cheap pre-flight check before any
`expect`/`actual`-specific engineering. This is NOT a new mechanism to build — it's a verification step using
existing code.

**Warning signs:**
Any claim that version-skew tolerance "already covers multiplatform" without a real, current-release
re-measurement; a milestone that ships `expect`/`actual` support but never actually re-runs EXTRACT-04's own
probe against a multiplatform-originated jar.

**Phase to address:**
A cheap pre-flight check folded into the Pitfall 1 ground-truth spike or the real-library validation phase
(Pitfall 6/item 4) — not a dedicated phase on its own, since the mechanism already exists and only needs
re-pointing at current artifacts.

---

### Pitfall 6: `actual typealias` to a generic platform class is a real, legal, and NON-obvious shape the extractor has never seen

**What goes wrong:**
A very common real-world KMP pattern (used by `kotlinx-atomicfu`, among others) is:
```kotlin
// commonMain
expect class AtomicRef<T>(value: T) { fun get(): T; fun set(value: T) }
// jvmMain
actual typealias AtomicRef<T> = java.util.concurrent.atomic.AtomicReference<T>
```
Kotlin enforces that the typealias target's type-parameter count AND variance must exactly match the
`expect class`'s declaration — this is checked and rejected by `kotlinc` itself before Kettle ever runs, so
it is NOT a correctness risk Kettle needs to defend against directly. The real risk is narrower: typealiases
never produce their own class declaration in IR or in compiled bytecode/`@Metadata` — so for the
compiler-plugin path, Kettle's IR walk will never see an `AtomicRef` IR class at all for the `jvmMain`
compilation; every reference to `AtomicRef<T>` in common code gets resolved directly to
`java.util.concurrent.atomic.AtomicReference<T>` by the time IR exists. For the consumer path, this is
automatically correct for the same underlying reason — the published `-jvm` jar contains only references to
the real JDK class, with `kotlin-metadata-jvm`'s `KmType.abbreviatedType` carrying the ORIGINAL alias name as
metadata (not a structural requirement to resolve). The actionable risk is specifically if a FUTURE phase
tries to recover "this was originally called `AtomicRef`" for a nicer Scala-facing name — that information
lives in `abbreviatedType`, not in the primary (expanded) type reference, and today's extractor has never
had a reason to read `abbreviatedType` at all (confirmed: it is a `kotlin-metadata-jvm` API surface specific
to typealias-expansion tracking, orthogonal to everything `kettle-metadata-frontend` currently reads).

**Why it happens:**
Every typealias Kettle has handled to date (TYPEALIAS-01/02, v1.1) was a SOURCE-visible Kotlin `typealias`
within a single compilation unit that Kettle's own front-end directly observed declaring the alias. An
`actual typealias` resolving to a THIRD-PARTY JDK/platform class the user's common code never declares
directly is a different shape — the alias information is metadata-only, recoverable only via
`abbreviatedType`, not via any declaration Kettle's extractor walks today.

**How to avoid:**
Scope explicitly: if the milestone's goal is JUST "the `actual` output type-checks and executes correctly
from Scala," this pitfall requires NO new engineering — the expanded type (`AtomicReference<T>`) is already
what every existing code path sees and handles. Only flag this as in-scope if a FUTURE requirement wants
Scala call sites to see the friendlier `AtomicRef` name — in which case, budget a dedicated
`abbreviatedType`-reading spike, since this is genuinely new ground for `kettle-metadata-frontend`.

**Warning signs:**
A requirement that implicitly assumes Scala-visible names for `actual typealias`-backed types will be the
ALIAS name rather than the expanded target name, without anyone having checked whether that's even what's
wanted (vs. accepting the expanded name, which costs nothing).

**Phase to address:**
Scope-decision point at roadmap-creation time, not an engineering phase by default — only promote to a real
phase if the alias-name-preservation requirement is explicitly wanted.

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Filter `isExpect` declarations with a blanket `.filterNot { it.isExpect }` at the top of `IrModuleExtractor.extract`, without threading expect↔actual correlation anywhere | Fast, unblocks "nothing crashes" milestone acceptance | Default-value fidelity (Pitfall 2), expect-side-only KDoc/annotations, and any other expect-only metadata are silently lost forever, not deferred | Acceptable ONLY as the FIRST landing (ship "it compiles and basic calls work"), never as the final state — must be explicitly tracked as a follow-up, not silently accepted |
| Treat `actual typealias`-backed types as "no work needed" (Pitfall 6) without ever reading `abbreviatedType` | Zero new code, correct type-checking/execution | Scala consumers see JDK/platform class names instead of the Kotlin-idiomatic alias name everywhere an `actual typealias` is used | Acceptable permanently UNLESS a requirement explicitly asks for alias-name preservation |
| Reuse COMPANION-01/02 unmodified against `actual class` companions without re-testing the `expect class` companion-matching interaction (Pitfall 4) | No new companion code | A real crash or malformed facade the first time a multiplatform library's `expect class` companion reaches the mapper | Never acceptable without at least the one fixture described in Pitfall 4 |

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| Kotlin Gradle Plugin (`KotlinCompilerPluginSupportPlugin`) on a multiplatform module | Assuming `isApplicable` is only ever evaluated once per module (like a single-target build) — in reality it is evaluated once PER `KotlinCompilation`, and a KMP module has many (`jvmMain`, `jvmTest`, possibly multiple `jvm()` targets, plus `common`/`js`/`native` compilations that must be excluded) | Keep the existing `platformType == KotlinPlatformType.jvm` gate, but explicitly test it against a module with 2+ jvm-platformType compilations before assuming it's sufficient (Pitfall 3) |
| Another `IrGenerationExtension`-based compiler plugin on the same compilation (e.g. kotlinx-serialization) | Assuming Kettle's extension always sees a "clean" module untouched by other plugins | Explicitly test a real fixture with BOTH plugins applied to the same `jvmMain` compilation; extension ordering is classpath-dependent, not controlled by either plugin |
| `kotlin-metadata-jvm`'s `KmType.abbreviatedType` for `actual typealias` | Assuming the expanded type is "the same as" the alias for naming purposes | Read `abbreviatedType` explicitly if alias-name preservation is ever required (Pitfall 6); don't assume it falls out of existing `KmType` handling |

## "Looks Done But Isn't" Checklist

- [ ] **`isExpect` filtering:** Looks done once `expect` declarations stop crashing extraction — verify
  default-argument fidelity (Pitfall 2) and companion-object handling (Pitfall 4) are ALSO correct for the
  surviving `actual` declarations, not just "doesn't crash."
- [ ] **Gradle wiring:** Looks done once a single jvm-target KMP module builds — verify a module with
  MULTIPLE jvm-platformType compilations (two `jvm()` targets, or `jvmMain`+`jvmTest`) produces two
  independently-correct outputs, not one silently overwriting the other (Pitfall 3).
- [ ] **Metadata version-skew tolerance:** Looks done because `readLenient`/EXTRACT-04 already exists —
  verify it's been RE-RUN against CURRENT kotlinx-datetime/kotlinx-serialization/Ktor-client jars, not just
  the original Arrow-based measurement (Pitfall 5).
- [ ] **Consumer-path "nothing to do" claim:** Looks done because no code changed — verify this was
  CONFIRMED by actually re-deriving `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm` and grepping for
  expect-shaped artifacts, not merely inferred from the language's own compilation semantics.

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|-----------------|
| `isExpect` declarations silently extracted and mis-mapped (Pitfall 1) | LOW | Add the filter at `IrModuleExtractor.extract`'s entry point; no downstream module needs to change since nothing valid was ever being produced for these declarations |
| Default values lost across expect/actual split (Pitfall 2) | MEDIUM | Requires locating the actual-to-expect IR correspondence and threading it into the existing `hasDefault`/default-value extraction call site — a scoped, single-file-ish change given DEFAULTBRIDGE-01's existing mechanism to extend |
| Multiple jvm-target collision in derived output (Pitfall 3) | LOW-MEDIUM | Likely already correct given per-compilation destination-dir wiring; if not, the fix is scoped to `applyToCompilation`'s existing per-compilation logic, not a redesign |
| Companion-object mismatch on `expect class` (Pitfall 4) | LOW | Resolves automatically once Pitfall 1's filter lands; only needs its own fix if the `actual class` companion ALSO breaks, which would be a COMPANION-01/02 regression, not new engineering |

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| 1 — "resolves away" asymmetry, `isExpect` visible in compiler-plugin IR | Phase 0 (mandatory ground-truth spike, mirrors `CSPIKE-01`/`COROUTINES-01` precedent) | Real minimal KMP fixture, dump `IrModuleFragment` declarations with `isExpect`/`isActual` flags logged; confirm presence before vs. absence after `ExpectDeclarationsRemoveLowering`-equivalent point |
| 2 — expect-side defaults invisible to actual's IR | Construct-specific phase, after Phase 0 | Fixture: `expect fun f(x: Int = 1)` / `actual fun f(x: Int)`, confirm `hasDefault` is `false` pre-fix, `true` post-fix, and a Scala call site omitting the argument actually compiles and runs |
| 3 — multi-jvm-target Gradle wiring | Folded into Phase 0 (same fixture, zero extra setup cost) | Real module with 2 jvm-platformType compilations, confirm 2 distinct correct `.tasty` outputs |
| 4 — expect-class companion collision | Construct-specific phase for `expect class`/`actual class`, after Phase 0's filter lands | Fixture: `expect class Foo { companion object { ... } }`, confirm `actual class`'s companion round-trips through COMPANION-01/02 unmodified |
| 5 — multiplatform metadata version-skew | Cheap pre-flight check, folded into Phase 0 or the real-library validation phase | Re-run `readMetadataLenient` against current kotlinx-datetime/kotlinx-serialization/Ktor-client jars |
| 6 — `actual typealias` to generic platform class | Scope-decision point at roadmap creation, promote to a phase only if alias-name preservation is required | If promoted: fixture using a real `actual typealias` (e.g. mirroring `kotlinx-atomicfu`'s `AtomicRef` pattern), confirm `abbreviatedType` read correctly |
| Real-library validation (item 4 of the research question) | Milestone-acceptance phase, LAST | See "Real Multiplatform Libraries Worth Testing Against" below — each library exercises a different real shape, not toy fixtures |

## Real Multiplatform Libraries Worth Testing Against

Toy fixtures prove a mechanism works in isolation; they do NOT prove it survives contact with how real
libraries actually use `expect`/`actual`. Specific, concrete recommendations, ranked by why each is worth
testing early:

1. **`kotlinx-coroutines-core` / `kotlinx-datetime`** (already real Kettle history, v2.0/v1.4) — ALREADY
   proven safe on the consumer path with zero expect/actual-specific defect found; re-test on the
   COMPILER-PLUGIN path specifically is low-value (these are published artifacts, not something a user
   builds WITH Kettle in their own multiplatform build) but re-confirming the consumer-path "nothing
   changed" claim against their CURRENT releases is a cheap, high-confidence sanity check (Pitfall 5).
2. **`kotlinx-serialization-core`** — genuinely new risk surface: its own FIR/IR compiler plugin generates
   companion objects and serializer classes, and multiplatform `expect`/`actual` serializer patterns
   (`actual typealias BigDecimal = java.math.BigDecimal` with a custom serializer, or platform-specific
   `KSerializer` implementations) directly exercise Pitfall 4's companion-matching risk AND Pitfall 3's
   multi-plugin-ordering risk simultaneously — the single highest-value real-library test for THIS
   milestone specifically, because it's the one most likely to be used in the SAME build as a future
   Kettle-built multiplatform library (unlike kotlinx-datetime/coroutines, which are typically pure
   dependencies, not co-compiled).
3. **`kotlinx-atomicfu`** — the canonical real-world source of the `expect class` → `actual typealias` to a
   GENERIC JDK class pattern named explicitly in the research question (Pitfall 6); worth a quick check even
   if alias-name preservation is out of scope, just to confirm the expanded-type path works end-to-end
   against this specific, real, well-known shape.
4. **Ktor client (`ktor-client-core`)** — heavy, systematic use of `expect fun`/`expect class` for engine
   configuration defaults (`actual fun HttpClientEngineConfig()`-style factory patterns per platform) — a
   good test of whether the compiler-plugin path's `expect`/`actual` resolution holds up against a LARGE,
   deeply-nested real API surface rather than a single flat function, and whether default-value fidelity
   (Pitfall 2) matters in practice for a widely-used library's actual public API shape.

## Sources

- Kettle's own real source, read directly: `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`
  (confirmed `hasDefault = this.defaultValue != null` at line 622, confirmed zero `isExpect`/`isActual`
  references anywhere in the module via `grep`)
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt` (confirmed
  `isApplicable`'s existing `platformType == KotlinPlatformType.jvm` gate, lines 38-39)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt` (confirmed
  `readMetadataLenient`'s existing try/catch-wrapped `KotlinClassMetadata.readLenient` call, lines 49-56)
- `.planning/PROJECT.md` — real validated history citing `kotlinx-datetime-jvm` (v1.4 Phase 33) and
  `kotlinx-coroutines-core`/`-jvm` (v2.0 Phases 64-69) as already-consumed real multiplatform artifacts;
  the explicit prior "Out of Scope" framing ("Kotlin Multiplatform constructs (`expect`/`actual`) — project
  is explicitly JVM-only") this milestone is now reconsidering
- [Expected and actual declarations — kotlinlang.org](https://kotlinlang.org/docs/multiplatform/multiplatform-expect-actual.html) — HIGH confidence, official docs, confirms defaults must live on `expect` side only and companion-object matching requirements
- [Custom compiler plugins — kotlinlang.org](https://kotlinlang.org/docs/custom-compiler-plugins.html) — HIGH confidence, official docs, confirms `IrGenerationExtension` runs before codegen, "add bodies to declarations already generated by the frontend"
- [IrGenerationExtension.kt — JetBrains/kotlin on GitHub](https://github.com/JetBrains/kotlin/blob/master/compiler/ir/backend.common/src/org/jetbrains/kotlin/backend/common/extensions/IrGenerationExtension.kt) — HIGH confidence, primary source for the extension point's contract
- [IR: move ExpectDeclarationRemover to ir.backend.common — JetBrains/kotlin@d85d7f4](https://github.com/JetBrains/kotlin/commit/d85d7f45fe362a989dc792b183f7e6b2d7cfba92) — MEDIUM-HIGH confidence, confirms `ExpectDeclarationsRemoveLowering` as a real, named lowering pass that removes `isExpect == true` declarations, corroborating the before/after-lowering timing argument in Pitfall 1
- [Don't apply Compose compiler plugin to JS and Native compilations — compose-multiplatform@76cccb9](https://github.com/JetBrains/compose-multiplatform/commit/76cccb93b92f9e9ad311d2d5322091f333ec017c) — HIGH confidence, real precedent of a popular multiplatform compiler plugin shipping the exact Gradle-wiring mistake Pitfall 3 warns about
- [KT-59644 — K2: the companion object in an `expect` class requires to be explicitly defined](https://youtrack.jetbrains.com/issue/KT-59644/K2-the-companion-object-in-an-expect-class-requires-to-be-explicitly-defined-for-compileNativeMainKotlinMetadata) — MEDIUM-HIGH confidence, official JetBrains issue tracker, corroborates Pitfall 4's companion-matching fragility claim
- `KotlinCompilerPluginSupportPlugin` / `isApplicable` API reference — [kotlinlang.org/api](https://kotlinlang.org/api/kotlin-gradle-plugin/kotlin-gradle-plugin-api/org.jetbrains.kotlin.gradle.plugin/-kotlin-compiler-plugin-support-plugin/is-applicable.html) — MEDIUM confidence (API page content not directly fetched, inferred from WebSearch snippet), confirms "evaluated per-`KotlinCompilation`" contract underlying Pitfall 3
- Mixing interfaces/typealias-to-generic-class discussion threads (Kotlin Slack/Discuss, kotlinlang.org
  typealias docs) — LOW-MEDIUM confidence (community sources), used only to corroborate the well-documented
  official rule that typealias type-parameter/variance must match exactly, not as a primary technical claim

---
*Pitfalls research for: Kotlin Multiplatform `expect`/`actual` (JVM-`actual`-only) support in Kettle*
*Researched: 2026-10-05*
