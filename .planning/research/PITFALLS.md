# Pitfalls Research

**Domain:** v2.6 "Community Build" — sweeping 10+ real, Maven-Central-popularity-selected Kotlin JVM
libraries through Kettle's consumer-side derivation pipeline (real derive → real scalac compile → real JVM
smoke test), scaling up from the 2 deeply-vetted libraries (Arrow, http4k) this project has validated
against so far.
**Researched:** 2026-10-18
**Confidence:** HIGH — every pitfall below is grounded in a real, already-documented incident in this
project's own `.planning/RETROSPECTIVE.md`/`PROJECT.md` history or in its own current source
(`KotlinJarClassifier.kt`, `examples/consumer-showcase/build.sbt`, `kettle-testkit/build.gradle.kts`), not
generic industry lore.

## Critical Pitfalls

### Pitfall 1: Maven Central 429 is not one hazard, it's (at least) two, and this project has already lost
multiple closing attempts to it

**What goes wrong:**
A sweep that resolves 10+ real GAVs across 2 Scala legs assumes "Maven Central rate-limited us" is a single,
uniform failure mode to retry past. It isn't. This project's own v2.2 Phase 77 research explicitly named
TWO architecturally distinct 429 causes sharing the same symptom: (1) `kettle-gradle-plugin:test`'s own
nested build-tool subprocess tests, which **bypass `--offline`/the Gradle cache entirely** — "historically
documented since v2.0, still unfixed" per `PROJECT.md` line 1088-1090; and (2) ordinary Gradle-resolution
paths (the `testKt19`/`testKt20` tasks), which *do* benefit from existing caching and only needed a milder
mitigation (combined invocation, concurrency group, per-leg stagger — `PROJECT.md` line 945-948,
`RETROSPECTIVE.md` line 1037-1041).

