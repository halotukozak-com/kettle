# Phase 64 Gate Evidence — Coroutines Ground-Truth Spike

**Measured:** all four required measurements were performed during research (commit `a3121122`, dated
2026-09-29). This plan (64-01) is the phase's sole, closing plan — it re-verifies and records those
measurements, it does not re-measure them.
**Requirements:** COROUTINES-01 (ground-truth spike, "Ground-Truth Spikes" section of REQUIREMENTS.md —
not independently ticked; feeds Phases 65-69).
**Tools:** kotlinc 2.0.21, `kotlinx-coroutines-core-jvm` 1.8.0 (ABI/cancellation spikes) / 1.6.4
(cross-build-tool spike), Gradle 8.11.1, sbt 1.10.7, Mill 0.12.5, OpenJDK 21.0.10.

---

## No blanket gate applies this phase

Zero production or test code was touched by Phase 64. `git show a3121122 --stat` confirms: nine files
changed, all under `.planning/phases/64-coroutines-ground-truth-spike/` (the `64-RESEARCH.md` doc plus
eight evidence files), none under any `kettle-*/src/main` or `kettle-*/src/test` directory. Therefore
`scripts/blanket-gate.sh` is not applicable to this phase and was not run. This differs from Phase
57/58's own `*-GATE-EVIDENCE.md` pattern only because those phases' plans touched real source/test files;
this phase's own plan boundary (`64-CONTEXT.md`, "Relationship to Phase 62/63") explicitly forbids
touching `kettle-mapper`/`kettle-tasty-emitter`/any other production surface, and no plan task did.

---

## SC1

**ROADMAP criterion (verbatim):**

> A real `javap` dump of a compiled `launch { ... }`/`async { ... }` call site records the exact erased
> descriptor of the suspend-lambda parameter, recorded as ground truth (whatever the measurement shows,
> not assumed in advance).

Satisfied by `evidence/64-01-suspend-lambda-abi-javap.txt` (committed `a3121122`), which records real
`kotlinc -cp kotlinx-coroutines-core-jvm-1.8.0.jar Spike.kt -d out` compilation and real
`javap -p -s -c` output for both the `SpikeKt` call site and the synthesized `SpikeKt$startLaunch$1`
lambda class, plus the `SpikeKt$startAsync$1` structural comparison. The file's own `DECISION abi-shape`,
`DECISION reverse-bridge-implication`, and `DECISION default-params` lines (quoted verbatim below in
"## Internal-consistency re-verification") record the finding: a `block: suspend CoroutineScope.() -> T`
parameter compiles to `kotlin.jvm.functions.Function2<CoroutineScope, Continuation<? super T>, Object>`,
erasing at every real call site to the single bridge descriptor
`(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;`.

### Verdict: PASS

---

## SC2

**ROADMAP criterion (verbatim):**

> `kotlinx-coroutines-core-jvm` is confirmed to resolve to the same real jar via Gradle Module Metadata
> across Gradle, sbt, and Mill's independent classpath mechanisms.

Satisfied by `evidence/64-02-cross-build-tool-resolution.txt` (committed `a3121122`), whose
`DECISION classified-coordinate-consistency` line records a real, live, offline three-way proof: Gradle
8.11.1, sbt 1.10.7 (Coursier), and Mill 0.12.5 (Coursier) all resolve the CLASSIFIED
`org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.6.4` coordinate to the byte-identical real jar
(sha256 `c24c8bb2...4c820be` on all three), from a shared, real, filesystem Maven-layout repository with
zero live network call.

This does NOT block on `DECISION unclassified-coordinate-redirect`, which the same evidence file
discloses as open/LOW-confidence: whether the UNCLASSIFIED `kotlinx-coroutines-core` coordinate's Gradle
Module Metadata `available-at` redirect resolves identically across all three tools could not be
independently re-verified live this session, because Maven Central rate-limited (HTTP 429) every fetch
attempt (curl, WebFetch, three real Gradle distributions). This sub-question is disclosed plainly, not
glossed over, but it does not block SC2 — SC2's own criterion names `kotlinx-coroutines-core-jvm` (the
classified coordinate) specifically, and that coordinate was proven three-way live today.

