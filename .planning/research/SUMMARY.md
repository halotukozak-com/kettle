# Project Research Summary

**Project:** Kettle v1.7 — Kotlin `suspend fun` Level-1 ABI Support
**Domain:** Kotlin-to-Scala-3-TASTY compiler/toolchain — extending an existing two-front-end derivation
pipeline to mechanically map Kotlin `suspend fun` ABI shapes onto callable Scala 3 signatures, plus a new
`kettle-runtime` bridge library.
**Researched:** 2026-09-23
**Confidence:** HIGH for the JVM/CPS ABI facts and integration points; MEDIUM for a small number of
TASTY-emission and runtime-forwarder design details explicitly flagged below for an in-phase spike.

## Executive Summary

Kettle already has all the mechanical building blocks this milestone needs — it just needs to compose them
in a new way. Every real ABI fact was verified this session against the actual pinned toolchain (a real
Kotlin 2.4.0 compile decompiled with `javap`, a real Scala 3 compiler source checkout) rather than trained
recall: a Kotlin `suspend fun` always compiles to `fun f(..., $completion: Continuation<T>): Object`, with the
`Continuation` parameter appended LAST and the return erased to `Object` (holding either the real value or the
`COROUTINE_SUSPENDED` sentinel), regardless of arity, genericity, receiver, or whether the function never
actually suspends. No new external dependency is needed anywhere except the new `kettle-runtime` module, which
needs only `kotlin-stdlib` (already pinned) and the Scala 3 standard library — explicitly no
`kotlinx-coroutines-core` anywhere, per the milestone's own Level-1 scope boundary.

The recommended approach is: (1) both front-ends (`IrModuleExtractor`, `MetadataMemberExtractor`) read the
already-exposed `isSuspend` boolean and add exactly one new field to `KFunctionDecl` — the shape
synthesis stays entirely out of the extractors; (2) `KotlinToScala3Mapper` mechanically synthesizes the
`Continuation[T]` trailing `using` parameter and a `T | COROUTINE_SUSPENDED` union return type from that one
flag, reusing (with position caveats) the already-proven `CTXREC-01` context-parameter/`using`-clause
machinery and the already-shipped `ANDtype` TASTY pattern as the direct template for the new `ORtype`
(tag 167, single opcode, no `-tpt` variant — genuinely simpler than the `APPLIEDtype`/`APPLIEDtpt` case that
cost a dedicated milestone phase in v1.4); (3) a new, hand-written (not Kettle-derived) `kettle-runtime` Scala
3 module binds the real `kotlin.coroutines.Continuation`/`COROUTINE_SUSPENDED` singleton and exposes a
`Future`-based convenience adapter; (4) a new `RuntimeBackingPass` forwarder kind verifies the real
post-lowering JVM descriptor via ASM and fails loud on mismatch, mirroring the project's established
"assume the rule, then verify it against a real `.class` scan" discipline.

The dominant risk is not any single mechanism but **composition**: this project's own bug history
(`COMPANION-01/02`, `FBOUND-01`, `A10`, the A1 `APPLIEDtpt`/`APPLIEDtype` tag confusion) shows that
independently-correct features break when combined, and suspend functions interact with four already-shipped
mechanisms that each independently reorder or inject parameters (context params, default-argument bridging,
extension receivers, value-class mangling). The mitigation is explicit: ground-truth-measure each real
combination before claiming "arbitrary suspend fun" support, and refuse — loudly, with a named diagnostic —
any unmeasured combination rather than let the mechanical rule apply blind. A second, concrete gap: none of
Kettle's four existing showcase libraries (Arrow, http4k, kotlinx-datetime, OkHttp) exercise `suspend fun` in
their public surface, so the milestone's own "real end-to-end proof" acceptance bar needs an explicit
target-library decision (a Room/Retrofit-shaped real dependency, or an honestly-labeled fixture) before the
final validation phase can run.

## Key Findings

### Recommended Stack

No new Maven coordinates are needed for `kettle-mapper`/`kettle-tasty-emitter`/either front-end — the entire
Level-1 ABI is expressible with types already on Kettle's classpath via `kettleKotlinVersion` (2.4.0). Only
the new `kettle-runtime` module needs a dependency graph, and it needs exactly one real dependency plus the
implicit Scala 3 stdlib.

**Core technologies:**
- `org.jetbrains.kotlin:kotlin-stdlib` 2.4.0 (existing pin) — source of `Continuation`, `IntrinsicsKt`/
  `COROUTINE_SUSPENDED`, `EmptyCoroutineContext`, `Result` — the real classfiles to reference, never
  reimplement