**Why it happens:**
A real-library sweep is, structurally, N nested nothing-cached subprocess builds (sbt/Mill/Gradle each
independently resolving a candidate library's own GAV), the exact shape of hazard (1). The v2.0 coroutines
milestone's own closing history is the proof this isn't rare: the full blanket gate passed clean on only
**ONE of eight closing attempts** (Phase 68) — every other attempt (62.1, 62.2, 63, 65, 66, 67, 69) hit the
identical condition, independently re-verified from real JUnit XML each time
(`RETROSPECTIVE.md` line 1429).

**How to avoid:**
- Treat "derive+compile+run library N" as its own isolated subprocess invocation, never folded into a
  nested-build-tool test that bypasses the Gradle cache (hazard class 1) — reuse the already-cached,
  already-resolved artifact wherever the sweep's own harness can share a Gradle/Ivy cache across libraries.
- Reuse the already-designed mitigation verbatim for hazard class (2): combined invocation (resolve all N
  libraries' coordinates in one Gradle configuration pass, not N separate `./gradlew` invocations), a
  concurrency group, and a per-leg stagger (the exact KGATE-01 mechanism, `PROJECT.md` line 945-948).
- Budget for a real retry, not a polling loop: this project's own rule is "re-attempt a previously-failed
  external-condition gate exactly once more, after a DIFFERENT phase's gate happened to pass clean" — not a
  repeated retry loop (`RETROSPECTIVE.md` line 807-811).
- Write "429 hit" into the sweep's own evidence format as an explicit outcome category distinct from "real
  engine gap" — conflating the two would wrongly inflate (or hide) the disclosed Known-gap count in
  `docs/FEATURE_PARITY.md`.

**Warning signs:**
A library's derive/compile/run cycle fails with an HTTP 403/429 from `repo1.maven.org` or a connection
refusal mid-resolution, not a scalac/JVM error — this is an environmental finding, not an engine finding,
and must be recorded and retried as such, never miscounted as a library-specific defect.

**Phase to address:**
The sweep's own foundation/harness phase (before any per-wave library derivation begins) — bake the
combined-invocation + stagger mitigation into the harness once, rather than re-discovering it per wave.

---

### Pitfall 2: "Derive library X" already means "derive every Kotlin jar on X's resolved classpath" — this
is existing, shipped behavior, not a design decision this milestone gets to make

**What goes wrong:**
Planning may frame "should we derive the whole resolved classpath or just the headline jar?" as an open
architectural choice for this milestone. It isn't open — `KotlinJarClassifier.carriesKotlinMetadata()`
(`kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt`) is already
applied unconditionally, by every shipped delivery layer (Gradle artifact transform, sbt classpath override,
Mill target override), to **every** resolved artifact — any jar carrying Kotlin `@Metadata` gets derived,
not just the one GAV the sweep "selected." The only jars exempted are the explicit runtime denylist
(`kotlin-stdlib`/`kotlin-reflect`/`annotations-*`).

**Why it happens:**
This project already hit the consequence for real: `examples/consumer-showcase/build.sbt` selecting
`com.squareup.okhttp3:okhttp-jvm:5.5.0` as the "headline" library transitively pulls in
`com.squareup.okio:okio-jvm`, which **also** carries Kotlin metadata and therefore gets derived
unconditionally by the production sbt override — the showcase needed a dedicated, documented
`unmanagedJars`/hidden-Ivy-configuration workaround (`OkioReal`, same file) just to get one test harness to
exclude it when isolation was needed. In production use, okio-jvm's unconditional derivation is exactly what
later surfaced a brand-new real engine bug (the A1 tag-confusion family manifesting on okio's `ByteString` in
`okhttp3.RequestBody`'s companion — see the same file's comment block).

**How to avoid:**
- Treat "10+ libraries" as a count of **headline GAVs selected**, not a count of jars actually derived —
  record, per headline library, the FULL list of Kotlin-metadata-carrying jars that actually got derived
  (a "derived jar manifest"), so any gap found can be attributed to the jar that actually caused it, not
  assumed to be the headline library's own code.
- Don't silently drop a transitively-pulled sibling jar from the sweep's evidence just because it wasn't the
  selected GAV — it was still exercised, and any gap it causes is still real.
- When multiple headline libraries pull the SAME sibling jar (plausible for popularity-ranked libraries,
  which cluster around common dependencies like `okio`, `kotlinx-coroutines-core`, `kotlin-stdlib`), dedupe
  derivation across the whole sweep rather than re-deriving the same jar N times.

**Warning signs:**
A library's resolved classpath report lists more Kotlin-metadata-carrying jars than the one coordinate that
was "selected" — this is the normal case for any non-trivial popular library, not an error.

**Phase to address:**
The per-wave derivation step itself — the harness that resolves each headline GAV should emit the full
resolved-classpath Kotlin-jar list as a first action, before any smoke test runs, so scope is visible up
front rather than discovered mid-investigation.

---

### Pitfall 3: Package-namespace collisions ACROSS multiple derived libraries are a confirmed, repeatable
failure mode at this project's current scale of 2 libraries — a 10+-library sweep will very likely hit more

**What goes wrong:**
Two or more derived libraries contributing members to the SAME Kotlin package produces a real Dotty
package-merge collision that blocks use of at least one of the colliding members, independent of any
per-library engine defect.

**Why it happens:**
This has already happened TWICE, independently, at a scale of only a handful of real libraries: (1)
`http4k-core` and the transitively-resolved `http4k-realtime-core` both contribute members to
`org.http4k.routing`/`org.http4k.server`, a disclosed, still-open residual blocking `examples/consumer-showcase`
from adopting `http4k-format-jackson` (`PROJECT.md` line 1031-1037); (2) Arrow's own `Either.kt` and
`Result.kt` both declare a top-level `flatMap` in package `arrow.core` — "a genuine Dotty package-merge
limitation... exposed BY the VALCLASS-12 fix, not caused by it" (`PROJECT.md` line 1114-1117,
`PROJECT.md` line 1578). Both were found from real, single-digit-library testing. A 10+-library sweep,
especially one selected by raw popularity (which clusters libraries sharing common group-IDs/package
prefixes — multiple `kotlinx-*`/`io.ktor:*`/JetBrains-ecosystem libraries are all plausible candidates).

**How to avoid:**
- Record, per wave, which packages EVERY derived jar in that wave contributes members to (not just the
  headline library's own top-level package) — a cheap static check (list package prefixes across all
  derived `.tasty` files in the wave) before running the smoke test, so a collision is caught and disclosed
  as its own Known-gap row rather than mis-attributed to one library's "broken" smoke test.
- Treat a package-merge collision as a distinct Known-gap category from an engine fidelity gap — this
  project already disclosed both prior instances this way (a Known gap in `docs/FEATURE_PARITY.md`, not a
  forced fix), the correct precedent to reuse.

**Warning signs:**
A smoke test that compiles and runs each library in isolation but fails only when two swept libraries are on
the same classpath together — this is the collision signature, and it will NOT reproduce in a single-library
smoke-test harness (exactly as http4k-realtime-core's collision did not show up until the full showcase
wired both jars together).

**Phase to address:**
A dedicated cross-library integration check at the END of each wave (or the whole sweep), separate from each
library's own individual smoke test — mirrors this project's own "a COMBINED real-JVM acceptance suite
across all of a milestone's phases... specifically to catch cross-phase interaction regressions" pattern
already used at v2.4's milestone audit (`RETROSPECTIVE.md` line 1414).

---

### Pitfall 4: sbt/Mill's Ivy-based resolution has no Gradle-style variant selection — a popularity-ranked
GAV can silently resolve the wrong (non-JVM) artifact

**What goes wrong:**
A Maven-Central-popularity list typically reports a library's "headline" group:artifact coordinate (e.g.
`io.ktor:ktor-client-core`), which for a genuinely multiplatform-published library is often the
Gradle-module-metadata-only root coordinate — Gradle auto-selects the real JVM variant from it, but sbt/Mill
cannot.

