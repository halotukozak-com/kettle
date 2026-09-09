# Kettle

## What This Is

Kettle generates TASTY — Scala 3's typed AST serialization format — from Kotlin JVM libraries, via THREE
architecturally distinct paths: (1) a **Kotlin compiler plugin** with full compiler/IR access, for libraries
built with Kettle in their own build (shipped v1.0/v1.1); (2) a **consumer-side extraction front-end** that
reads an already-published, plain Kotlin `.class`+`@Metadata` jar with NO cooperation from the library author
and NO Kettle step in that jar's own build, delivered as a Gradle artifact-transform pre-step, not a scalac
plugin (shipped v1.2); and (3) a still-deferred **Scala 2 → TASTY** path. As of v1.2, the compiler-plugin path
covers case classes, sealed hierarchies, extension functions, enums, generics-with-variance, top-level
defs/properties, `Mirror`-based `derives` derivation, context parameters, default argument values,
`typealias`, interface delegation, inner classes, `@JvmInline value class`/unsigned primitives, and
named-argument/operator/nullable/delegated-property/visibility fidelity; the consumer-side path reconstructs
the same `kettle-model` IR from ASM+`@Metadata` alone and reuses the unchanged `kettle-mapper`/
`kettle-tasty-emitter` cores, layering the v1.1 fidelity surface on additively as reach allows. Both paths are
proven against a real-world library (Arrow) and end-to-end, real-scalac-compiled and real-JVM-executed on
both the Scala 3 LTS and latest matrix legs. As of v1.3, the consumer-side path's "one config line, no
manual step" delivery experience is no longer Gradle-only: a shared `kettle-consumer-support` module backs
new `kettle-sbt-plugin` and `kettle-mill-plugin` delivery layers with the same automatic-substitution bar,
and scala-cli users get an honest, proven redirect (`scala-cli export --sbt`/`--mill`, then apply the
corresponding plugin) instead of a false promise of native integration.

## Core Value

A Scala 3 project can add a Kotlin library as a dependency — whether built with Kettle (compiler-plugin path)
or simply published as a plain jar (consumer-side path, v1.2) — and `scalac` resolves and typechecks it
directly from Kettle-generated TASTY, with no Java-interop fallback needed. **Validated in v1.0** against
Arrow; **deepened in v1.1** — default arguments, value classes, generic-constructor inference, typealiases,
interface delegation, and inner classes now hold the same bar, on both Scala 3 matrix legs. **Extended in
v1.2** — the same bar now holds for a Kotlin library the user does NOT control the build of: one Gradle
plugin (`dev.kettle.consumer`) + one normal `implementation(...)` dependency is enough, validated against real
published `io.arrow-kt:arrow-core` with zero Kettle anywhere in Arrow's own build, plus a real two-kotlinc-
major version-skew slice (1.9.25 vs 2.4.0). **Extended again in v1.3** — the same one-line, no-manual-step
bar now holds for sbt (`kettle-sbt-plugin`) and Mill (`kettle-mill-plugin`) too, both validated against real
published Arrow on a real JVM; scala-cli's real architectural limit (no post-resolution extension point) is
documented plainly with a proven `export --sbt`/`--mill` redirect rather than left silent or half-asserted.

<details>
<summary>Previous milestone: v1.1 Extended Kotlin Fidelity (shipped 2026-09-04)</summary>

**Goal:** Deepen Kotlin→Scala 3 TASTY fidelity — finish the partial features, add genuinely new language
constructs, and fix the one architectural gap blocking generic-constructor type inference.

**Delivered:**
- Finished default argument *values* (DEFARG-01/02/03) — non-trailing defaults, constructor/`copy()`
  parameters (abstract-member defaults deferred to v2)
- Full `@JvmInline value class` / unsigned primitive support (VALCLASS-01/02) — erase-to-underlying + real
  mangled-name-forwarder mechanism; deep-cut sub-cases safely refused
- Generic-constructor type-argument inference (GENINFER-02) — `Box(x)` / `new Box(x)` now infer `T`, via the
  milestone's one deliberate, narrowly-scoped exception to the pickler's "Invariant 1" rule
- New constructs: `typealias` → Scala 3 `type` alias (TYPEALIAS-01/02); interface delegation
  (TYPEALIAS/DELEG-01, `class X : Y by z`); `inner class` with outer reference (INNER-01)
- Retroactively formalized the 2026-08-29 post-v1.0 gap-closure work (FIDELITY-02..06, FUTURE-07/10/11,
  mutable `var` properties) as tracked, Validated v1.1 requirements
- **Deferred to v2** (both explicit, documented user decisions, not oversights): BOUNDS-01 (all-interface
  intersection-bound runtime round-trip — a real Kotlin↔Scala JVM erasure divergence) and BOUNDS-02 (both
  class-level and method-level f-bounds — a `classLevelTypeParam` TASTY tag bug plus the same erasure
  residual)

See `.planning/milestones/v1.1-ROADMAP.md`, `.planning/milestones/v1.1-REQUIREMENTS.md`, and
`.planning/MILESTONES.md` for the full archived record.

</details>

<details>
<summary>Previous milestone: v1.2 Consumer-Side TASTY Generation (shipped 2026-09-06)</summary>

**Goal:** Generate Kettle-quality TASTY from an already-published, plain Kotlin JVM artifact — `.class`
bytecode + Kotlin `@Metadata` — with NO cooperation from the library author and NO Kettle step in the
Kotlin build. A third TASTY-generation path alongside the shipped compiler-plugin path and the still-deferred
Scala 2 path.

**Delivered:**
- A feasibility spike (Phase 19, CSPIKE-01) measured both foundation blockers ground-truth (standalone-TASTY/
  `.class` pairing; metadata-version skew) before any construct-specific work — verdict: GO
- `kettle-metadata-frontend` (EXTRACT-01/02/03/05/06): a new extraction front-end reading `kotlin-metadata-jvm`
  + ASM, reconstructing the same `kettle-model` IR the IR-based front-end produces, proven byte-for-byte
  equivalent via a differential-equivalence harness against that IR-plugin oracle. `PermittedSubclasses` is
  captured but not yet consumed (honest partial — real Arrow's Java-8 bytecode carries no such attribute, so
  nothing forces consumption)
- Real, production `kettle-consumer` derived-jar assembler (DJAR-01/02/03/04): data classes, enums, and
  sealed hierarchies (Mirror-derivable, exhaustive matching) consumed from a plain published jar,
  deterministically and substitution-safe; signed-jar + multi-release-jar hygiene
- Extension functions, context parameters, and metadata-version-skew tolerance shipped as first-class
  consumer-path features (CPARITY-04/05, EXTRACT-04)
- A single Gradle plugin `dev.kettle.consumer` (DELIVER-01/02/03): one configuration block + normal
  `implementation(...)` → derived jars substituted automatically via a `@CacheableTransform` artifact
  transform, cached by (jar hash, Kettle version, Scala version) — no manual step