### Verdict: PASS

---

## SC3

**ROADMAP criterion (verbatim):**

> A minimal derived `Job` facade's `.cancel()` called from Scala causes a real running Kotlin coroutine's
> `delay()` to throw `CancellationException` and stop, executed on a real JVM — the mandatory foundation
> proof before any construct-specific work.

Satisfied by `evidence/64-03-job-cancellation-proof.txt` (committed `a3121122`). Real JVM execution
(`kotlinc -cp kotlinx-coroutines-core-jvm-1.8.0.jar Cancel.kt -include-runtime -d cancel.jar` then
`java -cp cancel.jar:kotlinx-coroutines-core-jvm-1.8.0.jar CancelSpike`) of a `facadeCancel(job: Job)`
function that does nothing but call the real `job.cancel()` — structurally identical to what a thin
Scala facade method body would compile to — produced:

```
JOB_IS_CANCELLED=true
JOB_IS_COMPLETED=true
OUTCOME=CAUGHT_CANCELLATION:StandaloneCoroutine was cancelled
```

with timing `real 0.57s` against the coroutine's own `delay(30_000)` (30-second) suspension — the only
way that is possible is if the `.cancel()` call actually interrupted the in-flight suspension via real
`CancellationException` propagation, not the delay elapsing naturally. Recorded in the file's own
`DECISION job-cancellation-facade` line (quoted verbatim below).

### Verdict: PASS

---

## SC4

**ROADMAP criterion (verbatim):**

> A written GO/NO-GO verdict for the "thin facade over the real Job tree" architecture is recorded.

Satisfied by `64-RESEARCH.md`'s own "GO/NO-GO VERDICT" section (committed `a3121122`), which states
plainly: "**Verdict: GO** for the 'thin facade over the real `Job` tree' architecture underlying Phases
65-69," backed by all three of this phase's real measurements (ABI shape tractable via a single erased
`invoke` method; `Job`-cancellation round-trip works with zero reimplemented cancellation logic;
cross-build-tool resolution fully proven for the recommended classified coordinate). The verdict is
explicit that this is a "GO with one disclosed, low-blast-radius caveat," not a forced/assumed GO — see
"## GO/NO-GO verdict carried forward" below for the full text.

### Verdict: PASS

---

## Internal-consistency re-verification

Each of the seven `DECISION` lines across the three evidence files, quoted verbatim, checked against
`64-RESEARCH.md`'s own Summary/GO-NO-GO-VERDICT section:

1. **`evidence/64-01-suspend-lambda-abi-javap.txt`:**