**Why it happens:**
This project's own `examples/consumer-showcase/build.sbt` documents the exact reason, verbatim, for every
headline dependency it lists: "sbt/Ivy has no Gradle variant selection, so the JVM artifact Gradle itself
variant-selects to is named directly" — i.e. every sbt coordinate in that file is hand-corrected to the real
`-jvm`-suffixed artifact (`arrow-core-jvm`, `okhttp-jvm`, `kotlinx-datetime-jvm`), never the bare headline
name. The v2.1/v2.2 KMP work independently confirms the same artifacts carry `-jvm` suffixes
(`kotlinx-atomicfu-jvm`, `kotlinx-serialization-core-jvm`, `ktor-client-core-jvm` —
`kettle-testkit/build.gradle.kts` lines 998-1004).

**How to avoid:**
- Whatever build tool drives the sweep's own resolution, do NOT feed a popularity ranking's bare GAV
  directly into it — resolve the real Gradle-module-metadata-selected JVM variant name first (e.g. via a
  throwaway Gradle probe module, the same technique `kettle-testkit` already uses for its KMP skew probes),
  THEN use that corrected, `-jvm`-suffixed (or equivalent) coordinate in the actual sweep harness.
- If the sweep's harness is sbt- or Mill-based (as this project's existing showcases are), this correction
  step is mandatory, not optional — every one of this project's 7 already-derived real libraries needed it.
- A resolved artifact with zero `.class` files carrying Kotlin `@Metadata` (a pure POM/metadata-only jar) is
  a silent false negative for "not derivable" — distinguish "library doesn't need derivation" (e.g. a
  pure-Java library) from "we resolved the wrong artifact" before disclosing either as a finding.

**Warning signs:**
`KotlinJarClassifier.carriesKotlinMetadata()` returns false for a jar that's supposed to be the real Kotlin
library — check the resolved jar's actual filename/size against the expected real JVM jar before concluding
"this library carries no Kotlin metadata."

**Phase to address:**
The sweep harness's own library-selection/resolution step, before any derivation is attempted — a one-time
"resolve + verify real JVM artifact" sub-step per candidate, reused across every wave.

---

### Pitfall 5: A candidate library's own kotlin-stdlib pin can diverge from Kettle's own tested Kotlin-line
matrix — this project has already had a real, confirmed instance of exactly this class of mismatch

**What goes wrong:**
`KotlinJarClassifier` explicitly passes `kotlin-stdlib`/`kotlin-reflect` through byte-unchanged (its runtime
denylist) rather than deriving them — but the SPECIFIC stdlib jar version actually present on a candidate
library's resolved classpath can itself be a source of failure independent of anything Kettle derives.

**Why it happens:**
Real, already-documented precedent: v2.4's own sbt/Mill Arrow delivery-path validation tests were "blocked
by a confirmed pre-existing, unrelated `kotlin-stdlib-2.4.0.jar` byte-identity mismatch between a
Gradle-resolved probe and a live `repo1.maven.org` fetch inside the sbt/Mill subprocess" — reproducing
identically even on a pre-fix base commit, i.e. a resolution-environment issue, not a code regression
(`PROJECT.md` line 1128-1131). This is exactly the shape of hazard a 10+-library sweep will re-trigger more
often, since each new candidate GAV is a fresh opportunity for its own declared stdlib version (or Kotlin
compiler line) to disagree with whichever of Kettle's three tested lines (`1.9.25`/`2.0.21`/current) actually
compiled it.