- `org.scala-lang:tasty-core_3` 3.8.4 (existing pin) — already carries `ORtype` (tag 167), no version bump
  required for this milestone
- Real pinned `kotlin-compiler-2.4.0.jar` (headless `K2JVMCompiler`) + real `dotc` source checkout — the
  ground-truthing tools this research used and future spike phases should reuse (mirrors
  `ContextParameterGroundTruthTest`/`EnumGroundTruthTest` precedent)
- New `kettle-runtime` module — hand-written Scala 3, compiled by real `scalac` (not Kettle-derived), the
  first module in the project built with the Scala Gradle plugin rather than Kotlin — depends on
  `kotlin-stdlib` and `scala3-library_3`

**Explicitly excluded:** `kotlinx-coroutines-core` — nothing in the real, pinned `kotlin.coroutines.*`
package needs it; adding it anywhere in this milestone's scope would be a scope violation, not a convenience.

### Expected Features

Full detail in FEATURES.md; the milestone's actual deliverable is narrower than "suspend function support"
sounds — it is specifically **calling** an already-compiled Kotlin `suspend fun` from Scala, mechanically,
never implementing one from the Scala side and never touching `kotlinx-coroutines` primitives.

**Must have (table stakes):**
- `isSuspend` detection wired into both front-ends (root cause of the whole gap — currently unread anywhere)
- Base mapping: top-level/member `suspend fun` → `Continuation[T]` `using` param + `T | COROUTINE_SUSPENDED`
  return
