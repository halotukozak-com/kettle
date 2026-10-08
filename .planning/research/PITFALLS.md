# Pitfalls Research

**Domain:** Adding a real multi-Kotlin-version CI test matrix to an existing, mature IR-based Kotlin
compiler plugin (Kettle's `kettle-compiler-plugin`), crossed with an existing Scala 3 LTS/latest matrix.
**Researched:** 2026-10-08
**Confidence:** HIGH on the single most important finding (verified against Kettle's own source and official
Kotlin compiler-plugin documentation); MEDIUM on K1/K2-specific IR-shape divergence beyond what Kettle's own
code already flags (no ground-truth spike has run yet — this is exactly what one should measure); HIGH on the
CI-cost/Maven Central 429 risk (this project's own `RETROSPECTIVE.md` documents it as a real, repeated,
measured condition, not a hypothetical).

## Critical Pitfalls

### Pitfall 1: The plugin's current source already depends on an IR API that didn't exist in two of the three target Kotlin lines

**What goes wrong:**
`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — the single file that
walks Kotlin IR into Kettle's language-neutral model — makes pervasive use (13+ call sites) of
`IrFunction.parameters: List<IrValueParameter>` and the `IrValueParameter.kind: IrParameterKind` enum
(`Regular`/`ExtensionReceiver`/`DispatchReceiver`/`Context`). This "unified parameter list" API
(tracked upstream as KT-68003, a deliberate replacement for the older `valueParameters` /
`extensionReceiverParameter` / `dispatchReceiverParameter` / `contextReceiverParametersCount` accessors) was
only introduced around Kotlin **2.2.0** (JetBrains' own 2.2.0 release notes list "Migrate analysis sources to
new IR parameter API" as 2.2.0-era work), with the OLD API scheduled for removal "somewhere around Kotlin
2.2.20 or 2.3" per the compiler's own migration guide. Kettle's current pin is `2.4.0` — well past that
removal window — which is exactly why `IrModuleExtractor.kt` already reads as fully migrated to the new API
(its own doc comment: *"Accessor names used by type navigation here, since the parameter API moved from
`valueParameters`/`extensionReceiverParameter` to a single unified `parameters` list"*).

The practical consequence: **this file, as it exists today, will almost certainly fail to COMPILE** — not
just behave differently at runtime — against `org.jetbrains.kotlin:kotlin-compiler:1.9.x` or `:2.0.x`,
because neither release line has `IrFunction.parameters`/`IrParameterKind` at all. This is a harder, earlier
failure than "IR shape changed silently" — it is a build break in `kettle-compiler-plugin`'s own `src/main`
the moment `kettleKotlinVersion` is swept down to either older line, confirmed directly from source rather
than inferred.

**Why it happens:**
The project's "pin one Kotlin version, override occasionally" history (`gradle.properties`:
*"These four consumption sites for `kettleKotlinVersion` are deliberately NOT independently overridable"*)
meant every past engine change was written and compiled against whatever the single pinned version's API
surface looked like at the time, with zero obligation to stay source-compatible with older compiler internals.
Nobody who wrote `IrModuleExtractor.kt`'s current form needed it to also compile against 1.9.x or 2.0.x,
because it never has.

**How to avoid:**
Do NOT assume the Cartesian product can be built by simply re-invoking the SAME compiled plugin artifact
against three different `kotlinc` CLIs. `kettle-compiler-plugin`'s `src/main` is a compile-time dependent of
`org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinVersion` (per `docs/version-configuration.md`), so the
matrix needs the plugin itself COMPILED three times, against three different compiler-internal API shapes —
which means either (a) three Kotlin-major-specific source sets/implementations of the parameter-extraction
logic behind one stable internal seam Kettle controls, selected per build, or (b) confirming (not assuming)
whether the OLD now-deprecated accessors are still present as a compatibility shim far enough into the 2.2.x+
line that a single source file written against the OLDEST common denominator could satisfy all three —
unlikely given 2.4.0 is past the stated removal window, but must be verified against the real 2.4.0 compiler
jar rather than assumed either way.

**Warning signs:**
`./gradlew :kettle-compiler-plugin:compileKotlin -PkotlinVersion=1.9.25` (or `2.0.x`) failing with
`unresolved reference: parameters` / `unresolved reference: IrParameterKind` on `IrModuleExtractor.kt` — this
is the single highest-value command to run first, before building any CI matrix mechanism at all.

**Phase to address:**
The ground-truth spike phase (first, before any matrix-building work) — this is precisely the kind of
"measure before assuming" finding this project has repeatedly found only by compiling/running for real
(v1.2 Phase 19 CSPIKE-01, v1.3 Phase 26 TSPIKE-01/02, v2.0 Phase 64 COROUTINES-01, v2.1 Phase 70). The spike
should attempt a real `compileKotlin` of `kettle-compiler-plugin` against real `1.9.25` and a real current
`2.0.x` patch, not reason from the changelog alone.

---

### Pitfall 2: K1-vs-K2 frontend divergence is architecturally narrowed but not zero — Kettle's own code already names the fragile seam

**What goes wrong:**
Kotlin 2.0.0 was the K2 (FIR-based) frontend's first stable-by-default release; `1.9.x` defaults to the old
K1 frontend (K2 reachable there only as an experimental opt-in on a subset of later 1.9 releases, never the
default); `2.0.x` and `2.4.x` both default to K2. Kettle's `KettlePluginRegistrar` already declares
`override val supportsK2: Boolean get() = true` and registers only `IrGenerationExtension` — deliberately
NOT a FIR extension — which is the single biggest architectural mitigation available: Kettle's hook fires
*after* `Fir2Ir`/`Psi2Ir` conversion, on the SAME `org.jetbrains.kotlin.ir.*` tree shape the (shared, frontend-
agnostic) JVM IR backend consumes regardless of which frontend produced it. This is a real, structural reason
the risk is narrower than "two totally different compilers emit totally different IR" — both frontends are
designed to converge on one IR contract specifically so the backend and backend-level plugins don't have to
care which frontend ran.

That said, "narrower" is not "zero," and Kettle's own code already documents exactly where the seam is
fragile: `IrModuleExtractor.kt`'s `SYNTHESIZED_MEMBER_ORIGIN = "GENERATED_DATA_CLASS_MEMBER"` constant is
flagged in-source as needing to *"stay in sync with `dev.kettle.plugin.DataClassIrOriginTest
.SYNTHESIZED_MEMBER_ORIGIN_NAME`"* and was *"verified against a real kotlinc"* — i.e., the exact string/shape
Kotlin uses to mark a data class's compiler-synthesized `equals`/`hashCode`/`toString`/`copy`/`componentN` as
distinct from user-authored members is exactly the kind of `IrDeclarationOrigin` value that has historically
differed between K1's `Psi2Ir` and K2's `Fir2Ir` lowering paths (fake-override materialization, synthetic
member origin tagging, and enum-entry/companion synthesis have all been real sources of K1/K2 IR divergence
in other compiler-plugin ecosystems). This is a real, concrete, already-present fragility — not a speculative
one — and it sits exactly on the 1.9.x(K1)/2.0.x+(K2) boundary this milestone's matrix crosses.

**Why it happens:**
K2 rewrote name/type resolution and lowering orchestration from scratch (FIR), and while the IR *contract* is
shared, the exact declaration-origin tagging, fake-override synthesis order, and some annotation/metadata
representations were reimplemented independently rather than ported byte-for-byte — differences surface
exactly where Kettle's extractor keys behavior off IR shape rather than off the Kotlin language spec (origin
strings, synthetic-vs-real member discrimination, declaration ordering).

**How to avoid:**
The ground-truth spike must run Kettle's EXISTING IR-shape-sensitive tests (`DataClassIrOriginTest`,
`SimpleEnumAcceptanceTest`, `MultiFileSealedHierarchyAcceptanceTest`, `FacadeJvmGroundTruthTest`,
`PluginRegistrarTest`) against a real `1.9.x` compile (K1, the only line in-scope that defaults to it) and
compare pass/fail and extracted-shape output against the same tests under `2.0.x`/`2.4.x` (K2). Do not reason
from "the IR contract is shared" alone — that claim is true at the architecture level and false as a
blanket guarantee at the declaration-origin-string level, which is exactly what Kettle's own code already
flags as verified-but-fragile.

**Warning signs:**
`DataClassIrOriginTest` (or any test asserting on `IrDeclarationOrigin`/synthetic-member discrimination)
passing on 2.0.x/2.4.x but failing or behaving differently on a real 1.9.x K1 compile — this is the concrete,
falsifiable signal the spike should look for first.

**Phase to address:**
Ground-truth spike phase (first) — same phase as Pitfall 1, same measured-not-assumed discipline, since both
risks live in the exact same file and are cheapest to investigate together in one real three-way compile/run
sweep.

---

### Pitfall 3: Broader IR-node/accessor churn beyond the parameter API — `ClassId`, fake-override member location, and ordinary rename churn

**What goes wrong:**
The parameter-list API (Pitfall 1) is the largest single break, but Kettle's own `IrModuleExtractor.kt`
comments document at least two OTHER accessor-shape changes it already had to account for even within the
single-version-pinned history it has lived through so far: `IrClass.classIdOrFail` is used "instead of a
manual parent-chain walk" (implying the walk-based approach was once necessary or considered), and
`isFakeOverride`/`modality` are called out as "members directly on `IrSimpleFunction`/`IrProperty` ... not
top-level extensions" (implying this, too, was something that needed confirming rather than assuming). Kotlin
compiler-internal IR accessors churn independently of language-level stability — JetBrains' own compiler-
plugin documentation states plainly: *"Currently, no stable API for compiler plugins is available. This
means there is no guarantee that a compiler plugin built against one version of the compiler will work with
another version,"* and recommends either building the plugin per-project or publishing separate builds "for
all the compiler versions you need." This is an explicit, named policy, not an inferred risk — and it applies
to the WHOLE IR surface Kettle reads (type navigation, visibility/modality, annotations, `ClassId`/`FqName`
shape), not only the parameter list.

**Why it happens:**
The Kotlin compiler-plugin SPI is explicitly carved out of Kotlin's own backward-compatibility guarantee —
it is internal-API surface the compiler team is free to refactor whenever internal needs change, with zero
obligation to plugin authors. Three simultaneously-pinned versions multiplies the surface area where SOME
accessor Kettle depends on moved, was renamed, or changed return shape between any pair of the three lines.

**How to avoid:**
Do not treat Pitfall 1's parameter-API fix as "the" compatibility fix. After resolving the parameter-list
break, re-run the FULL `kettle-compiler-plugin` test suite (not just the IR-shape-sensitive subset named in
Pitfall 2) against each of the three real compiler versions and treat any compile error or test behavior
change as a new, independently-diagnosed finding — exactly the "measured, not assumed" discipline this
project has applied to every other engine bug since v1.4. Budget real investigation time for more than one
API-shape surprise; Pitfall 1 is the one already provable from a `grep`, not necessarily the only one.

**Warning signs:**
Any `unresolved reference` compile error in `kettle-compiler-plugin/src/main` against 1.9.x or 2.0.x beyond
the already-known parameter-API one; any IR-shape assertion in existing tests that passes on 2.4.x but not on
the other two lines.

**Phase to address:**
Ground-truth spike phase (first) — the spike's scope should be "compile AND run the full `kettle-compiler-
plugin` test module against all three real Kotlin lines," not narrowly scoped to the parameter API alone.

---

### Pitfall 4: kctfork's own single-pinned-compiler-version ceiling blocks in-process multi-version testing

**What goes wrong:**
Kettle's own `docs/version-configuration.md` already documents a "Known ceiling": `dev.zacsweers.kctfork:core`
(pinned `0.13.0`, used to drive `kotlinc` in-process for acceptance tests like `PluginRegistrarTest` and
`DataClassIrOriginTest`) "can, per its own README, only support one `kotlin-compiler-embeddable` version at a
time," and overriding far past the range it was built against "does not fail with a clean diagnostic;
symptoms are classpath conflicts, `NoSuchMethodError`, or other internal-API-shape failures." If the new
matrix tries to keep using kctfork's in-process compilation for 1.9.x/2.0.x legs the way it does for the
current 2.4.0 pin, it risks exactly these unclean, hard-to-diagnose failures rather than an honest "this
can't work" signal — doubly dangerous alongside Pitfall 1's own unclean compile failures, since the two could
easily be conflated during debugging.

**Why it happens:**
kctfork is a third dependency Kettle does not control, itself built against ONE specific Kotlin compiler-
embeddable shape at a time — exactly the same "no cross-version guarantee" policy as Kettle's own plugin,
one layer further down the dependency stack.

**How to avoid:**
Treat the milestone's own stated test mechanism — real `kotlinc` → Kettle derivation → real `scalac` → real
JVM execution — as the answer: drive each Kotlin leg via a real, out-of-process `kotlinc` CLI invocation (the
same shape the matrix's Scala leg already uses for `scalac`), not via kctfork in-process compilation, for any
test that needs to vary the Kotlin compiler version. Confirm during the spike phase whether kctfork-driven
tests (`PluginRegistrarTest`, `DataClassIrOriginTest`, etc.) can be left pinned to a single reference Kotlin
version (likely the current 2.4.x pin) while the NEW matrix-driven acceptance coverage uses real `kotlinc`
subprocess invocation instead — avoiding a second, compounding kctfork-version-matrix problem nobody asked
for.

**Warning signs:**
`NoSuchMethodError` or classpath-conflict exceptions (not clean compile errors) when attempting to point
kctfork-driven tests at a non-2.4.x Kotlin version.

**Phase to address:**
Ground-truth spike phase (first) — resolve the test-mechanism question (in-process kctfork vs out-of-process
real `kotlinc`) before the matrix-building phase commits to either, since it changes how every matrix leg's
test infrastructure is wired.

---

### Pitfall 5: A naive 6-leg Cartesian product multiplies this project's own already-documented Maven Central 429 hazard

**What goes wrong:**
`.planning/RETROSPECTIVE.md` documents, across v2.0's coroutines milestone, that an intermittent external
Maven Central 429 (rate-limit) condition hit `kettle-gradle-plugin:test`'s own nested `GradleRunner`
subprocess builds on 5 of 7 closing-gate attempts (62.1, 62.2, 63, 65, 66, 67 — only Phase 68's gate passed
clean on the first attempt), independently re-verified from real JUnit XML each time, not assumed. This
condition is already proven real and recurring with only the EXISTING 2-leg (Scala LTS/latest) matrix. A new
3×2 = 6-leg Cartesian product, each leg independently resolving its own `org.jetbrains.kotlin:kotlin-compiler`/
`kotlin-gradle-plugin`/`kotlin-stdlib` coordinates (three DIFFERENT Kotlin versions, not the same one reused),
multiplies the number of distinct Maven-coordinate-resolution events hitting Maven Central per full gate run,
independent of and in addition to whatever the Scala dimension already contributes — a straightforward 3x
increase in exactly the kind of nested-subprocess dependency resolution this project's own evidence says
already triggers 429s intermittently at 2 legs.

**Why it happens:**
Kettle's acceptance tests at multiple layers (`kettle-gradle-plugin`'s `GradleRunner`-driven tests,
`kettle-sbt-plugin`/`kettle-mill-plugin`'s forked-subprocess builds, kctfork's in-process compiler
resolution) each independently resolve dependency coordinates rather than sharing one pre-warmed, pre-cached
resolution across legs — multiplying external-network dependency per leg rather than per gate run.

**How to avoid:**
Design the matrix mechanism to AVOID redundant re-resolution per leg from the start, rather than discovering
the 429 hazard the expensive way a sixth time: (1) pre-resolve and locally cache every Kotlin-version-specific
coordinate (kotlin-compiler, kotlin-stdlib, kotlin-gradle-plugin, kotlin-reflect) for all three pinned patch
versions ONCE, shared across both Scala legs that cross with each Kotlin version, instead of 6 independent
cold resolutions; (2) extend the v1.6 Phase 44 worktree-parallel-leg pattern (which already isolates
evidence-dir/derived-jar paths per leg) to 6 legs deliberately, checking whether 6 concurrent worktrees
overwhelm shared Gradle dependency-cache locks in a way 2 never did; (3) consider staggering leg start times
in CI (not all 6 bursting Maven Central simultaneously) as a cheap mitigation; (4) reuse this project's own
established "narrow" closing-gate verdict rule (SC-critical tests green both legs, external-condition gate
failures classified environmental) for the FIRST several matrix runs, rather than demanding a 6/6-green
blanket gate immediately — consistent with how 4 of 7 v2.0 closing phases already handled the identical
condition.

**Warning signs:**
HTTP 429 responses in Gradle/sbt/Mill build logs from `repo1.maven.org` or `repo.maven.apache.org`; CI legs
failing in dependency-resolution phases (not compile/test phases) with transient network errors; the SAME
condition recurring across unrelated phases, the signature this project's own RETROSPECTIVE already names.

**Phase to address:**
The matrix-building phase itself (not the spike) — this is a CI-mechanism design concern, not a Kettle-engine
correctness question, so it belongs in the phase that actually builds the Gradle/CI matrix wiring. The spike
phase should still measure it (does a real 6-leg sweep on real CI hit 429s, how often) so the matrix-building
phase designs against a MEASURED frequency rather than a guessed one.

---

### Pitfall 6: Picking "1.9.x"/"2.0.x" without the real current patch version, then anchoring CI to a version nobody will reproduce

**What goes wrong:**
The milestone's own target features explicitly flag this as a real risk: "current, exact patch versions for
the `1.9.x`/`2.0.x` lines (not guessed)." Picking an arbitrary or stale patch (e.g., an early `1.9.0` instead
of the actual latest maintained `1.9.x` patch, or an old `2.0.0` instead of the latest `2.0.x` patch) means
the matrix validates a version combination real consumers are unlikely to actually run, understating the
project's own "proving Kettle actually works across real Kotlin compiler releases" goal. `1.9.25` is already
named in this project's history (v1.2's own real two-kotlinc-major version-skew slice used exactly `1.9.25`
vs `2.4.0` for the CONSUMER-SIDE path) — but that is a different artifact lineage check than what the current
latest-patch `1.9.x` or `2.0.x` actually is as of this milestone's execution date, and must be re-verified,
not inherited from an 18-month-old decision.

**Why it happens:**
"Pick a representative version" sounds like a planning-time decision that doesn't need runtime verification,
but Kotlin patch releases land continuously and a stale guess silently drifts from what the milestone's own
goal ("proving Kettle actually works across real Kotlin compiler releases") requires.

**How to avoid:**
Resolve the exact latest `1.9.x` and `2.0.x` patch versions from the official Kotlin releases page/Maven
Central metadata at the time the matrix-building phase actually runs, not from training-data memory or this
research document's own knowledge cutoff — this is explicitly a "verify, don't guess" item the user already
flagged.

**Warning signs:**
A hardcoded patch version in planning docs that doesn't match what `https://kotlinlang.org/docs/releases.html`
or Maven Central's own version listing for `org.jetbrains.kotlin:kotlin-compiler` shows as current at
execution time.

**Phase to address:**
The matrix-building phase (resolve immediately before locking `gradle.properties`/version catalog values) —
cheap to get right, expensive to silently get wrong (validates the wrong version forever until someone
notices).

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|--------------------|-----------------|------------------|
| Skip the ground-truth spike, go straight to building the CI matrix mechanism | Faster-looking initial progress | Discovers Pitfall 1's compile break mid-matrix-build, after CI wiring is already shaped around an assumption that doesn't hold — costly rework | Never — this project's own 5-for-5 spike-first precedent (v1.2/v1.3/v2.0/v2.1) exists because this exact shortcut has cost real rework before |
| Use the OLD deprecated parameter API (`valueParameters`) as a "lowest common denominator" across all three lines without checking whether 2.4.x still has it | Avoids writing version-specific source sets | If 2.4.x has already removed the old API (plausible — it's past the stated "2.2.20 or 2.3" removal window), this doesn't compile either; wastes a cycle re-discovering Pitfall 1 from the other direction | Only after confirming via real compile that the old API still resolves on 2.4.0 — must be measured, not assumed, same as everything else here |
| Keep testing IR-shape-sensitive behavior (`DataClassIrOriginTest` etc.) only against the 2.4.x pin and extrapolate "it probably also holds for 1.9.x/2.0.x" | Saves real compile/test time across 3 lines | Exactly the kind of unverified negative claim this project's own research discipline forbids ("didn't find" ≠ "doesn't exist") — and Pitfall 2 names a concrete, plausible K1/K2 divergence this would silently miss | Never for the IR-path acceptance tests; acceptable only for the already-proven-safe consumer/metadata path (ASM + `kotlin-metadata-jvm`), which v1.2 already validated across a real 1.9.25/2.4.0 skew |
| Run all 6 legs in CI with independent, cold dependency resolution each time | Simpler initial CI YAML/Gradle wiring | Reproduces and multiplies the documented Maven Central 429 hazard (Pitfall 5) | Only for a first exploratory manual run to MEASURE the 429 frequency — never as the shipped, repeatable CI mechanism |

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|--------------|------------------|--------------------|
| `org.jetbrains.kotlin:kotlin-compiler` (compile-time dependency of `kettle-compiler-plugin`) | Assuming one compiled plugin jar can be pointed at three different `kotlinc` CLI versions at test time | Recognize the plugin's `src/main` must itself be compiled separately per Kotlin major whose IR-accessor API shape differs (Pitfall 1) — this is a build-topology change, not just a test-matrix change |
| `dev.zacsweers.kctfork:core` (in-process kotlinc driver for acceptance tests) | Pointing kctfork's existing in-process tests at a non-pinned Kotlin version and treating `NoSuchMethodError`/classpath conflicts as ordinary test flakiness | Treat kctfork as its own version-pinned dependency with its own single-version ceiling (already documented in-repo); use real out-of-process `kotlinc` invocation for any genuinely multi-version test instead (Pitfall 4) |
| Maven Central (artifact resolution for `kotlin-compiler`/`kotlin-stdlib`/`kotlin-gradle-plugin` per Kotlin leg) | Treating each of the 6 legs' dependency resolution as independent and uncached | Pre-resolve/cache all three Kotlin lines' coordinates once, share across both Scala-leg crossings, stagger CI leg starts (Pitfall 5) |
| `settings.gradle.kts`'s `pluginManagement` block (selects the Kotlin Gradle Plugin version applied to EVERY Kettle module, not just `kettle-compiler-plugin`) | Assuming only `kettle-compiler-plugin` is at risk when `kettleKotlinVersion` sweeps to 1.9.x/2.0.x | Confirm during the spike whether ordinary Kotlin application modules (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-gradle-plugin`, etc.) also need re-validation under each Kotlin Gradle Plugin version, even though they are far less likely to break than the IR-reading plugin itself |
| VERSCFG-03 anti-hardcode guard (fails the build if a Kotlin/Scala test-matrix version literal appears outside `gradle.properties`) | Adding per-Kotlin-major source sets or build-file branches with the new literal versions hardcoded inline, silently tripping or silently bypassing the existing guard | Extend `gradle.properties`/the version catalog with the new Kotlin-line values the same disciplined way the existing Scala LTS/latest values are managed, and re-run the guard rather than special-casing around it |

## Performance Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|-----------|------------|------------------|
| Cold, uncached dependency resolution per CI leg | Maven Central 429s, flaky gate failures in dependency-resolution phases | Shared, pre-warmed local cache/mirror for all three Kotlin lines' coordinates, resolved once | Already breaking at 2 legs per this project's own v2.0 history; will worsen at 6 |
| Full "representative test package" run per leg with no leg-level parallelism budget | Multi-hour full-gate wall-clock time, especially once Pitfall 1's fix means 3 separate plugin compiles are needed before any test even runs | Extend the v1.6 Phase 44 worktree-parallel-leg pattern from 2 to 6 legs deliberately, verifying shared Gradle dependency-cache locks and evidence-dir isolation hold at the larger fan-out | Likely at 6 concurrent legs sharing one Gradle dependency cache, unverified until measured |
| Re-running kctfork in-process compilation for every leg (if Pitfall 4 is not addressed) | Unexplained `NoSuchMethodError`s that look like flakiness but are actually a version-ceiling violation | Switch IR-path, version-varying acceptance tests to real out-of-process `kotlinc` invocation | As soon as any leg's Kotlin version falls outside kctfork `0.13.0`'s own supported range |

## "Looks Done But Isn't" Checklist

- [ ] **"Multi-Kotlin-version CI matrix green"**: Often means only the consumer/metadata path (`kettle-metadata-frontend`, ASM + `kotlin-metadata-jvm`) was exercised across versions — that path was ALREADY proven safe across a real 1.9.25/2.4.0 skew in v1.2. Verify the compiler-plugin/IR path (`kettle-compiler-plugin`) is independently exercised at EACH Kotlin leg, not just assumed to inherit the consumer path's already-proven safety.
- [ ] **"`kettle-compiler-plugin` compiles against all three Kotlin lines"**: Often means it compiles against the version it happens to currently be pinned to, with the other two merely planned. Verify via a real `compileKotlin` invocation per line (the exact command in Pitfall 1's warning signs), not a reading of the source for "looks portable."
- [ ] **"K1/K2 frontend difference handled"**: Often means `supportsK2 = true` is declared (it already is) and nothing else — this flag affects whether the compiler allows the plugin to run under K2 at all, not whether the specific declaration-origin/synthetic-member assumptions Kettle's extractor makes actually hold identically under K1. Verify `DataClassIrOriginTest` and friends genuinely pass against a real 1.9.x (K1) compile, not just 2.0.x/2.4.x (K2).
- [ ] **"CI matrix mechanism built"**: Often means the Gradle/CI wiring exists and ran green once. Verify it was run enough times (or deliberately stress-tested) to observe whether the Maven Central 429 condition recurs at the new 6-leg scale, given this project's own history of that condition being intermittent rather than consistently reproducible on a single run.

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|-----------------|-------------------|
| Pitfall 1 (parameter-API compile break discovered mid-matrix-build) | MEDIUM | Isolate the IR-accessor logic behind a small internal seam (already partially true — `IrModuleExtractor` is already a dedicated class); implement per-Kotlin-major variants behind that seam rather than reworking the whole extractor; re-run the full `kettle-compiler-plugin` test suite per line afterward |
| Pitfall 2 (K1/K2 declaration-origin divergence found) | LOW-MEDIUM | Same shape as every prior engine gap this project has fixed since v1.4: root-cause via real `kotlinc`/IR inspection (mirroring `DataClassIrOriginTest`'s own existing verification pattern), add a regression fixture, fix narrowly |
| Pitfall 5 (Maven Central 429 hits the new 6-leg matrix) | LOW | Already has an established playbook from v2.0: classify as environmental/foreign, re-attempt once after a different leg's gate passes clean, use the project's own "narrow" SC-critical-tests-green verdict rule rather than demanding a 6/6-green blanket gate on the first several runs |
| Pitfall 6 (wrong patch version locked in) | LOW | One-line `gradle.properties`/version-catalog edit plus a re-run of the affected leg — cheap IF caught before being treated as a long-standing baseline |

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|-------------------|----------------|
| 1. Parameter-API compile break across 1.9.x/2.0.x | Ground-truth spike phase (first) | Real `./gradlew :kettle-compiler-plugin:compileKotlin -PkotlinVersion=<1.9.x\|2.0.x>` attempted and its outcome (pass/fail, exact error) recorded before any matrix-mechanism code is written |
| 2. K1/K2 IR-shape divergence (declaration origins, synthetic members) | Ground-truth spike phase (first) | `DataClassIrOriginTest`/`SimpleEnumAcceptanceTest`/`MultiFileSealedHierarchyAcceptanceTest`/`FacadeJvmGroundTruthTest` run for real against 1.9.x (K1) and compared against 2.0.x/2.4.x (K2) results |
| 3. Broader IR-accessor churn beyond the parameter API | Ground-truth spike phase (first) | Full `kettle-compiler-plugin` test module run (not just the IR-shape subset) against all three real lines; every new compile/behavior difference logged as its own finding |
| 4. kctfork single-version ceiling | Ground-truth spike phase (first) | Confirm whether kctfork-driven tests can stay pinned to one reference version while new matrix coverage uses real out-of-process `kotlinc`; document the decision before the matrix-building phase wires test infrastructure around it |
| 5. Maven Central 429 at 6-leg scale | Matrix-building phase (second), measured by the spike | A real multi-leg trial run's dependency-resolution log inspected for 429s; shared/cached resolution and staggered leg starts designed in from the start, not retrofitted after the first CI failure |
| 6. Wrong/stale exact patch version pinned | Matrix-building phase (second) | Exact `1.9.x`/`2.0.x` patch resolved from the official Kotlin releases page/Maven Central metadata immediately before locking `gradle.properties` values, not inherited from this research document or an old decision (e.g., v1.2's `1.9.25`) without re-checking |

## Sources

- Kettle's own source, read directly for this research (HIGH confidence, primary evidence):
  `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettlePluginRegistrar.kt`,
  `KettleIrGenerationExtension.kt`, `ir/IrModuleExtractor.kt`; `docs/version-configuration.md`;
  `gradle.properties`; `gradle/libs.versions.toml`; `.planning/RETROSPECTIVE.md`; `.planning/PROJECT.md`
- JetBrains official Kotlin compiler-plugin stability statement (HIGH confidence, official source):
  `docs/compiler-plugins/basics.md` in the `JetBrains/kotlin` repository — *"Currently, no stable API for
  compiler plugins is available. This means there is no guarantee that a compiler plugin built against one
  version of the compiler will work with another version."*
- Kotlin's own "New IR parameter API + migration guide" (`docs/backend/IR_parameter_api_migration.md`,
  `JetBrains/kotlin` repository, mirrored copies read via `pigweed.googlesource.com`) — MEDIUM-HIGH confidence,
  official source via mirror: KT-68003's unified `IrFunction.parameters`/`IrParameterKind` API, old API
  (`valueParameters`/`extensionReceiverParameter`/`dispatchReceiverParameter`) "deprecated and scheduled for
  removal somewhere around Kotlin 2.2.20 or 2.3"
- JetBrains Kotlin 2.2.0 release blog (`blog.jetbrains.com/kotlin/2025/06/kotlin-2-2-0-released` /
  `kotlinlang.org/docs/whatsnew22.html`) — MEDIUM-HIGH confidence, official source: "Migrate analysis sources
  to new IR parameter API" listed as 2.2.0-era work, corroborating the parameter API's introduction timing
  postdating both the 2.0.x and (obviously) 1.9.x lines in this milestone's matrix
- Kotlin 2.1 stabilization coverage (WebSearch-aggregated, MEDIUM confidence, multiple corroborating secondary
  sources): K2 compiler stabilized for JVM/JS/Native and enabled by default starting with the 2.0.0/2.1 line;
  both K1 and K2 target the same shared, frontend-agnostic IR-based JVM backend — the structural reason
  Pitfall 2's risk is narrowed but not eliminated
- This project's own `RETROSPECTIVE.md` (HIGH confidence, primary first-party evidence): the Maven Central
  429 condition hitting 5 of 7 v2.0 closing-gate attempts via `kettle-gradle-plugin:test`'s nested
  `GradleRunner` subprocess builds, and the established "narrow vs strict" closing-gate verdict-rule
  precedent for handling it
- This project's own `docs/version-configuration.md` (HIGH confidence, primary first-party evidence): the
  kctfork single-pinned-compiler-embeddable-version ceiling, and the `kettleKotlinVersion` single-knob/
  four-lockstep-consumption-sites design

---
*Pitfalls research for: Kettle v2.2 Kotlin Version Matrix (IR-based Kotlin compiler plugin, multi-version CI)*
*Researched: 2026-10-08*