**How to avoid:**
- Record which Kotlin compiler line/stdlib version produced each candidate library's own published jar
  (visible via its `META-INF/MANIFEST.MF` `Kotlin-Version` or bytecode version) as part of the per-library
  evidence — a library compiled with a kotlinc version well outside Kettle's tested 1.9.25/2.0.21/current
  matrix is itself worth flagging as a scoping risk, not just a pass/fail outcome.
- Don't assume a byte-identity mismatch between a Gradle-cached probe and a live subprocess fetch of the
  SAME nominal coordinate is a Kettle defect — it reproduced on a pre-existing base commit once already and
  is a resolution-environment hazard, not an engine gap; classify it as such immediately rather than chasing
  it as a library-specific bug.

**Warning signs:**
A smoke test fails with a `NoSuchMethodError`/`VerifyError` whose stack trace never touches any Kettle-derived
class — this is the signature of a stdlib/toolchain version mismatch, not a derivation defect, and should be
disclosed/retried as an environmental finding, mirroring the Maven Central 429 classification discipline
above.

**Phase to address:**
Per-library evidence capture during derivation, not discovered only when a smoke test inexplicably fails.

---

### Pitfall 6: A too-narrow smoke test gives a false PASS — this project's own "typecheck-only hides bugs"
lesson applies directly to "a handful of APIs" per library