- Suspend extension functions (very common; composes EXT-01/02's receiver handling with the new mapping)
- Suspend functions on classes/interfaces called (not implemented) by Scala — the dominant real-world shape
  (Room/Retrofit-style DAOs and service interfaces)
- Correct two-path return handling (real value, sometimes boxed, vs. the sentinel) and BOTH exception paths
  (synchronous throw and later `resumeWith(failure)`)
- `kettle-runtime`: real type bindings + a `Future`-based adapter — without this the raw ABI mapping is
  technically correct but not usable
- A real, both-paths (did-not-suspend / did-suspend-and-resumed) end-to-end JVM proof

**Should have (competitive, P2):**
- Overloaded suspend/non-suspend pairs sharing a name (JVM already disambiguates via the extra parameter;
  needs its own explicit verification, not assumed)
- Auto-generated `Future`-returning convenience wrapper per derived method, beyond manual adapter invocation
- Configurable `ExecutionContext` on the runtime adapter

**Defer / explicitly out of scope:**
- Full `kotlinx-coroutines` (`CoroutineScope`, `launch`/`async`, structured concurrency, cancellation,
  dispatchers) — already tracked as a separate future milestone
- `Flow<T>` support — a materially larger, separate cold-stream problem
- Scala constructing a suspend LAMBDA to pass into Kotlin (reverse-direction, different ABI mechanism
  entirely — `FunctionN` with Continuation folded into `invoke`, not a `suspend fun` declaration)
- Scala implementing/overriding a Kotlin suspend interface member (reverse CPS direction, needs its own
  design)
- Suspend properties/constructors/operators — these do not exist in the Kotlin language at all (confirmed via
  official docs + open YouTrack tickets); nothing to build, just document so it's never mistaken for a gap

### Architecture Approach

The suspend ABI transform is a JVM backend lowering pass (`AddContinuationLowering`) that runs strictly AFTER
both front-ends' extraction points — neither `IrModuleExtractor` (pre-lowering IR) nor
`MetadataMemberExtractor` (`KmFunction`'s declared, pre-transform shape) can read the real post-transform
signature "for free." Both must synthesize it. `KFunctionDecl` needs exactly one new field
(`isSuspend: Boolean = false`) — no `Continuation` param or union-type field belongs on the language-neutral
IR; the shape decision belongs entirely in `KotlinToScala3Mapper`, matching how every comparable target-shape
decision (value-class erasure, vararg translation, default-argument bridging) already lives there and nowhere
else.

**Major components:**
1. `IrModuleExtractor` / `MetadataMemberExtractor` — one-line addition each, read `isSuspend` off the
   already-exposed IR/metadata property; no structural change otherwise
2. `KotlinToScala3Mapper` — new branch: from `isSuspend` + the already-correct logical return type, synthesize
   a trailing `Continuation[T]` using-param and a `T | COROUTINE_SUSPENDED` union return type
3. `Scala3TreePickler` — reuses the existing GIVEN-flagged-`PARAM` mechanism for the `using` clause shape, but
   needs a genuinely new TRAILING-clause capability (existing `contextParams` is leading-only and
   semantically distinct from Kotlin's own `context(...)`) plus a new `ORtype`-writing branch for the union
   return type, modeled directly on the already-shipped `ANDtype` pattern
4. `RuntimeBackingPass` (new `SUSPEND_FORWARD` kind) — reads the REAL post-lowering descriptor via ASM at
   post-compile time (when real bytecode exists on both front-end paths) and fails loud on mismatch, rather
   than trusting the mapper's mechanical assumption blindly
5. `kettle-runtime` (new module) — an end-user runtime dependency, architecturally unlike every other existing
   module (none of the current 10 are linked by Kettle's OWN generated output); binds the real
   `Continuation`/`COROUTINE_SUSPENDED` and exposes the `Future` adapter

### Critical Pitfalls

1. **Assuming ABI shape varies with tail-call-optimization ("does it really suspend")** — it does not;
   JetBrains's own docs confirm byte-identical external signatures regardless of internal suspend-point
   shape. Apply one mechanical rule unconditionally; do not analyze function bodies to decide the signature.
2. **Treating Kotlin-compiler-version range as the real drift risk** — the one real historical break was a
   full package rename (`kotlin.coroutines.experimental.*` → `kotlin.coroutines.*`, pre-1.3), not a subtle
   shape drift within the project's actual 1.9.25–2.4.0 matrix. Guard on package identity, not version
   ranges.
3. **Assuming both front-ends are symmetric in their asymmetry** — neither gets the post-transform shape "for
   free," but the metadata front-end already has production ASM access to the real compiled descriptor
   (reading it directly is free protection), while the IR front-end has no such option in production and must
   earn confidence via a same-build ground-truth oracle test instead.
4. **Compounding-feature interactions left unmeasured** — suspend combined with context params, default
   arguments, extension receivers, or value-class parameters (each independently reorders/injects synthetic
   parameters) is exactly where this project's prior bugs have lived. Ground-truth-measure each real
   combination or explicitly refuse it with a named diagnostic; never let the mechanical rule apply blind to
   an unmeasured combination.
5. **`kettle-runtime`'s `Future` bridge only handling the success path** — real CPS has three outcomes
   (synchronous success, synchronous throw, and asynchronous failure via
   `resumeWith(Result.failure(...))`, possibly cross-thread, arbitrarily later) plus a real risk of
   double-`resumeWith` crashing a background thread if unguarded. Handle all paths explicitly and test the
   async-failure and double-resume cases, not just the happy path.

## Implications for Roadmap

Research (Architecture) proposes a concrete build order this roadmap should follow closely; it is reproduced
and lightly regrouped into phases below.

### Phase 1: Ground-truth spike (ABI + TASTY shape)
**Rationale:** Must run before any extractor/mapper/pickler code — settles the exact CPS ABI shape across all
target shapes (plain/extension/member/interface), the real `COROUTINE_SUSPENDED` accessor, and confirms the
`ORtype` tag needs no tree-position variant, before locking in downstream design.
**Delivers:** A written verdict (matching the project's own `*-VERDICT.md` convention) covering: ABI shape
invariance across TCO/non-TCO; the real, stable `COROUTINE_SUSPENDED` accessor; confirmation that suspend
function TYPES (`suspend (T) -> R`) are explicitly out of scope and degrade through the existing
`KOTLIN_FUNCTION_TYPE` path unchanged.
**Addresses:** Table-stakes base mapping (prerequisite)
**Avoids:** Pitfalls 1 (TCO), 2 (version-range vs. package-identity), 3 (front-end asymmetry), 4 (suspend-type
scope confusion), 10 (ORtype tag over/under-caution)

### Phase 2: `isSuspend` detection in both front-ends
**Rationale:** Trivial, independently testable, no dependency on later phases; the root-cause fix everything
else depends on.
**Delivers:** `KFunctionDecl.isSuspend: Boolean = false`; one-line reads in `IrModuleExtractor` and
`MetadataMemberExtractor`; a package-identity guard (refuse `kotlin.coroutines.experimental.Continuation` if
ever seen) added alongside the flag read.
**Addresses:** `isSuspend` detection (table stakes)
**Avoids:** Pitfall 2 (package-identity guard)

### Phase 3: `kettle-runtime` module skeleton
**Rationale:** Fully independent of the mapper/pickler work (standalone library, no Kettle-pipeline
dependency) — can run in parallel with Phase 2, blocked only on Phase 1's sentinel-accessor finding.
**Delivers:** New Scala 3 Gradle module; real `Continuation[T]`/`COROUTINE_SUSPENDED` bindings via the real
accessor (not a fresh Scala value); a reference-identity regression test.
**Addresses:** `kettle-runtime` type bindings (table stakes)
**Avoids:** Pitfall 7 (sentinel re-implementation / wrong accessor)

### Phase 4: Mapper + emitter — union return type
**Rationale:** Highest-uncertainty new TASTY work (no existing union-type precedent in this codebase);
should be spiked with a real scalac round-trip before wiring into the mapper, directly modeled on the
already-shipped `ANDtype` phase.
**Delivers:** `Scala3TypeRef` union/`OrType` shape; `Scala3TreePickler` `orType` writer function; a golden-byte
+ real-scalac-readback acceptance test.
**Addresses:** Base `suspend fun` mapping (return-type half)
**Avoids:** Pitfall 10 (ORtype tag selection)

### Phase 5: Mapper + pickler — trailing `Continuation[T]` using-clause
**Rationale:** Depends on Phase 4's `Scala3TypeRef` shape for referencing `kettle-runtime`'s `Continuation`
type by name; resolves the leading-vs-trailing clause-position question flagged as the single highest-value
early spike item.
**Delivers:** A dedicated `isSuspend`-driven trailing-clause field/mechanism (NOT a reuse of
`contextParameters`, whose leading position is correct for Kotlin's own `context(...)` but wrong for
`Continuation`); pickler support for a trailing `using` clause.
**Addresses:** Base `suspend fun` mapping (parameter half)
**Avoids:** Pitfall 5 partially (position correctness prerequisite for later compounding-feature work)

### Phase 6: `RuntimeBackingPass` — new suspend forwarder kind
**Rationale:** Depends on Phases 4 and 5 being locked (needs the exact pickled signature it bridges FROM) and
Phase 1's real-descriptor findings (needs the exact real signature it bridges TO). This is where the
IR-vs-bytecode asymmetry gets its concrete mitigation.
**Delivers:** A new `SUSPEND_FORWARD` kind that reads the real post-lowering descriptor via ASM and fails loud
on mismatch; a dedicated PRIMITIVE-returning suspend fixture proven via real JVM execution.
**Addresses:** Correct call-site codegen
**Avoids:** Pitfall 9 (forced-boxing/erasure-descriptor mismatch for primitive returns) — the project's own
highest-probability regression class (`COMPANION-01/02`/`FBOUND-01`/`A10` precedent)

### Phase 7: `kettle-runtime` — `Future` adapter
**Rationale:** Completes the table-stakes ergonomics deliverable; depends on Phase 3's type bindings.
**Delivers:** `Continuation[T]`-implementing bridge backed by `scala.concurrent.Promise`; explicit handling of
all three real CPS outcomes (sync success, sync throw, async failure); explicit, documented double-resume
policy.
**Addresses:** `kettle-runtime` Future-based adapter (table stakes)
**Avoids:** Pitfall 6 (resumeWith failure-path mishandling), Pitfall 8 (double-resume/cross-thread safety)

### Phase 8: Compounding-feature measurement and suspend extension/member coverage
**Rationale:** This project's own bug history shows composition, not isolated constructs, is where bugs live;
must be addressed explicitly rather than assumed to "just work" under "arbitrary suspend fun."
**Delivers:** Suspend extension functions (EXT-01/02 composition); suspend member functions on
classes/interfaces; a fixture + refusal-or-pass verdict for each of suspend+context-param,
suspend+default-arg, suspend+extension-receiver, suspend+value-class-param.
**Addresses:** Suspend extension functions, suspend class/interface members (table stakes); overloaded
suspend/non-suspend pairs (P2)
**Avoids:** Pitfall 5 (compounding-feature interactions)

### Phase 9: Real target-library decision and end-to-end proof
**Rationale:** Necessarily last — depends on every prior phase; blocked on a genuine open gap (no existing
showcase library exercises `suspend fun`).
**Delivers:** A decision (new real Room/Retrofit-shaped dependency vs. an honestly-labeled vendored fixture);
real JVM proof of both the "did not suspend" and "did suspend, resumed later" paths, including a cross-thread
async-failure case.
**Addresses:** Real end-to-end proof (table stakes, the milestone's own explicit acceptance bar)
**Avoids:** Pitfall 6/8 verification, and closes the FEATURES.md-identified validation-target gap

### Phase Ordering Rationale

- Phase 1 (spike) must precede all construction phases — this project's own established pattern (CSPIKE-01,
  TSPIKE-01/02, GENINFER-01) treats ground-truthing as its own scoped phase, never folded into a construction
  phase, specifically because assumptions proven wrong AFTER code exists are far more expensive to unwind.
- Phases 2 and 3 are independent of each other and of the mapper/pickler chain — can run in parallel.
- Phases 4 and 5 are sequentially dependent (5 needs 4's type-reference shape) but are orthogonal TASTY
  questions (return-type shape vs. param-clause shape) — architecture research explicitly recommends spiking
  them independently even though they land in adjacent phases.
- Phase 6 cannot start before both 4 and 5 are locked, since the forwarder bridges between the pickled
  signature (4+5's output) and the real descriptor (1's output).
- Phase 8's compounding-feature work is placed AFTER the base mechanism (4-6) is solid and tested in
  isolation — measuring composition against an unstable base would conflate two different failure sources.
- Phase 9 is necessarily last per the milestone's own acceptance bar, and its target-library gap should be
  resolved as early as possible in planning (not deferred to phase 9's own execution) since it may affect
  fixture design in Phase 8 as well.

### Research Flags

Phases likely needing deeper research during planning:
- **Phase 1:** By design, this IS the research/spike phase — expect it to consume real `/gsd:research-phase`
  effort even though this milestone's overall research already narrowed the target questions substantially.
- **Phase 4:** Union-type TASTY emission — no existing precedent in this codebase; MEDIUM confidence only,
  needs a real scalac round-trip before implementation.
- **Phase 5:** Trailing using-clause positioning — MEDIUM confidence; the exact pickler mechanics for a
  trailing (not leading) `using` clause were not verified against real scalac output during this research
  pass.
- **Phase 6:** The forwarder-codegen path that places the `Continuation` argument in the correct real JVM call
  position was explicitly out of this research's provided file list — needs its own ground-truth spike
  (mirroring `ContextParameterGroundTruthTest`) before this phase is considered done.
- **Phase 9:** Target-library selection is an open gap, not a research question per se, but the decision
  itself (real dependency vs. fixture) should be made early, ideally before Phase 8's fixture design.

Phases with standard patterns (skip dedicated research-phase, reuse existing playbooks directly):
- **Phase 2:** One-line reads on both front-ends, structurally identical to the already-shipped `isOperator`
  pattern.
- **Phase 3:** Standard new-module setup; binding pattern is well-precedented (real-class-reference discipline
  already used for value classes).
- **Phase 7:** `scala.concurrent.Promise`-based adapter is a well-understood pattern; the Baeldung
  Kotlin-suspend-from-Java article documents the structurally identical problem already solved for a
  different caller language.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | Every ABI/bytecode claim verified against the real pinned toolchain this session (real `javap` decompilation, real compilation, real `dotc` source read) — not training-data recall |
| Features | MEDIUM-HIGH | JVM ABI mechanics HIGH (official Kotlin docs/compiler source); real-world usage-shape prevalence MEDIUM (WebSearch-verified against well-known libraries, not exhaustively surveyed); the showcase-library validation-target gap is a confirmed, concrete finding, not a guess |
| Architecture | HIGH for integration points (real file:line citations throughout); MEDIUM for the trailing-using-clause TASTY shape and long-term CPS-ABI stability, both explicitly flagged for phase-specific spikes |
| Pitfalls | MEDIUM-HIGH | JVM/CPS ABI facts HIGH (JetBrains internal docs, real TASTY format bytes read from cached sources jar, this project's own source read directly); the architectural-risk synthesis connecting those facts to Kettle's two-front-end shape is MEDIUM, with each item naming its own de-risking ground-truth check |

**Overall confidence:** HIGH — this is an unusually well-grounded research pass (real decompilation, real
compiler source, real TASTY format bytes, all four researchers converging independently on the same
"synthesize mechanically, verify post-compile" architecture) with a small number of explicitly-named,
narrowly-scoped MEDIUM-confidence items, each already assigned to a specific spike phase above.

### Gaps to Address

- **No existing showcase library exercises `suspend fun`** (FEATURES.md, ARCHITECTURE.md, PITFALLS.md all
  independently flag this): resolve during Phase 9 planning — either identify a real Room/Retrofit-shaped
  dependency or build a small, honestly-labeled vendored fixture. Do not defer this decision silently into
  execution.
- **Trailing `using`-clause pickler mechanics** (Phase 5): MEDIUM confidence only, needs a real scalac
  round-trip spike before implementation — flagged in both STACK.md and ARCHITECTURE.md.
- **Union-type TASTY tag confirmed at the format level, but not yet golden-byte-tested against real scalac**
  (Phase 4): the opcode-table reading (`ORtype`=167, no `-tpt` variant) is HIGH confidence; the full pickle/
  unpickle round-trip is not yet proven end-to-end.
- **Runtime-backing forwarder call-order verification** (Phase 6): explicitly out of this research's file
  list; needs its own dedicated spike before that phase is considered done.
- **`resumeWith` real accessor for `COROUTINE_SUSPENDED`**: STACK.md confirms this directly via `javap`
  (HIGH confidence: `IntrinsicsKt.getCOROUTINE_SUSPENDED()`); PITFALLS.md independently flags the same fact
  as only MEDIUM/WebSearch-confirmed. Treat STACK.md's direct decompilation as authoritative — this gap is
  effectively already closed, but Phase 3 should still include a permanent regression test.

## Sources

### Primary (HIGH confidence)
- Real decompilation and compilation this session: pinned `kotlin-stdlib-2.4.0.jar`,
  `kotlin-compiler-2.4.0.jar`/`kotlin-compiler-embeddable-2.4.0.jar`, `javap -p -s -v` output
- Real Scala 3 compiler source checkout: `/Users/bartlomiejkozak/IdeaProjects/scala3/scala3`
  (`TastyFormat.scala`, `TreePickler.scala`, `TreeUnpickler.scala`)
- `kotlin-compiler-2.4.0-sources.jar` → `AddContinuationLowering.kt` (real JVM backend lowering pass source)
- This repo's own source, read directly: `IrModuleExtractor.kt`, `MetadataMemberExtractor.kt`,
  `KotlinDecls.kt`, `Scala3Tree.kt`, `Scala3TreePickler.kt`, `RuntimeBackingPass.kt`, `TastyAttributionPass.kt`,
  `JvmSignatureFacts.kt`, `KettleGradlePlugin.kt`, `kettle-consumer-support/build.gradle.kts`,
  `settings.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `.planning/PROJECT.md`
- [Kotlin coroutines-codegen.md (JetBrains, official compiler-internal doc)](https://github.com/JetBrains/kotlin/blob/master/compiler/backend/src/org/jetbrains/kotlin/codegen/coroutines/coroutines-codegen.md)
- [Kotlin language specification — Asynchronous programming with coroutines](https://kotlinlang.org/spec/asynchronous-programming-with-coroutines.html)
- [kotlinlang.org: Stability of Kotlin components](https://kotlinlang.org/docs/components-stability.html)
- [kotlinlang.org: `suspendCoroutine`](https://kotlinlang.org/api/latest/jvm/stdlib/kotlin.coroutines/suspend-coroutine.html)
- [KT-15555 — suspend get/set of properties](https://youtrack.jetbrains.com/issue/KT-15555/) and
  [KT-27871 — suspend operators](https://youtrack.jetbrains.com/issue/KT-27871) (JetBrains YouTrack)

### Secondary (MEDIUM confidence)
- [Calling Kotlin Suspending Functions from Java — Baeldung](https://www.baeldung.com/kotlin/suspend-functions-from-java)
  — directly analogous `Continuation` → completable-future pattern
- Room DAO / Retrofit / Ktor suspend-fun usage patterns — WebSearch-verified against widely-known,
  representative libraries, not exhaustively surveyed
- [kotlinx-metadata-jvm `KmFunction` docs](https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata/-km-function/)
  plus [spring-framework#37299](https://github.com/spring-projects/spring-framework/pull/37299) — independent
  cross-source confirmation that `KmFunction` never carries the Continuation-appended shape
- [Bytecode behind coroutines in Kotlin (jonnyzzz.com)](https://jonnyzzz.com/blog/2017/04/26/corotines-or-state-machine/)
  — WebSearch-aggregated confirmation of the `IntrinsicsKt` accessor path
- [KEEP-0443](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0443-suspend-CoroutineContext-context-parameter.md)
  — proposed future ABI change, flagged as a forward drift risk, not shipped

### Tertiary (LOW confidence)
- None identified — this research pass consistently escalated findings to primary sources rather than relying
  on single-source or inferred claims.

---
*Research completed: 2026-09-23*
*Ready for roadmap: yes*