```
DECISION abi-shape: a `block: suspend CoroutineScope.() -> T` parameter compiles to a JVM type of
kotlin.jvm.functions.Function2<CoroutineScope, kotlin.coroutines.Continuation<? super T>, Object>
-- confirmed via real kotlinc + real javap, not assumed from general kotlinx-coroutines API
knowledge. At the erased-generics level (the ONLY level that matters for a value passed across a
Function2-typed slot, e.g. the `launch$default`/`async$default` parameter), the required JVM
descriptor for a value implementing this interface is exactly two methods:
  - the interface-erased bridge: `invoke(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;`
  - (kotlinc's own generated lambda ALSO emits a specialized, non-erased
    `invoke(Lkotlinx/coroutines/CoroutineScope;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`
    overload, but this is an IMPLEMENTATION DETAIL of how kotlinc's own SuspendLambda subclass
    organizes its CPS state machine, not a requirement imposed on outside implementers -- see the
    "reverse-bridge implication" decision below).
```

   Agrees with `64-RESEARCH.md`'s "Architecture Patterns" §"The suspend-lambda ABI, measured" claim,
   which states the identical erasure shape and the identical erased-bridge-descriptor finding.

2. **`evidence/64-01-suspend-lambda-abi-javap.txt`:**

```
DECISION reverse-bridge-implication (feeds Phase 66's own design directly): every call site inside
kotlinx-coroutines' own internals that invokes a caller-supplied `block: Function2<R, Continuation<T>,
Any?>` does so through a GENERICALLY-TYPED variable (the parameter's own declared type in
`BuildersKt`/`AbstractCoroutine`/etc.), which erases at the JVM level to the SAME bridge descriptor
`(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;` regardless of caller. This means a
Scala-authored value need only implement `kotlin.jvm.functions.Function2`'s single erased `invoke`
method (matching the existing v1.7 CPS-intrinsics style already used by `kettle-runtime`'s own
`Continuation`/`FutureContinuation` mechanism) -- it does NOT need to replicate kotlinc's own
specialized non-erased `invoke(CoroutineScope, Continuation)` overload, because no caller outside
kotlinc's own generated code ever calls that specialized signature directly. This narrows Phase 66's
own implementation surface: build a `Function2`-implementing CPS value (state machine driven by a
supplied `Continuation`, matching `FutureContinuation`'s existing `resumeWith` pattern in reverse),
not a full replica of kotlinc's `SuspendLambda`/`create`/`label`-field machinery.
```

   Agrees with `64-RESEARCH.md`'s "Don't Hand-Roll" table row on reverse-direction CPS calling convention,
   and with "Common Pitfalls" Pitfall 1 — both make the identical claim: only the erased `invoke` method
   is a real external contract.

3. **`evidence/64-01-suspend-lambda-abi-javap.txt`:**

```
DECISION default-params: `launch`/`async` are NEVER called via their nominal 4-parameter signature
from real compiled Kotlin call sites -- always via the `$default` bridge
(`launch$default`/`async$default`) with a trailing `int` bitmask + `Object` marker parameter, exactly
matching the same `$default`/`OverloadMarker` convention `DEFAULTBRIDGE-01` (Phase 39) already
handles for ordinary default parameters. Phase 66's reverse bridge should reuse that existing,
already-proven default-parameter-bridge mechanism rather than inventing a new one.
```

   Agrees with `64-RESEARCH.md`'s "Architecture Patterns" §"Call-site shape" and the "Don't Hand-Roll"
   table row on default-valued `launch`/`async` parameters — both name `DEFAULTBRIDGE-01` as the mechanism
   to reuse, not rebuild.

4. **`evidence/64-02-cross-build-tool-resolution.txt`:**

```
DECISION classified-coordinate-consistency: CONFIRMED, real, live, offline, three-way proof --
`org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` (the classified, JVM-only coordinate) resolves to
byte-identical real jars across Gradle, sbt, and Mill's independent classpath-resolution mechanisms.
```

   Agrees with `64-RESEARCH.md`'s "Standard Stack" table ("Classified coordinate — proven today to resolve
   to byte-identical real jars across Gradle 8.11.1... sbt 1.10.7... and Mill 0.12.5") and the Metadata
   section's confidence breakdown ("Classified-coordinate cross-build-tool consistency: HIGH").

5. **`evidence/64-02-cross-build-tool-resolution.txt`:**

```
DECISION unclassified-coordinate-redirect: NOT independently re-verified live in this session, due to
a persistent Central-side network rate limit (HTTP 429) that blocked every fetch attempt across curl,
WebFetch, and three separate real Gradle distributions. Residual, previously-cached evidence
(genuine parsed GMM variant names from an earlier, unidentified resolution on this machine) is
consistent with the expected `available-at` redirect mechanism, but this evidence file does not claim
this as independently confirmed today -- it is flagged for a follow-up check once live network access
is confirmed available, before COROUTINES-02/Phase 65 build files are finalized.
```

   Agrees with `64-RESEARCH.md`'s "Open Questions" §1, which records the identical rate-limit blocker and
   the identical "does not block Phase 65" recommendation, and with the Metadata confidence breakdown
   ("Unclassified-coordinate GMM-redirect: LOW/OPEN").

6. **`evidence/64-02-cross-build-tool-resolution.txt`:**

```
DECISION build-file-recommendation (de-risks Phase 65 regardless of the open item above): declare the
CLASSIFIED `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` coordinate directly in
`kettle-coroutines-runtime`'s build files for every delivery layer (Gradle, sbt-plugin, Mill-plugin),
rather than the unclassified `kotlinx-coroutines-core`. This sidesteps the GMM-variant-redirect
question ENTIRELY -- proven above to resolve identically and reliably across all three tools -- and is
also confirmed functionally complete standalone: 64-01's own ABI spike compiled and used
`launch`/`async`/`delay`/`CoroutineScope`/`Job`/`Deferred` successfully against ONLY the classified
`-jvm` jar, with no unclassified artifact on the classpath at all.
```

   Agrees with `64-RESEARCH.md`'s "Summary" ("Primary recommendation... Build `kettle-coroutines-runtime`
   (Phase 65) against the classified `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` artifact") and
   "Common Pitfalls" Pitfall 2, both naming the same mitigation.

7. **`evidence/64-03-job-cancellation-proof.txt`:**

```
DECISION job-cancellation-facade: a thin facade holding nothing but a real `kotlinx.coroutines.Job`
reference, exposing only `.cancel()` forwarding directly to the real `Job.cancel()`, correctly and
immediately propagates CancellationException into a real running coroutine's suspension point
(`delay`) and stops it -- confirmed via real JVM execution (0.57s wall-clock vs. the coroutine's own
30s delay), zero reimplemented cancellation logic. This is the mandatory foundation proof for
COROUTINES-05's later "thin facade over the real Job tree" architecture: cancellation semantics do
not need re-deriving by hand (matching PROJECT.md's own explicit anti-pattern prohibition), because
the real `Job.cancel()` method alone, called from outside Kotlin source (here simulated by a bare
static-method call, structurally identical to what a derived Scala facade method body would compile
to), already does the complete, correct job.
```

   Agrees with `64-RESEARCH.md`'s "Don't Hand-Roll" table row on cancellation propagation and with the
   GO/NO-GO VERDICT's point 2 ("The `Job`-cancellation round-trip works correctly with ZERO reimplemented
   cancellation logic").

No disagreement was found between any DECISION line and `64-RESEARCH.md`'s own Summary/GO-NO-GO-VERDICT
section — all seven are faithfully carried forward into the research report with no material change in
meaning.

---

## GO/NO-GO verdict carried forward

Quoted verbatim, in full, from `64-RESEARCH.md`'s "GO/NO-GO VERDICT" section — this is the input Phase
65+ must consume when choosing `kettle-coroutines-runtime`'s build-file coordinate and Phase 66's
reverse-bridge shape:

> **Verdict: GO** for the "thin facade over the real `Job` tree" architecture underlying Phases 65-69.
>
> All three measurements this phase set out to take were taken for real, and all three support the
> architecture:
>
> 1. The suspend-lambda ABI shape is fully measured and tractable — a Scala-authored `Function2` value
>    implementing just the single erased `invoke(Object,Object):Object` method, driven by the existing
>    `Continuation`/CPS pattern, is sufficient for Phase 66's reverse bridge. No unknowns remain here.
> 2. The `Job`-cancellation round-trip works correctly with ZERO reimplemented cancellation logic — a bare
>    `.cancel()` forwarder is provably sufficient, confirmed via real JVM execution and timing.
> 3. Cross-build-tool artifact resolution is fully proven for the recommended (classified) coordinate; the
>    one open sub-question (unclassified-coordinate GMM redirect) is disclosed honestly as unresolved due
>    to a real, external network constraint — but it does NOT block the architecture, because the
>    recommended mitigation (declare the classified coordinate) removes the need to ever answer it.
>
> This is a **GO with one disclosed, low-blast-radius caveat**, not a forced/assumed GO: the caveat is
> narrowly scoped to a single build-file coordinate choice, has a concrete, already-proven mitigation, and
> does not touch the architecture's core cancellation/ABI claims at all.

---

## Frozen boundary

Research's own measurement commit, `git show a3121122 --stat`:

```
 .../64-RESEARCH.md                                 | 375 +++++++++++++++++++++
 .../evidence/64-01-Spike.kt                        |  14 +
 .../evidence/64-01-javap-SpikeKt.txt               |  40 +++
 .../evidence/64-01-javap-startAsync-lambda.txt     |  86 +++++
 .../evidence/64-01-javap-startLaunch-lambda.txt    |  85 +++++
 .../evidence/64-01-suspend-lambda-abi-javap.txt    | 184 ++++++++++
 .../evidence/64-02-cross-build-tool-resolution.txt | 143 ++++++++
 .../evidence/64-03-Cancel.kt                       |  41 +++
 .../evidence/64-03-job-cancellation-proof.txt      |  78 +++++
 9 files changed, 1046 insertions(+)
```

All nine files under `.planning/phases/64-coroutines-ground-truth-spike/`. This plan's own Task 1 commit
adds exactly one more file to that same directory (`64-GATE-EVIDENCE.md`); Task 2's own commit touches
only `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`, plus this file and the
plan file itself. The union of research's commit and this plan's two commits is confined entirely to
`.planning/phases/64-coroutines-ground-truth-spike/**` and `.planning/{REQUIREMENTS,ROADMAP,STATE}.md` —
zero `kettle-runtime`, `kettle-mapper`, or any other `kettle-*/src/**` file touched by any Phase 64 commit.

---

## Out-of-order / parallel-execution disclosure

Phase 64 closes before Phase 62 (Value-Class Deep-Cut — mid-execution: `62-01`..`62-05` have committed
SUMMARYs, `62-06`/`62-07` do not yet) and before Phase 63 (Unsigned Arithmetic Semantics — only
`63-CONTEXT.md` exists, not yet planned). This is authorized by `64-CONTEXT.md`'s own explicit
"Relationship to Phase 62/63 (file-region independence)" section: Phase 64 touches an entirely disjoint
file region — no `kettle-mapper`/`kettle-tasty-emitter` production code is read or modified here at all —
and ROADMAP's "Depends on: Phase 63" for Phase 64 is an explicit soft/sequencing dependency ("reduces the
risk of rediscovering the same erasure divergence Phases 59-61 already closed"), not a hard file/data
dependency.

Practical consequence: Phase 65's own ROADMAP dependency line reads "**Depends on**: Phase 64" alone, so
Phase 65 is technically unblocked by this closure. However, the project's own stated "strict dependency
chain" execution-order narrative (`ROADMAP.md`'s Progress section) still lists Phase 62 and Phase 63
before Phase 64 and Phase 65 in the v2.0 execution order (`56 → 57 → 58 → 59 → 60 → 61 → 62 → 63 → 64 →
65 → ...`). Phase 62 (Value-Class Deep-Cut) — not Phase 65 — remains the project's actual next sequential
step, still in progress. This closing plan does not plan Phase 65 as a result of Phase 64's closure.

---

## Bookkeeping call

COROUTINES-01: RECORDED (not Validated — ground-truth spikes are not independently ticked per
REQUIREMENTS.md's own convention, matching the Phase 57 shared-BOUNDS-spike precedent).

```
COROUTINES-01-CALL: RECORDED
```

---
*Phase: 64-coroutines-ground-truth-spike*
*Gate recorded: 2026-09-29*