**What goes wrong:**
The milestone's own stated pass bar — "a real `scalac` compile... plus a real JVM smoke test calling a
handful of the library's own representative APIs" (`PROJECT.md` line 97-100) — is deliberately narrower than
a full test-suite port. Picking the WRONG handful (e.g. only the library's simplest, most-Java-like surface)
would produce a PASS that validates almost nothing, for the same underlying reason this project's v1.0
retrospective already names: "the rung-3 evidence bar... caught real bugs that typecheck-only testing would
have missed — the `MODULE$` bug... were all found because the project insisted on EXECUTING emitted code,
not just compiling it" (`RETROSPECTIVE.md` line 25-27). The same logic generalizes one level up: narrowing
WHICH code gets executed is just as capable of hiding a real gap as narrowing HOW it gets executed.

**Why it happens:**
This project's own 57-row supported-construct table in `docs/FEATURE_PARITY.md` already enumerates the
construct categories known to be fidelity-sensitive (generics-with-variance, sealed hierarchies, value
classes, varargs, default arguments, companion/object factories, suspend functions, inner classes) — a
smoke test assembled by picking "whatever 3 methods are easiest to call" from a library's README has no
reason to land on any of these, and every one of this project's real engine gaps to date (http4k's `Lens`
API, OkHttp's `ByteArray` overloads, kotlinx-datetime's multi-file-class merge, Arrow's `Raise` DSL) was
found specifically because the showcase code tried to use a construct-rich API surface, not the simplest one.

**How to avoid:**
- Require each library's smoke test to deliberately exercise at least 2-3 DISTINCT construct categories
  from the existing `FEATURE_PARITY.md` table (not just "whatever compiles easily") — e.g. for a library with
  a companion-factory pattern AND a sealed-hierarchy return type, call both, not just one.
  base an API choice on the library's own idiomatic usage (its README/getting-started snippet), which
  naturally tends to combine several constructs, rather than hand-picking individual leaf methods.
- Reuse this project's own "purpose-built fixture" precedent: v2.0 Phase 69's coroutines acceptance fixture
  deliberately "composes `launch`+a Scala-constructed `Flow`+cancellation in ONE coherent scenario"
  (`PROJECT.md` line 541-546) rather than three unrelated one-liners — the same compositional principle
  applies to a 10+-library sweep's own per-library smoke test.

**Warning signs:**
A smoke test that only calls static/companion factory methods with primitive-typed parameters, or never
constructs a value of the library's own domain type, is very likely too shallow to find anything.

**Phase to address:**
Smoke-test DESIGN itself should be a reviewed, named step per library (or per wave) — not left as an
executor's ad hoc choice while running the derivation — exactly the kind of decision this project's planning
discipline already insists get written down (e.g. v2.5's `84-ROADMAP.md` fixture rationale) rather than
discovered mid-execution.

---

### Pitfall 7: A too-deep smoke test investigation is just as real a risk — this project's own single-library
history shows how far "one more root-cause step" can go

**What goes wrong:**
Breadth (10+ libraries) and depth (root-causing a found gap) are in direct tension; without a hard stop,
"let me just find the exact TASTY tag/erasure boundary causing this" naturally expands scope on ANY single
library, exactly as this project's own OkHttp/okio investigation did.

**Why it happens:**
The OkHttp+okio pairing alone absorbed a multi-phase investigation across v1.4 (Phases 32-33: `ByteArray`
overload poisoning, wrongly-abstract methods) AND v1.5's residuals AND the separately-discovered "A1"
TASTY-tag-confusion family that first surfaced on `okhttp3.Handshake` (Phase 30) and later reappeared on
`okio.ByteString` (documented directly in `examples/consumer-showcase/build.sbt`'s own comments). That is
real evidence that a single popular library's dependency graph can legitimately consume phase after phase of
root-cause work if followed all the way down — exactly the shape this milestone's "disclose, don't fix
inline" decision exists to prevent.

**How to avoid:**
- Time-box the SMOKE TEST'S OWN construction per library to a fixed, small number of API calls drawn from
  the library's own published usage examples — not iteratively adjusted to "find the real root cause" when
  the first attempt fails.
- The MOMENT a smoke-test call fails (scalac error or JVM exception), the required next action is: capture
  the real stack trace/scalac diagnostic verbatim, write ONE short diagnosis paragraph (what failed, which
  construct it involves, at what call site), and record it as a Known-gap row — not open an investigation
  thread into the TASTY-tag/erasure root cause. Root-causing is explicitly the job of a FUTURE, dedicated
  fix milestone (the same "measure first, fix second" pattern v2.4's Arrow sweep → v2.5 fix milestone already
  used, `PROJECT.md` line 103).
- A diagnosis paragraph is enough to disclose a Known gap usefully (this project's own `FEATURE_PARITY.md`
  rows already do this for dozens of entries) — a full root cause is NOT required to disclose, and pursuing
  one mid-sweep is itself the scope-creep this pitfall names.

**Warning signs:**
Spending more than one smoke-test iteration (first attempt fails → try a different, narrower API call to
see if THAT one works) on a single library is already past the intended depth for this milestone — the
correct move at that point is "record a Pending/Partial finding and move to the next library," exactly
v1.5's own EXAMPLE-02 precedent (two of five success criteria shipped honestly PARTIAL rather than chased
further, `PROJECT.md` line 417-419).

**Phase to address:**
Every wave's own closing step — an explicit rule in that wave's plan (not just a general project norm) that
caps smoke-test iteration per library.

---

### Pitfall 8: "Disclose, don't fix inline" will erode under this project's OWN standing Rule-1/Rule-3
auto-fix convention unless explicitly overridden in writing for this milestone

**What goes wrong:**
This project's own executor deviation-rule table (reused across every milestone) classifies a "Bug" found
mid-task as **Rule 1: fix → test → verify, AUTO, no user ask required**, and a "Blocking" issue as
**Rule 3: fix blocker → verify proceeds, AUTO** — see `execute-plan.md`'s own rule table. Both rules are
designed to apply by default, with zero friction, specifically so an executor doesn't stop to ask about an
obvious bug. That is exactly the discipline that would override "disclose, don't fix inline" the moment
library #3 produces a real crash during derivation, UNLESS this milestone's own scope document says
explicitly that it doesn't apply here.

**Why it happens:**
This project has ALREADY auto-fixed real bugs found mid-plan under Rule 1 without hesitation, by design — a
real, named precedent: v2.3 Phase 78's classifier bug was "found mid-plan while running the plan's own
acceptance test... correctly treated it as 'Rule 1: bug, in scope' rather than scope creep, and fixed it in
the same plan rather than deferring to a new phase" (`RETROSPECTIVE.md` line 1142-1143,
`PROJECT.md` line 1569). That same reflex, applied unmodified to a library-sweep phase, would silently
re-introduce "fix inline" for exactly the findings this milestone's 2026-10-18 scope decision says must NOT
be fixed inline.

**How to avoid:**
- Write an EXPLICIT scope override into this milestone's own ROADMAP/CONTEXT.md, in the same place the
  2026-10-18 gap-handling decision already lives: "A Kettle engine gap found while deriving, compiling, or
  running any swept library is NOT a Rule-1 ('bug, in scope') or Rule-3 ('blocking, auto-fix') target for
  this milestone. It is recorded as a Known-gap row in `docs/FEATURE_PARITY.md` with the real measured
  symptom; the smoke test for that library stays honestly Pending/Partial, never forced green." This is not a
  new invention — it reuses v1.5's own proven "honest non-tick" pattern (`VARARG-01`, `EXAMPLE-02` both
  shipped PARTIAL rather than forced, `RETROSPECTIVE.md` line 509-511) and the already-established
  "measure first, fix second" milestone-boundary discipline (v2.4 sweep → v2.5 fix milestone,
  `PROJECT.md` line 103).
