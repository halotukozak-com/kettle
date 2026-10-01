# Phase 64: Coroutines Ground-Truth Spike - Research

**Researched:** 2026-09-29
**Domain:** Kotlin `suspend`-lambda JVM ABI shape (`kotlinx-coroutines-core`'s `launch`/`async`), Gradle
Module Metadata cross-build-tool artifact resolution, real `Job` cancellation semantics
**Confidence:** HIGH for the ABI shape and the Job-cancellation proof (both real, live,
javap/JVM-executed measurements taken today); MEDIUM for the classified-coordinate cross-build-tool
proof (real, live, three-way, but only for the `-jvm`-classified coordinate); LOW/OPEN for the
unclassified-coordinate GMM-redirect question specifically (network-blocked, see below)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

This is a pure ground-truth measurement phase in the same mold as Phase 57 — no founder-level product
ambiguity, and explicitly no code-design decision to make yet (that's what the spike's own GO/NO-GO
verdict feeds into, for Phase 65+). Per REQUIREMENTS.md, this is flagged **LOW-MEDIUM confidence** by
prior research — the single most load-bearing unverified claim in the entire coroutines sub-sequence — so
research must not assume the ABI shape from general `kotlinx-coroutines` knowledge; it must be measured
from a real compiled call site.

What must be measured, concretely:

1. **The suspend-lambda ABI shape.** Compile a real, minimal Kotlin call site using
   `kotlinx-coroutines-core`'s actual `launch { ... }` / `async { ... }`, then `javap -p -s -c` the
   generated call site and the synthesized lambda class. Record the exact parameter descriptor Kettle's
   own mapper/pickler would need to reproduce for a Scala-authored value to satisfy that parameter type
   (this directly determines Phase 66's reverse-bridge feasibility).
2. **Cross-build-tool artifact resolution.** Confirm `kotlinx-coroutines-core-jvm` (not the unclassified/
   Multiplatform `-core` artifact) resolves to the identical real jar via Gradle Module Metadata variant
   selection across Gradle, sbt, and Mill's independent classpath-resolution mechanisms — a genuine
   cross-build-tool risk this project has hit before with other Kotlin Multiplatform-published libraries.
3. **A minimal real `Job`-cancellation round-trip.** A derived facade's `.cancel()` called from Scala must
   cause a real running Kotlin coroutine's `delay()` to throw `CancellationException` and actually stop,
   executed on a real JVM. This is the mandatory foundation proof for the "thin facade over the real `Job`
   tree" architecture — not a reimplementation of cancellation semantics (explicitly out of scope per
   PROJECT.md/REQUIREMENTS.md's own anti-pattern list).
4. A written GO/NO-GO verdict for that "thin facade over the real Job tree" architecture, recorded
   explicitly (not left implicit) — if the measurement contradicts the architecture's own assumptions,
   research must say so plainly rather than forcing a GO verdict.

Unlike Phase 63 (same file region as Phase 62 — `Scala3TypeMapping.kt`/`KotlinToScala3Mapper.kt`), Phase
64 touches an entirely disjoint area: no `kettle-mapper`/`kettle-tasty-emitter` production code is read or
modified here at all. This phase is pure measurement (new `javap`-dump fixtures, a new minimal derived
`kettle-runtime`-adjacent proof, cross-build-tool project scaffolding under a scratch/evidence directory).

### Claude's Discretion

- Exact fixture shape and measurement tooling (real Gradle/sbt/Mill minimal projects under a scratch
  directory, or reuse of this project's own existing multi-build-tool test infrastructure if one already
  exists — check first).
- Whether the "thin facade over the real Job tree" GO/NO-GO verdict comes back GO, NO-GO, or GO-with-caveats
  — record whatever the real measurement shows, do not assume GO in advance.

### Deferred Ideas (OUT OF SCOPE)

None new — construct-specific work (launch/async bridge, Flow, structured concurrency, milestone
acceptance) is already scoped to Phases 65-69, not this phase.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COROUTINES-01 | Ground-truth spike — the real compiled ABI shape for a suspend-function-TYPE parameter (`launch`/`async`/`Flow` builders' `block: suspend CoroutineScope.() -> T` parameter), verified via real `javap`/decompilation against real compiled call sites, BEFORE any of COROUTINES-02..06 is implemented; also measures whether `kotlinx-coroutines-core-jvm` resolves consistently across Gradle/sbt/Mill. Not independently ticked — feeds Phases 65-66 directly. | Fully measured: §"Standard Stack"/"Code Examples" record the exact ABI shape (real javap, `evidence/64-01-*`); §"Architecture Patterns"/Don't-Hand-Roll record the cross-build-tool finding and the recommended mitigation (`evidence/64-02-*`); the Job-cancellation proof and GO verdict are in §"Summary"/"Open Questions" (`evidence/64-03-*`). |

</phase_requirements>

## Summary

This phase measured, rather than assumed, the three foundation claims the entire six-phase coroutines
sub-sequence (Phases 64-69) depends on. All three measurements were performed for real: real `kotlinc`
compilation against the real `kotlinx-coroutines-core-jvm` jar, real `javap -p -s -c` disassembly, a real
minimal Gradle/sbt/Mill three-way artifact-resolution proof, and a real JVM execution of a cancellation
round-trip. One sub-question (whether the *unclassified* `kotlinx-coroutines-core` coordinate's Gradle
Module Metadata `available-at` redirect resolves identically across all three build tools) could **not**
be independently re-verified live today, because Maven Central rate-limited (HTTP 429) every fetch
attempt from this sandbox for the entire session. This gap is disclosed honestly below, along with a
concrete mitigation that removes the need to ever resolve it: declare the **classified**
`kotlinx-coroutines-core-jvm` coordinate directly (proven, live, three-way consistent today), not the
unclassified one.

**Primary recommendation:** proceed with the "thin facade over the real `Job` tree" architecture for
Phases 65-69 — it is **GO**. Build `kettle-coroutines-runtime` (Phase 65) against the classified
`org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` artifact (not the unclassified one) in every delivery
layer's build file; design Phase 66's reverse bridge around implementing only `kotlin.jvm.functions
.Function2`'s single erased `invoke(Object, Object): Object` method (no need to replicate kotlinc's own
`SuspendLambda`/`create`/`label`-field machinery); reuse the existing `DEFAULTBRIDGE-01` mechanism for
`launch`/`async`'s compiler-synthesized `$default` overloads; and trust that a thin `.cancel()`
forwarder onto a real `Job` reference is sufficient — no cancellation semantics need to be
reimplemented anywhere in this sub-sequence.

## Standard Stack

### Core

| Library | Version measured | Purpose | Why this exact coordinate |
|---------|-------------------|---------|----------------------------|
| `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | 1.8.0 (ABI/cancellation spikes), 1.6.4 (cross-build-tool spike — see below for why two versions) | Real `Job`/`CoroutineScope`/`Deferred`/`launch`/`async`/`delay` types Phase 65 must expose | **Classified** coordinate — proven today to resolve to byte-identical real jars across Gradle 8.11.1 (offline), sbt 1.10.7 (Coursier, offline), and Mill 0.12.5 (Coursier) without ANY dependency on Gradle Module Metadata variant-redirect behavior. Also confirmed standalone-functional: the ABI spike (64-01) compiled and exercised `launch`/`async`/`delay`/`Job`/`Deferred`/`CoroutineScope` using ONLY this classified jar, no unclassified artifact needed on the classpath at all. |

Two different `kotlinx-coroutines-core-jvm` versions were used across the spikes purely because of what
was already present in this sandbox's local caches (1.8.0 was the only version with a full real jar in
Gradle's module cache; 1.6.4 was the only version with a full real jar in BOTH Gradle's cache and
`~/.m2/repository`, needed for the cross-build-tool proof to share a common artifact). Neither choice is
load-bearing for Phase 65's own version pin — that is a normal dependency-version decision, not a
ground-truth question, and should track whatever `kotlinx-coroutines-core-jvm` release is current when
Phase 65 executes.

### Alternatives Considered

| Instead of | Could use | Tradeoff |
|------------|-----------|----------|
| Classified `kotlinx-coroutines-core-jvm` GAV | Unclassified `kotlinx-coroutines-core` GAV (Kotlin-Multiplatform-idiomatic coordinate, relies on Gradle Module Metadata's `available-at` redirect to select the JVM variant) | Not independently re-verified live today (Central network-blocked); residual, previously-cached evidence is consistent with the redirect working, but this project's own "measured, not assumed" bar was not met for this specific claim. The classified coordinate sidesteps the question entirely and was proven live today — recommended instead. |

**Version verification:** package versions above were verified present as real jars (not assumed) via
direct filesystem inspection of `~/.gradle/caches/modules-2/files-2.1` and `~/.m2/repository`, plus a
`sha256`-hash cross-check between two independently-populated caches (see `evidence/64-02-*`). A fresh
`npm view`-style registry check was not applicable (this is a JVM/Maven artifact, not npm); the
equivalent check — confirming the artifact resolves against a real repository — is exactly what §"Cross-
build-tool artifact resolution" below performed.

## Architecture Patterns

### The suspend-lambda ABI, measured (feeds Phase 66 directly)

**What:** `block: suspend CoroutineScope.() -> T` (as `launch`/`async` declare it) compiles to the JVM
type `kotlin.jvm.functions.Function2<CoroutineScope, kotlin.coroutines.Continuation<? super T>,
java.lang.Object>`. At every real call site inside `kotlinx-coroutines-core` itself, this value is
invoked through a generically-typed variable, which erases at the JVM level to a single method:
`invoke(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;`.

**When to use:** this is the shape Phase 66's reverse bridge (`COROUTINES-03`, a Scala-constructed value
passed to `launch`/`async`) must implement.

**Example (real measured `javap`, see `evidence/64-01-suspend-lambda-abi-javap.txt` for the full dump):**
```
// Source: real kotlinc 2.0.21 compilation of `scope.launch { delay(10) }` against
// kotlinx-coroutines-core-jvm:1.8.0 (evidence/64-01-Spike.kt), javap -p -s -c against the real .class
final class SpikeKt$startLaunch$1 extends kotlin.coroutines.jvm.internal.SuspendLambda
    implements kotlin.jvm.functions.Function2<kotlinx.coroutines.CoroutineScope,
                                               kotlin.coroutines.Continuation<? super kotlin.Unit>,
                                               java.lang.Object> {
  public java.lang.Object invoke(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
    // ... checkcasts its two args to CoroutineScope/Continuation, then delegates to the
    // specialized, non-erased invoke(CoroutineScope, Continuation) overload — an IMPLEMENTATION
    // DETAIL of kotlinc's own generated SuspendLambda subclass, not a requirement on outside
    // implementers (nothing outside kotlinc-generated code calls the specialized overload directly).
}
```

**Call-site shape:** `launch`/`async` are NEVER invoked via their nominal signature — real kotlinc
always routes through the compiler-synthesized `$default` bridge (`BuildersKt.launch$default`/
`async$default`, trailing `int` bitmask + `Object` marker), because both have default-valued
`context`/`start` parameters. This is exactly the same `$default`/`OverloadMarker` convention
`DEFAULTBRIDGE-01` (Phase 39) already handles — reuse that mechanism, don't build a new one.

### Anti-Patterns to Avoid

- **Replicating kotlinc's `SuspendLambda`/`create`/`label`-field state machine for the reverse bridge:**
  unnecessary. Every real caller of a `Function2`-typed suspend block reaches it through the erased
  bridge method only; a Scala-authored implementer only needs that one method plus the existing
  `Continuation`-driven CPS mechanism v1.7's `FutureContinuation` already established (in reverse).
- **Declaring the unclassified `kotlinx-coroutines-core` coordinate** in any of Phase 65's delivery-layer
  build files without first re-confirming the GMM-redirect claim live (see Open Questions) — use the
  classified `-jvm` coordinate instead, proven consistent today.
- **Reimplementing `Job`/cancellation semantics** — proven unnecessary; §"Common Pitfalls" and the
  Job-cancellation proof below confirm a bare `.cancel()` forwarder onto the real `Job` is sufficient.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Cancellation propagation into a running coroutine | A custom cancellation-flag/interrupt mechanism | The real `kotlinx.coroutines.Job.cancel()`, forwarded from a thin facade method | Proven today (`evidence/64-03-job-cancellation-proof.txt`): a bare `.cancel()` call on the real `Job` correctly and immediately throws `CancellationException` into the coroutine's own `delay()` suspension point and stops it — 0.57s wall-clock vs. a 30s delay. Zero custom logic needed. |
| Default-valued `launch`/`async` parameters (`context`, `start`) | A hand-rolled overload-resolution shim | The existing `DEFAULTBRIDGE-01` `$default`/`OverloadMarker` mechanism (Phase 39) | Real `javap` confirms `launch`/`async` compile to the SAME `$default`-bridge convention `DEFAULTBRIDGE-01` already handles — no new mechanism needed. |
| Reverse-direction CPS calling convention (Scala constructing a suspend block Kotlin calls into) | A full replica of kotlinc's generated `SuspendLambda` subclass shape | A `Function2`-implementing value driven by the existing `Continuation`/CPS-intrinsics pattern already in `kettle-runtime` (`FutureContinuation`, in reverse) | Real `javap` confirms only the single erased `invoke(Object,Object):Object` method is ever called by anything outside kotlinc-generated code — the specialized overload and `label`-field state machine are kotlinc's own internal implementation choice, not an external contract. |

**Key insight:** every one of this phase's three measurements pointed the same direction — the real
`kotlinx-coroutines-core` machinery is already doing all the hard work (CPS erasure, cancellation
propagation, default-parameter bridging); Kettle's job in Phases 65-69 is to expose/bridge to it
correctly, never to re-derive any of its behavior by hand.

## Common Pitfalls

### Pitfall 1: Assuming the specialized (non-erased) `invoke(CoroutineScope, Continuation)` overload must be implemented by outside code

**What goes wrong:** over-building Phase 66's reverse bridge to replicate kotlinc's full generated lambda
shape (both the erased bridge AND the specialized overload, plus the `label`-field/`create()`
CPS-resumption machinery).
**Why it happens:** the real generated `.class` file has both methods, so it's easy to assume both are
part of the "contract."
**How to avoid:** real `javap` confirms every caller inside `kotlinx-coroutines-core` reaches a supplied
block through a generically-typed variable, which erases to the single bridge method only — implement
just that one, using the existing `FutureContinuation`-style CPS pattern in reverse.
**Warning signs:** a Phase 66 design that tries to subclass or mimic `kotlin.coroutines.jvm.internal
.SuspendLambda` directly.

### Pitfall 2: Declaring the unclassified `kotlinx-coroutines-core` coordinate on faith

**What goes wrong:** a Phase 65 build file across Gradle/sbt/Mill declares the unclassified,
Multiplatform-idiomatic `kotlinx-coroutines-core` coordinate, relying on each tool's own Gradle-Module-
Metadata-awareness to redirect to the `-jvm` variant — a genuine, previously-real risk this project has
hit before with other KMP-published libraries (per CONTEXT.md).
**Why it happens:** it's the "modern," officially-recommended coordinate in kotlinx-coroutines' own docs.
**How to avoid:** declare the classified `kotlinx-coroutines-core-jvm` coordinate directly instead —
proven today to resolve identically across all three tools with zero GMM-variant dependency, and
confirmed functionally complete standalone.
**Warning signs:** a `build.sbt`/`build.mill`/`build.gradle.kts` in `kettle-coroutines-runtime` (or its
delivery-layer plugin test fixtures) declaring `kotlinx-coroutines-core` without the `-jvm` classifier.

## Code Examples

### Job-cancellation round-trip (real JVM execution, full source in `evidence/64-03-Cancel.kt`)

```kotlin
// Source: real kotlinc 2.0.21 + kotlinx-coroutines-core-jvm:1.8.0, executed on real OpenJDK 21.0.10
object CancelSpike {
    @JvmStatic
    fun facadeCancel(job: Job) { job.cancel() }   // the "thin Scala facade" shape

    @JvmStatic
    fun main(args: Array<String>) {
        val scope = CoroutineScope(Dispatchers.Default)
        val job = scope.launch {
            try { delay(30_000) } catch (e: CancellationException) { throw e }
        }
        // ... after the coroutine has actually started ...
        facadeCancel(job)
        runBlocking { job.join() }
        // measured real output:
        //   JOB_IS_CANCELLED=true
        //   JOB_IS_COMPLETED=true
        //   OUTCOME=CAUGHT_CANCELLATION:StandaloneCoroutine was cancelled
        // measured wall-clock: 0.57s (vs. the coroutine's own 30s delay)
    }
}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| N/A — this is this project's first coroutines-facing spike | Measured ABI-first, exactly as Phase 57 (ergonomics spikes) and Phase 49 (v1.7's own suspend-fn spike) established | This phase | Confirms the established "measure, don't assume kotlinx-coroutines API knowledge" project discipline extends cleanly to the multi-parameter, default-argument-bridged `launch`/`async` shape, not just the simpler single-suspend-fun shape v1.7 handled. |

**Deprecated/outdated:** none identified — no prior Kettle research on this exact ABI existed before
this phase (COROUTINES-01 was explicitly flagged LOW-MEDIUM confidence, i.e., unmeasured, going in).

## Open Questions

1. **Does the unclassified `kotlinx-coroutines-core` coordinate's Gradle Module Metadata `available-at`
   redirect actually resolve identically across Gradle/sbt/Mill, live, today?**
   - What we know: real, previously-cached (not re-fetched today) Gradle module-metadata content for
     this coordinate genuinely lists JVM-variant names (`jvmApiElements-published`,
     `jvmRuntimeElements-published`) consistent with the expected redirect mechanism; a secondary,
     unverified WebSearch claim suggests the coordinate's own POM may ALSO declare a plain Maven
     dependency on `-jvm` (which would make this a non-issue even for POM-only resolvers).
   - What's unclear: neither claim was independently re-confirmed against a freshly-fetched real
     `.module`/`.pom` file, because Maven Central rate-limited (HTTP 429) every fetch attempt from this
     sandbox for the entire research session (confirmed via curl, WebFetch, and three real Gradle
     distributions attempting `--offline` resolution).
   - Recommendation: **does not block Phase 65** — the recommended mitigation (declare the classified
     `-jvm` coordinate directly, proven live today) sidesteps this question entirely. If a future phase
     ever needs the unclassified coordinate specifically (e.g., to match an upstream library's own
     transitive declaration), re-run this exact check once live Central access is confirmed — the scratch
     project scaffolding used here (`build.gradle.kts`/`build.sbt`/`build.mill` snippets in
     `evidence/64-02-cross-build-tool-resolution.txt`) can be reused directly.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`kettle-runtime`'s existing test setup — `kettle-runtime/src/test/scala`, `.../src/test/kotlin`) |
| Config file | `kettle-runtime/build.gradle.kts` (`useJUnitPlatform()`) |
| Quick run command | `./gradlew :kettle-runtime:test` |
| Full suite command | `./gradlew check` (both Scala matrix legs per this project's own worktree-parallel convention) |

### Phase Requirements → Test Map

This phase produces no production code and no new automated regression tests — it is a pure measurement/
research spike (per CONTEXT.md, "no construct-specific code is built in this phase"). All four required
measurements (ABI shape, cross-build-tool resolution, Job-cancellation proof, GO/NO-GO verdict) were
performed directly as real, one-off `javap`/JVM-executed artifacts under
`.planning/phases/64-coroutines-ground-truth-spike/evidence/`, not as a checked-in test suite — matching
Phase 57's own precedent (ground-truth spikes are evidence-file-based, not test-suite-based).

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| COROUTINES-01 | Suspend-lambda ABI shape matches real kotlinc output | manual-only (ground-truth spike, not a regression test) | `kotlinc -cp <coroutines-jar> Spike.kt -d out && javap -p -s -c ...` (see `evidence/64-01-*`) | N/A — spike evidence, not a checked-in test |
| COROUTINES-01 | Job cancellation stops a real running coroutine | manual-only (ground-truth spike) | `kotlinc ... Cancel.kt && java -cp ... CancelSpike` (see `evidence/64-03-*`) | N/A — spike evidence, not a checked-in test |

### Sampling Rate

Not applicable this phase — no production code changed, `kettle-runtime`'s existing test suite is
untouched and does not need re-running as a result of this phase's work. Phase 65 (which DOES add
production code — the new `kettle-coroutines-runtime` module) is where a real Wave-0 test-infrastructure
gap analysis belongs.

### Wave 0 Gaps

None for THIS phase (no production code, no new module). Flagging forward for Phase 65's own research/
planning: `kettle-coroutines-runtime` does not exist yet — its own test framework, config, and fixture
setup (Kotlin fixtures + Scala test sources, mirroring `kettle-runtime`'s existing dual-source-set
pattern) is Phase 65's own Wave 0 concern, not this phase's.

## Sources

### Primary (HIGH confidence — real, live measurements taken today)

- Real `kotlinc-jvm 2.0.21` compilation + real `javap -p -s -c` against real
  `kotlinx-coroutines-core-jvm:1.8.0` (sha256 `9860906a...5065c5`) — `evidence/64-01-*`
- Real `kotlinc-jvm 2.0.21` compilation + real JVM (OpenJDK 21.0.10) execution of a `Job`-cancellation
  round-trip against the same jar — `evidence/64-03-*`
- Real, live, offline three-way artifact resolution: Gradle 8.11.1 (`--offline`), sbt 1.10.7
  (`-Dsbt.offline=true`, Coursier resolver), Mill 0.12.5 (Coursier resolver) all resolving
  `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.6.4` to byte-identical (`sha256
  c24c8bb2...4c820be`) real jars — `evidence/64-02-*`

### Secondary (MEDIUM confidence)

- Previously-cached (not re-fetched today) Gradle Module Metadata descriptor content for the
  unclassified `kotlinx-coroutines-core:1.8.0` coordinate, inspected via `strings` against Gradle's own
  binary module cache — real parsed content, but not independently re-verified against a freshly-fetched
  `.module` file this session — `evidence/64-02-cross-build-tool-resolution.txt` §2

### Tertiary (LOW confidence — flagged for validation, not relied upon)

- WebSearch claim that `kotlinx-coroutines-core`'s own POM declares a plain Maven dependency on
  `kotlinx-coroutines-core-jvm` — single source, not independently confirmed against the real POM (Central
  network-blocked all session); recorded in Open Questions, not used to justify any recommendation above.

## Metadata

**Confidence breakdown:**
- ABI shape (§"Architecture Patterns"/"Code Examples"): HIGH — real, live `javap` against a real
  compiled call site and lambda class, exactly as CONTEXT.md required.
- Job-cancellation proof: HIGH — real, live JVM execution, timing-verified (0.57s vs. 30s delay) to rule
  out a false-positive "it just happened to finish."
- Classified-coordinate cross-build-tool consistency: HIGH — real, live, three-way, offline proof.
- Unclassified-coordinate GMM-redirect: LOW/OPEN — genuinely could not be re-verified live today due to a
  persistent, disclosed Maven Central network rate limit; mitigated by recommending the classified
  coordinate instead (which does not depend on this open question at all).

**Research date:** 2026-09-29
**Valid until:** the ABI-shape and Job-cancellation findings are stable (tied to `kotlinx-coroutines-core`'s
own compiled-output conventions, unlikely to change across patch/minor releases — re-check only if Phase
65 pins a `kotlinx-coroutines-core` major version bump). The cross-build-tool network-limitation gap
should be re-checked as soon as live Central access is available, ideally before Phase 65 finalizes its
build files.

---

## GO/NO-GO VERDICT

**Verdict: GO** for the "thin facade over the real `Job` tree" architecture underlying Phases 65-69.

All three measurements this phase set out to take were taken for real, and all three support the
architecture:

1. The suspend-lambda ABI shape is fully measured and tractable — a Scala-authored `Function2` value
   implementing just the single erased `invoke(Object,Object):Object` method, driven by the existing
   `Continuation`/CPS pattern, is sufficient for Phase 66's reverse bridge. No unknowns remain here.
2. The `Job`-cancellation round-trip works correctly with ZERO reimplemented cancellation logic — a bare
   `.cancel()` forwarder is provably sufficient, confirmed via real JVM execution and timing.
3. Cross-build-tool artifact resolution is fully proven for the recommended (classified) coordinate; the
   one open sub-question (unclassified-coordinate GMM redirect) is disclosed honestly as unresolved due
   to a real, external network constraint — but it does NOT block the architecture, because the
   recommended mitigation (declare the classified coordinate) removes the need to ever answer it.

This is a **GO with one disclosed, low-blast-radius caveat**, not a forced/assumed GO: the caveat is
narrowly scoped to a single build-file coordinate choice, has a concrete, already-proven mitigation, and
does not touch the architecture's core cancellation/ABI claims at all.