- The milestone's falsifiable acceptance bar (CVALID-01/02): real published `io.arrow-kt:arrow-core:2.2.3`
  (zero Kettle in Arrow's own build) compiles `-Werror` and executes on both Scala 3 matrix legs,
  `-Ycheck:all` clean both legs; a real two-kotlinc-major version-skew slice (1.9.25 vs 2.4.0) consumed
  correctly, both legs
- The v1.1 fidelity surface layered onto the consumer path additively (CPARITY-06, "refuse more, ship less"):
  nullable types, operators, delegated properties, companion factories, default arguments, typealiases,
  interface delegation, inner classes (first real `$outer` synthesis on this path), value classes — every
  unreached construct a located skip-with-warning or IR-path-consistent refusal, never silent
- Zero pickler-boundary exception at Phases 23 and 24 (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`
  `src/main` byte-unchanged) — a stricter bar than v1.1's

See `.planning/milestones/v1.2-ROADMAP.md`, `.planning/milestones/v1.2-REQUIREMENTS.md`,
`.planning/v1.2-MILESTONE-AUDIT.md`, and `.planning/MILESTONES.md` for the full archived record.

</details>

<details>
<summary>Previous milestone: v1.3 Build-Tool Delivery Beyond Gradle (shipped 2026-09-09)</summary>

**Goal:** Extend v1.2's "one config line, no manual step" consumer-side delivery experience beyond Gradle to
sbt and Mill, and give scala-cli users an honest, proven answer instead of silence or a false promise —
without re-validating Kotlin-fidelity coverage itself (already closed v1.0-v1.2); every new delivery layer a
thin adapter in front of the unchanged, already-shipped `kettle-consumer` headless CLI contract.

**Delivered:**
- `kettle-consumer-support` (SHARE-01/02/03): jar-classification (`KotlinJarClassifier`) and content-hash
  cache (`DerivedJarCache`) logic hoisted out of `kettle-gradle-plugin` into one new, tool-agnostic module —
  reused unchanged by every delivery layer instead of copy-pasted per tool; zero regression to the existing
  Gradle mechanism after the refactor (Phase 25)
- Real, measured scratch-project spikes — not documentation assumptions — locked sbt 1.x as the target major
  and confirmed the tool-classpath isolation pattern (TSPIKE-01); a real probe of the "GAV-identical shadow
  Maven repository" idea returned NO-GO, confirming three separate tool-native substitution mechanisms were
  needed rather than one shared one (TSPIKE-02) (Phase 26)
- `kettle-sbt-plugin` (SBT-01/02/03/04): one `addSbtPlugin(...)` line — Kotlin dependencies automatically
  substituted with Kettle-derived jars on BOTH `Compile` and `Runtime` classpaths, content-hash cached,
  isolated via a genuine forked subprocess (never sbt's in-process `run`-task shortcut), validated against
  real published `io.arrow-kt:arrow-core` on a real JVM (Phase 27)
- `kettle-mill-plugin` (MILL-01/02/03): the same bar via one trait mixin — BOTH `compileClasspath` and
  `runClasspath` targets substituted, `PathRef`-cached via Mill's own task-caching model (proven to hold even
  across Mill's persistent daemon, not just per-invocation), validated against real published Arrow (Phase 28)
- scala-cli honest answer (SCALACLI-01): `docs/USAGE.md` states plainly that no automatic in-process
  integration exists (scala-cli exposes no post-resolution extension point, per TSPIKE research) and gives
  the concrete, copy-pasteable redirect — `scala-cli export --sbt`/`--mill`, then apply the corresponding
  plugin — proven for REAL: both redirects measured end-to-end (real export → real plugin → real forked-JVM
  run, `KETTLE-SCALACLI-RUN=8`/`KETTLE-SCALACLI-MILL-RUN=8`) against the real Phase 27/28 artifacts, not a
  mock (Phase 29)
- Milestone audit PASSED: 13/13 requirements Validated, zero critical gaps, zero orphaned requirements, zero
  broken cross-phase wiring (5/5 integration checks, 2/2 E2E flows) — every shared-module export genuinely
  consumed where the design calls for it, no duplicate classifier/cache logic anywhere

See `.planning/milestones/v1.3-ROADMAP.md`, `.planning/milestones/v1.3-REQUIREMENTS.md`,
`.planning/milestones/v1.3-MILESTONE-AUDIT.md`, and `.planning/MILESTONES.md` for the full archived record.

</details>

## Current Milestone: v1.4 Engine Hardening

**Goal:** Fix the five real Kettle engine gaps found building `examples/consumer-showcase/` during v1.3 —
all genuine, already root-caused via real measurement against real published Kotlin libraries, none of them
hypothetical. This is a fidelity/correctness milestone, not a delivery milestone: it lifts v1.3's
frozen-engine boundary (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`
`src/main`) for the first time since v1.2 Phase 22, deliberately, because that's exactly where every one of
these bugs lives. User confirmed this as v1.4's direction 2026-09-09 ("naprawa błędów" — fix the bugs).

**Target features** (each already diagnosed to file/line or exact measured behavior — this is fix-and-
regression-test work, not exploratory feature work):
- **`data object` derivation crash** — Kotlin's zero-constructor-param singleton (1.9+) aborts deriving the
  WHOLE containing jar; root cause located at `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/
  KotlinDecls.kt:404`'s `require(!isData || primaryConstructorParams.isNotEmpty())`, which doesn't account
  for `kind == KDeclKind.OBJECT`. Found via real `org.http4k:http4k-core:6.58.0.0`
  (`org.http4k.core.BodyMode$Memory`, a real nested `data object`).
- **kotlinx-datetime JVM multi-file-class merge not handled** — Kotlin's own `@JvmMultifileClass`/`@JvmName`
  merging isn't replicated; every type with both a common-source declaration and a JVM-specific one derives
  into TWO conflicting top-level `.class` facades in the same jar, an ambiguous-import error. Confirmed for
  `DayOfWeek` and `LocalDateTime` independently (dropping one still failed on the other) via real
  `org.jetbrains.kotlinx:kotlinx-datetime-jvm`.
- **A `kotlin.ByteArray`-typed parameter poisons Scala overload resolution for its whole method name** — one
  unresolvable derived-TASTY `kotlin.type.ByteArray` reference blocks EVERY overload of that name, and even
  subclassing to avoid the companion entirely. Found via `okhttp3.RequestBody`'s `create(...)` cluster
  (real `com.squareup.okhttp3:okhttp-jvm`).
- **Concrete methods with real default bodies wrongly marked abstract in derived TASTY** — confirmed via
  `javap` against real bytecode: `RequestBody.contentLength()`/`.isDuplex()`/`.isOneShot()` (ordinary open,
  real default bodies) and `.sha256()` (`final`) all wrongly marked abstract in Kettle's derived TASTY.
- **A genuinely corrupted derived classfile** (the most severe finding) — merely referencing
  `okhttp3.OkHttpClient` (which transitively touches `WebSocketListener`) crashes scalac's own classfile
  reader with `ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499` on
  `okhttp3/WebSocketListener.class is broken (version 52.0)` — real bytecode corruption in the derived jar,
  not merely a TASTY-representation gap like the other four.

Each fix gets a real regression-test fixture (bare + realistic-shape, matching how the real library actually
uses the construct) AND a real re-run against the actual triggering library (`http4k-core`, `kotlinx-
datetime-jvm`, `okhttp-jvm`) to confirm the specific real-world failure is gone — this project's own
"measured, not assumed" rung-3 discipline applied to bug-fixing, not just new-feature construction.

**Plus one cross-cutting infra phase (Phase 35, added 2026-09-09 by user decision):** bring the Scala 3 test
matrix current with **Scala 3.9.0 LTS** (released 2026-09-03, 6 days after this milestone's roadmap). The
"latest" leg moves `3.8.4 → 3.9.x`; the `3.3.8` LTS floor is unchanged (Scala 3.3 LTS stays maintained one
year past 3.9.0). Deliberately its own dedicated closing phase — not folded into any of the five engine-fix
phases (keeps each fix single-themed) and not deferred to v1.5 (v1.4 should ship validated on the current
LTS). `SCALA39-01/02`. Milestone is now **6 phases (30-35), 13 requirements**. Progress so far: **Phase 30
CLOSED 2026-09-09** — the corrupted-classfile bug root-caused (dotc `TreeUnpickler.readModifiers` reads one
byte past physical EOF when a pickled tree ends on the `ABSTRACT` tag; Kettle's `TastyFileWriter.assemble`
emitted an `ASTs`-only `.tasty` with nothing after it) and fixed (unconditional trailing zero-length
`KettlePadding` TASTY section on every emitted unit); systemic-but-bounded (3 of 144 derived okhttp `.tasty`),
all fixed; both matrix legs green; only 4 files in `kettle-tasty-emitter/src/main` touched. Separate
pre-existing `okhttp3/Handshake` `APPLIEDtpt`/162 `MatchError` routed to Phase 34 / v1.5.

**Deliberately NOT in v1.4's scope** (real candidates surfaced alongside these, explicitly deferred, not
forgotten): `SCALACLI-02` (a true scala-cli-native wrapper), `METALS-01` (Metals/BSP-visible derived
symbols for sbt/Mill), `DOCTOR-01` (a uniform `kettle doctor`/`--dry-run` diagnostic), and publishing
`kettle-sbt-plugin`/`kettle-mill-plugin` to a public registry — all still v1.3's own deferred items, none
re-scoped here since v1.4 is deliberately single-themed (engine correctness, not new delivery capability).
EXTRACT-02's `PermittedSubclasses` (captured, unconsumed since v1.2) and the frozen nested-plain-class `val`
accessor-name gap (v1.2 Phase 24) remain open too, not part of this milestone either.

**Post-v1.4 strategic direction — user-stated 2026-09-09 (during Phase 31 execution):** *"chciałbym w
kolejnych fazach spróbować pozbyć się tych wszystkich gapów, błędów i unsupported rzeczy"* — a
**fidelity-completeness push** across one or more post-v1.4 milestones: systematically drive down the
accumulated set of refusals / deferred items / unsupported constructs, not just the five v1.4 findings. This
is a direction, not yet a scoped milestone. When it's scoped (`/gsd:new-milestone` questioning), start with a
full inventory + triage of every open gap, each bucketed as: **(a) real fixable bug** (e.g. the
`fun <R : ClassTypeParam>` generics crash above, the `okhttp3/Handshake` `APPLIEDtpt`/162 `MatchError` from
Phase 30, the emit loop's missing per-unit `try/catch`); **(b) deliberate tradeoff, revisitable** (BOUNDS-01/02
f-bounds refused to ship v1.1 on time; value-class deep cuts FUTURE-05; EXTRACT-02 `PermittedSubclasses`
unconsumed; the nested-plain-class `val` accessor-name gap); **(c) architectural, needs a design, not just
effort** (`reified` FUTURE-01 — the compiled fallback carries no runtime type info; `data object` is now
being closed in Phase 31; nested-object sealed children likewise); **(d) genuinely out of scope by nature**
(`suspend`/coroutines FUTURE-03 — *no direct Scala 3 equivalent exists*; the realistic move there is the
`kettle-runtime` MANUAL interop helpers below + possibly the desugared-`Continuation`-signature idea, never
automatic `suspend fun` → TASTY). Buckets (a) and (b) are the real target; (c) needs per-item research; (d)
stays honest about its ceiling. `METALS-01` (below) and `kettle-runtime` (below) are separate threads that may
run before, alongside, or after this — sequencing is a `/gsd:new-milestone` decision.

**v1.5 direction — user-stated 2026-09-09 (during Phase 30, after hitting it live):** the next milestone
after v1.4 should be **`METALS-01`** — BSP/IDE visibility of Kettle-derived symbols for the sbt and Mill
plugins. Trigger: the user opened `examples/consumer-showcase` in IntelliJ and the whole project highlighted
red — IJ's native sbt import records the raw Maven-Central jar as the module library and never observes the
plugin's substitution, which happens only in the downstream `config / managedClasspath` task
(`KettlePlugin.scala:66`; derived jars land in `<project>/target/kettle-derived/`). Terminal `sbt compile`/
`run.sh` is unaffected — the gap is purely IDE/BSP surfacing. Likely shape: make sbt's built-in BSP server
(and Mill's) expose the substituted classpath so `buildTarget/scalacOptions` carries the TASTY-carrying
derived jars, plus whatever is needed for IJ's Scala plugin / Metals to read derived TASTY for navigation.
Scope undecided — `METALS-01` has always been tagged "needs its own targeted spike"; the `/gsd:new-milestone`
questioning pass owns nailing it down. This supersedes `kettle-runtime` as the *leading* v1.5 candidate;
`kettle-runtime` (below) stays a tracked candidate for v1.5+ but is no longer the presumed next one.

**Refinement, user-verified 2026-09-09 same session:** **Metals already works fine** on
`examples/consumer-showcase` — it consumes sbt's built-in BSP server, which computes the real classpath task
and so already carries the substituted TASTY-carrying derived jars. So the BSP/plugin side is NOT broken for
BSP consumers. The failure is specifically **IntelliJ's native sbt importer** (sbt-structure extractor), which
reads the static `update` report and never evaluates `managedClasspath`. This shrinks the likely v1.5 scope
substantially: probably (a) verify IJ-via-BSP import also resolves (very likely, since Metals-via-BSP does),
(b) Mill parity check (does Mill's BSP carry the substitution too?), (c) documentation steering IJ users to
BSP import + whatever small smoothing the spike finds — NOT a plugin rewrite. Confirm all this in the
questioning pass before committing to scope.

**v1.5 candidate — a real engine bug found during Phase 31 research (user decision 2026-09-09: refuse in
v1.4, fix in v1.5):** a **method or constructor type parameter whose bound references an enclosing class type
parameter** — e.g. `class LensInjector<IN, OUT> { fun <R : OUT> invoke(...): R }` — crashes
`Scala3TreePickler.typeRef` (`kettle-tasty-emitter`, ~`:1035`): `defDef` calls
`selfAwareConstructorLevelTypeParam` with `owner = null`, so the bound's `TYPEREF` for the class type-param
has no enclosing class to qualify against. And because `DerivedJarAssembler.assembleFromModule`'s emit loop
has no per-unit `try/catch`, one such member aborts the WHOLE jar. Found in exactly 3 real `http4k-core:6.58.0.0`
units (`org.http4k.lens.LensExtractor` / `LensInjector` / `BiDiLens`). This is a distinct generics gap, NOT
one of v1.4's five diagnosed findings — per the "no speculative gap-hunting" rule it does not get fixed in
v1.4. **Phase 31 handles it by a `kettle-mapper` `refuse`** for that member shape (the jar derives with 3
documented skips, Kettle's normal skip-with-warning contract), so DATAOBJ-02/SC3 is still met via the
`data object` singletons. **Known downstream cost:** Phase 34's real-http4k `examples/consumer-showcase/` demo
can't use http4k's typed `Lens` API (`Query.string().required(...)`, `Body.auto()`) — http4k's core routing /
`Request` / `Response` / `Status` / `Method` model is unaffected and still demonstrable. The real fix (thread
`owner` into `defDef`'s type-param-bound pickling + a per-unit `try/catch` in the emit loop) is a v1.5 item.

**Post-v1.4 candidate — codebase comment cleanup (user-stated 2026-09-09, during Phase 31):** its own phase
(or small milestone) to run the "no AI slop" skill over the whole codebase — **reduce comment volume** and
make every remaining comment **GSD-agnostic**. Today the source is heavily annotated with planning-process
leakage: phase-number tags (`08-06`, `Phase 17`, `17-03`), requirement IDs (`VALCLASS-02`, `FIDELITY-07`,
`BOUNDS-02`), and planning-doc filenames (`16-PROTOTYPE-FINDINGS.md`). A reader of the open-source code should
not need to know what `08-07` means. No behaviour change — mechanical-ish codebase-wide comment refactor;
keep the *why* a comment captures, drop the *when-in-our-process* it came from. Best done LATE (after the
fidelity-completeness work stops churning the same files) so it isn't immediately re-slopped. Track the
`.planning/` cross-reference convention that replaces the inline tags (e.g. a `CHANGELOG`/`docs/` pointer)
as part of scoping.

**Triage artifact written 2026-09-09** (`.planning/research/unsupported-construct-triage.md`) — first-pass
inventory + bucketing of every `UnsupportedConstruct` entry for the fidelity-completeness milestone(s). Key
takeaway: most enum entries are already vestigial/supported; the real open set is ~12 items clustering into
(A) fixable bugs — esp. the `APPLIEDtpt`(162)/`APPLIEDtype`(161) tag + `owner=null` generics family that also
underlies the Phase 30 `Handshake` and Phase 31 `Lens` findings — (B) revisitable tradeoffs (value-class deep
cuts, delegated properties, default-arg residuals, multi-level inner classes), (C) architectural (`reified`,
HKT, general nested-class hosting), (D) genuinely bounded (`suspend`/`Raise`), (E) niche. Suggested sequencing
is in the doc; `/gsd:new-milestone` refines it.

**New candidate surfaced 2026-09-09, explicitly deferred to v1.5+ (user-confirmed, not v1.4 scope):**
a new `kettle-runtime` module providing MANUAL Kotlin↔Scala interop helpers for coroutine-shaped values —
e.g. `Deferred`/`Flow` conversions to a Scala equivalent (`Future`, or similar) — invoked explicitly by the
user's own code, never automatic `suspend fun` → TASTY generation. User explicitly confirmed this does NOT
reopen the locked FUTURE-03 decision ("Coroutines/`suspend` functions — no direct Scala 3 equivalent exists;
permanently out of scope") — it's a separate, additive utility library, not a TASTY-emission capability.
Scope, exact conversion set, and whether it lives in `kettle-consumer-support` or its own new module are all
undecided — needs its own questioning/research pass when its milestone comes up.

**Design note appended 2026-09-09 (user exploration during Phase 30 — a v1.5 `kettle-runtime` option to
evaluate, NOT a decision, NOT v1.4 scope):** a possible path for `suspend` functions specifically, keyed off
the kotlin-metadata `IS_SUSPEND` flag. On the JVM a `suspend fun foo(x: Int): String` is erased to
`java.lang.Object foo(int x, Continuation<? super String> $completion)` — the `suspend` modifier IS literally
"one extra trailing `Continuation<T>` parameter, return widened to `Object`", and the runtime `Object` is
either the real value or the singleton sentinel `kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED`. So Kettle
*could* emit the desugared signature into TASTY as
`def foo(x: Int, $completion: Continuation[String]): String | KettleSuspended` — using a **Scala 3 union
return type** to make the sentinel calling-convention type-visible and force the caller to branch, instead of
an opaque `: Any`. Wrinkles already identified: (1) the sentinel's *type* `CoroutineSingletons` is Kotlin
`internal`, so Kettle must synthesize its own marker (`opaque type`/sealed object) and `kettle-runtime` does
the identity check against the public `COROUTINE_SUSPENDED` value; (2) primitive/nullable/generic returns all
stay expressible as unions (`Int | KettleSuspended`, `String | Null | KettleSuspended`, `T | KettleSuspended`);
(3) the union makes the *shape* honest but does NOT remove the need for a `kettle-runtime` bridge helper that
supplies a real `Continuation`, drives the state machine, and adapts the result to a Scala `Future[T]` (the
union return type does make that helper's `match` type-check cleanly rather than casting from `Any`). This
would be the *engine* half (desugared-signature emission) paired with the *runtime* half (the `Future` bridge)
— and because it IS automatic `suspend fun` → TASTY emission, adopting it would require explicitly revisiting
both the "manual helpers only" decision above and LOCKED FUTURE-03 with the user first. Captured here so the
framing isn't lost; unresolved.

## Requirements

### Validated

- ✓ Kotlin compiler plugin hooks into `kotlinc` compilation and emits a `.tasty` file alongside normal `.class`
  output — v1.0 (Phase 3)
- ✓ Generated TASTY represents regular Kotlin classes/interfaces and inheritance — v1.0 (Phase 3, TYPE-02)
- ✓ Generated TASTY represents Kotlin data classes as Scala 3 case classes — v1.0 (Phase 4, DATA-01)
- ✓ Generated TASTY represents Kotlin sealed classes/interfaces as Scala 3 sealed hierarchies usable in
  exhaustive pattern matching, including multi-file and nested hierarchies — v1.0 (Phase 5, SEALED-01/02/03)
- ✓ Generated TASTY represents Kotlin extension functions as Scala 3 extension methods, with cross-file
  same-name resolution on SIP-54-capable Scala versions — v1.0 (Phase 6, EXT-01/02)
- ✓ Generated TASTY represents Kotlin objects/companion objects as Scala objects — v1.0 (Phase 3, TYPE-05)
- ✓ Generated TASTY represents generics with correct variance (in/out) — v1.0 (Phase 3, TYPE-03)
- ✓ Generated TASTY represents Kotlin enum classes as Scala 3 enums — v1.0 (Phase 4, DATA-02)
- ✓ Generated TASTY represents top-level Kotlin functions and properties — v1.0 (Phase 3, TYPE-04)
- ✓ A real Scala 3 project can add a Kotlin library built with Kettle as a dependency and `scalac`
  resolves/typechecks it via generated TASTY (end-to-end acceptance test) — v1.0 (Phase 8, ARROW-01)
- ✓ Comprehensive automated test suite covering each supported Kotlin feature, not just happy-path — v1.0
  (every phase; 867 tests green across 5 modules at milestone close)
- ✓ Validation suite runs Kettle against a real-world Kotlin library (Arrow) rather than synthetic examples
  only — v1.0 (Phase 8, ARROW-02/03), including `examples/arrow-showcase`, a real Gradle-built jar consumed by
  a real `scala-cli` Scala 3 program
- ✓ Kotlin context parameters translate into a Scala 3 `using` clause, invocable via `given`/explicit `using`
  — v1.0 (Phase 10, CTXREC-01)
- ✓ Kettle-emitted data classes/sealed hierarchies get real `scala.deriving.Mirror` instances usable by
  `derives` — v1.0 (Phase 10, MIRROR-01) — proven to require ZERO dedicated Kettle-side Mirror code
- ✓ Scala 3 and Kotlin compiler versions are configurable Gradle properties, not hardcoded — v1.0 (Phase 9,
  VERSCFG-01..04)
- ✓ Named arguments resolve against Kettle-emitted TASTY parameter names — v1.1 (Phase 11, FIDELITY-01a)
- ✓ Operator overloading (`operator fun`) gets a real executable Scala-callable symbolic alias — v1.1
  (Phase 11, FIDELITY-02)
- ✓ Nullable types: reference types map to plain `T`, nullable primitives box to their real wrapper — v1.1
  (Phase 11, FIDELITY-03)
- ✓ Delegated properties (`by lazy`, custom delegate), `val` and `var` — v1.1 (Phase 11, FIDELITY-04)
- ✓ Companion factory patterns (`companion object { operator fun invoke }`) → factory call site — v1.1
  (Phase 11, FIDELITY-05)
- ✓ `internal` visibility excluded from the emitted TASTY surface — v1.1 (Phase 11, FIDELITY-06)
- ✓ Function literals with receiver — functional half (receiver as leading positional param) — v1.1
  (Phase 11, FUTURE-07)
- ✓ Callable/property references used as a function type — v1.1 (Phase 11, FUTURE-10 function-type half)
- ✓ Functional interfaces (`fun interface`, SAM) → automatic Scala 3 lambda conversion — v1.1 (Phase 11,
  FUTURE-11)
- ✓ Mutable class-body `var` properties readable and writable from Scala — v1.1 (Phase 11, FIDELITY-14)
- ✓ A written go/no-go verdict on generic-constructor type inference, backed by ground-truth measurement —
  v1.1 (Phase 11, GENINFER-01 — verdict: GO)
- ✓ Kotlin `typealias` (monomorphic and alias-to-function-type) emitted as a Scala 3 `type` alias — v1.1
  (Phase 12, TYPEALIAS-01/02) — zero new production code (Scala 3's own typer handles it)
- ✓ Interface delegation (`class X : Y by z`) exposes forwarding members callable from Scala — v1.1
  (Phase 12, DELEG-01) — zero new production code
- ✓ Single-level Kotlin `inner class` constructible from Scala with a correctly-wired outer instance —
  v1.1 (Phase 13, INNER-01) — outer folded into the inner class's primary constructor, no pickler change
- ✓ Data-class `copy()` with a partial argument set — v1.1 (Phase 14, DEFARG-01)
- ✓ Non-trailing Kotlin default parameters (`fun f(a, b = 1, c)`) — v1.1 (Phase 14, DEFARG-02)
- ✓ Constructor default parameters — v1.1 (Phase 14, DEFARG-03; secondary-ctor-with-default safely refused)
- ✓ Generic-constructor type-argument inference: `Box(x)` / `new Box(x)` infer `T` — v1.1 (Phase 16,
  GENINFER-02) — the milestone's one deliberate, narrowly-scoped exception to the pickler's Invariant-1
  address-bookkeeping rule
- ✓ `@JvmInline value class` over a primitive or `String`, table-stakes parameter/return position — v1.1
  (Phase 17, VALCLASS-01) — erase-to-underlying + real `.class`-scan mangled-name forwarder
- ✓ Kotlin unsigned primitives (`UInt`/`ULong`/`UByte`/`UShort`) as parameters/return types — v1.1
  (Phase 17, VALCLASS-02) — rides VALCLASS-01's mechanism unchanged
- ✓ `examples/feature-showcase` demonstrates every v1.1 construct end-to-end on both Scala 3 matrix legs,
  in CI — v1.1 (Phase 18, VALID-01) — the milestone's falsifiable acceptance bar, zero regressions found
- ✓ A written go/adjust-scope verdict for consumer-side TASTY generation, backed by ground-truth measurement
  of both foundation blockers — v1.2 (Phase 19, CSPIKE-01 — verdict: GO)
- ✓ Extraction front-end reconstructs the full core v1.0 declaration surface from `@Metadata` + ASM,
  proven byte-for-byte equivalent to the IR-plugin oracle via differential equivalence — v1.2 (Phase 20,
  EXTRACT-01/03/05/06)
- ✓ `.class` bytecode read (via ASM) for JVM-level facts `@Metadata` omits (erased descriptors, mangled
  names, `PermittedSubclasses`) — v1.2 (Phase 20, EXTRACT-02 — `PermittedSubclasses` captured, unconsumed;
  honest partial, see Current Milestone brief)
- ✓ Classes/interfaces/inheritance, generics-with-variance, objects/companions, top-level defs/properties
  consumed from a plain published jar, real scalac `-Werror` + real JVM execution, both legs — v1.2
  (Phase 20, CPARITY-01)
- ✓ Data classes, enums, sealed hierarchies consumed from a plain published jar as Scala 3 case
  classes/enums/exhaustive hierarchies — v1.2 (Phase 21, CPARITY-02/03)
- ✓ Derived-jar assembler: `.class` files copied out of the immutable dependency jar into a Kettle-owned
  work dir, driving the unchanged `RuntimeBackingPass`/`TastyAttributionPass`, deterministic and
  substitution-safe — v1.2 (Phase 21, DJAR-01/02/03)
- ✓ Metadata-version-skew tolerance (`readLenient`/`readStrict`) as a first-class feature — v1.2 (Phase 22,
  EXTRACT-04)
- ✓ Signed-jar and multi-release-jar hygiene in the derived-jar assembler — v1.2 (Phase 22, DJAR-04)
- ✓ Extension functions and context parameters consumed from a plain published jar resolve via Scala 3
  dot-syntax/`using` clauses and execute — v1.2 (Phase 22, CPARITY-04)
- ✓ `Mirror` derivation holds on the consumer path — v1.2 (Phase 22, CPARITY-05)
- ✓ A Scala 3 Gradle project adds Kettle with one configuration block and its Kotlin dependencies are
  automatically substituted with derived jars before `scalac` runs — v1.2 (Phase 23, DELIVER-01)
- ✓ Derived jars generated once per (jar content hash, Kettle version, Scala 3 version) and cached via
  Gradle's own transform cache — v1.2 (Phase 23, DELIVER-02)
- ✓ Headless `kettle-consumer` CLI invoked out-of-process by the Gradle transform with the right args and
  classpath — v1.2 (Phase 23, DELIVER-03)
- ✓ The v1.1 fidelity surface layered onto the consumer path additively; every unreached construct a
  located skip-with-warning + Java-interop fallback, never silent ("refuse more, ship less") — v1.2
  (Phase 24, CPARITY-06)
- ✓ Real published `io.arrow-kt:arrow-core:2.2.3`, zero Kettle in its own build, consumed as its own jars:
  compiles `-Werror`, executes `Either`/`Option`/`Ior`/extension-functions/variance, both legs,
  `-Ycheck:all` both legs — v1.2 (Phase 24, CVALID-01)
- ✓ Two real kotlinc majors (1.9.25, 2.4.0) — version-skew slice consumed correctly, both legs,
  `-Ycheck:all` both legs — v1.2 (Phase 24, CVALID-02)
- ✓ Jar-classification and cache-key logic used by every build-tool integration lives in one new,
  tool-agnostic module, never copy-pasted per tool — v1.3 (Phase 25, SHARE-01)
- ✓ A shared, content-hash-addressed on-disk derived-jar cache, available to any build-tool integration
  lacking its own native cache-key equivalent — v1.3 (Phase 25, SHARE-02)
- ✓ The existing v1.2 Gradle delivery mechanism passes its full test suite unmodified after being refactored
  to consume the shared module — zero regression — v1.3 (Phase 25, SHARE-03)
- ✓ A written, REAL-measured scope-lock verdict on which sbt major(s) are in scope and how Kettle's own tool
  dependencies are isolated from the host build's classloader — v1.3 (Phase 26, TSPIKE-01 — `LOCKED: v1.3
  Phase 27 targets sbt 1.x`)
- ✓ The "GAV-identical shadow Maven repository" cross-tool substitution idea measured against a real
  scratch probe, written go/no-go verdict recorded — v1.3 (Phase 26, TSPIKE-02 — verdict: NO-GO)
- ✓ A Scala 3 sbt project adds a single `addSbtPlugin(...)` line and its plain Kotlin dependencies are
  automatically substituted with Kettle-derived jars on BOTH `Compile`- and `Runtime`-scoped classpaths —
  v1.3 (Phase 27, SBT-01)
- ✓ The derived jar for a given `(jar content hash, Kettle version, Scala version)` is generated once and
  cached — a second consecutive build is a no-op — v1.3 (Phase 27, SBT-02)
- ✓ Kettle's own tool dependencies never leak onto the host build's or a neighboring plugin's classpath;
  derivation runs via a genuine forked subprocess, never sbt's in-process `run`-task shortcut — v1.3
  (Phase 27, SBT-03)
- ✓ Real published `io.arrow-kt:arrow-core`, consumed via the sbt plugin, compiles and executes on a real
  JVM — v1.3 (Phase 27, SBT-04)
- ✓ A Scala 3 Mill module mixes in one trait and its plain Kotlin `mvnDeps` are automatically substituted
  with Kettle-derived jars on BOTH `compileClasspath` and `runClasspath` targets — v1.3 (Phase 28, MILL-01)
- ✓ The derived-jar-producing Mill target returns a `PathRef` and participates correctly in Mill's own
  content-hash task caching — v1.3 (Phase 28, MILL-02)
- ✓ Real published `io.arrow-kt:arrow-core`, consumed via the Mill plugin, compiles and executes on a real
  JVM — v1.3 (Phase 28, MILL-03)
- ✓ Kettle's documentation states the honest scala-cli answer — no automatic in-process integration exists
  (no post-resolution extension point), with the concrete `scala-cli export --sbt|--mill` redirect proven
  end-to-end against the real sbt/Mill plugins — v1.3 (Phase 29, SCALACLI-01)

### Active

None — v1.4 not yet scoped. Run `/gsd:new-milestone` (see `## Current Milestone: Planning v1.4` above for
the starting brief).

### Deferred to v2 (from v1.1/v1.2/v1.3, explicit user decisions — not oversights)

- **SCALACLI-02**: a true scala-cli-native wrapper/launcher — a materially different, unprecedented-in-this-
  project control-flow shape; pursue only if a future TSPIKE proves a substitution mechanism feasible AND
  there is demonstrated user demand (v1.3, deferred by locked scope decision)
- **METALS-01**: Metals/BSP-visible derived symbols (navigate-to-definition into synthetic runtime-backing
  members) for sbt and Mill — real, unverified risk that a classpath override may not propagate to each
  tool's independently-computed BSP export path; needs its own targeted spike (v1.3, deferred)
- **DOCTOR-01**: a uniform `kettle doctor`/`--dry-run` diagnostic subcommand across all delivery layers,
  listing which dependencies would be substituted and why (v1.3, deferred)

- Multiple upper-bound type parameters (`where T : A, T : B`) — the *emission* half (intersection-type
  typecheck) shipped in v1.1 Phase 15; the rung-3 *runtime* round-trip for all-interface bounds is blocked
  by a real Kotlin↔Scala JVM erasure divergence (`erasedGlb` commutativity) plus Kettle's own `JvmErasure`
  erasing a bounded type-param to `Object` in forwarders (BOUNDS-01, deferred 2026-09-03)
- F-bounded type parameters (`class Sorter<T : Comparable<T>>`, `fun <T : Comparable<T>> f()`) — both
  class-level (a `classLevelTypeParam` TASTY tag-selection bug, `APPLIEDtpt`/162 vs the semantic
  `APPLIEDtype`/161) and method-level (the same erasure residual as BOUNDS-01) refused with a located
  diagnostic, deferred to v2 in full (BOUNDS-02, deferred 2026-09-03)
- Value-class deep-cut: generic/nullable/`Any` position, non-primitive underlying type, nested value class,
  interface-implementing value class, `kotlin.Result` — all refused with a located diagnostic (v1.1 Phase 17)
- Unsigned-arithmetic semantics (raw round-trip only ships in v1.1; unsigned-correct `+`/`-`/comparison
  semantics are a separate, unaddressed concern)
- Default argument values on abstract members (v1.1 Phase 14 shipped concrete-member defaults only)
- EXTRACT-02's `PermittedSubclasses` remains captured-but-unconsumed (v1.2 Phase 20) — real Arrow's Java-8
  bytecode carries no such attribute, so nothing in v1.2's own acceptance bar forced consumption; revisit if
  a future validation target needs it
- The nested-plain-class (non-`data`) `val` property accessor-name gap (`Owner$Nested.name()` emitted vs
  kotlinc's real `getName()`) found at v1.2 Phase 24 — a frozen shared-mapper/emitter naming choice,
  confirmed orthogonal to metadata-version skew; no v1.2 construct verdict depends on it, closing it is a
  future shared-mapper change
- Inner class of a generic outer, on the consumer path (v1.2 Phase 24) — located skip, Java-interop fallback
- Value class in a generic position (`List<UserId>`), `class X : Interface<Concrete>` (`APPLIEDtpt`/162) on
  the consumer path (v1.2 Phase 24) — refused, matching the pre-existing IR-plugin path's own limits, not a
  new gap
- DELIVER-02's "a dependency-version bump invalidates exactly the right targets under Zinc/Bloop incremental
  compilation" proven only at transform-cache-invalidation granularity, never Zinc per-file granularity
  (v1.2 Phase 23, non-blocking — the narrower REQUIREMENTS.md wording is satisfied)

### Out of Scope

- Scala 2 → TASTY generation (`.class` + Scala 2 pickled metadata reader, no compiler plugin) — still deferred
  until further Kotlin-path coverage lands; sequencing choice, not a rejection (unchanged from v1.0/v1.1/v1.2)
- `.klib` (Kotlin/Native / Multiplatform container format) as a v1.2 input — a genuinely separate binary
  format/problem; v1.2's committed scope was `.class` + `kotlin-metadata-jvm` (the JVM domain) only. Remains
  a stretch goal for a later milestone, not settled scope.
- A true scala-cli-native wrapper/launcher (`SCALACLI-02`) — scala-cli itself has no automatic in-process
  integration by design (v1.3, `26-SPIKE-VERDICT.md`/TSPIKE research); a native wrapper is a materially
  different control-flow shape, not pursued unless a future spike proves a substitution mechanism feasible
  AND there is demonstrated user demand
- A consumer-side Scala 3 **compiler plugin** reading Kotlin `@Metadata` directly (v1.2's own original,
  pre-research ask) — NOT a v1.3 candidate, a closed architectural door: v1.2's research measured that a
  dotc `PluginPhase` runs after the frontend has already fixed the classpath and loaded dependency symbols,
  so it physically cannot inject the Kotlin dep's TASTY at that point. This is why v1.2 built a Gradle
  artifact-transform pre-step instead; the same physical constraint applies to any Scala 3 compiler
  regardless of build tool, so this path stays closed unless dotc itself gains a different extension point.
- Coroutines/`suspend` functions — no direct Scala 3 equivalent exists; permanently out of scope (FUTURE-03)
- Kotlin Multiplatform constructs (`expect`/`actual`) — project is explicitly JVM-only
- Compiler contracts (`contracts { ... }`) — Deferred v2+, narrower than originally scoped (FUTURE-08)
- `@DslMarker` scope isolation, callable/property references (`::foo`) — Deferred v2+ (FUTURE-09/10)
- Reified generics (`inline fun <reified T>`) — re-typechecked at call sites, no direct TASTY analog; Deferred
  v2+ (FUTURE-01)
- `Raise` DSL's own context-receiver-shaped surface — CTXREC-01 (v1.0) delivered the underlying context-
  parameter mechanism; `Raise`'s specific DSL usage of it remains unaddressed (FUTURE-02)

## Context

- Repository: `kettle` (github.com/halotukozak/kettle)
- **v1.0 shipped 2026-08-28** — 10 phases, 68 plans, ~45,300 lines of Kotlin/Scala across `kettle-model`,
  `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit`.
- **v1.1 shipped 2026-09-04** — 8 phases (11-18), 29 plans, ~61,700 lines of Kotlin/Scala across the same
  6 modules (up from ~45,300 at v1.0 close); 222 files changed, +54,156/-1,842 lines, 192 commits since v1.0.
- **v1.2 shipped 2026-09-06** — 6 phases (19-24), 36 plans, ~86,500 lines of Kotlin/Scala across 8 modules
  (up from ~61,700 at v1.1 close) — two new production modules, `kettle-metadata-frontend` and
  `kettle-consumer`, plus consumer-path additions to `kettle-gradle-plugin`; 517 files changed,
  +50,799/-2,024 lines, 177 commits since v1.1. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`
  `src/main` byte-unchanged the whole milestone except one pre-blessed exception (Phase 22, extension-
  operator-alias routing). See `.planning/MILESTONES.md` for the full shipped summary and
  `.planning/milestones/v1.0-ROADMAP.md`/`v1.0-REQUIREMENTS.md`/`v1.1-ROADMAP.md`/`v1.1-REQUIREMENTS.md`/
  `v1.2-ROADMAP.md`/`v1.2-REQUIREMENTS.md` for the archived phase-by-phase records.
- **v1.3 shipped 2026-09-09** — 5 phases (25-29), 22 plans, 56 tasks; 163 files changed, +62,428/-223 lines,
  102 commits since v1.2 (2026-09-06 → 2026-09-09). Two new sbt-native/Mill-native modules
  (`kettle-sbt-plugin`, `kettle-mill-plugin`) plus one new tool-agnostic `kettle-consumer-support` module —
  NO new TASTY-generation path; every delivery layer is a thin adapter in front of the unchanged
  `kettle-consumer` headless CLI. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
  `kettle-metadata-frontend`/`kettle-consumer` `src/main` frozen byte-unchanged the WHOLE milestone, no
  exceptions (stricter than v1.2's one pre-blessed exception). See `.planning/MILESTONES.md` for the full
  shipped summary and `.planning/milestones/v1.3-ROADMAP.md`/`v1.3-REQUIREMENTS.md`/`v1.3-MILESTONE-AUDIT.md`
  for the archived record.
- **Five new, real Kettle engine gaps found via `examples/consumer-showcase/`** (built during v1.3, outside
  its own scope — the frozen boundary above): `data object` derivation crash (`KotlinDecls.kt:404`),
  kotlinx-datetime JVM multi-file-class merge not handled, a `kotlin.ByteArray` parameter that poisons Scala
  overload resolution for its whole method name, concrete open methods wrongly marked abstract in derived
  TASTY, and a genuinely corrupted derived classfile (`WebSocketListener.class`) that crashes scalac's own
  classfile reader. All disclosed in the example's own README and worked around with JDK equivalents so the
  example ships working end-to-end; none yet scoped as a requirement (see `## Current Milestone: Planning
  v1.4` above).
- Tech stack: Kotlin compiler plugin (IR-based extraction) for the compiler-plugin path; a new
  `kettle-metadata-frontend` (`kotlin-metadata-jvm` + ASM, no kotlinc dependency) for the consumer-side path
  as of v1.2 — both feed the same pure-Kotlin intermediate model (`kettle-model`, guarded by
  `checkModelPurity`), the same Scala3-tree mapper (`kettle-mapper`), and the same hand-built TASTY pickler
  (`kettle-tasty-emitter`, using `dotty.tools.tasty`'s format constants directly). Delivery: a Gradle plugin
  (`KotlinCompilerPluginSupportPlugin`, id `dev.kettle`) for the compiler-plugin path; a second Gradle plugin
  (`dev.kettle.consumer`, a `@CacheableTransform` artifact transform, NOT a scalac plugin) for the
  consumer-side path, both in `kettle-gradle-plugin`. Scala 3 versions 3.3.8 (LTS floor) and 3.8.4 (latest)
  are both tested in CI; Kotlin is pinned at 2.4.0 for the compiler-plugin path, with a real kotlinc 1.9.25
  also exercised for the consumer-side path's version-skew validation (v1.2 Phase 24) — all via configurable
  Gradle properties.
- Three distinct generation paths by design:
    - **Kotlin → TASTY, compiler-plugin path**: full compiler/IR access during compilation, for libraries
      built with Kettle in their own build — **shipped in v1.0/v1.1**
    - **Kotlin → TASTY, consumer-side path**: reads an already-published, plain `.class`+`@Metadata` jar, no
      cooperation from the library author, no Kettle step in that jar's build, delivered as a Gradle
      artifact-transform pre-step — **shipped in v1.2**
    - **Scala 2 → TASTY** (future): implemented as a post-hoc reader working only from `.class` files and
      Scala 2's pickled metadata — no compiler plugin involved — **not started**
- Real-world validation target: [Arrow](https://arrow-kt.io) — validated in Phase 8 (compiler-plugin path:
  `Either`, `Option`, `Ior`, extension functions, generics-with-variance) and again in v1.2 Phase 24
  (consumer-side path: the same core surface consumed from real published `io.arrow-kt:arrow-core:2.2.3`
  jars with zero Kettle in Arrow's own build). `Raise`/context-receiver APIs explicitly excluded from both
  validation passes. `examples/arrow-showcase` is a maintained, real end-to-end demo of the compiler-plugin
  path.
- **This project's founding evidentiary discipline** ("measured, not assumed"): every new TASTY/JVM shape is
  verified against real dotc/scalac/kotlinc output before being implemented, and every requirement's tick
  requires rung-3 evidence (real kotlinc/plain-jar → real Kettle mechanism → real scalac → real JVM
  execution), not typecheck-only success — held through v1.0, v1.1, v1.2, and v1.3 (real sbt/Mill/scala-cli
  subprocess builds this time, not just real Gradle builds).
- **Multi-plan-requirements bookkeeping discipline** (a real past bug this project's own memory tracks): only
  a phase's designated CLOSING plan may mark that phase's requirement IDs `[x]` Complete — verified held
  across every multi-plan phase in v1.0, v1.1, v1.2, AND v1.3 (`gsd-tools`' state-mutating subcommands
  — `phase complete`/`state advance-plan`/`roadmap update-plan-progress` — are confirmed to corrupt
  STATE.md/ROADMAP.md; v1.3 hand-edited these files directly at every phase close instead of calling those
  subcommands at all, avoiding the corruption rather than catching and reverting it).
- **Known non-blocking tech debt carried from v1.0** (see `.planning/milestones/v1.0-MILESTONE-AUDIT.md`):
  parameterized enum cases (`enum class Planet(val mass: Double)`) remain typecheck-only, not
  execution-proven (Phase 4); a documented pre-existing flaky multi-module parallel-test-execution race
  unrelated to Kettle's own code (Phase 3).
- **v1.1 speed decision** (user, 2026-09-03, "strasznie to wolno idzie"): Phases 14-17 verified on the FAST
  Scala 3 leg (3.8.4) only per phase, with the full both-legs gate batched into Phase 18. **Re-evaluated for
  v1.2: not carried forward** — every v1.2 phase ran the full both-legs gate at its own close (23-05,
  24-07), a stricter-than-v1.1 discipline that held without a speed complaint this milestone.
- **v1.1/v1.2 "refuse more, ship less" precedent**: v1.1 shipped BOUNDS-01/BOUNDS-02 and two constructor
  cases as safe, located refusals rather than forced implementations. v1.2 extended this explicitly to
  CPARITY-06 alone (the v1.1-fidelity-reach requirement) — a bounded set of REFUSED/LOCATED-SKIP cases, all
  matching the pre-existing IR-plugin path's own limits — while requiring CVALID-01's core Arrow surface to
  clear the bar in full, no exceptions. Confirmed an acceptable, precedented milestone-closing pattern when
  scoped this way — carry into v1.3 planning with the same care about which requirement it may apply to.
- **v1.1 milestone audit** (`.planning/milestones/v1.1-MILESTONE-AUDIT.md`): PASSED, 22/22 tickable
  requirements Validated, zero critical integration gaps, zero broken E2E flows.
- **v1.2 milestone audit** (`.planning/milestones/v1.2-MILESTONE-AUDIT.md`): PASSED, 22/22 requirements
  Validated, zero critical integration gaps, zero broken E2E flows, all 4 ROADMAP cross-cutting success
  criteria met with quoted per-leg evidence.
- **v1.3 milestone audit** (`.planning/milestones/v1.3-MILESTONE-AUDIT.md`): PASSED, 13/13 requirements
  Validated, zero critical integration gaps, zero orphaned requirements, zero broken E2E flows (5/5
  integration checks, 2/2 flows) — every shared-module export genuinely consumed where the design calls for
  it, no duplicate classifier/cache logic anywhere across the three delivery-layer plugins.

## Constraints

- **Platform**: JVM only — both Kotlin and Scala compile to JVM bytecode
- **Kotlin generation, compiler-plugin path**: full compiler/IR access — chosen for richer type fidelity;
  validated correct through v1.0/v1.1
- **Kotlin generation, consumer-side path (v1.2)**: `.class` bytecode + `@Metadata` only, via ASM +
  `kotlin-metadata-jvm`, no kotlinc dependency — feeds the same `kettle-model` the IR path produces
- **Scala 2 generation approach (future)**: `.class` file + Scala 2 pickled metadata only, no compiler plugin
- **Testing**: heavy emphasis on automated test coverage, per-feature test suites, rung-3 (real-execution, not
  typecheck-only) evidence for every requirement tick — explicit user directive, held throughout v1.0/v1.1/v1.2
- **Sequencing**: Kotlin → TASTY (compiler-plugin path, then consumer-side path) ships before Scala 2 → TASTY
  (both Kotlin paths now shipped; Scala 2 path not started)
- **Concurrent-build-tool hazard**: never run two Gradle/sbt/Mill/scala-cli builds against the same
  non-worktree checkout concurrently — a real, repeatedly-observed hazard (documented at 08-05, 08-10, every
  v1.2 phase close, and every v1.3 phase gate) that shaped fully sequential plan-execution ordering within
  each phase, doubly important for phases whose own tests run nested `GradleRunner` builds (v1.2 Phases
  23-24) or spawn real sbt/Mill/scala-cli subprocesses (v1.3 Phases 26-29)
- **Build-tool delivery: hook the tool's own dependency-resolution/pre-step, never rebuild its resolver**
  (v1.3): every new delivery layer post-processes an already-resolved classpath/report — a Gradle artifact
  transform, an sbt `managedClasspath` task override, a Mill `compileClasspath`/`runClasspath` target
  override — never hooks the resolver itself, and never assumes one shared cross-tool mechanism without a
  real measured spike proving it feasible first (v1.3 Phase 26's TSPIKE-02 measured NO-GO on exactly that)
- **Dependency-scoped phase gate for v1.4 Phases 32-33** (user decision 2026-09-09, during Phase 31 — a
  speed measure, `kettle-model`/`kettle-tasty-emitter` centrality makes a full both-legs gate ≈ running
  everything twice): the closing plan's gate is SCOPED, not blanket. **Module scope** — run `:test` for the
  module(s) this phase edited `src/main` in + their build-graph reverse-dependencies + `kettle-testkit`; a
  module the frozen-boundary proof shows byte-unchanged AND with no changed dependency may be skipped (the
  proof is what justifies the skip, and GATE-EVIDENCE must list exactly which suites ran / were skipped and
  why). **Matrix scope** — the scalac-version-sensitive suites (anything invoking the real Scala oracle:
  `kettle-testkit` consumer-proof / oracle tests, `kettle-consumer`) run on BOTH legs (3.3.8 + 3.8.4),
  sequentially; pure Kettle-output unit suites (`kettle-model` / `kettle-mapper` / `kettle-tasty-emitter`
  golden-byte + tree-shape tests, no scalac invocation) run ONCE on the default leg — their output bytes do
  not depend on the consumer's scalac version. **Phases 34 and 35 keep the FULL blanket both-legs gate** —
  Phase 34 is the "everything holds together" milestone-acceptance proof; Phase 35's whole purpose is a
  full-matrix re-gate on the new Scala. Phase 31 (already planned) keeps the full gate too.

## Key Decisions

| Decision                                                                   | Rationale                                                                                                               | Outcome   |
|----------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------|-----------|
| Kotlin path ships before Scala 2 path                                      | Kotlin compiler plugin has full compiler access, likely faster to reach high fidelity and prove the TASTY emission core | ✓ Good — v1.0 shipped Kotlin path only, validated against Arrow |
| Kotlin generation via compiler plugin, not bytecode-only                   | Full compiler/IR access enables broader feature fidelity (generics, sealed hierarchies, extension functions)            | ✓ Good |
| Scala 2 generation via `.class` + metadata only, no compiler plugin        | User's explicit architectural choice                                                                                    | — Pending (not started through v1.2) |
| Previous planning history discarded, fresh start                          | User chose to reset rather than carry forward prior artifacts                                                           | ✓ Good |
| Success measured by real Scala 3 project compiling against generated TASTY | Concrete, falsifiable acceptance test rather than unit-test-only validation                                             | ✓ Good — extended in-flight to require real JVM *execution*, not just compile, after early gaps (e.g. `MODULE$`) were found surviving typecheck-only tests |
| Method bodies emitted as body-less `DEFDEF`, runtime dispatches to kotlinc's own compiled bytecode (Phase 7) | Satisfies BODY-01/02's observable success criteria without building an expression/statement IR-to-TASTY translator | ✓ Good — no regressions found through Phase 10 |
| Kotlin function types map to the real `kotlin.jvm.functions.FunctionN` class, not a bridging shim (FIDELITY-07, Phase 8) | The Kotlin IR type name (`kotlin.FunctionN`) is a fictional marker; the real compiled JVM class is a genuine SAM interface Scala 3's own SAM conversion already handles | ✓ Good — dropped 239 of 241 measured coverage-ratchet refusals in one fix |
| CTXREC-01 targets a Scala 3 `using`-clause encoding, not the literal `Foo ?=> R` context-function-VALUE encoding (Phase 10) | Both were measured to erase to the identical JVM descriptor and support identical caller syntax (`given` auto-supply and explicit `using`); the `using` clause reuses EXT-01's existing PARAM/SPLITCLAUSE pickler machinery at a fraction of the cost | ✓ Good — confirmed by `ContextParameterGroundTruthTest`/`ContextParameterAcceptanceTest`, zero regressions |
| MIRROR-01 required zero new production Kettle code (Phase 10) | Scala 3's own typer synthesizes `Mirror` instances purely from a type's symbol shape (`isCase` + companion `apply`/`unapply` arity), which Kettle's existing DATA-01/SEALED-01..03 encoding already produces | ✓ Good — proven for monomorphic and generic case classes, flat and nested sealed hierarchies |
| Only a phase's designated closing plan may tick that phase's requirement IDs | A real past bug: an executor previously marked multi-plan requirements complete too early | ✓ Good — held across every multi-plan phase in v1.0, v1.1, AND v1.2, verified at all milestone audits |
| Generic-constructor inference (GENINFER-02) pickles the primary constructor exactly like a generic method — a second, narrow exception to the pickler's Invariant-1 address-bookkeeping rule (Phase 16) | A Phase-11 measurement spike (GENINFER-01) produced a written GO verdict before any implementation; the exception is DEFDEF-local, structurally identical to an existing 08-06 exception | ✓ Good — zero golden-byte movement, zero regressions confirmed on both matrix legs at Phase 18 |
| Value classes erase to their underlying type everywhere in emitted TASTY ("erase-everywhere"), never surfaced as an `opaque type`/`AnyVal` (Phase 17) | Measured against a native Scala 3 `opaque type` comparison reference; erase-everywhere required zero pickler change and matched kotlinc's own real name-mangling behavior | ✓ Good — `Scala3TreePickler.kt` byte-identical across the whole phase, both matrix legs green |
| BOUNDS-01 (Phase 15) and BOUNDS-02 (Phase 16) deferred to v2 in full rather than fixed in-milestone | User explicitly chose refuse-and-defer over an in-scope fix for two separate, genuine architectural findings (a Kotlin↔Scala JVM erasure divergence; a TASTY tag-selection bug) — both against the default recommendation offered | ✓ Good — kept v1.1 shipping on schedule; both residuals are documented and located, not silent |
| Phases 14-17 verified fast-leg-only (Scala 3.8.4), both-legs (3.3.8+3.8.4) gate batched into Phase 18 | User's explicit "this is going too slowly" speed request; the milestone's one Invariant-1-adjacent change (GENINFER-02) was the main risk, and Phase 18's dedicated both-legs gate gives unambiguous regression attribution if anything broke | ✓ Good — zero 3.3.8-only regressions found, confirmed by real full-gate execution, not skipped |
| v1.2 delivery is a Gradle artifact transform, explicitly NOT a Scala 3 compiler plugin (locked scope, 2026-09-04 research) | A dotc `PluginPhase` runs after the frontend has already fixed the classpath and loaded dependency symbols — it physically cannot inject the Kotlin dep's TASTY at that point; a plugin would also drag `kotlin-metadata-jvm`/ASM into dotc and force a fragile per-binary-version dotc dependency | ✓ Good — `KettleDerivedJarTransform` + `dev.kettle.consumer` plugin proven end-to-end against real Arrow, both legs (Phase 23/24) |
| v1.2's extraction front-end reuses `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` unchanged, rather than building a parallel IR (locked scope, 2026-09-04) | The target-shape/erase decisions in the mapper are front-end-agnostic; reusing the pickler+backing cores meant only the extraction front-end (`kettle-metadata-frontend`) and delivery mechanism (`kettle-consumer`, Gradle transform) were genuinely new | ✓ Good — `src/main` in the three frozen modules byte-unchanged the whole milestone except one pre-blessed Phase-22 exception; a `DifferentialEquivalenceTest`-style harness proved structural equality against the IR-plugin oracle at every phase |
| v1.2 Phase 24's CPARITY-06 closed via "refuse more, ship less" while CVALID-01's core Arrow surface was required to clear in full, no exceptions | Distinguishing the milestone's falsifiable acceptance bar (Arrow, the real-world validation target) from the reach-as-allowed v1.1-fidelity layer let the milestone ship on schedule without softening its actual bar | ✓ Good — CVALID-01 exceeded its own bar (`-Ycheck:all` on both legs, not just the required one), while CPARITY-06's bounded refusals all matched pre-existing IR-path limits, introducing no new gap |
| `kettle-consumer-support` extracted BEFORE any sbt/Mill code was written (Phase 25, first phase of v1.3) | Prevents the exact anti-pattern v1.2 Phase 24 already found once (a denylist drifting between duplicated copies) — one shared module, never per-tool copies | ✓ Good — SHARE-01/02/03 Validated; confirmed by the milestone audit's integration check that no delivery-layer plugin reimplements classification/cache logic |
| sbt scope locked to 1.x only, NOT both 1.x and 2.x (Phase 26, TSPIKE-01) | A real measured probe confirmed sbt 1.x/2.x plugin artifacts are mutually incompatible (different Scala majors) — supporting both would mean two separate plugin builds for unproven demand | ✓ Good — kept Phase 27 tightly scoped; no user demand surfaced for sbt 2.x during the milestone |
| GAV-identical shadow-Maven-repo substitution mechanism rejected in favor of three separate tool-native overrides (Phase 26, TSPIKE-02) | A real scratch probe showed coursier's per-coordinate stickiness once warm-cached plus a hard checksum-mismatch failure — the shared mechanism would be fragile in exactly the case it exists to handle | ✓ Good — sbt (`managedClasspath`) and Mill (`compileClasspath`/`runClasspath`) each shipped independent, tool-native overrides without issue |
| scala-cli gets a documented, PROVEN manual redirect, not a native integration attempt (Phase 29, SCALACLI-01) | TSPIKE research established scala-cli has no post-resolution extension point at all — an architectural fact, not a gap closeable by more engineering; `SCALACLI-02` (a native wrapper) deferred to v2 pending demonstrated demand | ✓ Good — both `export --sbt`/`--mill` redirects measured working end-to-end against the real Phase 27/28 plugins, closing the loop honestly rather than leaving scala-cli users with silence |
| Frozen boundary widened to include `kettle-consumer`'s own `src/main` for the WHOLE of v1.3 (stricter than v1.2's one pre-blessed exception) | v1.3 is a delivery-only milestone — no Kotlin-fidelity work was in scope, so there was no reason to touch the engine at all | ✓ Good — byte-unchanged across all five phases, zero exceptions; five genuine engine gaps were found via `examples/consumer-showcase/` but correctly left untouched as out-of-milestone, tracked for v1.4 scoping instead |
| Scala 3.9.0 LTS matrix bump handled as v1.4 Phase 35 (a dedicated closing infra phase), not folded into an engine-fix phase and not deferred to v1.5 (user decision 2026-09-09, during Phase 30; 3.9.0 LTS shipped 2026-09-03, 6 days after the v1.4 roadmap was created) | Keeps each of the five engine-fix phases single-themed while still shipping v1.4 validated on the current LTS; the bump is a one-line `kettleScalaLatestVersion` change (VERSCFG-01) + a full both-legs re-gate + `tasty-core` check — discrete enough for its own phase, too cross-cutting to belong in a fix phase | — pending (Phase 35; `3.8.4 → 3.9.x` latest leg, `3.3.8` LTS floor unchanged, SCALA39-01/02) |

---
*Last updated: 2026-09-09 — Phase 30 closed (Corrupted Classfile fixed, CORRUPT-01/02 Validated); Phase 35
(Scala 3.9 LTS matrix bump) added as a dedicated v1.4 closing phase by user decision — milestone now 6 phases
(30-35), 13 requirements*