- Distinguish, explicitly, "blocking the PHASE's own measurement goal" (a missing dependency, a broken test
  harness — genuinely Rule 3) from "blocking THIS LIBRARY from working" (the library's own derivation/
  compile/run failing — NOT a Rule-3 target this milestone, by design, since the phase's measurement goal is
  "record a result," not "make the library work").
- This project has ALREADY faced near-identical pressure and held the line once at full-MILESTONE scale: v1.4
  deferred a severe, real, already-root-caused bytecode-corruption bug found while building a showcase to its
  OWN dedicated follow-up milestone rather than fixing it inline during v1.3 (`PROJECT.md`'s v1.4 "What This
  Is" section) — direct, milestone-level precedent that the discipline this question asks about is achievable
  here, not hypothetical.

**Warning signs:**
An executor's own plan-progress note says anything like "found and fixed inline (Rule 1)" for a construct
that originated from a SWEPT LIBRARY's own code (as opposed to the sweep harness's own test infrastructure) —
that is the exact erosion this pitfall names, and should be caught at plan-check or phase-verification time,
not discovered at milestone audit.

**Phase to address:**
Written into CONTEXT.md/ROADMAP.md BEFORE the first wave's plans are drafted — a plan-checker rule, not an
after-the-fact correction.

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|--------------------|-----------------|------------------|
| Running the full repo-wide `blanket-gate.sh` after every library's smoke test | Maximum regression confidence per library | ~35-60 min wall-clock PER library PER leg (this project's own measured per-gate cost, `RETROSPECTIVE.md` lines 253-256, 517, 770) — infeasible at 10+ libraries | Never for this milestone — a "disclose, don't fix" sweep makes zero `src/main` changes per library, so a full gate adds cost with no signal; reserve the blanket gate for the milestone's OWN closing phase, once |
| Treating every library's own `-jvm` suffix correction as "obvious, skip the explicit check" | Saves a short probe step per candidate | A silently-wrong artifact (KMP root/metadata-only jar) produces a false "not derivable" finding that looks like a real result (Pitfall 4) | Never — this project has needed the correction for 100% of its real multiplatform-adjacent candidates so far |
| Deep-diving a found gap's exact root cause mid-sweep "since we're already looking at it" | Feels efficient, avoids re-investigating later | Directly reproduces the OkHttp/okio multi-phase investigation shape (Pitfall 7) inside a milestone explicitly scoped to NOT do that | Never during this milestone; defer to the dedicated fix milestone this scope decision already anticipates |
| Re-sweeping a library this project has already derived in a prior milestone (kotlinx-datetime, OkHttp/okio, kotlinx-coroutines-core, kotlinx-atomicfu, kotlinx-serialization-core, ktor-client-core) because it wasn't on the two-item exclusion list named in `PROJECT.md` | Counts toward the "10+" quota with zero new derivation work | Wastes a sweep slot finding nothing new (already known-working or already disclosed) while the milestone's real goal — NEW real-world coverage — goes unmet | Never — cross-check the full candidate list against the actual already-derived-jar fixture set (see Pitfall 9 below), not just the ROADMAP's named Arrow/http4k exclusions |

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|--------------|-----------------|-------------------|
| Maven Central resolution | Assuming a single 429 mitigation covers both nested-subprocess AND ordinary-resolution paths | Apply the already-designed, two-part mitigation (Pitfall 1): avoid uncached nested-subprocess resolution where possible; combined-invocation + concurrency-group + per-leg stagger for ordinary resolution |
| sbt/Mill (Ivy) dependency coordinates | Feeding a popularity ranking's bare GAV directly into sbt/Mill | Resolve the real Gradle-variant-selected `-jvm` artifact name first (a throwaway Gradle probe), then use that corrected coordinate (Pitfall 4) |
| Transitively-pulled sibling Kotlin jars | Assuming only the "selected" GAV gets derived | Every Kotlin-metadata-carrying jar on the resolved classpath gets derived unconditionally by the existing `KotlinJarClassifier` — record the full resolved set, not just the headline GAV (Pitfall 2) |
| Cross-library package namespaces | Smoke-testing each library in total isolation | Add one cross-library integration pass per wave that loads ALL that wave's derived jars together, to catch package-merge collisions invisible to single-library tests (Pitfall 3) |

## Performance Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|-----------------|
| One undifferentiated "sweep everything" phase for 10+ libraries | A single phase's closing gate tries to cover 10+ independent derive→compile→run cycles sequentially, per this project's own standing "never run two Gradle/sbt/Mill/scala-cli builds against the same non-worktree checkout concurrently" constraint (`PROJECT.md` Constraints section) | Split into waves of ~3-4 libraries each — this project's own `examples/consumer-showcase` precedent (4 libraries) already found 5 real gaps "in under a day of work" (`RETROSPECTIVE.md` line 289-290); size each wave similarly rather than attempting all 10+ in one closing gate | Breaks as soon as wave size exceeds what one day of focused work (plus one scoped gate) can absorb — roughly the 3-4-library mark this project has already validated |
| Running a full blanket gate per library | Each full-suite run costs ~35-41 minutes PER LEG (measured, `RETROSPECTIVE.md` line 253-256); a 10-library sweep at full-gate-per-library would cost 700+ minutes minimum, two legs | Use a narrow, library-scoped test invocation per smoke test (the sweep makes no `src/main` changes, so a scoped run suffices) and reserve the ONE full blanket gate for the milestone's own closing phase | Breaks immediately at N > ~2 libraries if a full gate is run per library |
| Sequential library derivation with no worktree isolation | Each library's derive/compile/run cycle blocks the next, with zero parallelism | Extend the v1.6 Phase 44 pattern (isolated git worktrees for concurrent legs) to per-wave library parallelism where the harness supports it | Breaks once wave count exceeds what sequential wall-clock time can absorb within the milestone's own timeline |

## "Looks Done But Isn't" Checklist

- [ ] **A library's resolved classpath**: often missing the full list of transitively-pulled sibling Kotlin
  jars that also got derived — verify by diffing the resolved classpath report against just the one selected
  GAV, not assuming headline-jar-only derivation (Pitfall 2).
- [ ] **"Not derivable" findings**: often actually a wrongly-resolved non-JVM/metadata-only artifact, not a
  genuine absence of Kotlin metadata — verify the resolved jar's real filename/size matches the expected JVM
  artifact before disclosing a negative finding (Pitfall 4).
- [ ] **A library smoke-tested in isolation and passing**: often missing the cross-library package-collision
  check — verify by also loading it alongside every OTHER library derived in the same wave before declaring
  the wave's own evidence complete (Pitfall 3).
- [ ] **The sweep's own candidate list**: often missing a check against libraries this project has ALREADY
  derived in prior milestones (`kotlinx-datetime-jvm`, `okhttp-jvm`, `okio-jvm`,
  `kotlinx-coroutines-core-jvm`, `kotlinx-atomicfu-jvm`, `kotlinx-serialization-core-jvm`,
  `ktor-client-core-jvm`) — the ROADMAP's own stated exclusion list (Arrow, http4k) is narrower than the
  full already-covered set; cross-check before finalizing the 10+ candidate list.
- [ ] **A disclosed Known gap**: often missing the distinction between "real engine fidelity gap,"
  "environmental (Maven Central 429 / stdlib version mismatch)," and "package-merge collision" — each needs
  a different disclosure framing in `docs/FEATURE_PARITY.md`, and conflating them misleads whoever scopes the
  next fix milestone.

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|-----------------|------------------|
| Maven Central 429 hit mid-wave | LOW | Re-attempt exactly once more after a different wave's gate passes clean (this project's own established pattern, `RETROSPECTIVE.md` line 807-811); if it recurs, record as an environmental finding, not a library defect, and move on |
| Wrong (non-JVM) artifact resolved | LOW | Re-resolve via a throwaway Gradle probe to find the real `-jvm`-suffixed coordinate (Pitfall 4), re-run that one library's smoke test |
| Package-merge collision discovered after a wave already closed | MEDIUM | Disclose as its own Known-gap row immediately (same pattern as the existing http4k-core/http4k-realtime-core and Arrow Either/Result disclosures) — does not require reopening the wave's own individual library smoke tests, which remain independently valid |
| An executor auto-fixed a found library gap inline under Rule 1/3 despite the override | MEDIUM | Revert the inline fix (per this project's own `git diff`-first discipline for any unexpected change), re-record the finding as a disclosed Known gap instead, and flag the specific plan-check step that should have caught it before merging |

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|-------------------|---------------|
| Maven Central 429 (two distinct causes) | Sweep foundation/harness phase, before any wave begins | Harness uses combined invocation + concurrency group + per-leg stagger; 429 hits are logged as a distinct outcome category in wave evidence |
| Whole-classpath derivation scope | Each wave's own derivation step | Wave evidence includes a full resolved-Kotlin-jar manifest per headline library, not just the selected GAV |
| Package-namespace collisions | End of each wave (or sweep-wide integration phase) | A cross-library load test runs with ALL of that wave's derived jars present together, not just pairwise with the harness |
| Wrong non-JVM artifact resolved | Candidate-selection/resolution step, before derivation | Resolved jar's real filename/variant is checked against the expected `-jvm` (or equivalent) artifact before any "not derivable" claim is recorded |
| stdlib/toolchain version mismatch | Per-library evidence capture during derivation | Each library's own compiled Kotlin line/stdlib version is recorded; failures with no Kettle-derived class in the stack trace are classified environmental, not an engine gap |
| Too-narrow smoke test (false PASS) | Smoke-test design step, reviewed per library/wave | Each smoke test is checked against the `FEATURE_PARITY.md` construct-category list for ≥2-3 distinct categories exercised, not just "whatever compiled easily" |
| Too-deep smoke test (scope balloon) | Each wave's own plan, with an explicit iteration cap | A plan-check rule flags any library whose smoke-test construction took more than one failed-attempt iteration; recorded as Pending/Partial, not chased further |
| "Disclose don't fix" erosion via Rule 1/3 | CONTEXT.md/ROADMAP.md, before the first wave's plans are drafted | An explicit scope-override sentence exists in the milestone's own locked-scope section; plan-checker greps for any "fixed inline (Rule 1/3)" note whose target originated from swept-library code, not harness code |
| Re-sweeping an already-covered library | Candidate-list finalization, before Phase 1 | Candidate GAVs cross-checked against the full already-derived-jar fixture set across all prior milestones, not just the ROADMAP's named two exclusions |

## Sources

- `.planning/RETROSPECTIVE.md` (this project's own milestone-by-milestone retrospective) — specifically the
  v1.0 (lines 10-84), v1.3 (195-300), v1.4 (303-420), v1.5 (422-524), v2.0 (997-1108), v2.1/v2.2
  (857-1108), and cross-milestone summary table (1410-1460) sections.
- `.planning/PROJECT.md` — Current Milestone scope note (lines 86-107), Constraints (1453-1511), Active
  requirements / known-gaps ledger (1022-1136), Key Decisions table (1512-1590).
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt` — the
  universal, unconditional-over-the-whole-classpath derivation-classification mechanism all three delivery
  layers share.
- `examples/consumer-showcase/build.sbt` — real, documented okhttp-jvm/okio-jvm transitive-derivation
  handling, and the sbt/Ivy "no Gradle variant selection, name the `-jvm` artifact directly" convention.
- `examples/consumer-showcase/README.md` — "five separate, real Kettle engine gaps" found from a 4-library
  real-world showcase, the direct empirical precedent for this milestone's own expected gap-finding rate.
- `kettle-testkit/build.gradle.kts` and its `*ConsumerProofTest.kt` files — confirms the already-derived real
  library set beyond Arrow/http4k (`kotlinx-atomicfu-jvm`, `kotlinx-serialization-core-jvm`,
  `ktor-client-core-jvm`, `kotlinx-coroutines-core-jvm`, `kotlinx-datetime-jvm`, `okhttp-jvm`, `okio-jvm`).
- `/Users/bartlomiejkozak/.claude/get-shit-done/workflows/execute-plan.md` — the project-wide executor
  deviation-rule table (Rule 1 "Bug"/Rule 3 "Blocking", both AUTO) whose default behavior this milestone must
  explicitly override.

---
*Pitfalls research for: Kettle v2.6 "Community Build" (real Kotlin-jar sweep, consumer-side derivation)*
*Researched: 2026-10-18*
