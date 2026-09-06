---
gsd_state_version: 1.0
milestone: v1.2
milestone_name: Consumer-Side TASTY Generation
status: >-
  **v1.2 "Consumer-Side TASTY Generation" MILESTONE COMPLETE — Phase 24 CLOSED, 7/7 plans. 22/22
  requirements Validated, 0 Pending.** 24-07 (this plan) ran the both-legs falsifiable gate and ticked
  CPARITY-06/CVALID-01/CVALID-02 — the milestone's last three requirements. Full downstream gate green
  on Scala 3.3.8 (`BUILD SUCCESSFUL in 8m 4s`) then 3.8.4 (`BUILD SUCCESSFUL in 4s`), strictly
  sequential: 1492 tests / 0 failures / 0 errors, 8 modules, byte-identical both legs (up from Phase
  23's 1415). All three purity guards green; the 5-class differential-equivalence suite (19 tests)
  green both legs; the 16-class `--rerun` regression guard over every Phase-24 test class green both
  legs; both showcases rebuilt + executed both legs, output byte-identical (module one expected JVM
  identity-hashcode literal). **CVALID-01**: the real published `io.arrow-kt:arrow-core-jvm:2.2.3` jar
  (Arrow's own build grep-asserted free of `dev.kettle`) produces a derived jar a real Scala 3 consumer
  compiles `-Werror` and executes on BOTH legs, headless (`ArrowConsumerProofTest`) AND end-to-end via
  the real `dev.kettle.consumer` Gradle plugin (`ArrowTransformAcceptanceTest`), `-Ycheck:all` PASSED on
  BOTH legs. **CVALID-02**: a REAL second kotlinc major (1.9.25 vs the pinned 2.4.0) both derive with
  zero diagnostics/skips and execute `2|2|7|A3|By` on both legs, `-Ycheck:all` green on the
  kotlinc-1.9.25 TASTY on both legs. **CPARITY-06**: "refuse more, ship less" pre-blessed close — all
  10 v1.1 construct groups SHIPPED a slice both legs, 1 LOCATED SKIP (generic-outer inner class), a
  bounded set of REFUSED cases all matching the pre-existing IR-plugin path's own limits
  (`24-REACH-LEDGER.md`). The `MetadataTypeMapper.classifierRef` dot-vs-`$` gap CLOSED (24-01);
  EXTRACT-02's `PermittedSubclasses` STILL-DEFERRED with a measured reason (real Arrow is Java 8
  bytecode — no attribute exists; nothing in scope forces it). **NO pre-blessed pickler-boundary
  exception this phase** — `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`/
  `kettle-compiler-plugin` `src/main` ALL byte-unchanged the whole phase; all new production code is
  `kettle-metadata-frontend/src/main` (4 files) + `kettle-gradle-plugin/src/main` (2 files), both
  in-scope. `.planning/REQUIREMENTS.md` / `.planning/ROADMAP.md` hand-edited and hand-verified line by
  line; `.planning/FEATURE-PARITY.md` gained a `## Consumer-Side (v1.2)` section. `gsd-tools` was NOT
  used for these bookkeeping edits — every edit in REQUIREMENTS.md/ROADMAP.md/STATE.md this plan is a
  direct hand edit, diffed line-by-line before commit (the tracked v1.2-phase-close corruption pattern
  was avoided by never invoking the corrupting subcommands). See `24-GATE-EVIDENCE.md` +
  `24-07-SUMMARY.md` for full detail. **v1.2 is ready for `/gsd:audit-milestone`.**

  **Phase 24 plan history (24-01..24-06).** 24-06: CPARITY-06's
  M batch ("refuse more, ship less" boundary), proven. Inner classes execute rung-3 on BOTH Scala 3
  legs from the plain `reachFixture` jar (`InnerAndValue.kt` added): `new Outer.Inner(o, 5).describe()`
  = `"x:5"` (reads BOTH outer + inner state — the folded `$outer` param, Option B), identity control
  `"a:1|b:2"`. This is the FIRST fixture exercise of `MetadataClassExtractor.OUTER_BASE_NAME` /
  `isOuterGeneric` ("fully general but UNTESTED" per its own KDoc since Phase 20) —
  `InnerClassDifferentialTest` proves the metadata front-end's `$outer` synthesis produces a normalized
  `KModule` byte-identical to the Phase-13 IR oracle for `Outer.Inner`, ZERO front-end logic change.
  Inner class of a generic outer (`GenericOuter.View`, `isOuterGeneric`) is a LOCATED SKIP both legs
  (frozen mapper `INNER_CLASS` diagnostic, Java-interop fallback), matching the IR path. The
  `@JvmInline value class` top-level-`fun` slice SHIPS both legs: `render(mint(42L))` = `"user-42"`,
  `slugify("Hello")` = `"hello"`, `twice(21)` = `42` (`kotlin.UInt` rides the same erase+mangle) — the
  metadata front-end already populates `isValueClass`/`valueClassUnderlying`, zero mapper/emitter
  spec-population. Every deeper value-class shape REFUSED with the located `FUTURE-05` diagnostic
  (`idCount(List<UserId>)`); `class AppliedIntRepo : GRepo<Int>` REFUSED loudly (`APPLIEDtpt`/162
  `scala.MatchError: 162`), asserted NOT fixed (the plan's literal `Wrapper : Comparable<Wrapper>`
  can't repro it — `kotlin/Comparable` is a builtin dropped by the supertype partition — so a user
  generic interface was substituted). `24-REACH-LEDGER.md` written: all 10 v1.1 construct groups have a
  shipped slice; 1 LOCATED SKIP; a bounded set of IR-path-matching refusals; the `classifierRef` gap
  CLOSED (24-01); EXTRACT-02 `PermittedSubclasses` still-deferred with the measured reason (real Arrow
  is Java 8 — no attribute exists; nothing in scope forces it). The nested-plain-class `val`-accessor
  gap (24-04/24-05): assessed — NOT a front-end population gap, it's a frozen shared-mapper/emitter
  nested-class accessor-name choice (`name()` vs `getName()`); recorded as a located, narrow
  v1.1-boundary limitation — no construct verdict depends on it. **Production code: one 2-line
  `kettle-metadata-frontend/src/main` fix** — the value-class/annotation-class declaration skip is now
  LOCATED at its own `SourceFile` (was the last unlocated front-end diagnostic; "never a silent gap");
  no `$outer` logic touched. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`
  `src/main` byte-unchanged. Full `:kettle-compiler-plugin:test` green (8m 33s, 0 failures — the whole
  differential suite unregressed). `requirements: []` — CPARITY-06 ticked only in 24-07 (above).

  24-05: CPARITY-06's XS-S
  v1.1 fidelity-reach batch, proven. One plain-kotlinc `reachFixture` jar (`kettle.reach.*`, no
  `dev.kettle`) carries nullable types / nullable-primitive boxing, class-member operators, delegated &
  mutable properties, companion factories, default arguments, monomorphic typealias (incl.
  alias-to-nested-type `LeafAlias = Tree.Leaf`, routed through 24-01's `classifierRef` fix), interface
  delegation. `FidelityReachProofTest` (19 rung-3 tests, real `kettle-consumer` `DerivedJarAssembler`):
  all 8 v1.1 constructs SHIPPED executing concrete values on Scala 3.3.8 AND 3.8.4; generic-supertype
  delegation (`IntRepo : GRepo<Int> by g`) REFUSED (`APPLIEDtpt`/162 `scala.MatchError: 162`); two
  default-argument call shapes REFUSED as located gaps matching the IR path's own v1.1 scoping
  (companion-`apply` `Prefs(fontSize = 20)`; arbitrary-subset / nested-class `DefaultsOuter.Nested`
  omission). `FidelityReachDifferentialTest`: IR-oracle vs metadata-front-end normalized-`KModule`
  equality over the whole fixture, green from construct one. **ZERO production code** — the metadata
  front-end already emits a normalized `KModule` byte-identical to the IR oracle for every reach
  construct and the shipped mapper/emitter runtime-backing logic fires from it unchanged; no
  `kettle-metadata-frontend/src/main` spec-population was needed. The 24-04 nested-plain-class
  `val`-accessor gap (`v()` vs kotlinc `getV()`) confirmed to touch `Tree.Leaf` / `DefaultsOuter.Nested`
  (proofs exercise those structurally, not via field reads) — still open for 24-06 / the ledger.
  `requirements: []` — no tick this plan (only 24-07 ticks CPARITY-06). `kettle-model`/`kettle-mapper`/
  `kettle-tasty-emitter`/`kettle-consumer`/`kettle-metadata-frontend` `src/main` byte-unchanged.

  24-04: CVALID-02's version-skew
  slice, proven. One small `kettle.skew.*` fixture (a `Pair2` data class, a `Season` enum, a
  `Box<out T>` generic, a nested sealed `Node` hierarchy) is compiled to a jar TWICE — by the pinned
  Kotlin Gradle Plugin kotlinc 2.4.0 (`@Metadata mv=[2,4,0]`) and by a GENUINELY DIFFERENT real
  kotlinc, 1.9.25, invoked as `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` via a Gradle `JavaExec`
  (`mv=[1,9,0]`, `-no-stdlib` + an explicit `kotlin-stdlib:1.9.25` on `-classpath`, `-jvm-target 1.8`,
  `-language/-api-version 1.9`, 180s timeout). `SkewFixtureHygieneTest` grep-proves both jars
  plain/unsigned/single-release with no `dev.kettle`, and that the two `@Metadata mv` arrays on `Pair2`
  genuinely differ (`[2,4,0]` vs `[1,9,0]`, both `<=` the `[2,4,0]` reader ceiling).
  `VersionSkewConsumerProofTest` drives BOTH jars through the real `kettle-consumer` `DerivedJarAssembler`:
  each is asserted CONSUMED CORRECTLY *or* CLEANLY SKIPPED-WITH-DIAGNOSTIC (located + Java-interop
  fallback) — both derived with ZERO front-end diagnostics / ZERO runtime-backing skips and a real
  Scala 3 consumer of `Pair2`/`Season`/`Box`/`Node` compiles `-Werror` and EXECUTES `2|2|7|A3|By` on
  Scala 3.3.8 AND 3.8.4; `-Ycheck:all` on the `kt19` (`mv=[1,9,0]`) generated TASTY green on both legs.
  The real second-kotlinc route was used — the synthetic `-Xmetadata-version` fallback
  (`MetadataVersionGroundTruthTest`, permanent, still green) was NOT needed and NOT silently
  substituted. `Node.A/B` are nested data classes so the sealed match uses proven pattern extraction; a
  plain nested-class `val` accessor (`Node$A.n()` vs `getN()`) surfaced as a CPARITY-06 fidelity-reach
  gap, orthogonal to the metadata-version skew and identical on both majors — noted for 24-05/24-06.
  `requirements: []` — no tick this plan (only 24-07 ticks CVALID-01/02/CPARITY-06).
  `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`/`kettle-metadata-frontend`
  `src/main` byte-unchanged.
stopped_at: Completed 24-07-PLAN.md — Phase 24 CLOSED, v1.2 milestone COMPLETE (22/22 Validated)
last_updated: "2026-09-06T21:10:00Z"
last_activity: 2026-09-06 — 24-07 committed (24-GATE-EVIDENCE.md + FEATURE-PARITY.md Consumer-Side section + REQUIREMENTS.md ticks + ROADMAP.md close, 4 commits); both-legs gate green (1492/0/0); CPARITY-06/CVALID-01/CVALID-02 Validated; v1.2 ready for /gsd:audit-milestone
progress:
  total_phases: 6
  completed_phases: 6
  total_plans: 36
  completed_plans: 36
---

# Project State

## Project Reference

See: `.planning/PROJECT.md` (updated 2026-09-04 — v1.1 shipped; v1.2 "Consumer-Side TASTY Generation" started).

**Core value:** A Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac`
resolves and typechecks it directly from the generated TASTY — extension methods, data classes, sealed class
hierarchies, `Mirror` derivation, and context parameters behave as native Scala 3 constructs, no Java-interop
fallback needed. **Validated in v1.0; deepened in v1.1** — default arguments, value classes, unsigned
primitives, generic-constructor inference, typealiases, interface delegation, and inner classes now hold the
same bar, confirmed on both Scala 3 matrix legs. **v1.2 extends this to already-published, plain Kotlin jars
whose authors never ran Kettle** — a third TASTY-generation path alongside the shipped compiler-plugin path.

**Current focus:** v1.2 "Consumer-Side TASTY Generation" — **roadmap created 2026-09-04**, 6 phases:
(19) measurement-first feasibility spike (both foundation blockers + five prerequisites + a written
go/adjust-scope verdict, near-zero production code — the v1.1 Phase-11 Row-27 spike analogue) →
(20) core v1.0 surface parity from a plain jar + the `kettle-metadata-frontend` module + classpath classifier
resolver + the differential test harness →
(21) data/enum/sealed + the derived-jar assembler (the riskiest new integration point, pulled early) →
(22) extensions / context params / `Mirror` / metadata-version-skew + signed/MRJAR jar hygiene →
(23) Gradle artifact-transform delivery + per-version caching →
(24) Arrow-as-a-plain-published-jar validation + the v1.1 fidelity reach ("refuse more, ship less"
pre-blessed for CPARITY-06). Next: `/gsd:plan-phase 19`.

## Current Position

Phase: 24 (Arrow Plain-Jar Validation + v1.1 Fidelity Reach) — **CLOSED, 7/7 plans. v1.2 MILESTONE
COMPLETE, 22/22 requirements Validated.** Ready for `/gsd:audit-milestone`.

24-07 done (`6d34577`/`dca970e`/`ff197cf`/`a4e95da` — the both-legs closing gate + the ONLY requirement
tick of this phase: CPARITY-06, CVALID-01, CVALID-02 all Validated. See the dedicated
"### Phase 24 close (24-07)" section below for full detail — gate results, the three ticks with
pre-tick proof, CVALID-01/02 evidence (both headless + end-to-end), the CPARITY-06 ship/skip summary,
the boundary proof, and the bookkeeping-tooling record.

24-06 done (`1dd4104`/`824dc68` — CPARITY-06's M batch, the "refuse more, ship less" boundary.
`InnerAndValue.kt` added to `reachFixture`. **Inner classes SHIP rung-3 both legs:** `val o = new
Outer("x"); new Outer.Inner(o, 5).describe()` = `"x:5"` (folded `$outer` param, Option B, reads BOTH
outer `tag` + inner `n`); identity control `new Outer.Inner(a,1)` / `(b,2)` → `"a:1|b:2"`.
`InnerClassConsumerProofTest` + `InnerClassDifferentialTest` — the FIRST fixture exercise of
`MetadataClassExtractor.OUTER_BASE_NAME` / `isOuterGeneric` ("fully general but UNTESTED" per its own
KDoc since Phase 20): the metadata front-end's `$outer` synthesis produces a normalized `KModule`
byte-identical to the Phase-13 IR oracle for `Outer.Inner`, ZERO front-end logic change. **Inner class
of a generic outer (`GenericOuter.View`, `isOuterGeneric`): LOCATED SKIP** both legs — frozen mapper
`INNER_CLASS` diagnostic (`kettle.reach.View: "...captures the outer's type parameters..." [at
InnerAndValue.kt]`), `GenericOuter$View.class` Java-interop fallback; matches the IR path (both carry
`isOuterGeneric=true`). **`@JvmInline value class` top-level-`fun` slice SHIPS both legs**
(`ValueClassConsumerProofTest`): `render(mint(42L))` = `"user-42"` (value class over `Long`),
`slugify("Hello")` = `"hello"` (over `String`), `twice(21)` = `42` (`kotlin.UInt` rides the same
erase+mangle, RAW round-trip only) — the metadata front-end already populates
`isValueClass`/`valueClassUnderlying`, ZERO mapper/emitter spec-population. **Every deeper value-class
shape REFUSED with the located `FUTURE-05` diagnostic** (`idCount(List<UserId>)` — generic position).
**`class AppliedIntRepo(private val n: Int) : GRepo<Int>` REFUSED loudly** (`APPLIEDtpt`/162
`scala.MatchError: 162`), asserted NOT fixed (ROADMAP v1.2 cross-cutting rule) — DEVIATION: the plan's
literal `class Wrapper : Comparable<Wrapper>` can't repro the gap on the metadata path (`kotlin/Comparable`
is a compiler built-in with no `.class`, dropped by the supertype partition → `Wrapper` maps as a plain
class), so a user generic interface (`GRepo<T>`) was substituted. **`24-REACH-LEDGER.md` written** — the
full per-construct CPARITY-06 record: all 10 v1.1 construct groups have a shipped slice; 1 LOCATED SKIP;
a bounded set of IR-path-matching refusals (generic typealias, generic-supertype/applied-parent, two
default-arg call shapes, all deeper value-class shapes); the `classifierRef` gap CLOSED (24-01);
EXTRACT-02 `PermittedSubclasses` still-deferred with the measured reason (real published Arrow is Java 8
bytecode → no attribute exists; the Phase-21 consumer-path sealed fixture has no `object` subclass;
nothing in scope forces it — do NOT build a bespoke jvm-21-sealed-`object` fixture). **Nested-plain-class
`val`-accessor gap (24-04/24-05):** assessed (24-06 owns the inner/nested paths) — NOT a
`kettle-metadata-frontend` population gap (the front-end extracts the property faithfully); `name()` vs
kotlinc `getName()` is a FROZEN shared-mapper/emitter nested-class accessor-name choice. Recorded as a
located, narrow v1.1-boundary limitation; every affected construct ships its verdict via method calls /
structural use, never a nested `val` read — no verdict depends on it; closing it is a v1.3 shared-mapper
change. **Production code: ONE 2-line `kettle-metadata-frontend/src/main` fix** — the
value-class/annotation-class declaration skip is now LOCATED at its own `SourceFile` (`location` computed
before the out-of-scope guard; it was the last unlocated front-end diagnostic — "never a silent/unlocated
gap"); no `$outer` logic touched; `MetadataClassExtractor` KDoc updated (Plan 24-06 discharged the "Phase
21+ owns exercising it" note). `FidelityReachDifferentialTest` (24-05's, extended per the plan) now
tolerates the now-located value-class-decl skip as benign (the IR path's own value-class early-return
emits nothing). Full `:kettle-compiler-plugin:test` green (BUILD SUCCESSFUL in 8m 33s, 0 failures — the
whole differential suite unregressed); `ArrowConsumerProofTest` green on 3.3.8 (the locate fix does not
touch Arrow's required `Either.kt`/`Option.kt`/`Ior.kt` surface); `checkFrontendPurity`/`checkModelPurity`
green. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer` `src/main` byte-unchanged.
`requirements: []` — REQUIREMENTS.md untouched (CPARITY-06 ticks only in 24-07). See `24-06-SUMMARY.md`
+ `24-REACH-LEDGER.md`.

24-05 done (`a9d7baa`/`e22c8f5`/`3f03fa2` — CPARITY-06's XS-S v1.1 fidelity-reach batch. One plain-kotlinc
`reachFixture` jar (`kettle.reach.*`, no `dev.kettle`) carries nullable types / nullable-primitive boxing,
class-member operators, delegated & mutable properties, companion factories, default arguments, monomorphic
typealias (incl. alias-to-nested-type `LeafAlias = Tree.Leaf`, routed through 24-01's `classifierRef` fix),
interface delegation. `FidelityReachProofTest` (19 rung-3 tests, real `kettle-consumer` `DerivedJarAssembler`):
all 8 v1.1 constructs SHIPPED executing concrete values on Scala 3.3.8 AND 3.8.4 — `NullableHolder` → 3,
`firstNonBlank` → "y", `Vec + Vec` → 3, `Config` getter/setter → "L1|9", `Widget(5).id + Widget.blank().id`
→ 5, `new Prefs()`/`new Prefs("light")`/`new Prefs("light",20)` → "dark/14/false|light/14/false|light/20/false",
`Prefs.copy(theme=)` + `.copy(fontSize=,compact=)` → "light/14/false|dark/99/true", `greet("K")` +
`greet("K", loud=true)` → "Hello, K|HELLO, K", `Name`/`greetByName` → 4, `LeafAlias` pattern-match → 21,
`CachingRepo(...).get("hello")` → 5 (zero front-end code, one benign located `MemberKind.DELEGATION` drop).
REFUSED (located, not fixed): generic-supertype delegation `IntRepo : GRepo<Int> by g` (`APPLIEDtpt`/162,
`scala.MatchError: 162`); companion-`apply` arbitrary-subset `Prefs(fontSize = 20)` (14-DEFARG-VERDICT.md
`<init>`-only + v2+ default-getters); nested-class default-arg `DefaultsOuter.Nested` (v1.1 nested-class
scoping — full-arity ships, omitting call fails loudly). `FidelityReachDifferentialTest`: IR-oracle vs
metadata-front-end normalized-`KModule` equality over the whole fixture, per-construct + clean-fixture +
falsifiability, green from construct one. **ZERO production code** — no `kettle-metadata-frontend/src/main`
spec-population was needed; `mapperUnsupported`/`runtimeBacking.skipped` empty. 3 deviations, all
test/fixture-scope (Rule 1/3): default-arg consumer call shapes tracked to Kettle's shipped default-omission
set; nested-class refusal proven by loud consumer failure (mapper frozen, emits no diagnostic); nested proof
avoids the 24-04 `val`-accessor gap. That gap (`v()` vs kotlinc `getV()`) confirmed to touch `Tree.Leaf` /
`DefaultsOuter.Nested` but changed no verdict — still open for 24-06 / `24-REACH-LEDGER.md`. `requirements: []`.
`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`/`kettle-metadata-frontend` `src/main`
byte-unchanged. See `24-05-SUMMARY.md`.

24-04 done (`2481220`/`8f23ee8` — CVALID-02's version-skew slice. One `kettle.skew.*` fixture (`Pair2`
data class, `Season` enum, `Box<out T>` generic, nested sealed `Node` hierarchy) compiled to a jar
TWICE: the pinned KGP kotlinc 2.4.0 (`skewFixtureJar`, `@Metadata mv=[2,4,0]`) and a REAL kotlinc
1.9.25 via `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` in a Gradle `JavaExec` (`skewFixtureKt19Jar`,
`mv=[1,9,0]`, `-no-stdlib` + explicit `kotlin-stdlib:1.9.25` `-classpath`, `-jvm-target 1.8`,
`-language/-api-version 1.9`, 180s timeout). `SkewFixtureHygieneTest`: both jars plain/unsigned/
single-release, no `dev.kettle`, and the two `Pair2` `@Metadata mv` arrays genuinely differ
(`[2,4,0]` vs `[1,9,0]`). `VersionSkewConsumerProofTest`: BOTH jars through the real `DerivedJarAssembler`
— each asserted CONSUMED CORRECTLY *or* CLEANLY SKIPPED-WITH-DIAGNOSTIC (located + Java-interop
fallback); both derived with ZERO diagnostics / ZERO skips and a real Scala 3 consumer of
`Pair2`/`Season`/`Box`/`Node` compiles `-Werror` and EXECUTES `2|2|7|A3|By` on Scala 3.3.8 AND 3.8.4;
`-Ycheck:all` on the `kt19` (`mv=[1,9,0]`) TASTY green both legs. Real second-kotlinc route USED — the
synthetic `-Xmetadata-version` fallback (`MetadataVersionGroundTruthTest`, permanent, re-run green) was
NOT needed / NOT silently substituted. `Node.A/B` are nested data classes (sealed match uses proven
pattern extraction); a plain nested-class `val` accessor (`Node$A.n()` vs kotlinc `getN()`) surfaced as
a CPARITY-06 fidelity-reach gap — orthogonal to the metadata skew, identical on both majors, noted for
24-05/24-06. `requirements: []`. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`/
`kettle-metadata-frontend` `src/main` byte-unchanged. See `24-04-SUMMARY.md`.

24-03 done (`8e67697`/`02218db` — the Kotlin-runtime-jar denylist in `KettleDerivedJarTransform`
(`isKotlinRuntimeJar`, companion-object + unit-testable: filename-prefix OR `Kotlin-Runtime-Component:`
manifest line OR `META-INF/kotlin-stdlib*.kotlin_module` entry — ANY one signal), `StdlibPassThroughTest`
(each signal tripped independently on hand-built jars, negative control for real-shaped Arrow/Scala names,
and the load-bearing nested-`GradleRunner` proof: real `kotlin-stdlib` on `implementation`, `:compileScala`
still SUCCESS, SHA-256 byte-identity vs a dedicated `kotlinStdlibProbe` resolve), and
`ArrowTransformAcceptanceTest` — ONE full `dev.kettle.consumer` nested-`GradleRunner` build against real
`io.arrow-kt:arrow-core:2.2.3` + the `arrowGlueFixture` glue: `:compileScala` SUCCESS, real JVM executes
`Either`/`Option`/`Ior`/`Either.swap()`/variance, TASTY attribute on the substituted `arrow-core-jvm` jar,
GREEN on both legs. Arrow sibling jars (`arrow-atomic`/`-annotations`/`-exception-utils`) DERIVE harmlessly
(build green either way). THREE `kettle-gradle-plugin/src/main` deviations, all in scope and necessary:
(1) the transform threads an always-on `kotlin-stdlib` classifier-resolution root — `@InputArtifactDependencies`
carries only compile-scope transitive deps, and Arrow declares `kotlin-stdlib` as an `implementation` dep, so
arrow-core's derived package facades (which reference `kotlin.jvm.functions.FunctionN`) mapped against an
incomplete classpath; (2) `KettleConsumerGradlePlugin` exposes `KETTLE_KOTLIN_VERSION` from the version
resource to pin that stdlib; (3) `kettle-metadata-frontend` added to the test-repo publish list so the
out-of-process `ConsumerMain` resolves 24-02's local/anonymous-class-skip fix instead of a stale jar. The
nested consumer also declares `kotlin-stdlib:2.4.0` explicitly (Arrow's `implementation` scope leaves it off
the consumer's own compileClasspath, but scalac needs the real `kotlin.jvm.functions.FunctionN` as Java
interop). `requirements: []`. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`
`src/main` byte-unchanged (verified before every commit). See `24-03-SUMMARY.md`.

24-02 done
(`fa0f0ee`/`9ec7d0a`/`a205c3a` — `arrowCoreProbe` + `arrowGlueFixture` fixture, the multi-jar
`ConsumerJarOracle.assertRoundTripsAgainst` path, and `ArrowConsumerProofTest`: the real published
`arrow-core-jvm-2.2.3.jar` through the real `DerivedJarAssembler` compiles `-Werror` + `-Ycheck:all`
and EXECUTES `Either`/`Option`/`Ior`/extension-function/generics-with-variance on BOTH matrix legs,
8/8 tests green each leg — CVALID-01's core surface cleared via the headless path. Four genuine
`kettle-metadata-frontend/src/main`-only bug fixes along the way (local-class crash,
`kotlin/FunctionN`+`kotlin.collections` builtin-classifier gaps, a JDK-classpath resolution fallback,
a generic-typealias type-parameter-scope fix); a measured, honestly-documented milestone finding that
the WHOLE real Arrow jar still carries 40 diagnostics/30 skips OUTSIDE the required surface (Raise-DSL
delegation owned by 24-05, value classes pre-blessed by CPARITY-06, a frozen `kettle-tasty-emitter`
overload-disambiguation limit) — zero touch Either/Option/Ior, precisely asserted, not exhaustively
allowlisted. `requirements: []`. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`
`src/main` byte-unchanged. Next: 24-03 (kotlin-stdlib denylist in `KettleDerivedJarTransform` + one
full `dev.kettle.consumer` end-to-end Arrow run, both legs). See `24-02-SUMMARY.md`.

24-01 done (`1048a11`/`5f39540`/`a810835` — the `MetadataTypeMapper.classifierRef` dot-vs-`$` fix + its
nested-classifier differential proof + the `-Ycheck:all` Wave-0 probe, all three tasks green, zero
deviations, `requirements: []`). See `24-01-SUMMARY.md`.

Phase 23 (Gradle Artifact-Transform Delivery + Caching) — **CLOSED, 5/5 plans. DELIVER-01/02/03
Validated.** 23-01
built the `dev.kettle.consumer` plugin + `KettleDerivedJarTransform` + the publishing-chain fix + the
`KettleConsumerSampleProject` fixture + a green combined `scala`-plugin/transform sanity probe. 23-02
proved DELIVER-01 + ROADMAP criterion 4 end-to-end: `ConsumerTransformAcceptanceTest` (real nested
`GradleRunner` `compileScala` + real JVM execution to `8` + `TASTY`-attribute check on the resolved
`runtimeClasspath` derived jar, GREEN on both legs) and `ConsumerTransformSubstitutionControlTest` (the
substitution-not-prepend negative control). 23-03 proved DELIVER-02's cache-key mechanics:
`ConsumerTransformCachingTest` (4 `@Test` methods, all green), each an isolated-Gradle-user-home
(`GradleRunner.withTestKitDir`) build — second-consecutive-build no-op (`:compileScala` `UP_TO_DATE`,
zero `"Kettle: derived"` markers), unrelated-source-touch no-op (`SUCCESS`, zero markers), a
byte-different fixture-jar copy is a content-hash cache MISS (marker `>= 1`, shared user home), and a
`scalaVersion` `@Input` bump (3.3.8 vs 3.8.4) on an identical jar is a cache MISS on BOTH builds. 23-04
enforced DELIVER-03 with an automated gate: `checkConsumerPurity` on `kettle-consumer/build.gradle.kts`
(the `checkModelPurity`/`checkFrontendPurity` four-classpath filename-scan idiom, denylist keyed on real
Gradle 9.6.1 API jar names), wired into `:kettle-consumer:check`, green today; plus
`ConsumerTransformVerificationTest` — a nested `GradleRunner` `compileScala` build with
`gradle/verification-metadata.xml` present (pinning ONLY the original fixture jar, `com.example` un-trusted)
SUCCEEDS, so the Kettle-transformed derived jar needs no verification entry of its own (23-RESEARCH.md Q5,
now a permanent guard; mutation-verified). Phase 22
(Extensions / Context Params / Mirror / Version-Skew Policy) CLOSED, 7/7 plans complete, both-legs gate
green. Phase 21 (Data / Enum / Sealed + Derived-Jar Assembly) CLOSED, 6/6 plans complete, both-legs gate
green. Phase 20 (Core v1.0 Surface Parity from a Plain Jar) CLOSED, 7/7 plans complete, both-legs gate
green. Phase 19 (Consumer-Side Feasibility Spike) CLOSED, 4/4 plans complete, GO verdict.
Next: 23-05 (the both-legs phase gate, `23-GATE-EVIDENCE.md`, and the DELIVER-01/02/03 requirement ticks).

23-04 done (`10584be`/`c39a710` — DELIVER-03 `checkConsumerPurity` gate + the dependency-verification
regression guard, TWO deviations both test/build-script scope, zero `src/main` code. NEW `checkConsumerPurity`
in `kettle-consumer/build.gradle.kts`: scans `compileClasspath`+`runtimeClasspath`+`testCompileClasspath`+
`testRuntimeClasspath` artifact filenames against `forbiddenConsumerArtifacts = [gradle-api-, gradle-test-kit-,
gradle-installation-beacon-, gradle-core-api-, gradle-base-services-]`, throws
`GradleException("DELIVER-03 violation: ...")` on any hit, `tasks.named("check") { dependsOn(...) }`. First
three substrings CONFIRMED (2026-09-06, via an `--init-script` probe on `:kettle-gradle-plugin`) to match
the real Gradle 9.6.1 API jars `gradle-api-9.6.1.jar` / `gradle-test-kit-9.6.1.jar` /
`gradle-installation-beacon-9.6.1.jar`; last two defensive. `:kettle-consumer:checkConsumerPurity` GREEN
(zero `org.gradle` artifacts resolved). NEW `ConsumerTransformVerificationTest` (`kettle-gradle-plugin/
src/test`, one `@Test`): `KettleConsumerSampleProject.write` → real SHA-256 of `libs/kettle-dataenum-fixture-1.0.jar`
→ write `gradle/verification-metadata.xml` (`verify-metadata=true`, `verify-signatures=false`, one
`<trust group="(?!com[.]example).*" regex="true"/>`, one `<sha256>` on the original fixture jar) →
`GradleRunner compileScala --stacktrace` → assert `:compileScala` SUCCESS. The derived jar
(`kettle-dataenum-fixture-1.0-kettle-derived.jar`, also `com.example`, deliberately un-trusted) is never
named — its absence is the invariant. Mutation check (recorded, not committed): a bogus all-zeros pinned
checksum fails the build with `One artifact failed verification: kettle-dataenum-fixture-1.0.jar
(com.example:kettle-dataenum-fixture:1.0) from repository flatDir` — proving verification IS active on the
flatDir fixture, the pin IS exercised, and only the ORIGINAL artifact is ever named
(`Cannot fingerprint input file property 'inputArtifactDependencies'` — verification fires as the transform
reads its `@InputArtifact`, before it writes output). DEVIATIONS: (1) [Rule 1] dropped the plan's proposed
`"org.gradle"` denylist entry — no Gradle jar FILENAME contains that substring (group is `org.gradle`, jars
are `gradle-*.jar`), so it is a rule that can never fire; replaced with `gradle-test-kit-` /
`gradle-installation-beacon-`. (2) [Rule 3] the verification XML uses a negative-lookahead trust regex
instead of 23-RESEARCH.md Q5's empty "verify everything" components list (which was designed to FAIL so the
research could observe which artifacts appear) — a regression guard needs the build to SUCCEED.
`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer` `src/main` `git status --porcelain`
EMPTY (only `kettle-consumer/build.gradle.kts`, a build script, changed). `requirements: []` —
`.planning/REQUIREMENTS.md` untouched (DELIVER-01/02/03 tick only in 23-05). See
`.planning/phases/23-gradle-artifact-transform-delivery-caching/23-04-SUMMARY.md`.

23-03 done (`4b8d32a`/`0963b53` — DELIVER-02 caching/incremental proofs, zero deviations, zero production
code. NEW `ConsumerTransformCachingTest` (`kettle-gradle-plugin/src/test`, 4 `@Test` methods): a private
`runner(projectDir, gradleUserHome, vararg args)` helper = `GradleRunner.create().withProjectDir(...)
.withTestKitDir(gradleUserHome).withArguments(*args, "--stacktrace").forwardOutput()` — a FRESH `@TempDir`
Gradle user home per scenario so the real global `~/.gradle/caches/<v>/transforms/` can't mask a broken
cache key; `markerCount(output) = output.split("Kettle: derived").size - 1` over `BuildResult.output`
(ConsumerMain's own println, no transform code change). (1) second consecutive `compileScala` build:
`:compileScala` `UP_TO_DATE`, marker count `0`. (2) after writing a new `Unrelated.scala` into the
consumer source tree: `:compileScala` `SUCCESS`, marker count `0` (jar `@InputArtifact` unchanged). (3)
build project A (original fixture jar, marker `1`) then project B against `bumpedCopyOf(...)` — the same
jar + one extra `META-INF/kettle-bump-marker.txt` entry appended via `FileSystems.newFileSystem("jar:" +
dest.toUri())`, same `Money` class, different content hash — SHARING project A's isolated Gradle user
home: project B `:compileScala` `SUCCESS`, marker `>= 1` (content-hash cache MISS). (4) two fresh project
dirs at the IDENTICAL fixture jar, written `scalaVersion = "3.3.8"` vs `"3.8.4"`, SHARING one isolated
Gradle user home: BOTH `:compileScala` `SUCCESS`, BOTH marker `>= 1` (the `scalaVersion` `@Input` param is
a real cache-key axis; a broken key would show `0` on the second). Full 4-method run
`BUILD SUCCESSFUL in 5m 33s` (each isolated user home re-downloads the Scala toolchain). Evidence phrased
as transform-cache invalidation, NOT a Zinc per-file-granularity claim (deliberately not measured this
phase). `git status --porcelain` on `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`
`src/main` EMPTY before both commits. `requirements: []` — `.planning/REQUIREMENTS.md` untouched
(DELIVER-01/02/03 tick only in 23-05). See
`.planning/phases/23-gradle-artifact-transform-delivery-caching/23-03-SUMMARY.md`.

23-02 done (`a499b61`/`db3fa8c` — DELIVER-01 + ROADMAP success criterion 4's full acceptance, both matrix
legs, zero deviations, zero production code. NEW `ConsumerTransformAcceptanceTest` (`kettle-gradle-plugin/
src/test`, one `@Test`): `KettleConsumerSampleProject.write(projectDir)` → `GradleRunner` runs
`compileScala kettleResolveRuntimeClasspath --stacktrace` → asserts `:compileScala` SUCCESS, EXACTLY ONE
`*-kettle-derived.jar` on the copied-out `runtimeClasspath` (substitution, one entry per dependency, not a
prepend), that jar's `kettle/dataenum/Money.class` bytes contain `"TASTY"` (ISO-8859-1 scan, the
`KettleGradlePluginFunctionalTest` idiom), and `ScalaOracle.invokeObjectMethod(listOf(scalaClassesDir,
derivedJar, kotlinStdlibJar), "kettle.consumer.transform.TransformConsumer", "run")` returns `8`
(`Money(5,"USD").copy(amount = 8)` pattern-matched back). GREEN on `-PscalaTestVersion=3.3.8`
(`BUILD SUCCESSFUL in 43s`) THEN `-PscalaTestVersion=3.8.4` (`BUILD SUCCESSFUL in 24s`), run as two
strictly-sequential invocations. `KettleConsumerSampleProject.scalaClassesDir`'s hardcoded
`build/classes/scala/main` matched the real `compileScala` output dir on Gradle 9.6.1 — no helper fix
needed. NEW `ConsumerTransformSubstitutionControlTest` (one `@Test`, single leg — a mechanism check):
`KettleConsumerSampleProject.write(projectDir, overrideRuntimeClasspathAttribute = true)` makes the
generated build script re-request `dev.kettle.derived = false` on `runtimeClasspath` AFTER the plugin's
`apply()` requested `true` (last write on the same Configuration wins); `GradleRunner` runs
`kettleResolveRuntimeClasspath --stacktrace` (compileScala NOT asserted — the override only touches
runtimeClasspath); asserts the fixture dependency resolves to `kettle-dataenum-fixture-1.0.jar` (the
ORIGINAL, un-derived jar), NOT `*-kettle-derived.jar` — proving the Task-1 substitution is
attribute-driven, not a prepend or an always-on hack (ROADMAP criterion 4's "substitution, not prepend"
clause). GREEN. Full `--tests "*ConsumerTransform*"` (acceptance + substitution control + 23-01's sanity
probe, 3 tests) re-confirmed GREEN on BOTH legs, strictly sequential. Observed derived-jar name:
`kettle-dataenum-fixture-1.0-kettle-derived.jar`. `requirements: []` — `.planning/REQUIREMENTS.md`
untouched (DELIVER-01/02/03 tick only in 23-05). `git status --porcelain` on
`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer` `src/main` EMPTY. See
`.planning/phases/23-gradle-artifact-transform-delivery-caching/23-02-SUMMARY.md`.

23-01 done (`8dc3761`/`6238b2f` — the whole `dev.kettle.consumer` delivery mechanism, cheaply, before any
richer acceptance test. NEW `KettleConsumerGradlePlugin` (package `dev.kettle.gradle`, a plain
`Plugin<Project>` — NOT `KotlinCompilerPluginSupportPlugin`): registers `Attribute.of("dev.kettle.derived",
Boolean::class.javaObjectType)` on the schema, `artifactTypes.getByName("jar")` default `false`,
`registerTransform(KettleDerivedJarTransform)` `from` `derived=false`+`artifactType=jar` → `to`
`derived=true`+`artifactType=jar` (artifactType HELD CONSTANT — never a same-value `jar→jar`
self-transform, which `23-RESEARCH.md` Q1 measured as silently never firing), and requests `derived=true`
on BOTH `compileClasspath` and `runtimeClasspath` inside `plugins.withId("scala") { }` (`23-RESEARCH.md`
Q4: each Configuration's requested-attribute set is independent, no propagation). Inert with no `scala`
plugin. NEW `KettleDerivedJarTransform` (`dev.kettle.gradle.consumer`, `@CacheableTransform`): `@Input`
kettleVersion + `@Input` scalaVersion + `@Classpath` toolClasspath params, `@InputArtifact`
`@PathSensitive(NONE)`, `@InputArtifactDependencies` `@CompileClasspath`, `@Inject ExecOperations`;
`transform()` shells out `execOperations.javaexec { classpath(toolClasspath); mainClass =
dev.kettle.consumer.ConsumerMain; args = [in, out] + depRoots }` — throws `ExecException` on non-zero exit,
`isIgnoreExitValue` never set (`23-RESEARCH.md` Q2 — `ExecOperations` works directly in a `TransformAction`,
no `WorkerExecutor`; `tasty-core`/`kotlin-metadata-jvm`/ASM stay off the consumer buildscript classpath).
PUBLISHING-CHAIN FIX: root `build.gradle.kts` `publishableModules` gained `kettle-consumer` AND
`kettle-metadata-frontend` (the latter is load-bearing — `kettle-consumer`'s
`implementation(project(":kettle-metadata-frontend"))` becomes a real Maven `<dependency>` in its published
POM, unresolvable if the frontend was never published); `kettle-gradle-plugin/build.gradle.kts`
`kettleTestRepoPublishTasks` gained `:kettle-consumer` and `gradlePlugin { plugins { } }` gained the
`dev.kettle.consumer` id. NEW `KettleConsumerSampleProject` (test fixture, full 23-02/03/04 parameter
surface): writes a nested Scala 3 consumer project — `flatDir` copy of the `dataEnumSealedFixture` jar as
`com.example:kettle-dataenum-fixture:1.0`, `plugins { scala; id("dev.kettle.consumer") }`,
`java { toolchain { languageVersion = 21 } }` (MANDATORY for the 3.8.4 leg per `23-RESEARCH.md` Q3),
`scala { scalaVersion = ... }`, `kettleResolveCompile/RuntimeClasspath` `Copy` tasks, an
`overrideRuntimeClasspathAttribute` knob for 23-02's negative control. NEW `ConsumerTransformSanityProbeTest`
(single-leg Wave-0 combined check): `compileScala` + `kettleResolveCompileClasspath` GREEN; the resolved
`compileClasspath` carries EXACTLY ONE file for the fixture dep, named `*-kettle-derived.jar` (direct
evidence the attribute transform fired, not a no-op self-transform); that jar has ≥1 `.tasty` entry and the
original `kettle/dataenum/Money.class`. Observed derived-jar name:
`kettle-dataenum-fixture-1.0-kettle-derived.jar`; `ConsumerMain` printed
`patched=9 created=0 backed=14 skipped=0`.

THREE DEVIATIONS, all test/plugin-scope, zero frozen-`src/main` impact:
1. **[Rule 1 - Bug]** `KettleConsumerGradlePlugin` initially referenced `KettleGradlePlugin.KETTLE_VERSION`
   as the plan's `<interfaces>` block directed ("reuse verbatim") — but merely referencing that class
   forces the JVM to load+verify `KettleGradlePlugin`, which `implements KotlinCompilerPluginSupportPlugin`
   (`kotlin-gradle-plugin-api`, `compileOnly` on the module). In a Scala-only consumer (no Kotlin JVM
   plugin applied — this plugin's whole reason to exist) that class is absent → `NoClassDefFoundError` on
   `apply()`. Measured directly by this plan's own probe. Fixed: `KettleConsumerGradlePlugin` has its own
   independent lazy `KETTLE_VERSION` reading the SAME `/dev/kettle/gradle/kettle-version.properties`
   resource (one file, one jar, both plugin classes ship in it) — never loads `KettleGradlePlugin`.
2. **[Rule 1 - Bug]** `KettleConsumerSampleProject`'s generated `build.gradle.kts` declares a project-level
   `repositories { }` block (needed for `flatDir`), which makes Gradle IGNORE the settings-level
   `dependencyResolutionManagement` repositories entirely ("The project declares repositories, effectively
   ignoring the repositories you have declared in the settings"). The transform's `detachedConfiguration`
   on `dev.kettle:kettle-consumer` then could not resolve (searched `flatDir`'s `libs/` only). Fixed: the
   generated script declares the `kettleTestRepo` `maven { url }` at project level too, alongside `flatDir`.
3. **[Rule 2 - Missing critical functionality]** The plugin requests `derived=true` on the WHOLE
   compile/runtime classpath, so the transform runs on EVERY jar — including `scala3-library_3` /
   `scala-library`, which the `scala` plugin itself contributes. `ConsumerMain` HARD-THREW on those
   (`IllegalStateException: emitter wrote no runtime-backing sidecar` — `DerivedJarAssembler`'s Pitfall-1
   guard, correct for a Kotlin jar, wrong as a fatal error for a non-Kotlin one). CONTEXT.md's LOCKED
   decision is "no-op silently on any jar with no `@Metadata`". Fixed IN THE TRANSFORM (keeps
   `kettle-consumer/src/main` byte-unchanged this phase): `transform()` scans the input jar's `.class`
   entries for the `kotlin/Metadata` constant-pool marker; a jar carrying none is passed through unchanged
   via `outputs.file(input)` (Gradle's documented no-op-transform result; delivery is by substitution so
   the non-Kotlin variant must be the original bytes). The plan's Task-2 "watch for" note anticipated a
   related kotlin-stdlib concern but not the `scala` plugin's own stdlib jars.

SCOPE-BOUNDARY NOTE (carried from the plan's Task 2 "watch for"): this fixture's only declared
`implementation` dependency is the fixture jar itself, and `dependencyArtifacts` (`@InputArtifactDependencies`)
for it is empty (`isTransitive`-free plain jar). Whether transforming a real `kotlin-stdlib` on a consumer's
classpath stays fast / correct is still not exercised by THIS phase's fixture — sidestepped by construction,
not by design. The `@Metadata`-marker pass-through (deviation 3) means a plain-Java transitive dep is now
also a proven no-op, but a Kotlin stdlib WOULD be sent to `ConsumerMain`; 23-02+ acceptance fixtures that
add real Kotlin deps are where that first gets measured.
Verify: `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransformSanityProbeTest*"` GREEN;
`:kettle-consumer:` + `:kettle-metadata-frontend:publishAllPublicationsToKettleTestRepoRepository` succeed;
`:kettle-gradle-plugin:test :kettle-consumer:test` full GREEN (58 tasks, all prior tests incl.
`ScalaConsumerDependencyTest`/`KettleGradlePluginFunctionalTest` unregressed);
`git status --porcelain` on `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`
`src/main` EMPTY. `requirements: []` — `.planning/REQUIREMENTS.md` untouched (DELIVER-01/02/03 tick only in
23-05). See `.planning/phases/23-gradle-artifact-transform-delivery-caching/23-01-SUMMARY.md`.

22-07 done (`3fe3a73` + this plan's own bookkeeping commit — the both-legs phase gate,
`22-GATE-EVIDENCE.md`, and the ONLY requirement tick of this phase: EXTRACT-04, DJAR-04, CPARITY-04,
CPARITY-05 all Validated. Full `./gradlew build --continue` green on 3.3.8 (7m 59s) then 3.8.4 (8m 29s),
strictly sequential, 1407 tests / 0 failures / 0 errors / 8 modules both legs; `checkFrontendPurity`/
`checkModelPurity` green; the `--rerun` regression guard green across all 24 named test classes on both
legs (118 tests each, non-overlapping on-disk XML: 3.3.8 window `17:55:47Z`–`17:56:21Z`, 3.8.4 window
`17:56:48Z`–`17:57:21Z`); both showcases rebuilt and executed on both legs, program output identical
(arrow byte-identical; feature identical except one JVM `Object.toString()` identity-hashcode literal, an
expected non-determinism). `kettle-model/src/main` byte-unchanged across the WHOLE phase (`f2b477e..HEAD`);
`kettle-mapper`/`kettle-tasty-emitter` `src/main` carry ONLY 22-02's operator-alias change
(`KotlinToScala3Mapper.kt` + `RuntimeBackingSpec.kt`, commits `4cf9ed4`/`37e3c3c`) — this phase's one
pre-blessed pickler-boundary exception, named and traced. See the dedicated Phase 22 close section below.

22-06 done (`8c92d6c`/`ba468e3`/`fdbc0a5`/`15a2ca7` — DJAR-04's multi-release-jar half. New `mrjarFixture`
source set (`kettle.mrjar.Coupon`, a deliberately PLAIN class `class Coupon(val code: String) { fun
codeLength(): Int }` — NOT the `data class` the plan's literal text showed; the plan's own Task 2 read_first
and 22-RESEARCH.md Open Question 2 scope this to "a plain class with no synthesized methods" so step 6.5
stays TASTY-attribute-only). `mrjarFixtureJar` (single-release base) + `mrjarFixtureMultiReleaseJar` (real
JEP 238 MRJAR: every base entry plus a byte-for-byte `include("kettle/mrjar/Coupon.class").into("META-INF/
versions/9")` duplicate, `Multi-Release: true` manifest), exposed via `mrjarFixtureElements`; `kettle-consumer`
gained a matching `mrjarFixture` resolvable config. New `MultiReleaseJarSupport.kt` (`kettle-consumer/src/
main`): `patchVersionedCopies(rootDir)` walks `META-INF/versions`, maps each `<N>/<relpath>.class` back to the
base `<relpath>.tasty`, and replicates that `.tasty`'s UUID onto the versioned copy via the exact primitives
`TastyAttributionPass.run` itself uses (`TastyAttributionPass.uuidOf` + `CompanionClassWriter.addTastyAttributes`
— no hand-rolled parsing/emitting, no emitter-module visibility widening). Idempotent (`alreadyAttributed`
branch mirrors the pass's own); skips a versioned copy with no base `.tasty` (`skippedNoBaseTasty`); pure
byte-for-byte no-op when no `META-INF/versions/` entries exist (proven: `DerivedJarAssemblerTest`/
`DeterministicAssemblyTest` unmodified, still green). Wired into `DerivedJarAssembler` as step 6.5 (right
after `TastyAttributionPass.run(work)`, before the deterministic re-jar); `DerivedJar` gained
`multiReleaseVersionedCopies: MultiReleaseJarSupport.Report` (default empty) so a versioned-copy patch/skip
is never silently dropped. MRJAR OUTCOME: **FULL patching, not a refusal.** MEASURED (identical on the e2e
unit run, the 3.3.8 rung-3 leg, and the 3.8.4 rung-3 leg — the TASTY UUID is a deterministic function of
pickled content): base `Coupon.tasty` UUID = `[0, 69, 81, 125, 22, 117, -12, -4, 0, 0, 0, 0, 0, 0, 0, 0]`,
and those same 16 bytes appear verbatim in BOTH `kettle/mrjar/Coupon.class` and `META-INF/versions/9/kettle/
mrjar/Coupon.class` in the final derived jar; `Multi-Release: true` survives; `multiReleaseVersionedCopies`
= `Report(patched=[.../versions/9/kettle/mrjar/Coupon.class], alreadyAttributed=[], skippedNoBaseTasty=[])`.
Rung-3 both legs strictly sequential (3.3.8 XML `17:31:56.207Z` → 3.8.4 XML `17:32:15.714Z`, no overlap):
real scalac `-Werror` + real JVM EXECUTE `Coupon("SAVE10").codeLength()` == **6** on both — and on JDK 21
(this project's toolchain) the `META-INF/versions/9/` copy is the one the JVM actually resolves (JEP 238),
so that execution proves the versioned copy is correctly attributed. `MrjarFixtureHygieneTest` (permanent, 4
tests) + `MultiReleaseJarSupportTest` (6: 4 unit + 2 e2e) + `MultiReleaseJarAssemblerProofTest` (3 rung-3,
`dev.kettle.testkit.consumer`). `:kettle-testkit:test :kettle-consumer:test --rerun` green in full (1m 2s);
`checkFrontendPurity`/`checkModelPurity` green. DEVIATION: 1 adjusted (Rule 1 — the plan's Task 1 fixture
spec `data class Coupon` + Task 3 `Coupon("SAVE10").code.length == 7` is internally inconsistent: "SAVE10"
is 6 chars, and `.code` exercises a runtime-backed accessor the versioned copy would lack under a
TASTY-only step 6.5 → real JDK 21 `NoSuchMethodError`; changed to a plain class + `codeLength()` method +
`== 6`), scoped to the fixture and its own proof test, zero production-logic impact. `kettle-consumer/src/
main` IS in-scope for this plan (the assembler module); `git status --porcelain` on `kettle-model`/
`kettle-mapper`/`kettle-tasty-emitter` `src/main` EMPTY. `requirements: []` — `.planning/REQUIREMENTS.md`
untouched (DJAR-04 is ticked by 22-07 only). See
`.planning/phases/22-extensions-context-params-mirror-version-skew-policy/22-06-SUMMARY.md`.

22-05 done (`06245af`/`c29f692`/`33e512e`/`7505f09` — DJAR-04's signed-jar half. A real, `jarsigner`-produced
self-signed toy jar fixture: new `signedFixture` source set (`kettle.signed.Ticket`), `signedFixtureJar`
(UNSIGNED base) + `generateSigningKeystore`/`signedFixtureSignedJar` Gradle `Exec` tasks invoking the JDK's own
`${java.home}/bin/keytool` + `jarsigner` (Gradle-task route — external-process spawn worked first try, the
`@BeforeAll` fallback was NOT needed), exposed via `signedFixtureSignedElements` and consumed by both
`:kettle-testkit:test` and `:kettle-consumer:test`. MEASURED, not assumed: `jarsigner` (alias `kettle-test`)
produced `META-INF/KETTLE-T.SF` + `META-INF/KETTLE-T.RSA`, and JDK 21 `jarsigner` writes `SHA-384-Digest`
manifest attrs (NOT SHA-256 as the plan text said — test matches any `<hash>-Digest`, `SignedJarHygiene`'s
`endsWith("-Digest")` drop rule already generic, zero production change). New `SignedJarHygiene.kt`
(`kettle-consumer/src/main`, pure/in-memory): `isSignatureFile` (case-sensitive ext, only entries directly
under `META-INF/`) + `stripSignature` (`java.util.jar.Manifest` round-trip — drops `*-Digest` + `Sealed:`
main-or-per-entry, drops now-empty per-entry sections, PRESERVES `Multi-Release` per Pitfall 5, synthesizes
`Manifest-Version` if absent). `DerivedJarAssembler` step 2 detects signedness once and only then skips
signature files + regenerates the manifest; an unsigned jar keeps the verbatim `Files.copy` path — byte-for-byte
no-op, PROVEN: `dataEnumSealedFixture` derived-jar SHA-256 still `13fa6cb6c621f82c9831127cebde4fc0771fe62a79ed6e6c9a4cbcfbb3acabcf`
(== `21-03-SUMMARY`), `DeterministicAssemblyTest`/`DerivedJarAssemblerTest` (11 tests) pass unmodified.
`SignedFixtureHygieneTest` (permanent, 3 tests) + `SignedJarHygieneTest` (6 unit) + `SignedJarAssemblerProofTest`
(3 rung-3, `dev.kettle.testkit.consumer`): the signed jar assembles with `frontEndDiagnostics`/`skipped`/
`mapperUnsupported` all empty, `patched=[Ticket.class]`, and a real Scala 3 consumer EXECUTES
`Ticket(1,"gold").label.length == 4` on both legs (3.3.8 then 3.8.4, strictly sequential, non-overlapping XML;
3.8.4 leg at `17:17:56.805Z`), with NO `.SF`/`.RSA`/`.DSA`/`.EC` entry in the final re-jarred derived jar
(entries: `MANIFEST.MF`, `signedFixture.kotlin_module`, `Ticket$.class`, `Ticket.class`, `Ticket.tasty`).
`:kettle-testkit:test :kettle-consumer:test --rerun` green in full (58s). DEVIATIONS: 2 auto-fixed (Rule 3 —
a literal `META-INF/*.SF` in a KDoc opened a nested Kotlin block comment → reworded; Rule 1 — test assumed
SHA-256, real JDK 21 writes SHA-384 → tests match any `<hash>-Digest`), both TEST-scope only, zero
production-code impact. `kettle-consumer/src/main` IS in-scope for this plan (the assembler module, not the
frozen model/mapper/emitter trio); `git status --porcelain` on `kettle-model`/`kettle-mapper`/
`kettle-tasty-emitter` `src/main` EMPTY. `requirements: []` — `.planning/REQUIREMENTS.md` untouched (DJAR-04 is
ticked by 22-07 only). See
`.planning/phases/22-extensions-context-params-mirror-version-skew-policy/22-05-SUMMARY.md`.

22-04 done (`db1e45f`/`2295f14` — EXTRACT-04's genuinely-unshipped half: a `@Metadata` version newer than
Kettle's pinned reader now reads leniently and emits EXACTLY ONE `<module>`-subject diagnostic per
`extract()` call — never one per class, never an abort. Wired into `MetadataModuleExtractor.extract()`'s
existing per-class loop (a `var tooNewMvWarned = false` local + a `classFile.metadata?.version >
JvmMetadataVersion.LATEST_STABLE_SUPPORTED` Comparable check right after `MetadataReader.read(bytes)`,
falling through to the unchanged `when` dispatch — the class is never skipped for this reason alone). NO
second `readMetadataLenient` call site; `MetadataReader.kt` byte-unchanged (`grep -c` still 4, `git diff`
empty). Exact text: `compiled with a Kotlin metadata version (99.0.0) newer than Kettle's pinned reader
(2.4.0); some declarations may be incomplete`. `TooNewMetadataVersionDiagnosticTest` (5 tests, front-end
unit): exactly-one/not-per-class, `module` byte-identical to the un-patched extraction, global flag
regardless of trip count, the shipped `@Metadata`-less-class per-class refusal (`MetadataModuleExtractor.kt:132`)
separate + unaffected (distinct subject, reason text unchanged), zero on the pinned fixture.
`TooNewMetadataVersionAssemblyTest` (3 tests, end-to-end through the REAL `kettle-consumer`
`DerivedJarAssembler.assemble()`): exactly one `<module>` entry in `frontEndDiagnostics`, `skipped` empty,
derived jar still rung-3 EXECUTES `Money.copy(amount=5)` round-trip = 8 via real scalac `-Werror` + real
JVM, zero `<module>` on the clean fixture. Both Scala legs strictly sequential, non-overlapping on-disk XML
(3.3.8 `17:04:01.953Z` → 3.8.4 `17:04:11.417Z`), 3/3 each, no per-leg divergence.
DEVIATIONS (both Rule 3 - blocking, both test-scope only, zero production impact): (1) Task 2's test placed
in `kettle-testkit/src/test/.../consumer/` (package `dev.kettle.testkit.consumer`), NOT `kettle-consumer`
as the plan's literal text said — `ConsumerJarOracle` + the `-PscalaTestVersion` Scala-matrix wiring live
only in `kettle-testkit`, and `kettle-consumer` must not depend on `kettle-testkit`; this is where every
other Phase 20/21/22 rung-3 proof test already lives. (2) the test's own `mv`-patch helper is
code-preserving (`ClassReader.accept(node, 0)`, not `SKIP_CODE`) so the patched jar stays executable for
rung-3. `checkFrontendPurity`/`checkModelPurity` green; `:kettle-metadata-frontend:test`/`:kettle-consumer:test`/
`:kettle-testkit:test` (3.3.8) all green. `requirements: []` — `.planning/REQUIREMENTS.md` untouched
(EXTRACT-04 is ticked by 22-07 only). See
`.planning/phases/22-extensions-context-params-mirror-version-skew-policy/22-04-SUMMARY.md`.

22-03 done (`1db15e4` + this plan's own bookkeeping commit — `MirrorFormalValidationTest`, CPARITY-05's
OWN dedicated both-legs rung-3 evidence, independent of Phase 21's opportunistic `DataEnumSealedProofTest`
proof. Derives + EXECUTES `Mirror.ProductOf[Money].fromProduct((11,"USD"))` (both fields: `amount==11`,
`currency=="USD"`) and `Mirror.SumOf[Shape].ordinal` (measured `Circle(1)=1`, `Square(2)=0`, both legs —
discriminating) from a plain published jar via the real assembler. 6/6 on 3.3.8 then 3.8.4 strictly
sequential; `DataEnumSealedProofTest` 10/10 both legs (no regression, unedited). DEVIATION (Rule 1, plan
acceptance text only): the plan's "grep Mirror in src/main returns nothing" premise is inaccurate — Kettle
DOES deliberately synthesize the standard companion Mirror surface (`MirroredMonoType` alias +
`scala.deriving.Mirror.Product/Sum` marker parent) since Phase 4; test 6 reframed to pin the accurate
invariant (no hand-rolled Mirror *instance* anywhere in `src/main` + a measured 10-file baseline for the
surface-synthesis sites). Zero production code changed; `requirements: []`, `.planning/REQUIREMENTS.md`
untouched. See `.planning/phases/22-extensions-context-params-mirror-version-skew-policy/22-03-SUMMARY.md`.
Plan: 22-01 done (`20729c4`/`a56babf`/`532d160` — the `extContextFixture` source set/jar/cross-module
wiring (a fourth parallel plain-kotlinc fixture, `kettle.extctx.*`), `ExtContextFixtureHygieneTest`,
`ExtensionContextParamProofTest` (rung-3 proof via the REAL `kettle-consumer` `DerivedJarAssembler`: a
plain extension function resolves via Scala 3 dot-syntax, a `context(logger: Logger)` function resolves
via both implicit `given` and explicit `using`, both legs), and `ContextReceiverTypesMeasurementTest`
(permanent regression pin of the `contextReceiverTypes` vacuous-satisfaction finding). MEASURED and
recorded (not fixed): the symbolic extension-operator form `p1 + p2` does NOT yet resolve on either leg
(byte-identical error text) — the starting point 22-02's mapper/emitter work fixes. Two test-authoring
findings (both Rule 1, both corrected in this plan's own test call-sites, never in production code): dot-
syntax extension calls need the extension imported into scope; context parameters emit as a LEADING
`using` clause, so an explicit call must write `weight(using x)(5)`, not `weight(5)(using x)`. Zero
production code changed (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` confirmed
untouched); `requirements: []`, `.planning/REQUIREMENTS.md` untouched. Both Scala 3 matrix legs, strictly
sequential, 26/26 tests green each leg (this plan's own 3 new test classes + the Phase 19/20/21 hygiene
regression guards); `checkFrontendPurity`/`checkModelPurity` both green. See
`.planning/phases/22-extensions-context-params-mirror-version-skew-policy/22-01-SUMMARY.md`.
21-06 done (`dbf8ef8` + this plan's own bookkeeping commit — the both-legs phase gate,
`21-GATE-EVIDENCE.md`, and the ONLY requirement tick of this phase: DJAR-01, DJAR-02, DJAR-03, CPARITY-02,
CPARITY-03 all Validated. Full `./gradlew build --continue` green on 3.3.8 (8m 55s) then 3.8.4 (1m 4s),
strictly sequential, 1345 tests / 0 failures / 0 errors / 8 modules both legs; `checkFrontendPurity`/
`checkModelPurity` green; the `--rerun` regression guard green across all 18 named test classes on both
legs, non-overlapping on-disk XML timestamps confirmed; both showcases rebuilt and executed on both legs,
byte-identical program output (one expected JVM-identity-hashcode literal aside); `kettle-model`/
`kettle-mapper`/`kettle-tasty-emitter` `src/main` byte-unchanged across the whole phase (`806e16d..HEAD`).
Two partials carried forward to Phase 22, named explicitly, neither a blocker: EXTRACT-02's
`PermittedSubclasses` still captured-but-unconsumed; `MetadataTypeMapper.classifierRef`'s nested-class-name
gap still unexercised. `Mirror` derivation proven opportunistically; CPARITY-05 explicitly NOT ticked
(belongs to Phase 22) — see the dedicated Phase 21 close section below).
21-05 done (`7aed765`/`c381465` — `SealedRefusalTest` + `DerivedJarSubstitutionTest`, criterion 3's
cross-class refuse-to-seal negative control (a genuinely missing sealed-subclass `.class` entry degrades to
an unsealed parent with a located diagnostic, never a dangling `@Child`, and does NOT cascade up the
two-level hierarchy) and criterion 4's substitution negative control (the derived jar wins only by
classpath substitution, never prepending, re-confirmed against the REAL `kettle-consumer` assembler on both
Scala 3 matrix legs) — zero production code, two measured findings correcting the plan's own task-level
assumptions — see the dedicated Phase 21 section below).
21-04 done (`4a4f186`/`c33e004` — `DataEnumSealedProofTest`, CPARITY-02/CPARITY-03/DJAR-01/DJAR-02's
rung-3 evidence via the REAL `kettle-consumer` assembler: `Money`/`Ratio` apply/unapply/copy/equality,
`Suit`/`Palette` values/fromOrdinal/valueOf, the `Shape`/`Polygon`/`Circle`/`Square`/`Triangle` two-level
sealed hierarchy exhaustively matched at both levels with a falsifiable exhaustivity control, and
`Mirror.ProductOf`/`Mirror.SumOf` derivation — both Scala 3 matrix legs green, strictly sequential; zero
deviations — see the dedicated Phase 21 section below).
21-03 done (`a59d740`/`860ef51`/`331b650` — real `kettle-consumer` module, `DerivedJarAssembler`
promoted from Phase 19's throwaway helper, `ConsumerMain` headless entry point,
`DeterministicAssemblyTest`'s byte-identity/untouched-input/no-orphan-`.tasty` proof; one Rule-2 fix
surfacing a non-fatal mapper refusal instead of hard-aborting — see the dedicated Phase 21 section below).
21-02 done (`320af04`/`9b90855`/`998d9b7` — kind-based synthesized data-class member filter in
`MetadataMemberExtractor`, `KEnumEntry.hasBodyOverride` via the ASM `InnerClasses` fallback in
`MetadataClassExtractor`, `DataEnumSealedDifferentialTest` IR-oracle proof; two Rule-1 bug fixes, one in each
front-end — see the dedicated Phase 21 section below).
21-01 done (`8e3a155`/`ba9dc28`/`544c1d6` — `dataEnumSealedFixture` source set/jar + cross-module
wiring, `DataEnumSealedFixtureHygieneTest`, `SynthesizedMemberKindProbeTest`; FILTER DECISION: kind-based).
19-01 done (`f2d6511`/`3be80f6`/`9844e9f`); 19-02 done (`ca67199`/`30b79c7`/`15933e5`); 19-03 done
(`7439e2b`/`a5cbf9d`/`b78027a`); 19-04 done (`359766c` — `19-SPIKE-VERDICT.md` + the CSPIKE-01 tick).
20-01 done (`9063fd1`/`ade2d08`/`e762660` — core-surface fixture jar + build wiring + hygiene test).
20-02 done (`f174783`/`7b82dd8`/`a491cc2` — MetadataReader/ClasspathIndex/AsmClassFacts/JvmSignatureFacts).
20-03 done (`a648500`/`114edb7` — MetadataTypeMapper + MetadataMemberExtractor).
20-04 done (`ea0c607`/`6c84245` — MetadataClassExtractor + MetadataModuleExtractor).
20-05 done (`b80df01`/`11176f1`/`1ab0ef9` — KModuleNormalizer + DifferentialEquivalenceTest, EXTRACT-05).
20-06 done (`11a431a`/`4e87aaf`/`41db3dc` — CoreSurfaceProofTest, CPARITY-01's rung-3 both-legs proof).
20-07 done (`ccbd710`/`7efe9f6` — `20-GATE-EVIDENCE.md` + EXTRACT-01/02/03/05/06 + CPARITY-01 ticked;
phase close bookkeeping in this same commit range).
Status: **Phase 20 CLOSED 2026-09-05.** 20-07 ran the both-legs phase gate: full `./gradlew build
--continue` green on 3.3.8 (8m 41s) then 3.8.4 (9m 15s), byte-identical module/test counts (1286 tests,
0 failures/errors, 7 modules) both legs; `checkFrontendPurity`/`checkModelPurity` green; the `--rerun`
regression guard green across all 13 named test classes on both legs; both showcases REBUILT (publish +
`scala-cli --scala 3.8.4` override for the fast leg) and executed clean, byte-identical output both legs.
`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` confirmed byte-unchanged across the WHOLE
phase (`9f03f9a..HEAD`). EXTRACT-01, EXTRACT-02, EXTRACT-03, EXTRACT-05, EXTRACT-06, CPARITY-01 all
Validated — the ONLY requirement tick of this phase, hand-verified: no prior Phase-20 commit touched
`REQUIREMENTS.md`, all six prior plans carried `requirements: []`. EXTRACT-02 documents one partial
explicitly (`AsmClassFacts.permittedSubclassesOf` — captured, proven never-throws, but not yet consumed by
any mapping logic; deferred to Phase 21 alongside the sealed-hierarchy construct). See
the phase-close section below (20-07, 2026-09-05) for full detail, and
`.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-GATE-EVIDENCE.md` for the underlying
evidence. Next: Phase 21 (Data / Enum / Sealed + Derived-Jar Assembly).
`kettle-metadata-frontend` is registered, compiles, and `checkFrontendPurity` passes with zero
compiler/dotc/Scala artifacts on its four classpaths; `kettle-model`'s `checkModelPurity` denylist now trips
on `kotlin-metadata`/`asm` and still passes. A plain-kotlinc toy fixture jar (`kettle.sample.Point`/`Box`/
`Pair2`/`Color`/`Out`/`describe`, zero `dev.kettle` anywhere) is produced by an ordinary KGP source set and
injected into both `:kettle-testkit:test` and `:kettle-metadata-frontend:test` as `-Dkettle.toyFixture.jar`.
`ConsumerJarOracle` (`kettle-testkit/src/main`, no JUnit import) compiles `-Werror` and executes a real Scala
3 consumer against a `DerivedJarResult` on both matrix legs; `ConsumerJarOracleSmokeTest` pins the
**falsifiable "before" control for Blocker A**: against the un-derived toy jar, `p.getX()` compiles and `.x`
does not (`value x is not a member of kettle.sample.Point`, identical on 3.3.8 and 3.8.4) — 19-02 flips this
once a real derived jar exists. Full `./gradlew build --continue` green both legs; zero `src/main` changes in
kettle-model/kettle-mapper/kettle-tasty-emitter; `.planning/REQUIREMENTS.md` untouched (19-01 ticks nothing —
only 19-04 ticks CSPIKE-01). See `.planning/phases/19-consumer-side-feasibility-spike/19-01-SUMMARY.md`.
`.planning/REQUIREMENTS.md` traceability filled — all 22 v1.2 requirements mapped to exactly one phase, 0
orphans (Phase 19: CSPIKE-01 · Phase 20: EXTRACT-01/02/03/05/06 + CPARITY-01 · Phase 21: DJAR-01/02/03 +
CPARITY-02/03 · Phase 22: EXTRACT-04 + DJAR-04 + CPARITY-04/05 · Phase 23: DELIVER-01/02/03 · Phase 24:
CPARITY-06 + CVALID-01/02). Phase 19 is a measurement + prototype spike (near-zero production code) that
resolves both foundation blockers (standalone-`.tasty` is silently ignored → derived jar required;
metadata-version skew → `readLenient` policy) plus five prerequisites (`ConsumerJarOracle` harness,
`KotlinDecls.kt` field-by-field walk, metadata-vs-bytecode source-of-truth matrix, module topology +
`checkFrontendPurity`, `kettle-tasty-emitter/classfile/` pure-vs-orchestrator audit) and ends with a written
go/adjust-scope verdict. **Nothing construct-specific is built until Phase 19 lands.**

v1.2 cross-cutting rules (recorded once in `ROADMAP.md`'s v1.2 section): rung-3 evidence on **both** Scala 3
matrix legs (real plain-kotlinc jar published WITHOUT Kettle → derived jar → real scalac `-Werror` → real JVM
execution) at every phase close — the v1.1 fast-leg speed lever does NOT carry forward (new malformed-TASTY
surface); the differential test (shipped IR-plugin path as oracle) from construct one; `checkFrontendPurity`
enforced + `kotlin-metadata`/`asm` on the `checkModelPurity` denylist; "measured, not assumed" spike-first for
anything metadata-version- or `.class`↔`.tasty`-pairing-related; the pickler is a "do not touch" boundary
(one exception: the pre-blessed `KSourceLocation.UNKNOWN` mapper tolerance; a SECOND pre-blessed exception
was added in Phase 22 — 22-02's extension-function operator-alias routing in `kettle-mapper`/
`kettle-tasty-emitter` `src/main`); "refuse more, ship less" is a pre-blessed close for CPARITY-06.

### Phase 24 close (24-07, 2026-09-06) — v1.2 milestone complete

- **Both-legs phase gate, strictly sequential**: confirmed no `BUSY` Gradle daemon before starting. Full
  `./gradlew build --continue` GREEN on 3.3.8 (`BUILD SUCCESSFUL in 8m 4s`) then 3.8.4 (`BUILD SUCCESSFUL
  in 4s`, several modules genuinely `FROM-CACHE` from earlier in this same gate session — correct Gradle
  incrementality, not a false pass); on-disk test XML **1492 tests / 0 failures / 0 errors, 8 modules,
  byte-identical both legs** (Phase 23 closed at 1415). All three purity tasks
  (`checkFrontendPurity`/`checkModelPurity`/`checkConsumerPurity`) executed fresh and green
  (`BUILD SUCCESSFUL in 46s`). The differential-equivalence suite (5 classes, 19 tests:
  `DifferentialEquivalenceTest`/`DataEnumSealedDifferentialTest`/`NestedClassifierDifferentialTest`/
  `FidelityReachDifferentialTest`/`InnerClassDifferentialTest`) forced fresh with `--rerun`, green on both
  legs (`22s` / `18s`). A dedicated `--rerun` regression guard over all 16 test classes Plans 24-01..24-06
  created, green on both legs, non-overlapping fresh XML. Both showcases (`arrow-showcase`,
  `feature-showcase`) rebuilt + executed on both legs (`scala-cli --scala 3.8.4` override for the second
  leg) — output byte-identical modulo the one expected JVM `Object.toString()` identity-hashcode literal.
- **CPARITY-06/CVALID-01/CVALID-02 ticked** (the only requirement tick of the phase) — see
  `24-GATE-EVIDENCE.md`, one section per ROADMAP success criterion, plus `24-REACH-LEDGER.md`:
  - **CVALID-01**: the real published `io.arrow-kt:arrow-core-jvm:2.2.3` jar (Arrow's own build
    grep-asserted free of `dev.kettle` — `ArrowGlueFixtureHygieneTest`) produces a derived jar a real
    Scala 3 consumer compiles `-Werror` and EXECUTES on both legs — headless (`ArrowConsumerProofTest`, 8
    tests: `Either`/`Option`/`Ior` exhaustive matching, `Either.swap()`, variance, a real Arrow extension
    function) AND end-to-end via the real `dev.kettle.consumer` Gradle plugin
    (`ArrowTransformAcceptanceTest`: `:compileScala` `SUCCESS`, `TASTY` attribute on the substituted
    `arrow-core-jvm` jar, executed `Right(42),Left(negative: -7);Some(Hello from Kettle!),None;Left(no
    scores provided),Right(5),Both(both scores provided, summing, 7);1;99`). `-Ycheck:all` PASSED on BOTH
    legs (exceeding the "≥1 leg" bar).
  - **CVALID-02**: a real second kotlinc major — `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` 1.9.25
    (`@Metadata mv=[1,9,0]`) alongside the pinned KGP 2.4.0 (`mv=[2,4,0]`) — both derive with ZERO
    front-end diagnostics / ZERO runtime-backing skips and a real Scala 3 consumer of
    `Pair2`/`Season`/`Box`/`Node` compiles `-Werror` and EXECUTES `2|2|7|A3|By` on both legs
    (`VersionSkewConsumerProofTest`). `-Ycheck:all` PASSED on the kotlinc-1.9.25 TASTY on both legs. The
    real second-kotlinc route was used, the synthetic `-Xmetadata-version` fallback NOT needed.
  - **CPARITY-06**: "refuse more, ship less" pre-blessed close (`24-REACH-LEDGER.md`, 24-05 + 24-06). All
    10 v1.1 construct groups SHIPPED a slice on both legs (nullable types, class-member operators,
    delegated/mutable properties, companion factories, default arguments, monomorphic `typealias` incl.
    alias-to-nested-type, interface delegation, single-level non-generic-outer inner classes, the
    `@JvmInline value class` top-level-`fun` slice + unsigned primitives, generic-constructor inference).
    1 LOCATED SKIP (inner class of a generic outer, `isOuterGeneric`, frozen mapper `INNER_CLASS`
    diagnostic + Java-interop fallback). A bounded set of REFUSED cases, every one a pre-existing v1
    representability limit matching the IR-plugin path exactly, never a new gap: generic `typealias`;
    generic-supertype delegation / any `class X : Interface<Concrete>` (`APPLIEDtpt`/162,
    `scala.MatchError: 162`); companion-`apply` arbitrary-subset default omission; nested-class default
    omission; every value-class shape outside the top-level-`fun` slice (located `FUTURE-05`).
- **NO pre-blessed pickler-boundary exception this phase** (contrast Phases 20-22, each of which had
  exactly one; matches Phase 23's own precedent): `git diff --stat af8d2ab^..HEAD -- 'kettle-model/src/main/*'
  'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'` completely empty (base commit `b5c1332`,
  `af8d2ab`'s parent); `kettle-consumer/src/main` and `kettle-compiler-plugin/src/main` (the IR oracle)
  also byte-unchanged the whole phase. All new production code, both in-scope per `24-CONTEXT.md`:
  - `kettle-metadata-frontend/src/main` (4 files): `MetadataTypeMapper.kt` (24-01 `classifierRef`
    dot-vs-`$` normalization; 24-02 `kotlin/FunctionN` + `kotlin.collections` long-form builtin
    recognition), `MetadataClassExtractor.kt` (24-01 `toAsmInternalName` promoted `internal`; 24-06 the
    value-class/annotation-class declaration skip now LOCATED at its own `SourceFile`),
    `MetadataModuleExtractor.kt` (24-02 local/anonymous-class skip + generic-typealias
    type-parameter-scope fix), `ClasspathIndex.kt` (24-02 narrow `java/`/`javax/` JDK
    platform-classloader fallback).
  - `kettle-gradle-plugin/src/main` (2 files): `KettleDerivedJarTransform.kt` (24-03 the
    `isKotlinRuntimeJar` three-signal Kotlin-runtime denylist + `resolutionClasspath` param),
    `KettleConsumerGradlePlugin.kt` (24-03 `KETTLE_KOTLIN_VERSION` + populating `resolutionClasspath`).
- **Carried-forward items — resolved or explicitly deferred, confirmed this phase**:
  - `MetadataTypeMapper.classifierRef`'s nested-class-name (dot-vs-`$`) gap (carried since Phase 20,
    flagged at Phase 22/23's close) — **CLOSED** (24-01), unblocking Arrow's own nested
    `Either.Left`/`Ior.Both` and the `LeafAlias = Tree.Leaf` alias-to-nested-type case.
  - EXTRACT-02's `PermittedSubclasses` partial (`AsmClassFacts.permittedSubclassesOf` captured, proven
    never-throws, unconsumed) — **STILL-DEFERRED**, measured reason: the real published
    `arrow-core-jvm-2.2.3.jar` is Java 8 bytecode (class major 52) — JEP 409 sealing is only emitted at
    `-jvm-target 17+`, so Arrow's real `sealed` hierarchies carry no `PermittedSubclasses` attribute
    anywhere; nothing in scope forces its consumption. Cleanly deferrable past v1.2.
  - The `MetadataClassExtractor`/`MetadataTypeMapper` double-diagnostic redundancy (21-05) — confirmed
    unchanged again this phase (cleanup, not required).
  - The nested-plain-class `val`-accessor gap (`name()` vs kotlinc `getName()`, found 24-04) — recorded
    as a located, narrow v1.1-boundary limitation in `24-REACH-LEDGER.md`; no construct verdict depended
    on it; closing it is a shared-mapper change, out of this milestone's scope.
- **Bookkeeping**: `.planning/REQUIREMENTS.md` / `.planning/ROADMAP.md` / `.planning/STATE.md` ALL
  HAND-EDITED directly — `gsd-tools` was NOT used for any of these three files' edits this plan (the
  tracked v1.2-phase-close corruption pattern every prior phase hit was avoided by never invoking the
  corrupting subcommands at all, not by invoking-then-repairing). Every edit reviewed via `git diff -U0`
  before commit; the REQUIREMENTS.md diff confirmed to touch NO requirement ID other than
  CPARITY-06/CVALID-01/CVALID-02's own dedicated rows (the Coverage summary line's re-listing of
  already-Validated IDs, inherited unchanged from the pre-existing sentence, is the only place other IDs
  appear in the diff). Pre-tick proof: `git log --oneline af8d2ab^..HEAD -- .planning/REQUIREMENTS.md`
  EMPTY; `requirements: []` confirmed in all six `24-0{1..6}-PLAN.md` frontmatters (6/6). Coverage line:
  19 Validated / 3 Pending → **22 Validated / 0 Pending**.
- **v1.2 "Consumer-Side TASTY Generation" is COMPLETE: 6/6 phases, 36 plans, 22/22 requirements
  Validated.** Ready for `/gsd:audit-milestone`.

### Phase 23 close (23-05, 2026-09-06)

- **Both-legs phase gate, strictly sequential**: full `./gradlew build --continue` GREEN on 3.3.8
  (`BUILD SUCCESSFUL in 6m 41s`) then 3.8.4 (`BUILD SUCCESSFUL in 6m 58s`); on-disk test XML
  1415 tests / 0 failures / 0 errors (Phase 22 was 1407; +8 = the new `ConsumerTransform*` methods).
  All three purity tasks (`checkFrontendPurity`, `checkModelPurity`, `checkConsumerPurity`) executed
  green on both legs. A dedicated `--rerun` guard over all 5 new + 2 pre-existing `kettle-gradle-plugin`
  test classes: `BUILD SUCCESSFUL in 6m 47s` on 3.3.8.
- **DELIVER-01/02/03 ticked** (the only requirement tick of the phase) — see
  `23-GATE-EVIDENCE.md`, one section per success criterion:
  - DELIVER-01: `ConsumerTransformAcceptanceTest` — real nested `GradleRunner` build, one plugin +
    normal `implementation(...)`, `:compileScala` `SUCCESS` + real JVM execution to `8` + `TASTY`
    attribute on the substituted `runtimeClasspath` jar; `BUILD SUCCESSFUL` 3.3.8 `43s` / 3.8.4 `24s`.
    Artifact transform (`KettleDerivedJarTransform`, `dev.kettle.derived` attribute, `ConsumerMain`
    out of process via `ExecOperations`), not a scalac plugin.
  - DELIVER-02: `ConsumerTransformCachingTest` (4 methods, isolated Gradle user home) — second build
    marker `0` / `UP_TO_DATE`; unrelated touch marker `0`; dependency content-hash bump marker `>= 1`;
    `scalaVersion` `@Input` bump marker `>= 1`. Transform-cache-invalidation granularity.
  - DELIVER-03: `checkConsumerPurity` — new `kettle-consumer` task, `BUILD SUCCESSFUL`, zero
    `org.gradle` on any classpath; `grep -rn "org.gradle" kettle-consumer/src/main/` → none.
- **NO pre-blessed pickler-boundary exception this phase** (contrast Phases 20/21/22, each of which had
  exactly one): `git diff --stat 213833d^..HEAD -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*'
  'kettle-tasty-emitter/src/main/*'` completely empty; `kettle-consumer/src/main` also byte-unchanged.
  All new production code: `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/`
  (`KettleConsumerGradlePlugin.kt`, `consumer/KettleDerivedJarTransform.kt`) + `build.gradle.kts` edits
  (root `publishableModules` += `kettle-metadata-frontend`, `kettle-consumer`; `kettle-gradle-plugin`
  gradlePlugin entry + `kettleTestRepoPublishTasks`; `kettle-consumer` `checkConsumerPurity`).
- **Supporting proof:** `ConsumerTransformVerificationTest` (23-RESEARCH.md Q5, now permanent) — a
  consumer build with dependency verification enabled, `com.example` un-trusted, still compiles Scala 3
  against the Kettle-transformed derived jar; the transform output needs no verification entry.
- **Carried forward to Phase 24, confirmed untouched again**: EXTRACT-02's `PermittedSubclasses`
  partial; `MetadataTypeMapper.classifierRef`'s nested-class-name (dot-vs-`$`) gap (this phase reused
  only top-level `dataEnumSealed` fixture shapes); the 21-05 double-diagnostic redundancy.
- **Bookkeeping**: REQUIREMENTS.md / ROADMAP.md / STATE.md hand-edited; `gsd-tools phase complete "23"`
  run last, its STATE.md frontmatter + ROADMAP Progress-row corruption diffed and hand-reverted before
  commit (same pattern every v1.2 phase close has hit).

### Phase 22 close (22-07, 2026-09-05)

- **Both-legs phase gate, strictly sequential**: full `./gradlew build --continue` GREEN on 3.3.8
  (`BUILD SUCCESSFUL in 7m 59s`, 1407 tests / 0 failures / 0 errors across 8 modules) then 3.8.4
  (`BUILD SUCCESSFUL in 8m 29s`, byte-identical 1407/0/0 counts) — `./gradlew --status` showed one IDLE
  daemon and no `BUSY` before starting; never two builds concurrently. `checkFrontendPurity`/
  `checkModelPurity` both green (executed, not up-to-date). The `--rerun` regression guard (this phase's 15
  test classes plus Phase 19/20/21's 9 permanent ground-truth classes, 24 total, 118 tests each leg)
  re-confirmed green on both legs with fresh, non-overlapping on-disk XML (3.3.8 window `17:55:47Z`–
  `17:56:21Z`; 3.8.4 window `17:56:48Z`–`17:57:21Z` — strictly and entirely later). Both showcases REBUILT
  (not typechecked) on both consumer legs: `examples/feature-showcase/run.sh` and
  `examples/arrow-showcase/run.sh` unmodified for 3.3.8; republish + `scala-cli --scala 3.8.4` override for
  the fast leg — program output byte-identical between legs for `arrow-showcase` (50 lines), identical for
  `feature-showcase` (72 lines) except ONE `new Box(Circle(1.0)) [inferred] = …Box@<hash>` line (a raw JVM
  `Object.toString()` identity hash code, non-deterministic across any two JVM runs, not a per-leg logic
  divergence), exit 0, zero `AssertionError`.
- **No per-leg divergence found in Phase 22's own logic surface** — every executed value
  (`doubled().x`→6, `weight`→15, symbolic `+`→3, `Mirror.ProductOf[Money]` fields→11/"USD",
  `Mirror.SumOf[Shape].ordinal` Circle→1/Square→0, `Money.copy(amount=5)`→8 under a too-new `mv`,
  `Ticket.label.length`→4 for the signed jar, `Coupon.codeLength()`→6 for the MRJAR versioned copy), every
  `TastyAttributionPass.Report`, every SHA-256, and every diagnostic string held identically on 3.3.8 and
  3.8.4. Full evidence, one section per ROADMAP Phase-22 success criterion (1–4) plus a
  boundary/carried-forward section, in
  `.planning/phases/22-extensions-context-params-mirror-version-skew-policy/22-GATE-EVIDENCE.md`.
- **4 requirement IDs ticked — EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05 — the ONLY tick of this
  phase.** Verified via `git log --oneline f2b477e..HEAD -- .planning/REQUIREMENTS.md` (empty before this
  plan's own bookkeeping commit) and `grep -c 'requirements: \[\]'` across all six prior
  `22-0{1..6}-PLAN.md` files (all six matched, count 2 each) that no earlier Phase-22 plan touched the
  file. `git diff -U0` reviewed line by line: the four checkbox flips, four traceability-cell flips, four
  "Validated (both legs)" prose blocks citing `22-GATE-EVIDENCE.md` per criterion, and the recomputed
  Coverage line (`Validated: 16 … Pending: 6`, counted — exactly four moved from Pending to Validated); no
  other requirement ID's checkbox or traceability row was touched (DELIVER-01/02/03, CPARITY-06,
  CVALID-01/02 all stay `Pending`).
- **ROADMAP.md**: Phase 22 bullet + all seven `22-0N-PLAN.md` checkboxes flipped to `[x]`; Progress table
  row → `7/7 | Complete | 2026-09-05`, column-count-matched against the Phase 21 row above it; trailing
  v1.2 paragraph → `4/6 phases, 24 plans complete` (4+7+6+7), naming what Phase 22 shipped.
- **CPARITY-04**: `ExtensionContextParamProofTest` (22-01) + `ExtensionOperatorAliasProofTest` (22-02) drive
  the real `kettle-consumer` assembler over the plain `extContextFixture` jar — a plain extension function
  resolves via Scala 3 dot-syntax, a `context(logger: Logger)` function via implicit `given` and explicit
  leading `using`, and an extension **operator** via symbolic `+`. The operator alias routes through a
  Kettle-authored `Point$package$` facade `Forwarder` (`INVOKESTATIC` to the real `PointKt.plus`); the
  dependency jar's own `PointKt.class`/`WeighingKt.class` are SHA-256-identical before and after assembly.
- **CPARITY-05**: `MirrorFormalValidationTest` (22-03) — its OWN dedicated evidence, not a re-citation of
  Phase 21's opportunistic `DataEnumSealedProofTest`. `Mirror.ProductOf[Money]` both fields, discriminating
  `Mirror.SumOf[Shape].ordinal`, zero hand-rolled `scala.deriving.Mirror` instance in any `src/main` (a
  measured 10-file baseline pins the standard companion Mirror-surface synthesis sites).
- **EXTRACT-04**: `MetadataModuleExtractor.extract()` (+23 lines, commit `db1e45f`, in this phase's own
  front-end module) emits exactly one `<module>`-subject diagnostic for a too-new `mv` and never aborts;
  `MetadataReader.kt` is byte-unchanged (no second `readLenient` call site). Scope bound named: no
  genuinely newer Kotlin metadata format exists to test a real unrecognized-construct against — the
  version-ceiling comparison and module-level emission are what is proven (BOUNDS-01/EXTRACT-02 precedent).
- **DJAR-04**: closed via **full support** on BOTH jar shapes, not the permitted refusal fallback.
  `SignedJarHygiene.kt` (new) strips `*.SF`/`*.RSA`/`*.DSA`/`*.EC` + regenerates the manifest (drops
  `*-Digest` — measured `SHA-384-Digest` from JDK 21 `jarsigner`, not SHA-256 — and `Sealed:`, preserves
  `Multi-Release`); `MultiReleaseJarSupport.kt` (new, step 6.5) patches every `META-INF/versions/N/` class
  copy with the base `.tasty`'s 16-byte UUID via `TastyAttributionPass.uuidOf` +
  `CompanionClassWriter.addTastyAttributes` (no emitter-module visibility widening). Unsigned /
  no-`versions` inputs proven byte-for-byte inert (derived-jar SHA-256 unchanged from `21-03-SUMMARY.md`).
- **`contextReceiverTypes` — VACUOUSLY satisfied** and pinned by `ContextReceiverTypesMeasurementTest`
  (22-01, permanent): the `-Xcontext-receivers` flag is hard-rejected by the pinned kotlinc 2.4.0
  (`error: experimental context receivers are superseded by context parameters. Remove the
  '-Xcontext-receivers' compiler argument…`), and the new-syntax `@Metadata` reports
  `contextParameters=[logger]`, `contextReceiverTypes=[]`. There is no artifact `kettleKotlinVersion=2.4.0`
  can produce that populates the legacy field — the front-end's decision not to implement the fallback is
  vacuously correct; a future kotlinc bump that repopulates it fails this test loudly.
- **Production-code boundary, whole phase (`f2b477e..HEAD`)**: `kettle-model/src/main` byte-unchanged (diff
  empty — no exception exists for it). `kettle-mapper/src/main/…/KotlinToScala3Mapper.kt` +
  `kettle-tasty-emitter/src/main/…/RuntimeBackingSpec.kt` carry ONLY the 22-02 operator-alias change
  (`git log f2b477e..HEAD` on those two trees shows commits `4cf9ed4`/`37e3c3c` and nothing else) — the
  SECOND pre-blessed pickler-boundary exception, alongside the existing `KSourceLocation.UNKNOWN`
  tolerance. `OperatorAliasRuntimeBacking.kt`/`ModuleFacadeRuntimeBacking.kt` ended up byte-unchanged.
  `kettle-metadata-frontend/src/main` (22-04) and `kettle-consumer/src/main` (22-05/22-06) carry in-scope
  new production code for this phase's own front-end and assembler modules.
- **Two Phase-21 partials carried forward, unchanged, to Phase 23/24** (neither a Phase 22 blocker,
  restated so Phase 23's planner does not re-derive them):
  1. **EXTRACT-02's `PermittedSubclasses` partial is STILL open** — Phase 22 built no sealed-hierarchy
     fixture of its own (`MirrorFormalValidationTest` reuses Phase 21's top-level-class `Shape` hierarchy),
     so `AsmClassFacts.permittedSubclassesOf` was neither exercised nor consumed. EXTRACT-02 is NOT
     re-ticked (already Validated in Phase 20).
  2. **`MetadataTypeMapper.classifierRef`'s nested-class-name (dot-vs-`$`) gap is STILL unexercised** —
     `git log f2b477e..HEAD` on the file is empty. 22-CONTEXT.md warned a nested-classifier context
     parameter / extension-receiver type would trigger it; 22-01's `extContextFixture` deliberately used
     top-level types (`kettle.extctx.Point`, `kettle.extctx.Logger`), so it stayed latent.
- **The `MetadataClassExtractor`/`MetadataTypeMapper` double-diagnostic redundancy** (21-05 finding)
  remains untouched — 22-CONTEXT.md's "Deferred Ideas" scoped its cleanup out; 22-04's diagnostic work
  touched `MetadataModuleExtractor` only, a different code path. `SealedRefusalTest` re-run green by this
  gate confirms it is unchanged and still not a dangling-`@Child` risk.
- No `gsd-tools` state/roadmap bookkeeping subcommand was used for the tick itself — `REQUIREMENTS.md`/
  `ROADMAP.md`/`STATE.md` were all hand-edited directly per the tracked corruption history, then
  `git diff` reviewed line by line before committing. (`gsd-tools phase complete "22"` was run AFTER, per
  the orchestrator's instruction, and its STATE.md/ROADMAP.md output was `git diff`'d and hand-reverted
  where it introduced corruption — see the SUMMARY.)
- See `.planning/phases/22-extensions-context-params-mirror-version-skew-policy/22-07-SUMMARY.md` and
  `22-GATE-EVIDENCE.md`.

### Phase 21 close (21-06, 2026-09-05)

- **Both-legs phase gate, strictly sequential**: full `./gradlew build --continue` GREEN on 3.3.8
  (`BUILD SUCCESSFUL in 8m 55s`, 1345 tests/0 failures/0 errors across 8 modules) then 3.8.4
  (`BUILD SUCCESSFUL in 1m 4s`, byte-identical 1345/0/0 counts) — confirmed no `BUSY` Gradle daemon before
  starting, never two builds running concurrently. `checkFrontendPurity`/`checkModelPurity` both green.
  The `--rerun` regression guard (this phase's own 10 test classes plus Phase 19/20's 8 permanent
  ground-truth classes, 18 total) re-confirmed green on both legs with fresh, non-overlapping on-disk XML
  (3.3.8 window `12:22:35Z`-`12:23:04Z`, timestamps `[1788610962, 1788610984]`; 3.8.4 window
  `12:23:20Z`-`12:23:52Z`, timestamps `[1788611005, 1788611032]` — strictly and entirely later). Both
  showcases REBUILT (not typechecked) on both consumer legs: `examples/feature-showcase/run.sh` and
  `examples/arrow-showcase/run.sh` unmodified for 3.3.8; Kettle's modules + each `kotlin-lib` republished
  (cached, no Scala-version-dependent change) then `scala-cli run scala-consumer/Main.scala --scala 3.8.4`
  for the fast leg — program output byte-identical between legs for both showcases (arrow-showcase fully
  identical; feature-showcase identical except one JVM `Object.toString()` identity-hashcode literal, an
  expected non-determinism, not a logic divergence), exit 0, zero `AssertionError`.
- **No per-leg divergence found in Phase 21's own logic surface** — every executed value (`Money`
  copy/unapply, `Suit`/`Palette` values/fromOrdinal/valueOf, the two-level sealed match, `Mirror`
  derivation, the derived-jar SHA-256 pair, the substitution controls) held identically on 3.3.8 and 3.8.4;
  the two recorded differences (the dotty `E029` exhaustivity diagnostic's severity WORDING, and the one
  JVM identity-hashcode literal in feature-showcase) are both independently well-understood, expected,
  non-substantive artifacts, not Kettle-side divergences. Full evidence, one section per ROADMAP Phase-21
  success criterion (1-4) plus a boundary/carried-forward section, in
  `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-GATE-EVIDENCE.md`.
- **5 requirement IDs ticked — DJAR-01, DJAR-02, DJAR-03, CPARITY-02, CPARITY-03 — the ONLY tick of this
  phase.** Verified via `git log --oneline 806e16d..HEAD -- .planning/REQUIREMENTS.md` (empty before this
  plan's own commit) and `grep -c 'requirements: \[\]'` across all five prior `21-0{1..5}-PLAN.md` files
  (all five matched) that no earlier Phase-21 plan touched the file. `git diff --numstat`: `33 added / 11
  removed` lines — the five checkbox flips, five traceability-cell flips, five "Validated" prose blocks, and
  the recomputed Coverage line (`Validated: 12 ... Pending: 10`, counted, not assumed); `git diff -U0`
  confirmed no other requirement ID's checkbox or traceability row was touched.
- **ROADMAP.md**: Phase 21 bullet + all six `21-0N-PLAN.md` checkboxes flipped to `[x]`; Progress table row
  → `6/6 | Complete | 2026-09-05`, column-count-matched against the Phase 20 row above it; trailing v1.2
  paragraph → `3/6 phases, 17 plans complete`, naming what Phase 21 shipped.
- **Two hazards/partials carried forward explicitly for Phase 22's awareness** (not new information — named
  in 21-01's own summary and Phase 20's close, restated here so Phase 22's planner does not have to
  re-derive them from five separate SUMMARY.md files):
  1. **EXTRACT-02's `PermittedSubclasses` partial is STILL open** — `AsmClassFacts.permittedSubclassesOf`
     remains referenced only in its own KDoc; no call site in `kettle-metadata-frontend/src/main` consumes
     it (confirmed by this gate's own re-check). Phase 21's sealed-hierarchy classification reads
     `KmClass.sealedSubclasses` from Kotlin's own `@Metadata` directly and never cross-checks the JVM
     `PermittedSubclasses` attribute. EXTRACT-02 itself is NOT re-ticked (already Validated in Phase 20).
  2. **`MetadataTypeMapper.classifierRef`'s nested-class-name gap is STILL unexercised** — confirmed via
     `git log 806e16d..HEAD` on the file (empty). Phase 21's own fixture deliberately used TOP-LEVEL classes
     for its sealed hierarchy (21-01's own decision, `21-RESEARCH.md` Open Question 2) specifically to
     sidestep this gap, so it remains untested. If Phase 22 or later needs a nested-class sealed subclass or
     supertype reference, this gap will need addressing then.
  3. **The `MetadataClassExtractor`/`MetadataTypeMapper` double-diagnostic redundancy for a missing sealed
     subclass** (21-05's own measured finding, re-confirmed by this gate) is a minor, non-blocking,
     pre-existing verbosity issue in unchanged shipped code — available for a future cleanup pass, not a
     Phase 21 blocker, not a dangling-`@Child` risk.
  4. **`Mirror` derivation held on the first try for both `Mirror.ProductOf`/`Mirror.SumOf`** — no open
     partial here, but CPARITY-05 (Phase 22's own requirement) is explicitly NOT ticked by this plan despite
     the opportunistic proof.
- No `gsd-tools` state/roadmap bookkeeping subcommand was used for this task at all — `REQUIREMENTS.md`/
  `ROADMAP.md`/`STATE.md` (this file, including its own frontmatter) were all hand-edited directly per the
  tracked corruption history, then diffed line-by-line before committing; no repair was needed.
- See `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-06-SUMMARY.md` and
  `21-GATE-EVIDENCE.md`.

### Phase 21 — 21-01 data/enum/sealed fixture set + MemberKind measurement (2026-09-05)

- **New `kettle.dataenum.*` fixture set** (`kettle-testkit`'s `dataEnumSealedFixture` source set, a third
  parallel plain-kotlinc library mirroring `coreFixture`'s pattern verbatim): `Money`/`Ratio` (2-property
  data class + a user-`toString`-override variant), `Palette`/`Suit` (3-entry bodied-entry enum + a minimal
  3-entry enum with no bodied entry and no declared member), `Shape`/`ShapeExtras` (a genuinely 2-level,
  multi-file sealed hierarchy built entirely from TOP-LEVEL classes, per 21-RESEARCH.md Open Question 2 —
  sidesteps the known `MetadataTypeMapper.classifierRef` dot-vs-`$` nested-name gap). Wired into
  `:kettle-testkit:test` (jar), `:kettle-metadata-frontend:test` (jar, non-purity-scanned), and
  `:kettle-compiler-plugin:test` (original sources, for 21-02's differential IR oracle).
- **`DataEnumSealedFixtureHygieneTest`** (6 tests, permanent CI regression guard): unsigned/single-release/
  `dev.kettle`-free jar, all 10 locked class entries present, and the load-bearing MEASURED fact — Palette's
  ASM `InnerClasses` attribute lists ONLY `kettle/dataenum/Palette$GREEN` (the bodied entry), never `$RED`/
  `$BLUE`.
- **`SynthesizedMemberKindProbeTest`** (6 tests, measurement only, zero production code) answers
  21-RESEARCH.md's Open Question 1. **FILTER DECISION: kind-based** — every Kotlin-generated data-class
  member (`Money`/`Circle`: `copy`/`component1`/`component2`/`equals`/`hashCode`/`toString`) reads
  `MemberKind.SYNTHESIZED`, and `Ratio`'s user-overridden `toString` reads `DECLARATION`. **A second,
  unanticipated measured finding**: an enum's `values`/`valueOf`/`entries` never appear in
  `KmClass.functions`/`.properties` AT ALL (`Palette`/`Suit` both measured empty besides `Palette`'s own
  user-declared `label`, which correctly reads `DECLARATION`) — so `MetadataMemberExtractor` needs NO
  enum-specific synthesized-member filter, only the data-class one. 21-02 Task 1 consumes this directly.
- 1 Rule-3 auto-fix (missing `testImplementation(libs.asm.tree)` on `kettle-testkit`, needed for
  `ClassNode`-level `innerClasses`/`sourceFile` reads); 1 self-corrected measurement (first test-run
  surfaced that the plan's anticipated enum-filter shape didn't match reality — corrected before commit,
  per this project's own "measured, not assumed" discipline).
- `./gradlew :kettle-testkit:test --tests "*DataEnumSealedFixtureHygieneTest*" :kettle-metadata-frontend:test
  --tests "*SynthesizedMemberKindProbeTest*"` green; `checkFrontendPurity`/`checkModelPurity` both green; the
  `--rerun` regression guard (`ToyFixtureHygieneTest`, `CoreFixtureHygieneTest`) green. 21-01 ticked NO
  requirement IDs (`requirements: []`); zero production code changed in
  `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend/src/main`
  (`git status --porcelain` confirmed empty on all four). See
  `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-01-SUMMARY.md`.

### Phase 21 — 21-05 sealed refusal + derived-jar substitution negative controls (2026-09-05)

- **`SealedRefusalTest`** (`kettle-consumer/src/test`, 5 tests) proves criterion 3's cross-class refuse-to-
  seal negative control composes for free from shipped, unchanged code (`21-RESEARCH.md` Pattern 3): a
  byte-for-byte COPY of the `dataEnumSealedFixture` jar with exactly `kettle/dataenum/Square.class` omitted
  (the original fixture jar untouched) is skipped with a located front-end diagnostic (MEASURED: two
  diagnostics for the same root cause, not the plan's assumed one — see Measured Evidence below), the
  mapper refuses `SEALED_HIERARCHY_NOT_EMITTABLE` naming `Polygon` (the hierarchy level that lost a child),
  every other class still extracts and maps (skip-with-warning, never abort), `Polygon` is emitted with
  `isSealed == false` and zero annotations (no dangling `@Child`), and the refusal does NOT cascade up to
  `Shape` (level 1 stays sealed). The real production `DerivedJarAssembler.assemble()` on this input does
  NOT throw (MEASURED correction of the plan's own assumption — 21-03 deliberately removed the hard
  `check(mapped.unsupported.isEmpty())`) and instead surfaces the refusal via `mapperUnsupported`.
- **`DerivedJarSubstitutionTest`** (`kettle-testkit/src/test`, 4 tests) re-confirms
  `19-SPIKE-VERDICT.md` section 1's "original jar first on the classpath" control against the REAL
  `kettle-consumer` assembler (never Phase 19's throwaway helper), both Scala 3 matrix legs strictly
  sequential: Control A (original jar alone) fails `-Werror` compilation (`Money`'s plain Kotlin `copy()`
  erases to positional Java params `x$0`/`x$1`, rejecting the named argument `amount`); Control B (derived
  jar alone) compiles and executes to `5`; Control C (`[original, derived]`, original first) fails
  identically to A; Control D (`[derived, original]`) compiles AND real JVM execution (explicit classpath
  order) returns `5` — the derived jar's TASTY-attributed classes resolve even with the original
  transitively present. Both legs' compiler text is byte-identical this run (unlike some prior per-leg
  severity divergences).
- **Two measured findings correcting this plan's own task-level assumptions, both Rule 1, neither
  requiring production code**: (1) the front end reports the missing subclass TWICE, not once —
  `MetadataClassExtractor.toKSealedSubclass`'s own skip plus an independent re-resolution of the same
  missing classifier via `MetadataTypeMapper.classifierRef` when building its `KTypeRef`; recorded as a
  diagnostic-verbosity redundancy, not a bug (confirmed no dangling `@Child` results either way); (2) the
  real production assembler does not throw on a non-fatal mapper refusal (21-03's own deliberate design,
  already documented in that plan's key-decisions) — the test asserts the actual `mapperUnsupported`-
  surfacing behavior instead of the plan's assumed `assertThrows`.
- Both Scala 3 matrix legs, strictly sequential (no `BUSY` daemon confirmed before starting; test-report
  XML timestamps `12:00:31.995Z` (3.3.8) strictly precedes `12:01:04.701Z` (3.8.4)):
  `DerivedJarSubstitutionTest` 4/4 on both legs. Full regression: `:kettle-consumer:test --rerun` green;
  `:kettle-testkit:test --tests "*DataEnumSealedProofTest*" --rerun -PscalaTestVersion=3.3.8` green (10/10,
  no regression from either new control).
- Zero production code changed anywhere (`git status --porcelain` on `kettle-model`/`kettle-mapper`/
  `kettle-tasty-emitter`/`kettle-metadata-frontend`/`kettle-consumer` `src/main` all confirmed empty). 21-05
  ticked NO requirement IDs (`requirements: []`); `.planning/REQUIREMENTS.md` untouched. See
  `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-05-SUMMARY.md`.

### Phase 21 — 21-04 data/enum/sealed rung-3 proof via the real kettle-consumer assembler (2026-09-05)

- **`DataEnumSealedProofTest`** (`kettle-testkit/src/test`, 10 tests) drives the REAL `dev.kettle.consumer.DerivedJarAssembler`
  (21-03's production module, never Phase 19's throwaway helper) over the plain `dataEnumSealedFixture` jar
  and proves CPARITY-02/CPARITY-03/DJAR-01/DJAR-02's rung-3 bar with real `scalac -Werror` compilation + real
  JVM execution, every assertion through `ConsumerJarOracle.assertRoundTrips` (7 uses) except the two
  non-execution-shaped controls (the compile-failure falsifiability control and the Mirror.SumOf raw-value
  read). `kettle-testkit/build.gradle.kts` gained `testImplementation(project(":kettle-consumer"))`
  (test scope only, no cycle — `kettle-consumer/src/main` never depends on `kettle-testkit`).
- **Data class (`Money`)**: `copy`/pattern-match-`unapply` round-trip to `8`; equality + `productArity` to
  `2`. **Enums**: `Suit.values.length + Suit.fromOrdinal(2).ordinal == 5`; the BODIED-entry enum
  `Palette.values.length + Palette.valueOf("GREEN").ordinal == 4` — the documented `Palette`/`GREEN`
  contingency (21-03-SUMMARY.md: the per-entry body override surfaces via `DerivedJar.mapperUnsupported`
  rather than crashing) was never invoked; `Palette` executed correctly on the FIRST run on both legs, and
  `Suit` independently proves the same bar regardless.
- **Sealed hierarchy (`Shape`/`Circle`/`Polygon`/`Square`/`Triangle`, genuinely multi-file, two levels
  deep)**: level 1 (`Circle` vs. `Polygon`) proven in isolation with a stubbed `poly()`; level 2 (`Square`
  vs. `Triangle`) proven combined with the real level-1 `area`, executing `area(Circle(1)) + area(Square(2))
  + area(Triangle(3, 4)) == 33`, both with NO fallback `case _` branch anywhere. **The load-bearing
  falsifiability control**: a consumer that omits the `Triangle` branch FAILS `-Werror` compilation with a
  measured dotty `E029` exhaustivity diagnostic on both legs (a hard `Error` on 3.3.8, a `-Werror`-promoted
  `Warning`+error on 3.8.4 — same substance, different severity wording, consistent with
  `19-SPIKE-VERDICT.md`'s previously measured per-leg severity pattern) — proving the hierarchy genuinely
  sealed, not merely a coincidentally complete-looking match.
- **`Mirror` derivation** (proven opportunistically, explicitly NOT ticking CPARITY-05):
  `Mirror.ProductOf[Money].fromProduct((7, "GBP")).amount == 7`; `Mirror.SumOf[Shape].ordinal(Circle(1))`
  measured as `1` on BOTH legs (recorded as a measured fact, not hardcoded as an expected constant in the
  test itself, per the plan's own instruction that a Mirror.Sum's child order is measured, not guaranteed).
- **Measured `TastyAttributionPass.Report` for the whole data/enum/sealed fixture, identical both legs**:
  `patched=[Circle.class, Money.class, Palette.class, Polygon.class, Ratio.class, Shape.class, Square.class,
  Suit.class, Triangle.class]`, `created=[]`, `alreadyAttributed=[]`,
  `runtimeBacking.backed=[Circle.class, Circle$.class, Money.class, Money$.class, Palette.class,
  Palette$.class, Ratio.class, Ratio$.class, Square.class, Square$.class, Suit.class, Suit$.class,
  Triangle.class, Triangle$.class]`, `runtimeBacking.skipped=[]` (DJAR-02's bar, both legs);
  `mapperUnsupported` carries exactly the one already-tracked `Palette.GREEN` "04-02 Decision A" entry.
- **Both Scala 3 matrix legs, strictly sequential** (no `BUSY` daemon confirmed before starting; 3.3.8's
  test-report XML timestamp `13:48:11` strictly precedes 3.8.4's `13:49:07`): `DataEnumSealedProofTest`
  10/10 on both legs; the Phase 19/20 regression guards (`ConsumerJarProofTest` 6/6, `CoreSurfaceProofTest`
  9/9) unaffected on both legs; `:kettle-consumer:test` and `:kettle-metadata-frontend:test --rerun` both
  green.
- Zero deviations — plan executed exactly as written; the one documented contingency (Palette/GREEN) was
  anticipated by the plan itself and never needed to be invoked. Task 3 (both-legs verification) produced no
  file changes, so it carries no task commit of its own; Tasks 1/2 committed atomically
  (`4a4f186`/`c33e004`). 21-04 ticked NO requirement IDs (`requirements: []`); zero production code changed
  in `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` (`git status --porcelain` confirmed empty on all
  three); `.planning/REQUIREMENTS.md` untouched. See
  `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-04-SUMMARY.md`.

### Phase 21 — 21-03 the real kettle-consumer derived-jar assembler (2026-09-05)

- **New `kettle-consumer` module** (registered in `settings.gradle.kts`, deliberately NOT in
  `publishableModules` — publishing is Phase 23's job): depends on `kettle-metadata-frontend` +
  `kettle-mapper` + `kettle-tasty-emitter`, all three unchanged, never on `kettle-testkit`. A resolvable
  `dataEnumSealedFixture` configuration mirrors `kettle-metadata-frontend`'s own fixture-jar-as-file
  pattern, introducing no dependency cycle.
- **`DerivedJarAssembler.assemble(plainJar, classpath, workRoot, outJar)`** promotes Phase 19's throwaway
  `kettle-testkit/src/test/.../DerivedJarAssembler.kt` to production code: the same 7-step composition
  (fresh work dir → copy-first explode → `KotlinToScala3Mapper().map` → `Scala3TastyEmitter().writeTo` per
  unit → runtime-backing-sidecar guard → `TastyAttributionPass.run` → deterministic re-jar), but extracting
  its own `KModule` internally via `MetadataModuleExtractor.extractFrom` — no caller-supplied `KModule`
  anywhere on the primary API.
- **`ConsumerMain.main(plainJar, outJar, [classpathRoot...])`** — the headless entry point mirroring
  `TastyAttributionMain`'s shape, discharging that file's own "needs a v1.2 caller" open item
  (`19-SPIKE-VERDICT.md` §6). No build-tool wiring — that stays Phase 23's job.
- **16/16 new tests green**, all against the REAL `dataEnumSealedFixture` jar, no scalac anywhere in this
  plan. Measured evidence: derived jar SHA-256 identical across two independent assemblies
  (`13fa6cb6c621f82c9831127cebde4fc0771fe62a79ed6e6c9a4cbcfbb3acabcf`); input fixture jar SHA-256 and
  mtime unchanged before/after assembly
  (`f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48` both times); zero orphan `.tasty`
  entries (every `.tasty`'s sibling `.class` carries the matching TASTY-attribute UUID) — the 3.8.4-only
  bare-`.tasty` compile-time trap can never be armed by this assembler's own output.
- **One genuine Rule-2 fix, confined to `kettle-consumer/src/main` only**: the throwaway helper's verbatim
  `check(mapped.unsupported.isEmpty())` would hard-abort on `Palette.GREEN`'s real, measured
  `hasBodyOverride=true` entry — a pre-existing, documented `kettle-mapper` "04-02 Decision A" limitation
  (a per-entry enum method body is dropped and reported, never silently mangled) that the mapper itself
  already tolerates and continues past. Fixed by removing the hard `check()` and adding
  `DerivedJar.mapperUnsupported: List<UnsupportedFeature>` so this channel is surfaced, never swallowed and
  never fatal — mirroring the front-end's own "skip with warning, never abort" discipline. `kettle-mapper`/
  `kettle-tasty-emitter`/`kettle-model` `src/main` confirmed byte-unchanged (`git status --porcelain`
  empty). This is the exact, already-anticipated outcome 21-CONTEXT.md named ("if a later plan's
  mapper/assembler integration finds it gets refused ... that is an expected, already-designed-for
  outcome ... not a regression").
- `./gradlew :kettle-consumer:test --rerun` green (16/16, all three test classes);
  `:kettle-testkit:test --tests "*DerivedJarAssemblyTest*" --tests "*ConsumerJarProofTest*" --tests
  "*CoreSurfaceProofTest*" --rerun` green (18/18, Phase 19/20 evidence unaffected);
  `checkFrontendPurity`/`checkModelPurity` both green. 21-03 ticked NO requirement IDs
  (`requirements: []`); zero production code changed in `kettle-model`/`kettle-mapper`/
  `kettle-tasty-emitter` (`git status --porcelain` confirmed empty on all three); Phase 19's throwaway
  `DerivedJarAssembler.kt` left byte-unchanged (`git diff --exit-code` confirmed);
  `.planning/REQUIREMENTS.md` untouched. See
  `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-03-SUMMARY.md`.

### Phase 21 — 21-02 metadata front-end extraction gaps: synthesized-member filter + hasBodyOverride (2026-09-05)

- **`MetadataMemberExtractor.isSynthesizedMember`** implements 21-01's measured `FILTER DECISION: kind-based`
  verbatim — `owner.isData && kind == MemberKind.SYNTHESIZED`, no name heuristic, no enum-specific branch (an
  enum's `values`/`valueOf`/`entries` never appear on the metadata surface at all). `OwnerFacts(isData, kind)`
  threaded through `extractFunction`/`extractProperty` with a safe `OwnerFacts.NONE` default so every
  pre-existing Phase-20 test call site stayed source-compatible; all four production call sites now pass
  explicit owner context. Filtered members drop silently, never touching `diagnostics`.
- **`KEnumEntry.hasBodyOverride`** now reads `AsmClassFacts.innerClassNamesOf(classFile.node)` instead of a
  hardcoded `false` — `Palette`'s entries extract as `RED(false)`, `GREEN(true)`, `BLUE(false)`, in ordinal
  order; `Suit`'s three entries are all `false`.
- **`DataEnumSealedDifferentialTest`** (`kettle-compiler-plugin/src/test`, 4 tests, `DifferentialEquivalenceTest`
  left byte-unchanged): compiles the `kettle.dataenum.*` fixture once through the shipped IR-plugin oracle,
  diffs it against the metadata front-end's own extraction of the SAME compile output. All 4 green:
  structural equality, zero metadata-path diagnostics, per-construct attribution (`Money`/`Ratio`,
  `Palette`/`Suit` with `hasBodyOverride`, the full `Shape`/`Circle`/`Polygon`/`Square`/`Triangle` sealed
  hierarchy), falsifiability control.
- **Two genuine, previously-latent bugs found and fixed, both first exposed by this plan's own first-ever
  `ENUM_CLASS` extraction through either front-end** (both Rule 1 — see `21-02-SUMMARY.md` for full detail):
  1. `MetadataClassExtractor`'s supertype partition treated `kotlin/Enum` as an ordinary resolvable
     classifier; it has no physical `.class` file in `kotlin-stdlib` (like `kotlin/Any`), so every enum
     extraction emitted a spurious "unresolved supertype" diagnostic — fixed by recognizing `kotlin/Enum` by
     name, mirroring the existing `kotlin/Any` special case.
  2. `IrModuleExtractor` (the IR ORACLE itself, `kettle-compiler-plugin/src/main` — outside this phase's
     `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` "do not touch" boundary) never filtered
     `IrProperty.isFakeOverride`, unlike its sibling function filter — every real `enum class` genuinely
     inherits `name`/`ordinal` as real `FAKE_OVERRIDE` `IrProperty` declarations from `kotlin.Enum<T>`, so
     both leaked into `Palette`/`Suit`'s `KClassDecl.properties` on the IR side. Fixed with the same
     `!isFakeOverride` guard the function path already has; confirmed harmless downstream (`mapEnumClass`
     never reads `properties` for an `ENUM_CLASS`) by re-running the FULL `kettle-compiler-plugin`/
     `kettle-mapper`/`kettle-tasty-emitter` regression suites (all green).
- `./gradlew :kettle-metadata-frontend:test :kettle-compiler-plugin:test --tests
  "dev.kettle.plugin.DataEnumSealedDifferentialTest" --tests "dev.kettle.plugin.DifferentialEquivalenceTest"
  --tests "dev.kettle.plugin.IrModuleExtractorTest" --rerun` green; `checkFrontendPurity`/`checkModelPurity`
  both green; full `kettle-compiler-plugin`/`kettle-mapper`/`kettle-tasty-emitter` test suites green. 21-02
  ticked NO requirement IDs (`requirements: []`); zero production code changed in
  `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` (`git status --porcelain` confirmed empty on all
  three); `.planning/REQUIREMENTS.md` untouched. See
  `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-02-SUMMARY.md`.

### Phase 20 close (20-07, 2026-09-05)

- **Both-legs phase gate, strictly sequential**: full `./gradlew build --continue` GREEN on 3.3.8
  (`BUILD SUCCESSFUL in 8m 41s`, 1286 tests/0 failures/0 errors across 7 modules) then 3.8.4
  (`BUILD SUCCESSFUL in 9m 15s`, byte-identical 1286/0/0 counts) — confirmed no `BUSY` Gradle daemon before
  starting, never two builds running concurrently. `checkFrontendPurity`/`checkModelPurity` both green.
  The `--rerun` regression guard (this phase's own 9 test classes plus Phase 19's 4 permanent ground-truth
  classes) re-confirmed green on both legs with fresh on-disk XML. Both showcases REBUILT (not
  typechecked) on both consumer legs: `examples/feature-showcase/run.sh` and `examples/arrow-showcase/run.sh`
  unmodified for 3.3.8; Kettle's modules + each `kotlin-lib` republished (cached, no Scala-version-dependent
  change) then `scala-cli run scala-consumer/Main.scala --scala 3.8.4` for the fast leg — output
  byte-identical between legs for both showcases, exit 0, zero `AssertionError`.
- **No per-leg divergence found anywhere in Phase 20's own surface** — every construct (rung-3 executed
  values, `TastyAttributionPass.Report`, differential-equivalence result, showcase output) held identically
  on 3.3.8 and 3.8.4. Full evidence, one section per ROADMAP Phase-20 success criterion (1-5), in
  `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-GATE-EVIDENCE.md`.
- **6 requirement IDs ticked — EXTRACT-01, EXTRACT-02, EXTRACT-03, EXTRACT-05, EXTRACT-06, CPARITY-01 —
  the ONLY tick of this phase.** Verified via `git log --oneline 9f03f9a..HEAD -- .planning/REQUIREMENTS.md`
  (empty before this plan's own commit) and `grep -c 'requirements: \[\]'` across all six prior
  `20-0{1..6}-PLAN.md` files (all six matched) that no earlier Phase-20 plan touched the file.
  `git diff --numstat`: `44 added / 13 removed` lines — the six checkbox flips, six traceability-cell
  flips, six "Validated" prose blocks, and the recomputed Coverage line; `git diff -U0` confirmed zero
  mention of EXTRACT-04 or any Phase-21/22/23/24 requirement row. EXTRACT-02's tick documents one explicit
  partial: `AsmClassFacts.permittedSubclassesOf` (the `PermittedSubclasses` field EXTRACT-02 names) is
  captured and proven never-throws, but not yet consumed by any mapping logic — no Phase 20 fixture has a
  sealed hierarchy to consume it against; deferred to Phase 21 alongside the sealed-hierarchy construct,
  named explicitly rather than silently folded into a full "done" — the same discipline BOUNDS-01/02 used
  in v1.1.
- **ROADMAP.md**: Phase 20 bullet + all seven `20-0N-PLAN.md` checkboxes flipped to `[x]`; Progress table
  row → `7/7 | Complete | 2026-09-05`, column-count-matched against the Phase 19 row above it; trailing v1.2
  paragraph → `2/6 phases, 11 plans complete`, naming what Phase 20 shipped.
- **Two hazards carried forward explicitly for Phase 21's awareness** (named in 20-02/20-03/20-04's own
  summaries and in `20-GATE-EVIDENCE.md`, not new information, but restated here so Phase 21's planner does
  not have to re-derive them from six separate SUMMARY.md files):
  1. **The 3.8.4-only bare-`.tasty` compile-time-resolution trap** (originally measured in 19-02): a
     standalone `.tasty` file with no matching TASTY-attributed sibling `.class` is fully inert at COMPILE
     time on 3.3.8, but on 3.8.4 it actually COMPILES against (`p.x` typechecks with NO `.class` at all) —
     RUNG-3 EXECUTION still fails unconditionally on BOTH legs, so the derived-jar requirement itself is
     unaffected, but Phase 21's real derived-jar assembler must never leave an un-backed `.tasty` file
     reachable on a consumer's classpath without its matching attributed `.class`, or 3.8.4 specifically
     could produce a misleading compile-success-then-runtime-crash that 3.3.8 would never exhibit.
  2. **The measured `TastyAttributionPass.Report` shape for a `@JvmMultifileClass` facade** (20-06,
     re-confirmed by this plan's `--rerun`, verbatim): `patched=[Crate.class, EnglishGreeter.class,
     Greeter.class, Point.class, Registry.class, Sink.class, Widget.class]`, `created=[]`,
     `alreadyAttributed=[UtilsA$package.class, UtilsB$package.class]`,
     `runtimeBacking.backed=[Crate.class, EnglishGreeter.class, Point.class, Registry$.class,
     UtilsA$package$.class, UtilsB$package$.class, Widget$.class, Widget.class]`,
     `runtimeBacking.skipped=[]`. The real facade host class (`Utils.class`) is never itself patched or
     backed — only the two per-file synthetic `$package` module classes are, each carrying a thin
     `INVOKESTATIC` forwarder onto the shared host, coexisting without conflict. This is exactly the shape
     Phase 21's real assembler (replacing the throwaway `DerivedJarAssembler`) must reproduce when it drives
     `RuntimeBackingPass` over a copied work dir.
- No `gsd-tools` state/roadmap bookkeeping subcommand was used for this task — `REQUIREMENTS.md`/
  `ROADMAP.md`/`STATE.md` were all hand-edited directly per the tracked corruption history, then diffed
  line-by-line before committing; no repair was needed.
- See `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-07-SUMMARY.md` and
  `20-GATE-EVIDENCE.md`.

### Phase 20 — 20-06 rung-3 both-legs proof: CoreSurfaceProofTest (CPARITY-01) (2026-09-05)

- **`CoreSurfaceProofTest`** (`kettle-testkit/src/test`, 9 tests) closes CPARITY-01's evidence loop end to
  end: drives the REAL `MetadataModuleExtractor.extractFrom(coreFixtureJar, [kotlinStdlibJar])` front-end
  over the plain, un-Kettle'd `coreFixture` jar (never a hand-built `KModule` stand-in) and feeds the
  extracted `KModule` into Phase 19's unchanged throwaway `DerivedJarAssembler`. Every rung-3 test uses
  `ConsumerJarOracle.assertRoundTrips` (never stopping at `.success`): `Point` (`p.x + p.sum()` → `4`, a
  native Scala field); `Crate<out T>`/`Sink<in T>` (declaration-site widening/narrowing typechecks and
  executes to `7`/`1`); `Greeter`/`EnglishGreeter` (interface dispatch → `"hi bob"`, the contingent
  construct held on first try); `Registry` (`greet()` → `"registry"`, `size` → `3`); `Widget` companion
  (`Widget.create(5).id` → `5`, reached as the real Scala companion); the `UtilsA.kt`/`UtilsB.kt`
  `@JvmMultifileClass` facade (`alpha(1)+beta(3)+alphaTag.length` → `13`, consumer source asserted to never
  name `"Utils"`/`"$package"`).
- **Measured `TastyAttributionPass.Report` for the whole core fixture** (verbatim, either leg):
  `patched=[Crate.class, EnglishGreeter.class, Greeter.class, Point.class, Registry.class, Sink.class,
  Widget.class]`, `created=[]`, `alreadyAttributed=[UtilsA$package.class, UtilsB$package.class]`;
  `runtimeBacking.backed=[Crate.class, EnglishGreeter.class, Point.class, Registry$.class,
  UtilsA$package$.class, UtilsB$package$.class, Widget$.class, Widget.class]`,
  `runtimeBacking.skipped=[]`. Confirms the two multifile-facade parts' own synthetic `$package` module
  classes are backed against the SAME shared `kettle/core/Utils` host without conflict — the real host
  class itself is never patched or backed, only the two per-file synthetic module classes are (a thin
  `INVOKESTATIC` forwarder each). This is the exact shape Phase 21's real assembler inherits.
- **A genuine, previously-latent `ConsumerJarOracle` gap found and fixed**: `EnglishGreeter(who: String)`'s
  real kotlinc-compiled constructor calls `kotlin.jvm.internal.Intrinsics.checkNotNullParameter` at JVM
  EXECUTION time — bytecode a Scala 3 consumer resolves entirely through TASTY at COMPILE time still needs
  kotlin-stdlib on the classpath at EXECUTION time. Phase 19's toy fixture (`Point`/`Box`, Int-only members)
  never exercised this path. Fixed by adding kotlin-stdlib (borrowed via `kotlin.Unit`'s own class file) to
  `ConsumerJarOracle.run`'s execution classpath — confirmed backward-compatible (Phase 19's own
  `ConsumerJarProofTest`/`DerivedJarAssemblyTest` re-verified green after the change).
- **Both matrix legs, strictly sequential** (3.3.8 fully completed before 3.8.4 started, confirmed via
  on-disk XML test-report timestamps): `CoreSurfaceProofTest` 9/9 green on BOTH legs, `ConsumerJarProofTest`
  6/6 green on BOTH legs (regression guard). No per-leg divergence found — every construct held identically
  on 3.3.8 and 3.8.4.
- `./gradlew :kettle-testkit:test :kettle-metadata-frontend:test :kettle-compiler-plugin:test --tests
  "dev.kettle.plugin.DifferentialEquivalenceTest"` green; `checkFrontendPurity`/`checkModelPurity` both
  green. 20-06 ticked NO requirement IDs (`requirements: []`, matching this phase's established per-plan
  discipline — CPARITY-01 bookkeeping is deferred to 20-07); zero production code changed outside
  `kettle-testkit` (`git status --porcelain` on `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`
  confirmed empty). See
  `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-06-SUMMARY.md`.

### Phase 20 — 20-05 differential-equivalence harness (EXTRACT-05) (2026-09-04)

- **`KModuleNormalizer`** (`kettle-compiler-plugin/src/test`) makes two independently-extracted `KModule`
  trees comparable by plain `data class` equality: zeroes `KSourceLocation.line` (the ONE Audit-1
  expected-divergent field, `19-SPIKE-VERDICT.md` §4) on every location-bearing declaration, and sorts every
  list whose order is NOT semantic (files, classes, functions, properties, typealiases, superInterfaces,
  nested, secondaryConstructors) — deliberately leaving `primaryConstructorParams`/`valueParameters`/
  `typeParameters`/`enumEntries` untouched (their order IS semantic, `20-RESEARCH.md` "Don't Hand-Roll" row
  3). Its `describe(...)` walks both normalized trees POSITIONALLY (both sides are two extractions of the
  SAME compile, so after deterministic ordering every matching construct sits at the same index) and names
  the exact file/class/member/field that diverged. Proven by 3 self-tests (idempotence, order-invariance,
  line-invariance with zero reported divergence).
- **`DifferentialEquivalenceTest`** (`kettle-compiler-plugin/src/test`, never `kettle-metadata-frontend` —
  `checkFrontendPurity` forbids kctfork/kotlin-compiler there) compiles all five core-fixture `.kt` files
  ONCE via `KettleCompilation.compileFiles`, takes the IR-plugin's own extracted `KModule` as the oracle, and
  points `MetadataModuleExtractor.extractFrom` at that SAME compile's `.class` output directory. 4/4 tests
  green: normalized structural equality; zero metadata-path diagnostics on the clean fixture; independent
  per-construct attribution across all five locked rung-3 constructs (`Point`, `Greeter`/`EnglishGreeter`,
  `Crate<out T>`, `Sink<in T>`, `Registry`/`Widget.Companion`, the `UtilsA.kt`/`UtilsB.kt` multifile facade);
  and a falsifiability control proving a single perturbed field (a renamed function) surfaces as exactly one
  named divergence line, not a vacuous always-pass harness.
- **Three genuine metadata-front-end bugs found and fixed** (all confined to
  `kettle-metadata-frontend/src/main`, zero changes to `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`):
  (1) `MetadataClassExtractor`'s nested-class `KClassDecl.simpleName` carried the dot-qualified metadata tail
  (`"Widget.Companion"`) instead of the bare relative name (`"Companion"`) `IrModuleExtractor` uses for a
  DECLARATION's own name — fixed with `tail.substringAfterLast('.')`, confirmed against IR's own asymmetric
  convention (a declaration's `simpleName` is bare; a *reference*'s `KTypeRef.simpleName` correctly stays
  dot-qualified, deliberately untouched); (2) `MetadataTypeMapper.classifierRef` unconditionally resolved
  EVERY classifier through `ClasspathIndex`, and Kotlin's own built-in/magic types (`Any`, `Int`, `Long`,
  `String`, `CharSequence`, `Comparable`, `Number`, `Throwable`, `Array`, `Enum`, `Annotation`, the
  collection interfaces, the primitive array types) have NO physical `.class` file in ANY real jar (MEASURED:
  `unzip -l` against the real `kotlin-stdlib-2.4.0.jar` — zero matches for all 34 names checked) — every
  ordinary type reference was flooding the diagnostics list; fixed with a small, cited
  `KOTLIN_BUILTIN_CLASSIFIERS` set that skips both the resolve call and the diagnostic for these names only;
  (3) `MetadataTypeMapper.toKTypeParam`'s `upperBounds` was empty for an unbounded type parameter
  (`Crate<out T>`/`Sink<in T>`), while IR's `IrTypeParameter.superTypes` always carries an explicit
  `kotlin.Any?` bound (a real Fir2Ir fact `IrModuleExtractor` merely reads verbatim) — fixed by synthesizing
  the same implicit, NULLABLE `kotlin.Any?` bound when metadata's own list is empty, matching Kotlin's own
  "default upper bound is `Any?`" language rule.
- Updated 3 pre-existing 20-04 tests (`MetadataClassExtractionTest` x2, `MetadataModuleExtractionTest` x1)
  whose expected values had encoded the first two bugs' wrong behavior — a stale-assertion correction, not a
  scope change.
- `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DifferentialEquivalenceTest" --tests
  "dev.kettle.plugin.IrModuleExtractorTest" --rerun` green; `:kettle-metadata-frontend:test`,
  `:kettle-metadata-frontend:checkFrontendPurity`, `:kettle-model:checkModelPurity` all green.
  20-05 ticked NO requirement IDs (`requirements: []`, matching 20-01/02/03/04's established per-plan
  discipline — EXTRACT-05 bookkeeping is deferred to 20-07); zero production code changed outside
  `kettle-metadata-frontend` (`git status --porcelain` on `kettle-model`/`kettle-mapper`/
  `kettle-tasty-emitter` confirmed empty). See
  `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-05-SUMMARY.md`.

### Phase 20 — 20-04 class/module composition: MetadataClassExtractor, MetadataModuleExtractor (2026-09-04)

- **`MetadataClassExtractor.extractClass` — `KmClass -> KClassDecl`**, a literal structural mirror of
  `IrModuleExtractor.extractClass`: out-of-scope guard (`ANNOTATION_CLASS`/`ENUM_ENTRY`/value class) first;
  the supertype partition resolves each classifier through `ClasspathIndex` for class-vs-interface,
  recognizes `kotlin/Any` by NAME alone (no resolution needed), and applies the MEASURED rule verbatim —
  `kotlin.Any` drops the instant any OTHER supertype (even interface-only) is textually present, survives as
  `superClass` only when it is the sole entry; primary/secondary constructors, `isData`/`isSealed`/
  `isAbstract`/visibility map directly; companion and nested classes recurse with the real `$`-joined ASM
  owner name (FIDELITY-09). Proven against the real fixture: `Point` (`superClass=kotlin.Any`), `Greeter`
  (`INTERFACE`, `superClass=null`, abstract), `EnglishGreeter` (`superInterfaces=[Greeter]`, implicit Any
  dropped), `Widget.Companion` reachable only through `nested` with `create.jvmOwnerInternalName ==
  "kettle/core/Widget$Companion"`, `Crate<out T>`/`Sink<in T>` (both variance directions), and an isolated
  unresolved-`Greeter` negative control (no crash, conservative `superInterfaces`, one located diagnostic).
- **The dot-vs-`$` nested-class-name seam 20-03-SUMMARY.md carried forward is resolved at this composition
  layer**: a private `ClassName.toAsmInternalName()` (`replace('.', '$')`, lossless since the package segment
  never itself contains a literal `.`) is applied before every `ClasspathIndex.resolve` call this file makes
  against a metadata-sourced classifier name (supertype partition, sealed-subclass resolution). Nested-class
  recursion itself needed NO translation — `KmClass.nestedClasses` already returns plain relative simple
  names (`"Companion"`), so joining one onto the CURRENT class's own already-`$`-joined `internalName` was
  correct from the start. One residual, documented, UNEXERCISED gap carried forward to Phase 21:
  `MetadataTypeMapper.classifierRef` (20-03, frozen, untouched by this plan) still resolves a classifier's
  raw dot-joined name directly, so a nested-class-shaped SUPERTYPE or sealed-subclass reference would still
  trigger a spurious diagnostic there even after this file's own resolution succeeds — no Phase 20 fixture
  exercises this path (Phase 21's sealed-hierarchy construct is the first that could).
- **`MetadataModuleExtractor.extract`/`extractFrom` — the front-end's PUBLIC ENTRY POINT** — implements the
  LOCKED four-step extraction order (`19-SPIKE-VERDICT.md` §8) literally: enumerate every `.class` entry
  under the target root, read each ONCE through `MetadataReader.read` (same read gives both the ASM
  `ClassNode` and the `KotlinClassMetadata`); the resolver (`index`) is reused, never rebuilt; each bucket
  (`Class`/`FileFacade`/`MultiFileClassPart`/`MultiFileClassFacade`/`SyntheticClass`/`Unknown`/`null`) is
  mapped in one `when`; same-file groups merge into `KFileDecl` per its own contract (`jvmFacadeInternalName
  = ""` when there are no top-level functions/properties), sorted by `(packageName, fileName)` for
  determinism. A nested class is explicitly skipped at the top level (`AsmClassFacts.nestingOf`) so it is
  never double-surfaced; a `MultiFileClassPart`'s members carry the FACADE's internal name, never the
  part's own (Audit 1's facade-vs-part distinction).
- Proven against the real fixture: `extractFrom(coreFixtureJar, [kotlinStdlibJar])` returns exactly the five
  expected `KFileDecl`s, `Shapes.kt` groups `Greeter`/`Point`/`EnglishGreeter` from three separately-read
  `.class` entries sharing one `SourceFile`, `Widget.Companion` never appears as a top-level entry,
  `UtilsA.kt`/`UtilsB.kt` both carry `jvmFacadeInternalName == "kettle/core/Utils"` with every member's
  `jvmOwnerInternalName` pointing at the FACADE (never the `Utils__UtilsAKt`/`Utils__UtilsBKt` part classes),
  two `extract` calls on the same jar produce `==`-equal `KModule`s, an exploded directory produces a
  `KModule` structurally `==` to the jar-sourced one, and a `@Metadata`-stripped copy of `Point.class` yields
  a located diagnostic naming `kettle/core/Point` while every other file still extracts normally.
- All 15 new tests green (`MetadataClassExtractionTest` 7, `MetadataModuleExtractionTest` 8);
  `checkFrontendPurity`/`checkModelPurity` both stayed green; `MetadataVersionGroundTruthTest`/
  `MetadataSurfaceProbeTest` re-run `--rerun` clean.
- 20-04 ticked NO requirement IDs (EXTRACT-01 stays Pending; this phase's own established per-plan
  discipline defers requirement bookkeeping to a later closing plan); zero production code changed outside
  `kettle-metadata-frontend`. See
  `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-04-SUMMARY.md`.

### Phase 20 — 20-03 metadata leaf-level extraction: MetadataTypeMapper, MetadataMemberExtractor (2026-09-04)

- **`MetadataTypeMapper` — `KmType`/`KmTypeParameter`/`KmValueParameter`/`Visibility` -> `kettle-model`'s
  `KTypeRef`/`KTypeParam`/`KValueParam`/`KVisibility`**, one literal structural mirror per
  `IrModuleExtractor` function. Both variance directions carried verbatim (`Crate<out T>`/`Sink<in T>`); a
  new `TypeParameterScope` (immutable class-then-method frame stack) resolves a numeric
  `KmClassifier.TypeParameter(id)` to its declaring scope's parameter NAME; a nested class name
  (`kettle/core/Widget.Companion`) splits dot-nested on the last `/`; `Visibility` maps 1:1 with
  `PRIVATE_TO_THIS -> PRIVATE` and an unmapped case defaulting to `PUBLIC`. `KmType.abbreviatedType` is
  deliberately never read for ordinary mapping (reproduces IR's expand-at-use-site behavior exactly). An
  unresolved classifier or type-parameter id always degrades to a diagnostic-bearing fallback, never a
  crash. `isValueClass`/`valueClassUnderlying`/`valueClassHasExtraSupertype` are implemented fully general
  even though Phase 20's fixtures contain no value class, per the plan's own "build it now" instruction.
- **`MetadataMemberExtractor` — `KmFunction`/`KmProperty` -> `KFunctionDecl`/`KPropertyDecl`** with FEWER
  eligibility filters than the IR path (documented why each is unneeded): no fake-override filter (metadata
  lists only declared members), no property-accessor filter (accessors are never separate `KmFunction`
  entries), `MemberKind.FAKE_OVERRIDE`/`DELEGATION` skipped defensively, and the data-class/enum
  synthesized-member NAME heuristic deliberately NOT written (no fixture to measure against — 20-RESEARCH.md
  Open Question 1, explicitly deferred to Phase 21). The extension-receiver name is synthesized via the same
  `RECEIVER_BASE_NAME = "self"` collision-avoidance rule as `IrModuleExtractor.receiverName` (metadata
  carries no receiver name, only its type). Extension/contextual properties are skipped with a recorded
  diagnostic, mirroring `IrProperty.hasExtensionReceiver()`/`hasContextParameters()`.
- All 12 new tests green (`MetadataTypeMappingTest` 6, `MetadataMemberExtractionTest` 6); the full
  `kettle-metadata-frontend:test` suite (40 tests across 7 classes) green; `checkFrontendPurity`/
  `checkModelPurity` both stayed green; `MetadataVersionGroundTruthTest` re-run `--rerun` clean.
- 2 auto-fixed deviations, both minor: (1) removed two "unnecessary non-null assertion" K2 compiler warnings
  after smart-cast made `kmClass!!` redundant inside `classifierRef`'s value-class branch; (2) resolved
  `ExperimentalContextParameters` to `kotlin.ExperimentalContextParameters` (a `kotlin-stdlib` annotation,
  auto-imported) after confirming no such annotation exists in `kotlin-metadata-jvm` itself. Also DID NOT
  implement the legacy unnamed `contextReceiverTypes` fallback 20-RESEARCH.md's "read both" note suggested:
  the real `kotlin-metadata-jvm` 2.4.0 KDoc says that field "is no longer being read or written" and is
  `@Deprecated(level=ERROR)` — a legacy unnamed context receiver is already represented as a `"_"`-named
  entry inside the first-class `contextParameters` list per that same KDoc, so the fallback would be
  untestable dead code (documented explicitly in the file's own KDoc, not silently dropped).
- 20-03 ticked NO requirement IDs (EXTRACT-01 stays Pending until this phase's closing plan); zero
  production code changed outside `kettle-metadata-frontend`. One measured, non-blocking gap carried forward
  for 20-04's awareness: a metadata `ClassName` for a nested class is dot-nested (`"Widget.Companion"`)
  while the actual `.class` file/ASM internal name uses `$` (`"Widget$Companion"`) — `ClasspathIndex.resolve`
  on a dot-nested classifier name will not find a match; `MetadataTypeMapper` already degrades this safely
  (an unresolved classifier still yields a correct name-only `KTypeRef` plus a diagnostic), but 20-04's class/
  module composition layer should be aware of it if it ever needs to RESOLVE (not just name) a nested-class
  type reference. See `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-03-SUMMARY.md`.

### Phase 20 — 20-02 front-end foundation: MetadataReader, ClasspathIndex, ASM/signature gateways (2026-09-04)

- **`MetadataReader` — the ONE `KotlinClassMetadata.readLenient` call site anywhere in
  `kettle-metadata-frontend/src/main`** (grep-verified: exactly one matching line, in `MetadataReader.kt`;
  `readStrict` appears nowhere). A malformed per-class read or a stripped/absent `@Metadata` annotation both
  surface as a detectable `null` `KotlinClassFile.metadata`, never a crash. `MetadataDiagnostics` (the
  "skip with warning, never abort" channel) accumulates `subject`/`reason`/`location` in declaration order,
  ready for later plans' callers.
- **`ClasspathIndex` — the classpath-wide classifier resolver (EXTRACT-03)**: one up-front TOC pass per root
  (real `ZipFile` enumeration for a jar, `Files.walk` for an exploded directory), zero `.class` bytes read at
  index time; `resolve(internalName)` is lazy and memoized, returns `null` (never throws) for an unresolved
  name. Class-vs-interface is answered authoritatively from `KmClass.kind` for every Kotlin-authored
  classifier (`ResolvedClassifier.KotlinAuthored`) and only falls back to ASM `ACC_INTERFACE` — the ONLY file
  in `src/main` that reads it — for a `@Metadata`-less classifier (`JavaOrMetadataless`). Proven against a
  real N-root classpath (core fixture jar + the real `kotlin-stdlib-2.4.0.jar`), a real exploded directory,
  and a real stripped-metadata class.
- **`AsmClassFacts` + `JvmSignatureFacts` — the two Audit-2 "one helper per fact" gateways (EXTRACT-02)**,
  proven against the real core fixture: `sourceFileOf` recovers `"Shapes.kt"` for `Point` and
  `"UtilsA.kt"`/`"UtilsB.kt"` for the two multifile-facade parts; `nestingOf` reports `Widget.Companion`'s
  real outer class/simple name/static-ness; `JvmSignatureFacts` reads `Point.sum`'s/`Point.x`'s real erased
  JVM shapes straight off the metadata signature objects with zero ASM involvement (grep-verified).
- All 15 new tests green (`MetadataReaderTest` 4, `ClasspathIndexTest` 6, `AsmFactTest` 5);
  `checkFrontendPurity` stayed green after every task; Phase 19's permanent ground-truth tests
  (`MetadataVersionGroundTruthTest`, `MetadataSurfaceProbeTest`) re-run `--rerun` clean, unaffected.
- 3 auto-fixed deviations, all Rule 1: (1) reworded `MetadataReaderCeiling.kt`'s pre-existing Phase-19 KDoc
  (comment-only) to drop literal `readLenient`/`readStrict` substrings so this plan's own single-call-site
  acceptance greps pass — mirrors 20-01's own precedent for this exact class of plan/acceptance conflict;
  (2) a test method name containing `;` is an illegal Kotlin backtick identifier, fixed to a comma;
  (3) the plan named `kotlin/CharSequence`/`kotlin/String` for the cross-jar resolution test, but neither
  ships a physical `.class` file in `kotlin-stdlib` (both are compiler built-ins erased straight to
  `java.lang.CharSequence`/`String`, confirmed via a direct `unzip -l`) — substituted
  `kotlin/sequences/Sequence` (interface) + `kotlin/Pair` (final class), a real `@Metadata`-carrying pair
  from the same stdlib jar.
- 20-02 ticked NO requirement IDs (EXTRACT-02/EXTRACT-03 stay Pending until this phase's closing plan); zero
  production code changed outside `kettle-metadata-frontend`. See
  `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-02-SUMMARY.md`.

### Phase 20 — 20-01 core-surface fixture set + build wiring (2026-09-04)

- **`coreFixture` plain-kotlinc fixture jar built and cross-wired**, mirroring Phase 19's `toyFixture`
  source-set/jar/consumable-configuration pattern verbatim (in a NEW, parallel `kettle-testkit` source set;
  `toyFixture`/`toyFixtureOld` left byte-unchanged). `kettle-testkit-core-fixture.jar` (package
  `kettle.core`, deliberately distinct from Phase 19's `kettle.sample`) carries all four Phase-20 locked
  rung-3 constructs — plain class (`Point`), out/in-variance generics (`Crate<out T>`/`Sink<in T>`),
  object + companion (`Registry`/`Widget.Companion`), 2-file `@JvmMultifileClass` facade
  (`Utils__UtilsAKt.class`/`Utils__UtilsBKt.class`) — plus a non-generic interface/impl pair
  (`Greeter`/`EnglishGreeter`) for the classifier resolver to partition.
- **Cross-project wiring landed with zero task-cycle issues**: the jar reaches `:kettle-metadata-frontend:test`
  and `:kettle-testkit:test` as a file (`-Dkettle.coreFixture.jar`, via a non-purity-scanned resolvable
  configuration in the frontend module); the fixture's ORIGINAL `.kt` SOURCES reach
  `:kettle-compiler-plugin:test` as a directory input (`-Dkettle.coreFixture.srcDir`) for the future
  differential test's IR oracle. `asm-tree` promoted from `testImplementation` to `implementation` in
  `kettle-metadata-frontend` (src/main needs `ClassNode`/`AnnotationNode`/`InnerClassNode`); both purity
  guards (`checkFrontendPurity`, `checkModelPurity`) stayed green.
- **`CoreFixtureHygieneTest` (5 tests, permanent, all green)** mechanically proves the fixture jar is
  `dev.kettle`-free and `TASTY`-free, the four locked constructs are structurally present, the multifile
  facade is real (exactly two `Utils__*.class` parts, measured names recorded above), and `Greeter` carries
  `ACC_INTERFACE` while `EnglishGreeter` does not.
- 20-01 ticked NO requirement IDs (matches the plan's own `<verification>` block); zero production code
  changed outside `kettle-testkit`/`kettle-metadata-frontend`/`kettle-compiler-plugin` build files and the
  new fixture/test files. See
  `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-01-SUMMARY.md`.

### Phase 19 — 19-01 module topology + toy fixture + ConsumerJarOracle (2026-09-04)

- **`kettle-metadata-frontend` scaffolded and purity-guarded.** New module (registered in
  `settings.gradle.kts`, deliberately NOT in `publishableModules` yet — a skeleton until Phase 20) depends on
  `kettle-model` + `kotlin-metadata-jvm:2.4.0` + `asm`; `checkFrontendPurity` mirrors `checkModelPurity`'s
  exact shape (4 classpaths, substring-match denylist, `doLast` collect+throw) and confirms zero
  `kotlin-compiler*`/dotc/Scala artifact resolves. `MetadataReaderCeiling` proves `kotlin-metadata-jvm`
  compiles (used major/minor/patch accessors, not `toArray()`/`toIntArray()` — that method is internal to
  Kotlin's own callers on the pinned 2.4.0 API; same intent, mechanical deviation only).
- **`kettle-model`'s `checkModelPurity` denylist gains `"kotlin-metadata"` and `"asm"` tripwires** — the seam
  between "reads bytecode/metadata" (future `kettle-metadata-frontend` job) and "the pure IR model" is now
  enforced by CI, not just documented. `checkModelPurity` still passes.
- **Plain-kotlinc toy fixture jar built and cross-wired.** `kettle-testkit`'s new `toyFixture` source set
  (stdlib-only, zero `dev.kettle`) compiles `kettle.sample.Point`/`Box<T>` (the derived-jar target) +
  `Pair2`/`Color`/`Out`/`describe` (19-03's `@Metadata` probe shapes). `toyFixtureJar` + the
  `toyFixtureElements` consumable configuration expose it cross-project via `-Dkettle.toyFixture.jar` to both
  `:kettle-testkit:test` and `:kettle-metadata-frontend:test` (the latter through a dedicated non-purity-
  scanned `toyFixture` resolvable configuration). `ToyFixtureHygieneTest` (3 tests) mechanically proves no
  `dev/kettle` entry and no `TASTY` bytes are present.
- **`ConsumerJarOracle` — the rung-3 published-jar harness — proven on both legs.** Lives in
  `kettle-testkit/src/main` (no JUnit import, uses `check`/`error`); `DerivedJarResult` decouples it from
  whatever produces the derived jar (a throwaway helper in Phase 19, the real assembler from Phase 21).
  `compile`/`compileAgainst` delegate to `ScalaOracle.compile` with the derived jar as the ONLY classpath
  entry (substitution, never fronting); `assertRoundTrips` is the rung-3 bar in one call.
- **The falsifiable "before" control for Blocker A is pinned on both matrix legs**
  (`ConsumerJarOracleSmokeTest`): against the un-derived toy jar, `new Point(1,2); p.getX() + p.sum() == 4`
  compiles and executes, but `p.x` fails with `value x is not a member of kettle.sample.Point` — byte-identical
  error text on 3.3.8 and 3.8.4. 19-02 flips this assertion once a real derived jar with a `TASTY` attribute
  exists.
- Executed across two sessions: a prior session committed all 3 tasks (`f2d6511`/`3be80f6`/`9844e9f`) before
  hitting a rate limit, dying before the plan-level `<verification>` block, SUMMARY.md, or STATE.md/ROADMAP.md
  bookkeeping; this session re-verified every task's acceptance criteria on disk (no rework needed), then ran
  the full both-legs gate fresh (`./gradlew build --continue` on 3.8.4 then 3.3.8, both green) plus
  `checkFrontendPurity`/`checkModelPurity` and the `src/main` + `REQUIREMENTS.md` untouched guards.
- 19-01 ticked NO requirement IDs (per plan — only 19-04 ticks CSPIKE-01); zero production code changed
  outside the deliberately-scoped skeleton/harness files listed in the plan's frontmatter. See
  `.planning/phases/19-consumer-side-feasibility-spike/19-01-SUMMARY.md`.

### Phase 19 — 19-02 Blocker A: hand-built derived jar rung-3 proof (2026-09-04)

- **Blocker A resolved by measurement, both legs green.** `DerivedJarAssembler` (THROWAWAY,
  `kettle-testkit/src/test`, explicitly NOT the real Phase 21 assembler) composes the UNCHANGED
  `KotlinToScala3Mapper` + `Scala3TastyEmitter` + `TastyAttributionPass.run` over a copy-first exploded work
  dir; `ToyKModule` hand-builds the `KModule` for `kettle.sample.Point`/`Box<T>` standing in for Phase 20's
  metadata front-end. `ConsumerJarProofTest` (6 tests, green independently on 3.3.8 AND 3.8.4): a real
  `-Werror` Scala 3 consumer resolves `p.x` (a native Scala field — the flip of 19-01's pinned "before"
  control) and `b.value`, and a real JVM returns `44`; a second consumer proves `Box[Int].value: Int`
  resolves via TASTY, not the erased Java shape.
- **`TastyAttributionPass.Report` for the toy (both units, either leg): `patched=[Box.class, Point.class]`,
  `created=[]`, `alreadyAttributed=[]`; `runtimeBacking.backed=[Box.class, Point.class]`,
  `runtimeBacking.skipped=[]`.** `RuntimeBackingPass.run`/`TastyAttributionPass.run` needed ZERO adaptation
  over an exploded published jar (Audit 3 evidence).
- **Three negative controls pinned, both legs**: (1) a mismatched TASTY UUID fails under `-Werror` — real
  dotty says *"is out of sync with its TASTy file... Try cleaning the project"* (not the "UUID does not
  match" wording 19-RESEARCH.md assumed), a WARNING on 3.8.4 but a hard ERROR by default on 3.3.8; (2) with
  the original toy jar first on the classpath, the derived jar loses (measured justification for Phase 23's
  SUBSTITUTION delivery, never prepending).
- **MEASURED, genuinely new per-leg divergence (Pitfall 3), NOT forced to agree**: a bare `.tasty` with no
  TASTY-attributed sibling `.class` is fully inert at COMPILE time on 3.3.8 (matches the original 02-01
  ground truth exactly) but on 3.8.4 it actually COMPILES (`p.x` typechecks even with NO `.class` at all;
  once resolved it eclipses the real class's own Java-interop shape entirely, so `p.getX()` then fails to
  compile too). **RUNG-3 EXECUTION still fails unconditionally on BOTH legs** (`NoSuchMethodError` on 3.8.4,
  never even compiles on 3.3.8) — the derived-jar requirement itself is unaffected; only 19-RESEARCH.md's
  narrower "no standalone-`.tasty` classpath mode on either leg" claim was wrong for 3.8.4's compile-time
  behavior. A 3.8.4-only `-help` scan confirms no separate NAMED classpath-tasty-resolution flag exists
  beyond the known `-from-tasty` single-file compile mode. **19-04 must record this divergence explicitly.**
- Full `./gradlew build --continue` green both legs; `checkFrontendPurity`/`checkModelPurity` both green;
  zero `src/main` changes in kettle-model/kettle-mapper/kettle-tasty-emitter; `.planning/REQUIREMENTS.md`
  untouched (19-02 ticks nothing — only 19-04 ticks CSPIKE-01). See
  `.planning/phases/19-consumer-side-feasibility-spike/19-02-SUMMARY.md`.

### Phase 19 — 19-03 Blocker B: metadata-version-skew ground truth (2026-09-04)

- **Blocker B resolved by measurement.** `MetadataFixtures.kt` (test scope) provides the official kotlinlang
  ASM recipe for extracting/patching/stripping/leniently-reading `@kotlin.Metadata`. A real older-metadata
  toy jar (`kettle-testkit`'s new `toyFixtureOld` source set, `-Xmetadata-version=2.0.0` on the SAME pinned
  kotlinc) landed on the first attempt — the plan's decisive check confirmed `mv=[2,0,0]` in the built jar,
  so the ASM-patch-down fallback was never needed.
- **`MetadataVersionGroundTruthTest` (PERMANENT, ships in CI, 6 tests, no requirement ID) pins:** the reader
  ceiling `MetadataReaderCeiling.LATEST_STABLE_SUPPORTED = [2, 4, 0]` (now documented with a `PINNED` doc
  comment); the older (`mv=[2,0,0]`) and pinned (`mv=[2,4,0]`) points read identically; a synthetic too-new
  `mv=[99,0,0]` reads **leniently with a usable model and never aborts**, while `readStrict` on the SAME
  bytes **throws** `IllegalArgumentException: "...maximum supported version is 2.5.0"` — the measured
  justification for "readLenient always"; a `@Metadata`-stripped class is mechanically detectable
  (`readMetadataLenient() == null`), and is observably indistinguishable from a plain Java class at this
  single-class layer (jar-level heuristics deferred to Phase 22, DJAR-04).
- **`MetadataSurfaceProbeTest` (measurement only, 7 tests) answers every Audit-1 "measure first" probe**
  against the real toy jar: ALL SIX synthesized data-class members (`copy`/`component1`/`component2`/
  `equals`/`hashCode`/`toString`) appear in `KmClass.functions` for `Pair2`; ctor param names + no defaults;
  nullability is per-position and lossless; `Out<out T>`'s variance is `OUT`, carried verbatim; `typealias
  Name = String`'s `underlyingType`/`expandedType` both fully expand to `kotlin/String`, while a USE of the
  alias keeps the alias reference ONLY in `abbreviatedType` (`TypeAlias(kettle/sample/Name)`); `Color`'s
  bodied `GREEN` entry is **NOT** distinguishable from `RED` at the `@Metadata` level (`nestedClasses` is
  empty) — the ASM `InnerClasses` attribute (`Color$GREEN`) is the confirmed fallback; `KmFunction.signature`/
  `fieldSignature`/`getterSignature` give real erased descriptors for free.
- Full `./gradlew build --continue` green both legs; `checkFrontendPurity`/`checkModelPurity` both green;
  zero `src/main` changes in kettle-model/kettle-mapper/kettle-tasty-emitter; `.planning/REQUIREMENTS.md`
  untouched (19-03 ticks nothing — only 19-04 ticks CSPIKE-01). See
  `.planning/phases/19-consumer-side-feasibility-spike/19-03-SUMMARY.md` (has the full "Audit-1 Probe
  Answers" block ready to paste into `19-SPIKE-VERDICT.md`).

### Phase 19 close (19-04, 2026-09-04)

- **Verdict: GO.** `19-SPIKE-VERDICT.md` transcribes 19-02's and 19-03's measured evidence into the three
  audits plus the rendered verdict: the derived jar rung-3-executes on BOTH matrix legs with the plain
  "patched `.class` + `.tasty` + backing classes" packaging (zero internal adaptation to `RuntimeBackingPass`/
  `TastyAttributionPass` needed for an exploded-published-jar work dir); `readLenient` + one module-level
  diagnostic is a workable Blocker B policy across the whole measured skew matrix; every `KotlinDecls.kt`
  field is fillable from `@Metadata` + ASM except `KSourceLocation.line`, a diagnostic-cosmetic-only loss (no
  coverage-shrinking loss found); `kettle-mapper` survives **completely unchanged** — checked directly
  against the real `KSourceLocation.toString()`/`UnsupportedFeature.render()` code, not even the pre-blessed
  `KSourceLocation.UNKNOWN` tolerance is needed.
- **Per-leg Blocker A answer**: `derived-jar rung-3 — on 3.3.8: yes, on 3.8.4: yes`. One genuine, measured
  per-leg divergence is named for Phase 22/23 (not an ADJUST-SCOPE trigger): `standalone-.tasty classpath
  mode on 3.8.4: yes` at COMPILE time only (3.3.8: no) — RUNG-3 EXECUTION still fails unconditionally on
  BOTH legs, so the derived-jar requirement itself is unaffected; carried forward as a named hazard (a stray
  un-backed `.tasty` reaching a 3.8.4-only classpath could produce a misleading compile-success-then-
  runtime-crash that 3.3.8 would never exhibit).
- **Audit 3 confirmed both FS orchestrator passes reusable as-is** — `RuntimeBackingPass`/`TastyAttributionPass`
  needed zero adaptation over 19-02's exploded-published-jar run (measured `Report`:
  `patched=[Box.class, Point.class]`, `runtimeBacking.backed=[Box.class, Point.class]`,
  `runtimeBacking.skipped=[]`); all 15 `classfile/` files classified, the only open item is
  `TastyAttributionMain.kt`'s future caller shape (a Phase 21/23 design decision, not a code defect).
- **1 requirement ID ticked: CSPIKE-01** — the ONLY ID this phase ticks. Verified via `git log --oneline --
  .planning/REQUIREMENTS.md` that no prior Phase 19 commit touched the file, and `grep -c 'requirements: \[\]'`
  confirmed all three of 19-01/02/03-PLAN.md carried an empty requirements list. `git diff --numstat` on
  REQUIREMENTS.md: `4 added / 2 removed` lines — exactly the checkbox flip + one added "Validated" prose line
  + the traceability-table Status cell flip; no other requirement row touched.
- **ROADMAP.md**: Phase 19 bullet + `19-04-PLAN.md` checkbox flipped to `[x]`; Progress table row →
  `4/4 | Complete | 2026-09-04` with the `v1.2` milestone cell intact (column-count-matched against Phase 18's
  row); the trailing v1.2 paragraph → `1/6 phases, 4 plans complete`, naming the GO verdict.
- **Phase gate, both legs, strictly sequential**: full `./gradlew build --continue` green on 3.3.8 then
  3.8.4 (including `kettle-metadata-frontend`'s own build/test/`checkFrontendPurity` tasks, confirmed
  present in the task graph); `ConsumerJarProofTest` re-run `--rerun` green on both legs (6/6 tests each);
  `MetadataVersionGroundTruthTest` re-run `--rerun` green (6/6 tests); `checkFrontendPurity` +
  `checkModelPurity` both green. `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*'
  'kettle-tasty-emitter/src/main/*'` and the whole-repo `'*/src/*'` check both EMPTY — zero production code
  changed by this plan (or by the whole phase).
- No gsd-tools bookkeeping call was used for this task — `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` were all
  hand-edited directly per the tracked corruption history, so no repair was needed.
- See `.planning/phases/19-consumer-side-feasibility-spike/19-04-SUMMARY.md` and
  `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md`.

_Everything below this line is accumulated v1.0/v1.1 context, retained per the milestone-handoff
convention — historical reference, not current work._

### Phase 18 close (18-04, 2026-09-04)

- **What shipped**: reconciled `.planning/REQUIREMENTS.md` and `.planning/FEATURE-PARITY.md` to the final,
  both-legs-confirmed status of every requirement Phases 14-17 shipped fast-leg-only — DEFARG-01/02/03
  (Phase 14), GENINFER-02 (Phase 16), VALCLASS-01/02 (Phase 17) — dropping every "(fast leg)" /
  "fast-leg-provisional" qualifier now that `18-03-GATE-EVIDENCE.md` proves both matrix legs (3.3.8 and 3.8.4)
  are fully green. No 3.3.8-only regression was found anywhere by 18-03's gate, so this plan made a
  bookkeeping-only reconciliation — zero fixes needed.
- **1 requirement ID ticked: VALID-01** — the ONLY ID this plan (and this phase) ticks, per the
  multi-plan-requirements bookkeeping discipline (18-01/02/03 all carried `requirements: []`).
  `examples/feature-showcase` (extended by 18-01, wired into CI by 18-02) demonstrates DEFARG-01/02/03,
  VALCLASS-01/02, TYPEALIAS-01/02, DELEG-01, INNER-01, and GENINFER-02 end to end, real kotlinc → real Kettle
  plugin → real scalac → real JVM, on both matrix legs, in CI.
- **REQUIREMENTS.md**: VALID-01 `[x]` Validated (checkbox + traceability table); DEFARG-01/02/03, GENINFER-02,
  VALCLASS-01/02 traceability-table Status cells and their own checkbox-entry prose flipped from
  "Validated (fast leg)" to plain "Validated"; BOUNDS-01/BOUNDS-02 left byte-for-byte untouched (still `[~]`
  deferred to v2, confirmed via `git diff | grep -c '^[-+].*BOUNDS-0'` == 0 on the traceability rows); Coverage
  block recomputed to "22 Validated ... milestone complete"; dated 2026-09-04 footer replaces the Phase-17
  footer. Diff reviewed line by line — no other requirement row (Phase 11-13's own rows) touched.
- **FEATURE-PARITY.md**: Extended Fidelity rows for `@JvmInline value class` / unsigned primitives, and
  raw-interop pain-points rows 3, 4, 8, and 27 all reworded from "fast-leg evidence" / "fast-leg-provisional"
  to "both-legs evidence, confirmed 2026-09-04"; "Reading this table" paragraph gained a sentence noting Phase
  18 confirms existing rows on the 3.3.8 leg but adds no new row (the "roughly 80% (24/30 Complete rows)"
  figure is UNCHANGED); new dated 2026-09-04 footer records the milestone's both-legs close, pointing at
  `18-03-GATE-EVIDENCE.md`.
- **v1.1 "Extended Kotlin Fidelity" SHIPPED**: 22/22 tickable v1.1 requirements Validated; BOUNDS-01 and
  BOUNDS-02 remain `[~]` deferred to v2 (unchanged from Phases 15/16's own user decisions). Zero Kettle
  production code changed by this plan — pure bookkeeping (`git status --porcelain -- '*/src/*'` empty
  throughout).
- **Open question flagged, not blocking**: this plan does NOT create a `.planning/milestones/v1.1-ROADMAP.md`
  archive or a `.planning/MILESTONES.md` entry — per `18-04-PLAN.md`'s own instruction, that is a
  `/gsd:new-milestone`/`/gsd:complete-milestone`-time concern, not Phase-18 bookkeeping.

### Phase 18-03 (2026-09-04)

- **Ran the milestone's single both-legs gate** — full `./gradlew build --continue`, the complete mandatory
  regression guard (`--rerun`, byte-checked on disk), and both showcases, on BOTH Scala matrix legs (3.3.8
  then 3.8.4, strictly sequential, never concurrent). This discharges the fast-leg-provisional ("Validated
  (fast leg)") ticks from Phases 14-17: **DEFARG-01, DEFARG-02, DEFARG-03, GENINFER-02, VALCLASS-01,
  VALCLASS-02.**
- **3.3.8 leg (the genuinely new information):** full gate `BUILD SUCCESSFUL in 8m 24s` (6 modules, 1194
  tests, 0 failures); regression guard `--rerun` on all 3 named modules green (128 test classes, 880 tests, 0
  failures) and byte-unmoved on disk; both showcases rebuilt clean via `run.sh` — the **first-ever 3.3.8 run**
  of 18-01's 22 v1.1-construct assertions, all passing with zero `AssertionError`.
- **3.8.4 leg (re-confirmation):** full gate `BUILD SUCCESSFUL` (cache-served, on-disk XML is the real
  result); the same regression guard re-run, identical class/test counts to the 3.3.8 leg; both showcases
  rebuilt via publish + `scala-cli --scala 3.8.4` override; Arrow `@JvmInline value class` baseline confirmed
  unmoved at **106**.
- **No 3.3.8-only regression found anywhere** — every construct that shipped fast-leg-only in Phases 14-17
  round-tripped identically on 3.3.8. The plan's own documented contingency (narrow in-phase fix / downgrade
  the requirement to "Validated (3.8.4 only)" / escalate for a large architectural fix) was never triggered.
  **Zero production code changed.**
- One operational hiccup, not a build failure: the harness's own 5-minute tool-call timeout killed the client
  mid-run during the first `:kettle-compiler-plugin:test --rerun -PscalaTestVersion=3.3.8` invocation (429
  tests, no cache, ~9 min); the Gradle daemon had already returned to `IDLE` cleanly with no corruption —
  simply re-ran as a longer-lived background job and it completed green. A separate mid-task network/API
  error (`ENOTFOUND`) killed the executing session right after Task 1's full-gate build was launched in the
  background; on resume, the background build was confirmed already `BUILD SUCCESSFUL` on disk (exit 0), so
  no rework was needed.
- No requirement IDs ticked (by design — 18-04 owns VALID-01). **18-04 may now drop every "Validated (fast
  leg)" qualifier** for DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02. See
  `.planning/milestones/v1.1-phases/18-milestone-validation/18-03-GATE-EVIDENCE.md` and
  `.planning/milestones/v1.1-phases/18-milestone-validation/18-03-SUMMARY.md`.

### Phase 18-02 (2026-09-04)
- Wired both `examples/feature-showcase` and `examples/arrow-showcase` into `.github/workflows/ci.yml`'s
  existing matrixed `build` job: added a "Set up scala-cli" step (`VirtusLab/scala-cli-setup@main`) plus
  two matrixed showcase-run steps, positioned between "Build and test" and "Upload test reports".
- Each showcase step republishes Kettle's 5 modules to KettleTestRepo, publishes that showcase's
  `kotlin-lib` to `~/.ivy2/local`, then runs `scala-cli run examples/<showcase>/scala-consumer/Main.scala
  --scala ${{ matrix.scala3-version }}` — templated against the matrix leg with zero per-leg branching.
- Confirmed the "Assert no Kotlin or Scala 3 version literal is hardcoded outside gradle.properties" guard
  step's invariant still holds (`grep -E "3\.3\.8|3\.8\.4" .github/workflows/ci.yml` → zero matches,
  unchanged from the pre-edit baseline); confirmed `.github/workflows/ci.yml` is valid YAML.
- Touches ONLY `.github/workflows/ci.yml` — no Kotlin/Scala source or Gradle-tested module code changed.
- No requirement IDs ticked (by design — 18-04 owns VALID-01). See
  `.planning/milestones/v1.1-phases/18-milestone-validation/18-02-SUMMARY.md`.

### Phase 18-01 (2026-09-04)
- Extended `Defaults.kt` (Person/middleDefault/Sized — DEFARG-01/02/03) and `Variance.kt` (Pair<A,B>/Tag —
  GENINFER-02 two-type-param) in `examples/feature-showcase/kotlin-lib`.
- Created `ValueClasses.kt` (Meters/Name, addU/wideU/byteU/shortU — VALCLASS-01/02), `TypeAliases.kt`
  (AliasedBox/BoxAlias, Handler — TYPEALIAS-01/02), `InterfaceDelegation.kt` (Repo/Backing/Store — DELEG-01),
  `InnerClasses.kt` (Outer/Inner — INNER-01).
- Extended `Main.scala` with 22 `assert(...)` statements across all 9 constructs, every expected value copied
  verbatim from the corresponding passing rung-3 acceptance test; removed the stale GENINFER-02 "currently
  mis-infers" workaround comment (Phase 16 fixed the gap) and replaced it with an assertion-bearing demo of
  inferred `new Box(...)`, bare `Box(...)` (Creator Applications), and `Pair(a,b)` two-type-param inference.
- Verified via `./run.sh` (3.3.8 consumer leg): real kotlinc → real Kettle plugin → real scalac → real JVM,
  exit code 0, `Done.` printed, zero `AssertionError`. `git status --porcelain -- 'kettle-*/src/main/*'`
  confirmed empty — zero Kettle production code touched.
- No requirement IDs ticked (by design — 18-04 owns VALID-01). See
  `.planning/milestones/v1.1-phases/18-milestone-validation/18-01-SUMMARY.md`.

--- (prior status, retained for context) ---
Phase 17 CLOSED — Value Classes & Unsigned Primitives (4/4 plans complete). Phase 16 CLOSED.
Plan: 17-04 (closing, `requirements: [VALCLASS-01, VALCLASS-02]`) done — see "### Phase 17 close (17-04, 2026-09-04)" below. 17-01/02/03 done before it.
Status: **PHASE 17 CLOSED — FULL SHIP on fast-leg evidence.** Ship-or-refuse fork resolved FULL SHIP (decided in `17-VALUE-CLASS-VERDICT.md` / executed by 17-02/17-03; 17-04 only gathered evidence + worded the tracking files).
- **VALCLASS-01** (`[x]` "Validated (fast leg)"): a Kotlin function taking/returning a single-field `@JvmInline value class` over a primitive or `String` is Scala-callable and executes — erase-EVERYWHERE to the underlying (zero `Scala3TreePickler` change) + `ModuleFacadeRuntimeBacking` `.class`-scan of kotlinc's `-<hash>` mangle. `raw(stretch(3.0))==6.0`, `label(greet("bob"))=="hi bob"`. TOP-LEVEL functions only.
- **VALCLASS-02** (`[x]` "Validated (fast leg)"): `UInt`/`ULong`/`UByte`/`UShort` ride VALCLASS-01's mechanism unchanged (`valclass-02 route: rides-01`) → `kotlin.Int/Long/Byte/Short`; `SANCTIONED_UNSIGNED_PRIMITIVES` carve-out from the iface guard. `addU(2,3)==5` etc. — RAW round-trip value only; unsigned-correct arithmetic permanently out of scope.
- **Refused with located `FUTURE-05` diagnostics** (deferred to v2): generic/nullable/`Any`/type-param position, non-primitive underlying, nested value class, interface-impl value class, `kotlin.Result`, value-class-mangled fun + Kotlin default, class-member/property/ctor-param positions.
- **Evidence**: full fast-leg gate green (1194 tests); every Phase-17 test class + the complete mandatory regression guard re-run `--rerun` green + byte-unmoved (26 classes / 209 tests) — `Scala3TreePickler.kt` byte-identical across the WHOLE phase (17-01→17-04, last touched by 16-02); Phase 15 `IntersectionBoundGroundTruthTest` / Phase 16 `Row27GroundTruthTest` + `GenericConstructorInferenceAcceptanceTest` re-confirmed unmoved; Arrow `@JvmInline` baseline byte-unmoved at **106** (NOT 111); both showcases REBUILT clean on the 3.8.4 consumer leg. See `.planning/milestones/v1.1-phases/17-value-classes-unsigned-primitives/17-04-GATE-EVIDENCE.md`.
- **FEATURE-PARITY.md**: FUTURE-05/06 Extended Fidelity rows + pain-points rows 3/4 moved `🔭 Deferred` → `✅ Complete` in place; "roughly N%" recomputed 73% (22/30) → **80% (24/30)**; dated 2026-09-04 footer.
- **Bookkeeping discipline held**: 17-01/02/03 all carried `requirements: []` and left REQUIREMENTS.md/FEATURE-PARITY.md untouched; only 17-04 ticked VALCLASS-01/02 — verified `git log 8b9843c..HEAD`. Zero production code changed by 17-04.
- **Carried to Phase 18**: VALCLASS-01/02 tick is FAST-LEG-PROVISIONAL — the both-legs (3.3.8) gate is batched into Phase 18 alongside DEFARG-01/02/03, BOUNDS-01/02, GENINFER-02. VALID-01 must extend `examples/feature-showcase` with value-class + unsigned consumer code.

--- (prior status, retained for context) ---
Phase 16 CLOSED on FAST-LEG evidence only. GENINFER-02 `[x]` Validated (fast leg): the primary-constructor
pickler change (16-02) ships — `Box(Circle(1.0))`/`new Box(Circle(1.0))`/`Pair(...)` all infer and execute. BOUNDS-02
`[~]` deferred to v2 (2026-09-03), mirroring BOUNDS-01: BOTH the class-level and method-level f-bound cases are
REFUSED, not shipped — `KotlinToScala3Mapper.mapTypeParam` gained `ownerIsClass`/`ownerIsMethod`-scoped guards:
`CLASS_LEVEL_APPLIED_FBOUND` (`classLevelTypeParam`'s wrong-tag bug, untouched) and `FBOUNDED_METHOD_TYPE_PARAMETER`
(Phase 15's Problem B, `JvmErasure` untouched). Full `./gradlew build --continue -PscalaTestVersion=3.8.4` green
(1141 tests); the complete mandatory regression guard green + byte-unmoved (`--rerun`, 240 tests); both showcases
rebuilt clean on 3.8.4. **The both-legs (3.3.8) confirmation of GENINFER-02 is the #1 Phase-18 item.**
Last activity: 2026-09-03 — 16-04 committed (`ea954db`/`e6c574f`); Phase 16 CLOSED, Phase 17 next
Phase 15 CLOSED — Complex Type-Parameter Bounds. **BOUNDS-01 deferred to v2** (user decision 2026-09-03). The `ANDtype` intersection-bound EMISSION shipped in 15-02 (one shared left-nested `andType` writer, bare `TYPEREF` operands — a readback experiment found bare `ANDtype` IS accepted in the `TYPEBOUNDStpt` slot too, so the verdict's slot-dependent-fallback hedge was unnecessary; single-bound path byte-identical) and stays in the tree. The rung-3 RUNTIME round-trip is blocked: Kotlin erases a multi-interface bound to the FIRST bound, Scala's `erasedGlb` is commutative with a lexicographic tie-break → `new Pick[Person](...)` typechecks but throws `NoSuchMethodError` (language-level divergence, not a Kettle bug). Works when ≥1 bound is a class, or via factory/param position. Also v2: Kettle's `JvmErasure` erases a bounded method type-param to `Object` in forwarders.

v1.1 roadmap: 8 phases (11-18), execute in numeric order.
- **11** Retroactive Formalization & Row 27 Spike → **12** Type Aliases & Interface Delegation →
  **13** Inner Classes → **14** Default Argument Values (Full) → **15** Complex Type-Parameter Bounds →
  **16** Generic-Constructor Type Inference & F-Bounds (gated on Phase 11 verdict) →
  **17** Value Classes & Unsigned Primitives → **18** Milestone Validation

v1.0 shipped 2026-08-28 (tag `v1.0`, archived to `.planning/milestones/v1.0-*`). Between v1.0 and v1.1's
formal start, 37 ad-hoc post-v1.0 commits (2026-08-29) closed most of the original v1.1 candidate list
directly against `FEATURE-PARITY.md` — Phase 11 formalizes those as tracked v1.1 requirements
(FIDELITY-01a/02..06/14, FUTURE-07/10/11).

## Performance Metrics

Resets per milestone. v1.0 metrics: see `.planning/milestones/v1.0-ROADMAP.md` and phase `SUMMARY.md` files.

| Phase-Plan | Duration | Tasks | Files |
|------------|----------|-------|-------|
| 11-01 | ~40 min | 3 | 8 |
| 11-02 | ~90 min | 3 | 2 (0 production on master) |
| 11-03 | ~35 min | 2 | 2 (0 production) |
| Phase 12 P01 | 35min | 3 tasks | 3 files |
| Phase 12 P02 | 60min | 3 tasks | 8 files |
| Phase 12 P03 | ~50min | 3 tasks | 4 files |
| Phase 13 P01 | 70min | 3 tasks | 3 files |
| Phase 13 P02 | ~75min | 3 tasks | 4 files |
| Phase 13 P03 | ~2h | 3 tasks | 1 created + 3 bookkeeping (+1 deviation fix) |
| Phase 14 P01 | ~2h (multiple agent deaths to rate limit/sleep; orchestrator finished bookkeeping) | 3 tasks | 2 test files created, verdict doc |
| Phase 14 P02 | ~2h | 3 tasks | 9 files |
| Phase 14 P03 | ~3h | 3 tasks | 10 files |
| Phase 14 P04 | ~2.5h | 3 tasks | 11 files |
| Phase 14 P05 | ~30min | 3 tasks | 2 files (0 production) |
| Phase 15 P01 | ~40min | 2 tasks | 2 files (0 production) |
| Phase 15 P02 | ~4h (rate-limit interruption; STOPPED on an erasure-divergence finding) | 2.5/3 tasks | 3 production + 5 test |
| Phase 15 P03 | ~20min (orchestrator descope bookkeeping) | — | REQUIREMENTS.md + FEATURE-PARITY.md |
| Phase 16 P01 | ~110min | 2 tasks | 2 files |
| Phase 16 P02 | 70min | 3 tasks | 3 files |
| Phase 16 P03 | 75min | 2 tasks | 5 files |
| Phase 16 P04 | ~35min | 3 tasks | 4 files (1 created: `16-04-GATE-EVIDENCE.md`; 3 bookkeeping: REQUIREMENTS.md, FEATURE-PARITY.md, STATE.md/ROADMAP.md) |
| Phase 17 P01 | ~3h | 3 tasks | 3 files |
| Phase 17 P02 | ~2.5h | 3 tasks | 14 files |
| Phase 17 P03 | ~3.5h | 2 tasks | 6 files |
| Phase 17-value-classes-unsigned-primitives P04 | ~40min | 2 tasks | 2 files |
| Phase 18 P01 | 20min | 3 tasks | 7 files |
| Phase 18 P02 | ~10min | 2 tasks | 1 files |
| Phase 18 P03 | ~45min | 3 tasks | 1 files |
| Phase 18 P04 | ~40min | 3 tasks | 4 files (0 production; REQUIREMENTS.md, FEATURE-PARITY.md, STATE.md, ROADMAP.md) |
| Phase 19 P01 | ~95min (rate-limit interruption between task commits and plan-level verification; resumed cleanly) | 3 tasks | 11 files |
| Phase 19 P02 | ~140min | 3 tasks | 5 files (4 created, 1 modified) |
| Phase 19 P03 | ~100min | 3 tasks | 6 files (3 created, 3 modified) |
| Phase 19 P04 | ~90min | 3 tasks | 4 files (1 created: `19-SPIKE-VERDICT.md`; 3 bookkeeping: REQUIREMENTS.md, ROADMAP.md, STATE.md) |
| Phase 20 P01 | ~45min | 3 tasks | 9 files |
| Phase 20 P02 | ~50min | 3 tasks | 10 files (9 created, 1 modified) |
| Phase 20 P03 | ~65min | 2 tasks | 4 files |
| Phase 20 P04 | ~75min | 2 tasks | 4 files |
| Phase 20 P05 | 55min | 2 tasks | 6 files |
| Phase 20 P06 | 50min | 3 tasks | 2 files |
| Phase 20 P07 | ~100min | 3 tasks | 4 files (1 created: `20-GATE-EVIDENCE.md`; 3 bookkeeping: REQUIREMENTS.md, ROADMAP.md, STATE.md) |
| Phase 21 P01 | 28min | 3 tasks | 10 files |
| Phase 21 P02 | 55min | 3 tasks | 6 files |
| Phase 21 P04 | 25min | 3 tasks | 2 files |
| Phase 21 P05 | 25min | 2 tasks | 2 files |
| Phase 23 P02 | ~35min | 2 tasks | 2 files (0 production) |
| Phase 24 P02 | ~3h | 3 tasks | 8 files (3 created; 4 kettle-metadata-frontend bug fixes) |
| Phase 24 P03 | ~3h | 2 tasks | 6 files (1 created; 3 kettle-gradle-plugin/src/main deviations) |
| Phase 24 P07 | ~2.5h | 3 tasks | 5 files (24-GATE-EVIDENCE.md created; FEATURE-PARITY.md/REQUIREMENTS.md/ROADMAP.md/STATE.md bookkeeping) — closing plan, v1.2 milestone complete |

## Accumulated Context

### Established Project-Wide Disciplines (carry forward into every future milestone)

- **"Measured, not assumed"**: every new TASTY/JVM shape is verified against real dotc/scalac/kotlinc output
  (javap, TASTY byte dumps, tasty-query) before being implemented. Founding discipline since Phase 1,
  reconfirmed every phase through Phase 10 and every 2026-08-29 gap-closure commit. **v1.2:** spike-first for
  the standalone-`.tasty`/`.class`-pairing and metadata-version-skew questions.
- **Rung-3 evidence bar**: a requirement is only tickable with real kotlinc → real Kettle plugin → real scalac
  → real JVM EXECUTION, not typecheck-only success. Typecheck-only success has historically hidden real gaps
  (the `MODULE$` bug, FIDELITY-09/10/11, the reified/value-class runtime traps found 2026-08-29). **v1.2:**
  the fixture jar is built by plain kotlinc with NO Kettle plugin (grep-asserted), then Kettle generates the
  derived jar consumed by real scalac on both legs.
- **Multi-plan-requirements bookkeeping**: only a phase's designated CLOSING plan may mark that phase's
  requirement IDs `[x]` Complete in REQUIREMENTS.md. A real past bug (an executor ticking early) is why this
  is enforced — held across every multi-plan phase in v1.0 (3, 4, 5, 6, 8, 10) AND v1.1, verified at both
  milestone audits.
- **Concurrent-Gradle-build hazard**: never run two full Gradle builds against the same non-worktree checkout
  concurrently (documented occurrences at 08-05, 08-10, and a near-miss at 13-03/17-03). Plan execution
  within a phase runs fully sequential for this reason.
- **"Skip with warning, never abort"**: an unrepresentable Kotlin construct is refused via the
  `UnsupportedFeature`/`UnsupportedConstruct` registry with a located, categorized diagnostic — the module
  still compiles, nothing is silently mis-emitted. Reconfirmed 2026-08-29 for reified type params and value
  classes. **v1.2:** extends to an unresolved classifier, an unsupported metadata version, an obfuscated jar,
  and a mixed Java/Kotlin jar — and metadata carries no source positions, so v1.2 refusals may degrade to a
  class-FQN-only location (the pre-blessed `KSourceLocation.UNKNOWN` tolerance).
- **"Refuse more, ship less" is an acceptable milestone close** (v1.1 precedent: INNER-01 secondary ctors,
  DEFARG-03 secondary-ctor defaults, BOUNDS-01/02 in full) — carried into v1.2 as a pre-blessed close for
  CPARITY-06.
- **`gsd-tools` bookkeeping corruption**: the tool has garbled this project's hand-maintained ROADMAP/STATE
  format on nearly every Phase 11-18 invocation — hand-verify every ROADMAP/STATE/REQUIREMENTS edit before
  commit (see `project_kettle_requirements_bug.md` memory).

### v1.1 Phases 14-17 — fast-leg-only execution, both-legs batched at Phase 18 (user decision 2026-09-03)

**The user explicitly accepted this tradeoff** to speed up the remainder of v1.1 (Fazy 14-18 były "strasznie
wolno"). It deliberately relaxes the milestone's locked "both legs at every phase close" cross-cutting rule
for phases 14-17 ONLY:

- **During phases 14, 15, 16, 17:** per-plan AND per-phase-close verification runs on the FAST leg
  (`-PscalaTestVersion=3.8.4`) only. `./gradlew build --continue` on 3.3.8 is NOT run per phase. Showcases
  are rebuilt on the 3.8.4 consumer leg only per phase.
- **Requirement ticks in each phase's closing plan** are made on fast-leg evidence and are
  **provisional ("Validated (fast leg)")** until Phase 18 confirms them on 3.3.8.
- **Phase 18 (Milestone Validation)** becomes the single both-legs gate for everything phases 14-17 shipped:
  full `./gradlew build --continue` on BOTH legs, the full regression guard on BOTH legs, and both showcases
  rebuilt on BOTH consumer legs, covering DEFARG-01/02/03, BOUNDS-01/02, GENINFER-02 (if shipped),
  VALCLASS-01/02 collectively. A 3.3.8-only regression found there is fixed there.
- **Risk accepted:** a Scala 3.3.8-specific regression introduced in phase 14-17 is not caught until Phase 18.
- Infra to support the speedup (also user-approved 2026-09-03): a second git worktree at
  `../kettle-lts` (detached HEAD, kept synced to the master SHA under test) so any both-legs work that IS
  needed can run the two legs truly in parallel; next-phase planning pipelined against current-phase
  execution. **Gradle `configuration-cache` was evaluated and REJECTED** — 5 build-script incompatibilities
  ("cannot serialize Gradle script object references" in the `test` tasks of 4 modules + `checkModelPurity`).
  `org.gradle.caching=true` (build cache) is already on and doing the heavy lifting.
- **v1.2 re-evaluation (2026-09-04):** this fast-leg lever does NOT carry forward to v1.2 by default — the
  derived-jar / consumer-side-TASTY mechanism is new surface where malformed TASTY can hide, so v1.2 runs
  the full `./gradlew build --continue` gate + `-Ycheck` on one leg at EVERY phase close. The `../kettle-lts`
  parallel-worktree infra stays available.

### Row 27 / GENINFER-01 spike verdict (11-02, 2026-08-30)

- **GO.** Full evidence in `.planning/milestones/v1.1-phases/11-retroactive-formalization-row-27-spike/11-ROW-27-VERDICT.md`.
- **Corrected root cause:** real scalac writes a FRESH `TYPEPARAM` in the primary-constructor `DEFDEF`
  (not the hypothesised cross-scope `SHAREDtype`) and references it from the ctor's value-parameter types
  via `TYPEREFdirect` — the existing DEFDEF-local 08-06 `Picked`/`Patch`/`resolvePatches` mechanism.
  `Row27GroundTruthTest` (permanent, MEASUREMENT ONLY) pins this on both legs.
- **Prototype proven:** pickling `primaryConstructor` exactly like a generic method (~53-line change to one
  function + one call site, no `Scala3TypeMapping.kt` change) turned all three PINNED
  `GenericConstructorInferenceAcceptanceTest` cases green on 3.3.8 AND 3.8.4, with 0 newly-red tests,
  0 golden-byte movement, `TastyQueryReadBackTest` clean, both showcases clean on both consumer legs.
- **Per-leg answer:** inference-acceptance — on 3.3.8: yes, on 3.8.4: yes.
- **Generic data-class companion `apply`** already infers on the unmodified baseline (both legs) — the
  defect is `primaryConstructor`-specific; no companion-apply work needed in Phase 16.
- Phase 16 (GENINFER-02) can be scoped from the verdict's § "What Phase 16 must do" without re-measuring.
- 11-02 ticked NO requirement IDs and merged NO production code (spike branch `spike/row-27-shared-typeparam`
  deleted). GENINFER-01 is ticked only by 11-03.

### Phase 11 close (11-03, 2026-08-30)

- Full phase-close gate green on BOTH legs, run sequentially: `./gradlew build --continue -PscalaTestVersion=3.3.8`
  (6m28s, 693 tests) and `-PscalaTestVersion=3.8.4` (test tasks FROM-CACHE = green); 10 formalization acceptance
  tests + 2 ground-truth tests re-run with `--rerun` on each leg (38 + 5 green per leg); both showcases REBUILT
  (not typechecked) clean on both consumer legs (`run.sh` 3.3.8, `scala-cli --scala 3.8.4`).
- **11 requirement IDs Validated:** FIDELITY-01a/02/03/04/05/06/14, FUTURE-07/10/11, GENINFER-01 — checkbox list
  + traceability table; REQUIREMENTS.md diff reviewed line by line (exactly 11 + 11 flips, 24 total unchanged,
  no Phase 12–18 row touched, GENINFER-02 still `- [ ]`).
- FEATURE-PARITY.md: dated 2026-08-30 footer (v1.1 formalization + row 27 GO verdict); row 27 status cell updated
  to record GO + Phase 16 (GENINFER-02) scoping.
- `git stash@{0}` (the rogue 85-file 11-01 reformat) **dropped**; `git stash list` empty.
- **Zero production code changed across all three Phase 11 plans.**

### Phase 12 — 12-01 ground truth & delegation probe (2026-08-31)

- **`delegation zero-code: yes`** (`12-DELEGATION-PROBE.md`, `InterfaceDelegationProbeTest`). kotlinc's
  `DELEGATED_MEMBER` forwarders (`find` / `getCount` / `getCursor` / `setCursor` on `class Store : Repo by b`)
  are plain `public` methods carrying neither `ACC_SYNTHETIC` nor `ACC_BRIDGE`; they pass
  `IrModuleExtractor.isEligibleMember()` unchanged, `cursor` extracts mutable, the `$$delegate_0` `IrField`
  is dropped and never reaches TASTY, dual-channel clean. **12-02 is typealias-only**; 12-03 covers DELEG-01
  with acceptance tests only.
- **`generic-supertype delegation: resolved`** — `class GStore : GRepo<Int> by b`: forwarder
  `pick()Ljava/lang/Integer;` (+ erased `()Ljava/lang/Object;` bridge), extracted `GStore.pick` return type
  is `kotlin.Int`. The monomorphic generic-supertype case is free, not refused.
- **`typealias` shape frozen both legs** (`TypeAliasGroundTruthTest`, MEASUREMENT ONLY): a package-level
  `type Name = Box` pickles as `TYPEDEF [IDENTtpt, TYPEREF, SHAREDtype]` with NO `TEMPLATE`, sitting inside
  the `Alias$package$` module-class `TEMPLATE`. `PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE = true` — 12-02
  reuses `Scala3ObjectDef.typeAliases` / the `$package`-object route with no new pickler branch. Function-type
  alias `type F = Int => String` → `TYPEDEF [APPLIEDtpt, TYPEREF(Function1), ...]`; Kettle will write
  `kotlin.jvm.functions.Function1` (only the structure is reused).
- **Transparency proven by execution**: real scalac under `-Werror` compiled and ran
  `summon[Mirror.ProductOf[B]]` + `case Box(v)` through `type B = Box` to `"7|9"`, both legs.
- 12-01 ticked NO requirement IDs; ZERO production code changed; full fast-leg gate green (9m 22s).

### Phase 12 — 12-02 typealias implementation (2026-08-31)

- **Top-level `typealias` emitted end-to-end, NO pickler change.** `KTypeAliasDecl` + `KFileDecl.topLevelTypeAliases`
  (`hasTopLevelDeclarations` counts it); `IrModuleExtractor` `is IrTypeAlias` arm (PUBLIC-only) replaces the silent
  `else -> Unit` drop, carrying the expanded target + type-parameter names + location; `KotlinToScala3Mapper.mapTypeAlias`
  populates `Scala3ObjectDef.typeAliases` on the `<Base>$package` module. `Scala3TreePickler.kt` byte-identical.
- **Refusals** (located diagnostic, never abort): a GENERIC alias → `UnsupportedConstruct.TYPE_ALIAS` (type-lambda
  gap); an unrepresentable TARGET → propagates `Scala3TypeMapping.unrepresentableReason`/`unrepresentableConstruct`
  verbatim (e.g. a `@JvmInline value class` target → `VALUE_CLASS`).
- **Alias cycles: no Kettle path** — measured: kotlinc's own frontend rejects `typealias A = B; typealias B = A`
  (`RECURSIVE_TYPEALIAS_EXPANSION`) before IR. `TYPE_ALIAS` is not used for cycles; no dead code added.
- **`KTypeAliasDecl` is 4-field** (`name, target, typeParameterNames, location`), deviating from 12-RESEARCH §1's
  3-field proposal — the extractor has no `UnsupportedFeature` channel, so a generic alias must reach the mapper.
- **Real scalac resolves it** — `TypeAliasShapeAcceptanceTest`: a Kettle-pickled monomorphic AND
  `kotlin.jvm.functions.Function1` top-level alias resolves under `-Werror` on 3.8.4 + 3.3.8, negative control +
  `TastyInspector` confirm the TASTY is genuinely read.
- **Deviation (Rule 1):** two pre-existing Arrow tests encoded the now-obsolete "typealias silently dropped"
  contract. `ARROW-COVERAGE-BASELINE.md` ratchet bumped 122→128 (6 generic vendored-Arrow typealiases now
  diagnosed: `Atomic`, `EitherNel`, `IorNel`, `Nel`, `Effect`, `EagerEffect`), `emittedTastyCount` 33→34,
  `type alias` row 0→6; `ArrowIorAcceptanceTest` `IorNel` assertion inverted. Two test-only files.
- 12-02 ticked NO requirement IDs; `REQUIREMENTS.md`/`FEATURE-PARITY.md` UNCHANGED; full fast-leg gate green (8m 5s).

### Phase 12 close (12-03, 2026-09-02)

- Executed across two sessions: Task 1 (`TypeAliasAcceptanceTest`, `4a8f7ab`) and Task 2
  (`InterfaceDelegationAcceptanceTest`, `fc40831`) committed in a prior session that hit a rate limit; this
  session verified both commits, re-confirmed both test classes green on the fast leg, then ran Task 3 in full.
- Full phase-close gate green on BOTH legs, run sequentially: `./gradlew build --continue -PscalaTestVersion=3.3.8`
  and `-PscalaTestVersion=3.8.4`; 4 Phase-12 plugin test classes (18 tests) + 2 Phase-12 tasty-emitter test
  classes (6 tests) re-run with `--rerun` on each leg — 24 tests green per leg, 0 failed. Both showcases REBUILT
  (not typechecked) clean on both consumer legs (`run.sh` 3.3.8, `scala-cli --scala 3.8.4`).
- **3 requirement IDs Validated:** TYPEALIAS-01, TYPEALIAS-02, DELEG-01 — checkbox list + traceability table;
  REQUIREMENTS.md diff reviewed line by line (exactly 3 + 3 flips, 6/6 numstat, 24 total unchanged, no Phase
  13-18 row touched, Phase 13-17 Pending count unchanged at 9).
- FEATURE-PARITY.md: rows 28 (type aliases) and 29 (interface delegation) added to the raw-interop pain-points
  table, matching Extended Fidelity rows, updated "Reading this table" enumeration, dated 2026-08-31 footer.
- **NEW deferred finding**: generic-supertype interface delegation (`class GStore : GRepo<Int> by b`) — real
  scalac cannot unpickle Kettle's emitted TASTY for it (`scala.MatchError: 162`, `APPLIEDtpt`); Kettle's
  `Scala3TreePickler` emits an applied class-path mixin parent inside-out. A latent, pre-existing pickler gap
  affecting ANY `class X : SomeInterface<Concrete>`, not delegation-specific and not introduced by Phase 12 —
  deliberately not fixed, per the phase's premise of not touching the risky pickler surface. DELEG-01's literal
  (monomorphic) requirement is unaffected and fully proven.
- `git stash list` empty throughout; zero production code changed in 12-03 (bookkeeping + tests only).

### Phase 13 — 13-01 ground truth (2026-09-02)

- Measured Kotlin's `inner class` JVM+IR shape (javap: `$outer` field, outer-first ctor descriptor) and
  real scalac's own native inner-class shape as a comparison reference (NOT a target — Option B deliberately
  does not reproduce it). Pinned today's silent outer-receiver drop.
- **Verdict: Option B** (`inner option: B` in `13-INNER-VERDICT.md`) — fold the outer instance into
  `primaryConstructorParams` as an ordinary leading value parameter; reuses all existing downstream
  machinery. Zero production change in this plan.

### Phase 13 — 13-02 implementation (2026-09-02)

- `KClassDecl.isInner` (+ `isOuterGeneric`) added; `IrModuleExtractor` folds the `DispatchReceiver` (outer)
  into `primaryConstructorParams` with a collision-safe name (`OUTER_BASE_NAME`) instead of dropping it.
- `KotlinToScala3Mapper` refuses every unsupported sub-case (generic outer, `inner data class`, multi-level
  nesting, `inner` in a companion/object) with a located `INNER_CLASS` diagnostic, placed BEFORE the
  existing nested-class companion-member routing — that routing (`NESTED_CLASS_TYPEDEF_TAGS`) is untouched.
- **`Scala3TreePickler.kt` needed ZERO changes** — confirmed by both `git diff` and a passing
  `InnerClassShapeAcceptanceTest`: real scalac resolves `new Outer.Inner(o, 5)` under `-Werror` (omitting
  the outer argument fails to compile — the compile-time replacement for the old silent wrong-arity
  `NoSuchMethodError`), both legs, plus all 5 named golden-byte/regression tripwires green.
- Executor rate-limited right after Task 3's commit; SUMMARY/STATE/ROADMAP finalized by the orchestrator
  (same pattern as 11-01/11-02/12-03/13-01). All 3 task commits verified clean, scoped to exactly the
  planned files.
- 13-03 (closing) remains: rung-3 `InnerClassAcceptanceTest`, full gate both legs + both showcases,
  regression guard re-run, tick INNER-01.

### Phase 13 close (13-03, 2026-09-03)

- `InnerClassAcceptanceTest` (4 tests) proves INNER-01 by real JVM execution on both legs: `new
  Outer.Inner(o, 5)` → `"L:5"`; two-outer identity control → `"A:1|B:2"` (rules out a shared/stale outer);
  omitting the outer instance now fails scalac COMPILATION (the direct closure of the prior silent
  wrong-arity `NoSuchMethodError`); a sibling declaration in the same file is unaffected.
- Full phase-close gate green on BOTH legs, run sequentially: `./gradlew build --continue -PscalaTestVersion=3.3.8`
  (6m58s, 0 failures) and `-PscalaTestVersion=3.8.4` (6m45s, 0 failures). Mandatory four-test regression guard
  (`NestedClassShapeAcceptanceTest`'s `NESTED_CLASS_TYPEDEF_TAGS` triple, `ArrowEitherAcceptanceTest`,
  `ArrowIorAcceptanceTest`, `NestedSubtypeAcceptanceTest`) green + byte-identical on disk, both legs, `--rerun`.
  Golden pickler bytes + Arrow coverage ratchet unmoved. Both showcases REBUILT (not typechecked) clean on
  both consumer legs.
- **1 requirement ID Validated: INNER-01** — the ONLY ID this phase ticks. Checkbox + traceability table;
  REQUIREMENTS.md diff verified line by line (exactly 2/2 numstat, Pending 10→9, Validated 14→15, 24 total
  unchanged, no other phase row touched).
- FEATURE-PARITY.md: row 30 (inner classes) added, "Reading this table" enumeration updated, dated
  2026-09-03 footer.
- **Deviation, found by the full-gate run (not a production bug):** `InnerClassIrProbeTest`'s 13-01-pinned
  "no fixture produces a diagnostic" assertion had gone stale the moment 13-02 gave the generic-outer
  refusal a real located diagnostic (surfaced through kotlinc's own message collector, not just the mapper).
  Fixed (`2bb0627`) by asserting no diagnostic for the two supported shapes and a diagnostic required for the
  refused one, matched by fully-qualified name (the bare `"Inner"` needle otherwise false-positived as a
  substring of `"GInner"`'s own message).
- **Process note**: a stale, redundant duplicate "13-02" background agent (13-02's work was already fully
  committed) was still running a concurrent Gradle build during 13-03's first regression-guard attempt,
  hitting the documented concurrent-Gradle-build corruption hazard. Stopped via `TaskStop`, then the 13-03
  executor was resumed; after a second watchdog stall the orchestrator finished Task 2's evidence-gathering
  and all of Task 3 directly. Zero production code changed by 13-03; `git stash list` empty throughout.
- `gsd-tools roadmap update-plan-progress 13` again produced a garbled ROADMAP.md progress-table row for
  Phase 13 (columns shifted left by one, missing the `v1.1` milestone cell) — same class of bug as the
  Phase-11 substring-match incident, different manifestation. Fixed manually; see
  `project_kettle_requirements_bug.md` memory (updated with this new occurrence).

### Phase 14 — 14-01 ground truth (2026-09-03)

- Measured, `ConstructorDefaultGroundTruthTest` (10 tests) + `AuxConstructorGroundTruthTest` (6, both legs):
  - **`ctor default abi: marker-mask`** — kotlinc compiles a defaulted primary-ctor parameter the same way
    as a defaulted function: a synthetic second `<init>` with a trailing `int` mask +
    `kotlin.jvm.internal.DefaultConstructorMarker`, reached by `INVOKESPECIAL` (NOT a static
    `<init>$default`). Proven by real reflective execution: `new Sized(w=3, dummy h=999, mask=2, marker=null)`
    → `area()==15` (uses the real default `h=5`, ignores the dummy). Mask bit for value-param index `i` is
    `1 shl i`, non-trailing included (`Middle`'s `b` at index 1 → mask 2).
  - **`aux ctor route: methods-list`** — a native Scala aux constructor is a second `<init>` DEFDEF in the
    same `TEMPLATE` member list as ordinary methods; its signature is byte-identical to an ordinary method's
    modulo name + return-type node; the aux `<init>` carries NO `STABLE` flag (the primary does). 14-04
    appends `Scala3DefDef(name="<init>", returnType=Unit, params=<reduced>)` to `Scala3ClassDef.methods` and
    **`Scala3TreePickler.kt` stays byte-identical** — the generic `defDef()` writer already handles it.
  - **`secondary ctor scope: refuse`** — a Kotlin secondary constructor is ENTIRELY invisible to Kettle today
    (no `KClassDecl` field, `IrConstructor` excluded from every extraction walk). Supporting its defaults
    would first require representing/emitting the secondary constructor at all — beyond the phase boundary.
    So: **primary-ctor default omission ships fully (14-04, not optional)**; a secondary constructor
    *carrying a defaulted parameter* gets a located `UnsupportedConstruct.DEFAULT_ARGUMENT` diagnostic (the
    INNER-01 / Phase 13 "requirement text allows a safe located refusal" precedent). A secondary ctor
    without defaults keeps today's silent-unrepresented behaviour unchanged.
- Native `copy` default mechanism measured = the bare `HASDEFAULT` PARAM flag (tag 31), **no `copy$default$N`
  getter** on this pinned scala3 — 14-RESEARCH.md's `DEFAULTGETTER` cite was for a different scala3.
  `Scala3TreePickler` has never emitted `HASDEFAULT`. DEFARG-01 (14-03) does NOT reproduce this — it
  synthesizes real reduced-arity `copy` overloads sourcing omitted args from `GETFIELD this.<field>`.
- Two ground-truth consumer-gap assertions are DELIBERATELY inverted later: `new Sized(3)` fails-to-compile
  today (14-04 flips it), `Point(1,2).copy(x=10)` fails-to-compile today (14-03 flips it). A red there = the
  feature landing.
- 14-01 changed ZERO production code, ticked NO requirement ID. Fast-leg full gate green (7m 6s). Multiple
  agent deaths (rate limit + sleep) during the run; orchestrator finished SUMMARY/STATE/ROADMAP.
- The three locked implementation design decisions for 14-02/03/04 are recorded in
  `.planning/milestones/v1.1-phases/14-default-argument-values-full/14-DEFARG-VERDICT.md` § "Consequences".

### Phase 14 — 14-02 DEFARG-02 (2026-09-03)

- **Non-trailing single-drop function defaults ship (fast leg).** `DefaultForwarderRuntimeBacking.emitBody`
  now walks ORIGINAL value-parameter positions driven by `mask` + `Type.getArgumentTypes(defaultMethodDescriptor)`
  (`originalParamCount = defaultArgTypes.size - receiverCount - 2`), interleaving each dropped dummy at its
  original position and advancing local slots by real JVM argument size. The strict-trailing-drop path is
  **byte-identical** to the pre-DEFARG-02 output — pinned by `DefaultForwarderRuntimeBackingTest`'s named
  `TRAILING_DROP_INSTRUCTIONS` constant (4 ASM-level instruction-list tests total).
- `KotlinToScala3Mapper.mapFunction` synthesizes one extra overload per NON-trailing defaulted parameter
  (`mask = 1 shl index`); a defaulted parameter inside the trailing run, and abstract/extension/contextual
  functions, stay excluded. `middleDefault(a, b=1, c)` → overloads `[a,b,c]` + `[a,c]` (mask 2).
- **`JvmErasure`** added to `kettle-mapper` — a deliberate hand-synced duplicate of
  `kettle-tasty-emitter`'s `JvmDescriptors` (the mapper depends only on `kettle-model`). Computes erased
  overload keys (return type excluded).
- **`resolveDefaultOverloadCollisions`** — mandatory erased-signature collision guard: refuses a colliding
  SYNTHESIZED overload with a located `UnsupportedConstruct.DEFAULT_ARGUMENT` diagnostic
  (`... [default argument; tracked as FIDELITY-01]`), module still compiles, first-seen wins. Runs both
  inside `mapFunction` (with `fn.location`, for a single-declaration self-collision) and chained at every
  mapped-function call site. `clash(a, b=1, c, d=2)` → drop-`d` and drop-`b` both erase to `(III)` →
  drop-`b` refused, drop-`d` survives.
- **`Scala3TreePickler.kt` untouched. No new `RuntimeBackingSpec.DefaultForwarder` field, no
  `.kettle-backing` line-format change** (only two stale "TRAILING" KDoc passages corrected).
- Rung-3 fast-leg proof: `middleDefault(1, 3)` == `middleDefault(a = 1, c = 3)` == `5`; `tag("a", "z")` ==
  `"a-z"` (non-commutative interleaving proof); collision consumer `clash(1,2,3,4)+clash(1,2,3)` == `18`;
  `safe(3)` == `8`. `DefaultArgumentGroundTruthTest` UNEDITED. Fast-leg full gate green (7m 29s), no Arrow
  baseline / golden-byte movement.
- **Known limitation** (documented, not a regression): `RuntimeBackingSpec.buildDefaultForwarder` composes
  `defaultMethodDescriptor` as `def.params + droppedParams` — not original order for a non-trailing drop.
  Harmless for same-typed fixtures (the plan's cases); a genuinely mixed-type non-trailing drop would be
  SKIPPED by `verify()` (never mis-emitted). A future mixed-type case or DEFARG-03 may want
  `buildDefaultForwarder` to reconstruct original order from `mask`.
- **14-02 ticked NO requirement ID.** `REQUIREMENTS.md` / `FEATURE-PARITY.md` unmodified (14-05 owns those).
- Deviation: the plan's collision test value `16` was an arithmetic slip (`1+2+3+2 = 8`, not 6) → the test
  asserts `18`; the first-seen-wins order the plan predicted (drop-`d` survives) is correct.

### Phase 14 — 14-03 DEFARG-01 (2026-09-03)

- **`copy()` partial application ships for TOP-LEVEL data classes, on both matrix legs.** `Scala3CopyOverload`
  on `Scala3DefDef` (adds NO TASTY shape) + `CaseClassSynthesis.copyOverloads` synthesize one extra `copy`
  overload per trailing-suffix drop (`k=1..n`, including the zero-arg `copy()`) and per single-non-final-
  parameter drop, filtered by a SILENT erasure-based first-seen-wins rule reusing 14-02's `JvmErasure`.
  `RuntimeBackingSpec.CopyOverload` + a new `copyoverload` sidecar directive carry it to
  `CaseClassRuntimeBacking.constructFromSuppliedAndFields`, which emits `ALOAD 0; GETFIELD this.<field>` for
  every omitted argument. `Scala3TreePickler.kt` stays byte-identical — confirmed via `git status --porcelain`
  and unmoved `Scala3TreePicklerTest` golden bytes.
- **Deviation, found by the mandatory full-gate step (Rule 1 - Bug), not absorbed silently**: synthesizing
  partial-copy siblings for a NESTED data class (Arrow's own `Either.Left`/`Right` shape) crashes real
  scalac's `patternMatcher` phase (`dotty.tools.dotc.core.MissingType` on the nested class's own
  owner-qualified name) — a pickler-level interaction outside Phase 14's boundary. Fixed by gating
  `CaseClassSynthesis.classMembers`'s new `synthesizePartialCopy` flag off for nested classes
  (`KotlinToScala3Mapper.mapClassDef` gained a `nested: Boolean` param) — DEFARG-01 is TOP-LEVEL data classes
  ONLY; a nested data class keeps its single, unchanged full-arity `copy`. `ArrowEitherAcceptanceTest`/
  `ArrowIorAcceptanceTest`/`NestedSubtypeAcceptanceTest` all confirmed green and UNEDITED afterward;
  `ARROW-COVERAGE-BASELINE.md` did not move.
- **Rung-3 proof, both legs (`3.8.4` AND `3.3.8`)**: `Person("ann",30).copy(name="bob")` → `"bob:30"`;
  `copy(age=31)` → `"ann:31"`; `copy()` → `"ann:30|true"`; full-arity regression → `"cid:9"`;
  `Trio("a",1,true)`'s every one-parameter-omission shape; `Point(1,2).copy(x=10)` → `"10:2"` while
  `copy(y=20)` deliberately fails to compile (documented same-JVM-type limitation — `Point`'s two `Int`
  fields collide, so only the trailing drop survives). `ConstructorDefaultGroundTruthTest`'s own
  `copy(x=10)` gap-pin is deliberately INVERTED (now asserts success + `x+y==12`).
- Every moved test assertion (`DataClassMappingTest`'s exact method list + per-overload `suppliedIndices`,
  `CaseClassRuntimeBackingTest`'s reflective GETFIELD-execution proof, `RuntimeBackingSpecTest`'s
  `copyoverload` round-trip) was made MORE precise, never weakened; one new positive control
  (`Person(String, Int)`) proves distinct-JVM-type overloads survive the collision filter.
- **14-03 ticked NO requirement ID.** `REQUIREMENTS.md` / `FEATURE-PARITY.md` unmodified (14-05 owns those).
  Fast-leg full gate green (7m 15s); `git stash list` empty throughout.
- **New tracked limitation for 14-05/18**: nested-data-class partial `copy` (e.g. `Either.Left`) is
  permanently out of DEFARG-01's shipped scope until a future phase touches `Scala3TreePickler`'s nested-
  owner qualification — not a regression (nested classes never had it before), a scoping fact worth noting
  when 14-05 words DEFARG-01's tick.

### Phase 14 — 14-04 DEFARG-03 (2026-09-03)

- **Constructor default omission (`new Sized(3)`) ships for TOP-LEVEL classes, on both matrix legs**,
  following `14-DEFARG-VERDICT.md`'s three locked lines with no re-measurement: `ctor default abi:
  marker-mask` (kotlinc's own second `<init>` carrying a trailing `int` mask + `DefaultConstructorMarker`,
  reached by `INVOKESPECIAL` constructor chaining — never `INVOKESTATIC`, since a JVM `<init>` can never be
  static, so no `<init>$default` ever exists), `aux ctor route: methods-list` (a reduced-arity
  `Scala3DefDef(name = "<init>", ...)` appended to `Scala3ClassDef.methods`, riding the pre-existing generic
  `defDef()` pickler writer with ZERO `Scala3TreePickler.kt` change), `secondary ctor scope: refuse` (a
  defaulted secondary constructor gets a located `DEFAULT_ARGUMENT` diagnostic; one without defaults keeps
  today's silent-unrepresented behaviour).
- `KotlinToScala3Mapper.mapClassDef` synthesizes one overload per trailing-suffix drop and per single-non-
  trailing-parameter drop (reusing 14-02's `resolveDefaultOverloadCollisions`), scoped `!nested` — a
  deliberate, NOT re-measured, conservative narrowing mirroring DEFARG-01's own nested-class scoping against
  the same suspected scalac `patternMatcher` TEMPLATE-shape crash risk. `CtorDefaultForwarderRuntimeBacking`
  (new file) gives each overload real bytecode: `ALOAD 0`, mask-driven dummy/argument interleaving at
  ORIGINAL positions, `INVOKESPECIAL` into kotlinc's own real marker+mask `<init>`.
- `KClassDecl.secondaryConstructors` (new, diagnosis-only) + a minimal `IrModuleExtractor`
  `filterIsInstance<IrConstructor>()` read close a previously-silent gap: a secondary constructor with a
  default now gets a located diagnostic instead of a silent drop.
- **Deviation (Rule 1 - Bug), found by Task 3's own mandatory acceptance run**: the pre-existing
  `DEFAULT_FORWARD` spec builder in `RuntimeBackingSpec.allFor` did not exclude constructor-overload
  `defaultForward` entries (DEFARG-03 deliberately reuses `Scala3DefaultForward`, no new marker type), so it
  also tried to build a static `<init>$default` forwarder for them — which never exists — producing a
  spurious `runtimeBacking.skipped` entry on every fixture (the constructor overloads still worked; only the
  skip list was polluted). Fixed by excluding `name == CONSTRUCTOR_NAME` from that walk. Whole emitter suite
  re-confirmed green afterward.
- Rung-3 proof, both legs: `new Sized(3).area()` = `15` (real Kotlin default, not a dummy); `new Sized(3,
  4).area()` = `12`; `new Middle(1, 3)`/`new Middle(a = 1, c = 3)` both = `5`; `new Point(1)` then `x + y` =
  `3`; a sibling declaration = `"sibling:x"`; a real `TastyInspector`/tasty-query signature read-back proves
  no `DefaultConstructorMarker`/int-mask shape leaked into any emitted `<init>`. 14-01's DEFARG-03 gap pin
  genuinely inverted (`assertFalse` count 4 → 3).
- **New tracked limitation for 14-05/18**: (a) constructor-overload synthesis is TOP-LEVEL classes only,
  same suspected-but-unconfirmed nested-class risk as DEFARG-01; (b) the companion-apply form
  (`kettle.sample.Point(1)`, as opposed to `new kettle.sample.Point(1)`) does NOT compile — only the `new`
  form DEFARG-03's own requirement text names is covered; `CaseClassSynthesis`'s `apply` was never extended
  with a DEFARG-01-style reduced-arity treatment.
- **14-04 ticked NO requirement ID.** `REQUIREMENTS.md` / `FEATURE-PARITY.md` unmodified (14-05 owns those).
  Fast-leg full gate green (`BUILD SUCCESSFUL in 12m 1s`, zero failures); `Scala3TreePickler.kt` and its
  golden-byte tests stayed untouched and green; `ARROW-COVERAGE-BASELINE.md` unmoved; `git stash list` empty
  throughout. Session hit one transient 529 (server overload, not a rate limit) right after Task 1's own
  verification step; resumed cleanly from `git log`/`git status` with no rework.

### Phase 14 close (14-05, 2026-09-03)

**Phase 14 (Default Argument Values, Full) is closed on FAST-LEG evidence only**, per the "v1.1 Phases 14-17 —
fast-leg-only execution" policy above. No `-PscalaTestVersion=3.3.8` invocation ran anywhere in 14-05.

- **Regression guard, fast leg, `--rerun`**: `DefaultArgumentGroundTruthTest` (Phase 11 FIDELITY-01a ABI
  freeze) confirmed to have ZERO Phase-14 commits and byte-identical on disk; `Scala3TreePicklerTest`'s golden
  bytes, `CaseClassGroundTruthTest`, `NestedClassShapeAcceptanceTest`, `TastyQueryReadBackTest`,
  `MirrorAcceptanceTest`, the three Arrow acceptance tests, and `ARROW-COVERAGE-BASELINE.md` all green and
  unmoved. `DefaultArgumentAcceptanceTest`'s whole-phase diff (since pre-Phase-14 commit `eed70ac`) reviewed
  line by line — only 14-02's planned extension, `invokeObjectMethod`/`-Werror`/`runtimeBacking.skipped`
  counts unchanged (2/2/3), `must NOT compile` count `0`.
- **Criterion-4 evidence**: `ConstructorDefaultAcceptanceTest > the emitted TASTY contains no
  DefaultConstructorMarker and no int mask` — a real `TastyInspector`/tasty-query signature read-back, never a
  binary grep. All four Phase-14 acceptance tests confirmed `runtimeBacking.skipped` counts ≥ 1.
- **Full fast-leg gate**: `./gradlew build --continue -PscalaTestVersion=3.8.4` — BUILD SUCCESSFUL, 1118 tests
  across all 6 modules; every Phase-14 test class independently re-run with `--rerun` and confirmed green
  (13 classes, exact per-class counts in `14-05-SUMMARY.md`).
- **Both showcases REBUILT on the 3.8.4 consumer leg only** (`Main.scala`'s own `//> using scala 3.3.8`
  directive overridden via `scala-cli run Main.scala --scala 3.8.4`, after running each showcase's own publish
  steps directly) — real output recorded verbatim in `14-05-SUMMARY.md`. Neither showcase source edited.
- **DEFARG-01, DEFARG-02, DEFARG-03 ticked `[x]` + `"Validated (fast leg)"`** (not bare `"Validated"` — the
  fast-leg-provisional convention this policy establishes) in `.planning/REQUIREMENTS.md`, `7/7` numstat (the
  base 6/6 plus the plan's own authorized secondary-constructor deferred-note sentence, since 14-04 shipped
  that as a located refusal); Pending 9 → 6, ticked 15 → 18, Coverage block (24 total) unmoved, no other
  requirement row touched.
- **`.planning/FEATURE-PARITY.md`**: row 8 and the Extended Fidelity default/named-parameters row moved
  Partial → Complete (no duplicate row added); "Reading this table" prose corrected in both places; the
  "roughly 55%" figure recomputed to "roughly 70%" (21/30 Complete pain-points rows, a real, disclosed
  change); dated 2026-09-03 footer records the full fast-leg evidence, the three `14-DEFARG-VERDICT.md`
  verdict lines, every executed acceptance value, and the complete deviation/deferral list (DEFARG-01/03
  top-level-classes-only scoping; DEFARG-01's silent copy-collision resolution vs. DEFARG-02's diagnosed
  guard; DEFARG-03's secondary-constructor refusal and companion-apply gap).
- **`Scala3TreePickler.kt` confirmed untouched across the ENTIRE phase** (14-01 through 14-05) — Phase 14
  stayed fully inside its ROADMAP boundary.
- **Carried into Phase 18 (Milestone Validation)**: DEFARG-01/02/03's tick is provisional pending the 3.3.8
  leg. Note that `CopyPartialApplicationAcceptanceTest` (DEFARG-01) and `ConstructorDefaultAcceptanceTest` +
  `ConstructorDefaultGroundTruthTest` (DEFARG-03) already ran on BOTH legs as a bonus inside 14-03/14-04
  themselves — only `DefaultArgumentAcceptanceTest`/`DefaultArgumentCollisionAcceptanceTest` (DEFARG-02) and
  the full both-legs gate genuinely remain unconfirmed on 3.3.8 for this phase. Also carried forward
  (documented, not regressions): DEFARG-01/03's top-level-classes-only scoping (nested-class partial
  `copy`/reduced-arity `<init>` unavailable until a future phase touches `Scala3TreePickler`'s nested-owner
  qualification) and DEFARG-03's companion-apply gap (`Point(1)` vs `new Point(1)`).
- Zero production code changed by 14-05 (`git status --porcelain -- '*/src/main/*'` empty throughout);
  `git stash list` empty. Two files modified: `.planning/REQUIREMENTS.md`, `.planning/FEATURE-PARITY.md`,
  one commit (`2486e65`).

### Phase 15 — 15-01 ground truth (2026-09-03)

- **`andtype hi-position: other`, `andtype nesting: left-associative`** (`15-ANDTYPE-VERDICT.md`,
  `IntersectionBoundGroundTruthTest` — 8 tests, green on BOTH legs, run sequentially).
- **The intersection-bound TASTY encoding is SLOT-DEPENDENT** — this overturns the central assumption of
  `15-RESEARCH.md` / `15-CONTEXT.md` (both said `ANDtype` everywhere in the hi-position):
  - **class-level `TYPEBOUNDS` (163)** (`classLevelTypeParam`, `Scala3TreePickler.kt:805`): hi is a direct
    **`ANDtype` (165)** with **bare `TYPEREF`** operands (`NATIVE_ANDTYPE_OPERANDS_IDENTTPT_WRAPPED = false`);
    left-nested `ANDtype(ANDtype(A,B),C)` for 3+.
  - **method/ctor `TYPEBOUNDStpt` (164)** (`constructorLevelTypeParam` `:836`,
    `selfAwareConstructorLevelTypeParam` `:863`): hi is **`APPLIEDtpt` (162) of tycon `scala.&`** with
    **`IDENTtpt`-wrapped** operands — `&[A,B]`, the syntactic infix form, NOT `ANDtype`
    (`NATIVE_TPT_INTERSECTION_OPERANDS_IDENTTPT_WRAPPED = true`); left-nested `&[&[A,B],C]` for 3+.
- No inter-operand `SHAREDtype` back-reference in either encoding. f-bound component measured:
  `Comparable` → `java.lang.Comparable`, `java.io.Serializable` → `java.io.Serializable`, `T` inside
  `Comparable[T]` is `IDENTtpt "T" -> TYPEREFdirect` (no new self-reference machinery needed).
- **scalac ACCEPTS the dumped bound** — a `-Werror` consumer module resolved `Bounds.pick` + `Holder` from
  the dumped TASTY on both legs; negative control (satisfies only one bound) failed. `BoundsProbe.run`
  executed to **`14`** on both legs — the value 15-02's `MultipleUpperBoundsAcceptanceTest` must reproduce.
- **15-02 guidance** (from the verdict § Consequences): first run a throwaway readback experiment — a
  hand-built `ANDtype` in a `TYPEBOUNDStpt` MAY unpickle fine (Kettle already writes a bare `TYPEREF`
  unwrapped there and scalac accepts it). If accepted → one shared `andType` (`ANDtype`, bare) writer for
  all 3 sites. If rejected → slot-dependent pair (`ANDtype`/bare for class; `APPLIEDtpt(scala.&)`/
  `IDENTtpt`-wrapped for the two `TYPEBOUNDStpt` sites). Model field `Scala3TypeParam.additionalUpperBounds`;
  mapper `mapTypeParam` terminal `else` + `typeParamIsMappable` size cap; flip 4 stale
  `MULTIPLE_UPPER_BOUNDS` test sites (substitute `REIFIED_TYPE_PARAMETER`).
- **Residual, handed to 15-02**: (OQ3) whether a single-bound class-level f-bound
  (`class Sorter<T : Comparable<T>>`) throws uncaught vs is refused — NOT probed here; 15-RESEARCH reads it
  as an uncaught throw via `typeRef`'s `requireNotNull(owner)`; Phase 16 / BOUNDS-02 owns the fix, 15-02
  documents the failure mode in its SUMMARY. (OQ4) `kotlin.Comparable<T>` / `java.io.Serializable` map
  cleanly — expected yes, 15-02's acceptance fixture confirms.
- 15-01 changed ZERO production code, ticked NO requirement ID. Fast-leg full gate green (1m 57s);
  `git stash list` empty. Two files created: the test + the verdict.

### Phase 15 close (15-02 + descope, 2026-09-03)

- **15-02 shipped the `ANDtype` intersection-bound EMISSION** (`3c0ab0d` mapper + model, `a88c035` pickler +
  `IntersectionBoundShapeAcceptanceTest`, `7882e48` 4 stale-test flips). Key finding overturning 15-01's own
  verdict hedge: **a bare `ANDtype` node IS accepted by scalac in the `TYPEBOUNDStpt` slot too** — so ONE
  shared left-nested `andType` writer with bare `TYPEREF` operands covers all three type-param sites; the
  slot-dependent `APPLIEDtpt(scala.&)` fallback is not needed. `Scala3TypeParam.additionalUpperBounds`
  additive (empty ⇒ structurally byte-identical single-bound path); `mapTypeParam` builds the intersection
  instead of `refuse(MULTIPLE_UPPER_BOUNDS)`; `typeParamIsMappable` size cap relaxed. Three production files.
  All golden-byte / `TastyQueryReadBackTest` / `MirrorAcceptanceTest` / `*GroundTruthTest` green AND
  byte-unmoved. Fast-leg gate green.
- **BOUNDS-01 DEFERRED TO v2 (user decision).** 15-02 STOPPED before the rung-3 `MultipleUpperBoundsAcceptanceTest`
  on a **Kotlin↔Scala JVM erasure divergence**: Kotlin erases a multi-interface bound to the FIRST declared
  bound; Scala's `TypeErasure.erasedGlb` is commutative with a lexicographic full-name tie-break — so
  `Named & Aged` → `Aged` for scalac, `Named` for kotlinc. A typechecked Scala-side `new Pick[Person](p,p)`
  throws `NoSuchMethodError: Pick.<init>(Aged, Aged)` at runtime. This is BOUNDS-01's own headline case
  (`Comparable<T> & Serializable`). Emitted `ANDtype` operand order can't fix it (`erasedGlb` commutative).
  Also v2: Kettle's `JvmErasure.descriptorOf` unconditionally erases a `Scala3TypeRef.typeParam` to
  `Object` — so a *bounded* method type-param's module-facade forwarder descriptor mismatches kotlinc's real
  bound-erased method → `runtimeBacking.skipped`. Both recorded in `REQUIREMENTS.md` § v2+.
- **What round-trips today** (executes to `14`, dual-channel, `-Werror`): multi-bound with ≥1 CLASS bound via
  `new`; all-interface multi-bound consumed via Kotlin factory / parameter position (not Scala `new`);
  negative controls; bad-bound refusal.
- **Flagged, likely pre-existing** (unrelated to `ANDtype`): an `abstract class` used as a bound produced a
  corrupt `.tasty` at unpickle; `open class` as a bound is fine. Not investigated.
- 15-03 = orchestrator bookkeeping (no requirement tick): REQUIREMENTS.md BOUNDS-01 → `[~]` deferred +
  traceability row + v2 residuals + VALID-01 list trimmed + Coverage "23 tickable"; FEATURE-PARITY.md new
  Extended Fidelity row + dated footer; `15-VERIFICATION.md` status `passed_with_descope`.
- **For Phase 16 / 18:** the `ANDtype` emission code is IN the tree and must not regress — an f-bound can be
  a multi-bound. BOUNDS-02 (class-level f-bounds) is a distinct concern (self-reference, not multi-interface
  erasure) and unaffected by the BOUNDS-01 descope. Phase 15's 15-01 OQ3 (single-bound class-level f-bound
  `requireNotNull(owner)` throw) is still Phase 16's to fix.

### Phase 16 — 16-01 ground truth (2026-09-03)

- **`verdict still holds: yes`** — re-confirmed the 11-02 GO verdict against current (post-Phase-15) source,
  a month later: re-applying the verdict's exact 6-row `primaryConstructor` -> `Picked` change as a
  throwaway, uncommitted prototype turned all 3 `GenericConstructorInferenceAcceptanceTest` cases green (fast
  leg), 0 `GOLDEN_*` byte movement, `Row27GroundTruthTest` (both legs) + `TastyQueryReadBackTest` +
  `MirrorAcceptanceTest` + the full Arrow suite green, both showcases rebuilt clean on the 3.8.4 consumer
  leg. Baseline re-confirmed first: `Row27GroundTruthTest` green both legs, GCIAT's 2 PINNED cases still
  red-as-expected (`Found: Circle, Required: Nothing & Box#T`, captured verbatim). Prototype fully discarded
  (`git checkout --`, no branch, empty stash) — `16-02` re-implements from the verdict + `16-RESEARCH.md`,
  it does NOT resurrect this session's prototype.
- **`FBoundGroundTruthTest`** (new, permanent, MEASUREMENT ONLY): pins that emitting
  `class Sorter<T : Comparable<T>>` through the CURRENT pickler throws `IllegalArgumentException` from
  `typeRef`'s `requireNotNull(owner)` (`Scala3TreePickler.kt:987`) — an uncaught crash, not a located
  refusal; this test's throw-pin is EXPECTED to invert once 16-02 lands (confirmed empirically: it DID
  invert under the re-applied prototype). Freezes real scalac's native class-level f-bound `TYPEPARAM` tag
  sequence and records the inner `T` inside `Comparable[T]` as a `THIS`-chained by-name projection (NOT
  `TYPEREFdirect`) — matching Kettle's own `classLevelTypeParam` by-name form.
- **`class-level f-bound sufficiency: no` — BOUNDS-02's class-level f-bound needs a SEPARATE fix beyond the
  merged GENINFER-02 change.** Not the symbol-sharing architectural concern `16-RESEARCH`'s Open Question 1
  anticipated: `classLevelTypeParam`'s bound writer unconditionally uses `appliedType`'s `APPLIEDtpt` (162,
  tree-position) tag for an applied class-level upper bound, but real scalac's class-level `TYPEBOUNDS` slot
  expects the semantic `APPLIEDtype` (161) tag there (mirroring Phase 15's own class-level-vs-`TYPEBOUNDStpt`
  tag split) — causing `scala.MatchError: 162` on unpickle. Previously UNREACHABLE because
  `primaryConstructor`'s throw always crashed the emit first. **This generalizes the 12-03 open item below**
  (the applied class-path mixin-parent `MatchError: 162`) — it is one instance of the same defect, not
  mixin-parent-specific. Full analysis + the 16-02/16-03 escalation ask (fix the tag now vs.
  refuse-with-diagnostic and defer, mirroring BOUNDS-01) in
  `.planning/milestones/v1.1-phases/16-generic-constructor-type-inference-f-bounds/16-PROTOTYPE-FINDINGS.md`. The
  METHOD-level f-bound (Open Question 2) is unaffected — it never touches `classLevelTypeParam`.
- 16-01 changed ZERO production code, ticked NO requirement ID. Fast-leg full gate green after the prototype
  revert; `git stash list` empty throughout. Two files created: `FBoundGroundTruthTest.kt` +
  `16-PROTOTYPE-FINDINGS.md`. One session rate-limit interruption between Task 1's commit and Task 2's start;
  resumed cleanly, no rework.

### Phase 16 — 16-02 GENINFER-02 implementation (2026-09-03)

- **`Scala3TreePickler.primaryConstructor` now returns `Picked` and pickles a generic class's primary
  constructor exactly like `defDef` pickles a generic method** — own `patchScopeCounter` scope
  (`ctorTypeParamLabels`), each class type parameter re-emitted as a FRESH labelled `TYPEPARAM` via
  `selfAwareConstructorLevelTypeParam` (not the plain, unaware `constructorLevelTypeParam`), value-param
  types via a NEW `selfAwareCtorParamTpt` helper. `pickleClass` folds the constructor's `Picked` directly
  (`plain(constructor)` → `constructor`); patches/labels bubble to `pickle()`'s single `resolvePatches()` —
  still entirely DEFDEF-local, a second exception structurally identical to 08-06's, documented verbatim in
  the class KDoc. `constructorLevelTypeParam` has no remaining call site — kept, `@Suppress("unused")`d, body
  unchanged (verdict row 6). `patchScopeCounter` ordering shifts (ctor now `scopeId=0`, first method `=1`) —
  confirmed zero-byte-impact (`scopeId` is a label-map key only).
- **Deviation (Rule 1 - bug), found deriving the new golden**: reusing `defDef`'s own `selfAwareTpt` verbatim
  for the constructor's value-parameter types (as the verdict table's row 4 literally specifies) silently
  dropped the pre-existing UNCONDITIONAL `IDENTtpt` wrap real scalac's own primary constructor always uses
  (`CaseClassGroundTruthTest`'s measured ground truth) for a NON-type-param-typed parameter (`class
  Circle(val radius: Double)`, `class Plain(val n: Int)`) — `selfAwareTpt`'s fallback is `tpt()` (wraps
  `IDENTtpt` ONLY for a type-param ref), correct for `defDef`'s own ordinary method params but wrong for the
  constructor's own idiosyncratic always-wrap shape. No existing golden/regression test caught it (`BOX_UNIT`'s
  `ctorParams` is empty), so the full Task-2 regression run passed regardless — real scalac accepts either
  shape at the `PARAM.tpt` slot (not a correctness bug, a byte-identity violation of the plan's own stated
  invariant). Fixed with a new `selfAwareCtorParamTpt` (falls back to `identTpt`, not `tpt`) — restores exact
  pre-plan bytes for every ordinary constructor parameter; the T-typed self-reference path is unaffected.
- **`GenericConstructorInferenceAcceptanceTest`'s 4 cases green, fast leg**: `new Box(Circle(1.0))` → `1.0`;
  bare `Box(Circle(1.0))` (Creator Applications) → `1.0`; `Pair(Tag("k"), Circle(2.0))` (both type args
  inferred) → `"k:2.0"`; the explicit-type-argument control unchanged → `1.0`. All `-Werror`, all execute via
  `invokeObjectMethod`. `class Sorter<T : Comparable<T>>` no longer throws `IllegalArgumentException` at emit
  (a SIDE EFFECT, not a claimed BOUNDS-02 fix — it is NOT consumer-usable: `classLevelTypeParam`'s own
  applied-bound tag bug from 16-01 is untouched by this plan; `FBoundGroundTruthTest`'s throw-pin test is now
  expectedly inverted, 16-03 replaces it with a positive/refuse test).
- **0 golden-byte movement, confirmed on disk**: every existing `GOLDEN_*` array, `Row27GroundTruthTest`,
  `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, `IntersectionBoundShapeAcceptanceTest`,
  `IntersectionBoundGroundTruthTest`, and the full Arrow suite green and byte-unmoved
  (`git status --porcelain kettle-tasty-emitter/src/test` clean after every `--rerun`). New
  `GOLDEN_GENERIC_CTOR_ASTS` added (a generic class WITH a `T`-typed ctor value parameter — the one shape
  `GOLDEN_BOX_ASTS` never covered, since `BOX_UNIT`'s `ctorParams` is empty) — added, not edited into the
  existing golden. `./gradlew build --continue -PscalaTestVersion=3.8.4` green module-wide except the one
  expected `FBoundGroundTruthTest` inversion (408 `kettle-tasty-emitter` tests, 1 expected fail).
- 16-02 ticked NO requirement ID (16-04 owns GENINFER-02/BOUNDS-02); `REQUIREMENTS.md`/`FEATURE-PARITY.md`
  unmodified. `Scala3TypeMapping.kt` and `kettle-model` untouched; `Row27GroundTruthTest` unedited; `git stash
  list` empty throughout. Four commits: `7e33c7b` (test, Task 1 RED), `2ef0397` (feat, Task 2 GENINFER-02),
  `bd67202` (fix, the Rule-1 deviation above), `66ef4c5` (test, Task 3 golden guard).

### Phase 16 — 16-03 BOUNDS-02 method-level fork (2026-09-03)

- **Both class-level and method-level f-bounds REFUSED, deferred to v2** — see `16-03-SUMMARY.md` for full
  detail (`KotlinToScala3Mapper.mapTypeParam` gained `ownerIsClass`/`ownerIsMethod`-scoped
  `CLASS_LEVEL_APPLIED_FBOUND`/`FBOUNDED_METHOD_TYPE_PARAMETER` guards; `classLevelTypeParam`/`JvmErasure`
  untouched; `ARROW-COVERAGE-BASELINE.md` updated deliberately 128 → 132). 16-03 ticked NO requirement ID
  (16-04 owns GENINFER-02/BOUNDS-02's final tick). Commits `cd97b79`/`88e579c`.

### Phase 16 close (16-04, 2026-09-03)

**Phase 16 (Generic-Constructor Type Inference & F-Bounds) is closed on FAST-LEG evidence only**, per the
"v1.1 Phases 14-17 — fast-leg-only execution" policy above. No `-PscalaTestVersion=3.3.8` invocation ran
anywhere in 16-04.

- **What shipped — GENINFER-02.** `Scala3TreePickler.primaryConstructor` (16-02) now pickles a generic
  class's primary constructor exactly like a generic method — its own `patchScopeCounter` scope
  (`ctorTypeParamLabels`), each class type parameter re-emitted as a FRESH labelled `TYPEPARAM` via
  `selfAwareConstructorLevelTypeParam`, value-parameter types via `selfAwareCtorParamTpt`. This is ONE
  function + one call site, the SECOND narrow DEFDEF-local address-bookkeeping exception, structurally
  identical in kind to 08-06's — **the ONE Invariant-1-adjacent pickler-symbol change of the whole v1.1
  milestone.** No `Scala3TypeMapping.kt` / model change. `GenericConstructorInferenceAcceptanceTest`'s 4 cases
  green (fast leg, 3.8.4, `-Werror`): `new Box(Circle(1.0))` = `1.0`; bare `Box(Circle(1.0))` (Creator
  Applications) = `1.0`; `Pair(Tag("k"), Circle(2.0))` = `"k:2.0"`; the explicit-type-argument control
  `new Box[Circle](...)` unchanged = `1.0`. 0 existing golden-byte movement; a new `GOLDEN_GENERIC_CTOR_ASTS`
  was ADDED (a generic class with a `T`-typed ctor value parameter, the one shape the pre-existing golden
  never covered), not edited into an existing golden.
- **What did NOT ship — BOUNDS-02 deferred to v2 IN FULL** (user decision 2026-09-03), mirroring BOUNDS-01's
  exact Phase-15 precedent (`[~]`, not `[x]`). Class-level applied f-bounds (`class Sorter<T : Comparable<T>>`)
  no longer THROW at emit — a side effect of the GENINFER-02 pickler change, not a fix — but are refused
  before emission by a new `CLASS_LEVEL_APPLIED_FBOUND` mapper guard: a separate, pre-existing
  `classLevelTypeParam` tag-selection bug (writes `APPLIEDtpt`/162 where the semantic `APPLIEDtype`/161 is
  required, causing `scala.MatchError: 162` at unpickle time), deferred, not fixed. Method-level
  self-referential f-bounds (`fun <T : Comparable<T>> maxOf`) are also refused, by a new
  `FBOUNDED_METHOD_TYPE_PARAMETER` guard: they hit Phase 15's own Problem B (`JvmErasure` erasing a bounded
  method type-param to `Object` in the module-facade forwarder), also untouched. **Also note**: the STATE.md
  12-03 open item (an applied class-path mixin parent hitting the identical `scala.MatchError: 162`)
  generalizes to the SAME `classLevelTypeParam` tag defect found here — NOT addressed by Phase 16 either; the
  new mapper guard refuses the broken shape before Kettle emits it, rather than emitting broken TASTY, but the
  tag itself stays broken, deferred to v2.
- **Full fast-leg gate**: `./gradlew build --continue -PscalaTestVersion=3.8.4` — BUILD SUCCESSFUL, 1141 tests
  across all 6 modules, 0 failures. The complete mandatory regression guard re-run `--rerun`: 33 test classes,
  240 tests, 0 failures, confirmed byte-unmoved on disk (`git status --porcelain kettle-tasty-emitter/src/test`
  clean; the only test-tree change in the whole phase is 16-02's already-committed `GOLDEN_GENERIC_CTOR_ASTS`
  addition; `ARROW-COVERAGE-BASELINE.md` unmoved by this plan).
- **Both showcases REBUILT on the 3.8.4 consumer leg only** (`Main.scala`'s own `//> using scala 3.3.8`
  directive overridden via `scala-cli run Main.scala --scala 3.8.4`, after each showcase's own publish steps)
  — real output recorded verbatim in `16-04-GATE-EVIDENCE.md`. Neither showcase source edited; `Box`/generic-
  constructor inference is not yet demonstrated IN either showcase's own source (extending the showcase with
  GENINFER-02 is VALID-01's job, Phase 18) — this run only proves both showcases still build and execute clean
  on the 3.8.4 leg, unaffected by Phase 16's pickler change.
- **GENINFER-02 ticked `[x]` + `"Validated (fast leg)"`** (not bare `"Validated"` — the fast-leg-provisional
  convention this milestone established at 15-03/14-05) in `.planning/REQUIREMENTS.md`, checkbox + traceability
  table. **BOUNDS-02 ticked `[~]` + `"deferred to v2 (2026-09-03)"`**, mirroring BOUNDS-01's exact precedent,
  NOT `[x]` — because BOTH levels are refused, not shipped. Coverage block updated (22 tickable — BOUNDS-01 AND
  BOUNDS-02 both now deferred); VALID-01's note and the Mapping-notes bullet reconciled; no other requirement
  row touched (`git diff .planning/REQUIREMENTS.md | grep -E '^\+' | grep -Ec 'Phase 1[78]'` = 0).
- **`.planning/FEATURE-PARITY.md`**: row 27 (generic-constructor type-argument inference) flips 🔭 Deferred →
  ✅ **Complete** — GENINFER-02 ONLY (Box/Pair type-argument inference); the multiple-upper-bounds row gains a
  note that class-level applied f-bounds no longer throw but remain refused (deferred v2, not emitted); a NEW
  f-bounded-type-parameter row is added to the Extended Fidelity table marked 🔭 Deferred (BOUNDS-02), NOT
  Complete; the "Reading this table" figure recomputed 70% → 73% (21/30 → 22/30 Complete pain-points rows) and
  disclosed; a dated 2026-09-03 footer records the full fast-leg evidence, the GENINFER-02 mechanism, the
  BOUNDS-02 full-deferral outcome (both levels, both root causes), and the #1 Phase-18 handoff.
- **#1 Phase-18 handoff, exact scope**: Phase 18 (Milestone Validation) must run the full `./gradlew build
  --continue -PscalaTestVersion=3.3.8` gate, the full mandatory regression guard `--rerun` on 3.3.8, and both
  showcases rebuilt on the 3.3.8 consumer leg — covering GENINFER-02 specifically, alongside DEFARG-01/02/03,
  BOUNDS-01/02, VALCLASS-01/02 collectively (per the existing "v1.1 Phases 14-17" policy). GENINFER-02 is
  named the #1 priority within that batch because it is the milestone's ONE Invariant-1-adjacent /
  pickler-symbol change — the whole reason Phase 16 was carved out as a dedicated, single-feature phase was
  unambiguous regression attribution, and that promise is only fully honored once the 3.3.8 leg is confirmed
  clean too.
- Zero production code changed by 16-04 (`git status --porcelain -- '*/src/main/*'` empty throughout); `git
  stash list` empty. Files modified: `.planning/REQUIREMENTS.md`, `.planning/FEATURE-PARITY.md`,
  `.planning/STATE.md`, `.planning/ROADMAP.md`; one new file `16-04-GATE-EVIDENCE.md`. Two commits so far:
  `ea954db` (docs, gate evidence), `e6c574f` (docs, requirements/feature-parity tick).

### Phase 17 — 17-01 ground truth (2026-09-03)

- **Two MEASUREMENT-ONLY test files (no requirement ID) + `17-VALUE-CLASS-VERDICT.md`. ZERO production code
  changed. NO requirement ID ticked** (VALCLASS-01/02 are ticked only by 17-04). Commits `11b8c79` (kotlinc/ASM
  probe), `90f4fc3` (native opaque dump), `0ed98e4` (verdict + gate). `git stash list` empty throughout.
- **`ValueClassIrProbeTest`** (`kettle-compiler-plugin`, 10 tests, BOTH legs) — real kotlinc 2.4.0 + ASM:
  - `METERS_METHOD_SET` / `NAME_METHOD_SET` — the full 12-method `-impl` set + access flags. `<init>(D)V` is
    `private synthetic` (`0x1002`); `constructor-impl(D)D` `public static` (`0x9`) returning the UNBOXED
    underlying; `box-impl`/`unbox-impl` `synthetic`; plus a public `getV()D` getter + delegating
    `equals`/`hashCode`/`toString`.
  - `BOX_VS_ERASE_MATRIX` (frozen string) — the mangle hash keys off the **erased value-class parameter
    shape**, not the full descriptor: `stretch-WBzxQrk(D)D`, `raw-WBzxQrk(D)D`,
    `asAny-WBzxQrk(D)Ljava/lang/Object;` all share `-WBzxQrk`; a NULLABLE `Meters?` boxes
    (`boxNullable-ZHXpzh4(Lkettle/sample/Meters;)Lkettle/sample/Meters;`, distinct suffix); a value class in
    GENERIC position (`inList(Ljava/util/List;)I`) is **not mangled at all**.
  - `MANGLED_METHOD_HAS_UNMANGLED_BRIDGE = false` — no plain `stretch` alongside `stretch-WBzxQrk`. The
    `.class`-scan resolution 17-02 adds is a clean single match.
  - `UINT_IR_MATCHES_SOURCE_VC = true` — `addU-feOb9K0(II)I`, `wideU-VKZWuLQ(J)J`, `byteU-7apg3OU(B)B`,
    `shortU-xj2QHRw(S)S`; `constructor-impl` `(I)I`/`(J)J`/`(B)B`/`(S)S`; underlyings
    `kotlin.Int`/`Long`/`Byte`/`Short`. Only shape difference: `kotlin.UInt` has no public `getData()I`
    (a `getData$annotations()` synthetic instead) — immaterial to the erase mechanism.
  - `IFACE_VC_DETECTABLE_FROM_CLASSFILE = true`; `IFACE_VC_SUPERTYPES = ["java.lang.Comparable"]`.
    **Measured surprise:** `bump(o: Ordinal): Ordinal` STILL erases to `bump-3ee8mFU(I)I` despite
    `Ordinal : Comparable<Ordinal>` — direct-position erase is NOT suppressed by interface implementation.
    Interface-implementing value classes are kept refused in v1.1 as a scope decision (17-CONTEXT deferred
    list), not a functional necessity; the `targeted` guard exists for the cases that genuinely box.
  - Today's `FUTURE-05` refusal pinned: `stretch`/`raw`/`addU` produce located diagnostics + are absent from
    TASTY (`-Werror` consumer import fails) — **EXPECTED TO BE INVERTED by 17-02 (`stretch`/`raw`) and 17-03
    (`addU`)**; NOT 17-04 regression-guard members in that form. `first` (`Names`, non-primitive underlying)
    and `asAny` (`Any`-position) also pinned — **these MUST STAY GREEN** (criterion 4).
- **`ValueClassGroundTruthTest`** (`kettle-tasty-emitter`, 4 tests, BOTH legs) — native scalac
  `opaque type Meters = Double`: `NATIVE_OPAQUE_TYPEDEF_TAGS = [TYPEDEF(131), IDENTtpt(111), TYPEREF(117),
  TERMREFpkg(64), OPAQUE(35)]` — a plain type-alias TYPEDEF + a trailing `OPAQUE` flag byte, **NO
  `TYPEBOUNDS` node**; underlying `scala.Double`; `MetersProbe.run` executes to `6.0` (the value 17-02's
  erase path must reproduce with the consumer writing `Double`). `KETTLE_EMITS_OPAQUE = false` (0-hit grep in
  `Scala3TreePickler`). Marked COMPARISON REFERENCE, NOT A TARGET.
- **Verdict lines (17-04/17-03/17-02 grep for these):** `target shape: erase-everywhere` (zero
  `Scala3TreePickler` change) / `valclass-01 route: ship` / `valclass-02 route: rides-01` (17-03 is a small
  guards-plus-fixtures plan) / `valclass scope: functions` (top-level only, `ModuleFacadeRuntimeBacking`) /
  `iface-impl guard: targeted` (`classSymbol.owner.superTypes` reachable in `toKTypeRef`). Full per-plan
  consequences + locked design decisions in `17-VALUE-CLASS-VERDICT.md` §"Consequences for 17-02 / 17-03 /
  17-04" — 17-02/17-03/17-04 follow it without re-measuring.
- **Deviations (all test-only):** test 6's assertion re-framed to match real extractor behaviour (`Meters`
  `KClassDecl` absent, functions present with `isValueClass=true`); tests 9/10 gained a trivial
  always-supported sibling fn so `KettleEmittedClasspath.from`'s `attribution.total > 0` guard has something
  to attribute; native opaque probe needed an in-object `raw` un-wrapper + the real tasty path is
  `meters.tasty` not `meters$.tasty`.
- Fast-leg full gate: `./gradlew build --continue -PscalaTestVersion=3.8.4` → `BUILD SUCCESSFUL in 8m 2s`,
  managed via background task + watcher (concurrent-Gradle hazard respected). Executor stopped once mid-Task-3
  by the user, resumed cleanly from `git log`.

### Phase 17 — 17-02 VALCLASS-01 table-stakes (2026-09-03)

- **VALCLASS-01's table-stakes slice SHIPS on fast-leg evidence.** Fork branch = **SHIP** (verdict
  `valclass-01 route: ship`, re-read, not re-measured). Commits `7823901` (model+extractor), `f758b16`
  (mapper erase), `d55c176` (emitter `.class` scan + acceptance flip), `d9aa080` (deviation fix). NO
  requirement ID ticked; `REQUIREMENTS.md`/`FEATURE-PARITY.md` UNMODIFIED (17-04 owns the tick). `git stash
  list` empty.
- **`KTypeRef.valueClassUnderlying: KTypeRef? = null`** (additive) populated in `IrType.toKTypeRef` from
  `classSymbol.owner.primaryConstructor?.parameters?.singleOrNull { it.kind == IrParameterKind.Regular }?.type`.
  **Measured reachable for `kotlin.UInt` at the IR level** (not only in bytecode as 17-01 had it) — `addU`'s
  `UInt` param carries `valueClassUnderlying?.dottedName == "kotlin.Int"`. No `@OptIn` needed.
- **`Scala3TypeMapping.tableStakesValueClassUnderlying(ref)`** + allowlist (`kotlin.Int/Long/Short/Byte/
  Boolean/Char/Float/Double/String`). Position-scoped: consulted ONLY at `KotlinToScala3Mapper.mapFunction`'s
  return-type + value-parameter sites, NEVER a `toScala3` branch. `unrepresentableReason`/
  `unrepresentableConstruct` are **byte-unchanged** — so `List<Meters>` / `Box<Meters>` / `Meters?` / a
  `Meters` extension-receiver/context-param/ctor-param/property all stay refused by construction. Carries a
  `// 17-03: iface-impl guard goes here` marker.
- **`Scala3DefDef.valueClassMangledHost`** flags erased functions. `RuntimeBackingSpec.Forwarder` gains
  `HostNameResolution { EXACT, KOTLIN_VALUE_CLASS_MANGLED }`; `ModuleFacadeRuntimeBacking` resolves kotlinc's
  `-<hash>` mangle by `shape.members.keys.filter { it.startsWith("$name-") && it.endsWith(erasedDescriptor) }`
  — exactly one → `INVOKESTATIC/INVOKEVIRTUAL <resolved>`; 0 or >1 → `runtimeBacking.skipped += "<located
  reason>"`, never emitted bytecode (proven by dedicated ASM-level `ModuleFacadeRuntimeBackingTest` cases).
  The sidecar `forwarder` line gains an optional trailing ` mangled` token (absent ⇒ EXACT; every pre-17-02
  sidecar parses unchanged).
- **`Scala3TreePickler.kt` byte-identical** — `git diff --stat` empty; erase-everywhere means the pickler
  only ever sees `Double`/`Int`/`String`. **NO genuine pickler need was found** (the ROADMAP's "touches both
  shared files" was optimistic re: the pickler, exactly as the plan flagged). Live pickler last touched by
  16-02 (`bd67202`/`2ef0397`), unmoved.
- **Executed (fast leg, `-Werror`):** `kettle.sample.raw(kettle.sample.stretch(3.0))` → **`6.0`** (matches
  17-01's native `MetersProbe.run`), `kettle.sample.label(kettle.sample.greet("bob"))` → **`"hi bob"`**, both
  with `out.kettleWarnings.isEmpty()` + `out.attribution.runtimeBacking.skipped.isEmpty()`.
  `val f: Double => Double = kettle.sample.stretch` compiles; a consumer naming `kettle.sample.Meters` FAILS
  to compile (name absent from TASTY).
- **Unsigned primitives already ship** through the same generic mechanism (`addU`/`wideU`/`byteU`/`shortU`
  erase `kotlin.UInt/ULong/UByte/UShort` → `kotlin.Int/Long/Byte/Short`). 17-03 (`valclass-02 route:
  rides-01`) is now purely: (a) `UnsignedPrimitiveAcceptanceTest` (rung-3, + the note a Scala consumer gets
  the raw round-trip value, never unsigned-correct arithmetic); (b) the `iface-impl guard: targeted` at the
  marker (read `classSymbol.owner.superTypes`, refuse a non-`kotlin.Any` supertype); (c) an explicit named
  `kotlin.Result` refusal.
- **Deviations (2 auto-fixed bugs + 1 plan-filename drift):**
  1. **[Rule 1]** `fun asAny(m: Meters): Any` was shipping — kotlinc BOXES the returned value class
     (`asAny-WBzxQrk(D)Ljava/lang/Object;`), a value-class-name leak at runtime. Now refused: `mapFunction`
     refuses when `valueClassMangledHost && (returnType is kotlin.Any || returnType.isTypeParameterRef)`.
     Found by the FIRST full-gate run (`BUILD FAILED in 10m 6s`, 2 `ValueClassIrProbeTest` failures);
     fixed in `d9aa080`, re-ran green (`BUILD SUCCESSFUL in 8m 51s`).
  2. **[Rule 1 / expected]** 17-01's `stretch`/`raw`/`addU`-refused pins in `ValueClassIrProbeTest` went
     stale exactly as 17-01's own SUMMARY predicted ("EXPECTED TO BE INVERTED"). Rewrote them: those six
     unsigned+`Meters` funs ship; `boxNullable`/`inList`/`asAny` stay refused from the same fixture.
  3. **[Rule 3]** the plan's `files_modified`/grep criteria name `Scala3Decls.kt`; the real file is
     `Scala3Tree.kt` (`data class Scala3DefDef` at :252) — `valueClassMangledHost` added there.
- **Tracked limitations for 17-03/17-04/Phase 18:** (a) a value-class-erased fun with a Kotlin DEFAULT
  parameter is refused (`<name>$default` is itself mangled); (b) an `Any`/type-param RETURN position is
  refused (deviation 1); (c) the `mapFunction` erase is NOT gated to top-level-only, so a class-member
  value-class fun also erases but the forwarder scan is `ModuleFacadeRuntimeBacking`-only → a non-facade
  host degrades to a `runtimeBacking.skipped` located skip (safe, never mis-emitted); shipped scope is
  top-level functions (`valclass scope: functions`); (d) both-legs (3.3.8) confirmation batched to Phase 18.
- Both gate runs were a single background Gradle invocation each, no concurrent second build (`ps aux`
  checked; `kettle-lts` worktree idle).

### Phase 17 — 17-03 VALCLASS-02 + deep-cut refusal guards (2026-09-04)

- **VALCLASS-02 SHIPS on fast-leg evidence.** Fork = **SHIP** (inherited from 17-02). Commits `8c3473d`
  (feat: unsigned ride VALCLASS-01 + guards), `525d1ba` (fix: unsigned/iface-guard collision), `cd75d84`
  (test: rung-3 + deep-cut proofs). NO requirement ID ticked; `REQUIREMENTS.md`/`FEATURE-PARITY.md`
  UNMODIFIED (17-04 owns the tick). `git stash list` empty.
- **`valclass-02 route: rides-01` CONFIRMED** — no unsigned-specific erase path; `UInt`/`ULong`/`UByte`/
  `UShort` erase through the unchanged `VALUE_CLASS_UNDERLYING_ALLOWLIST` + `valueClassUnderlying` read
  (`→ kotlin.Int/Long/Byte/Short`). Round-trips (fast leg, `-Werror`): `addU(2,3)==5`, `wideU(2L,3L)==5`,
  `byteU(7)==7`, `shortU(9)==9` — the RAW round-trip value, NOT unsigned-correct arithmetic (documented in
  the test). Empty `kettleWarnings` + empty `runtimeBacking.skipped`.
- **`iface-impl guard: targeted` implemented** — `KTypeRef.valueClassHasExtraSupertype: Boolean = false`
  (additive) populated in `IrType.toKTypeRef` as `classSymbol.owner.isValue && superTypes.any { !isKotlinAny() }`
  (new `IrType.isKotlinAny()` helper, `@OptIn` mirroring `isInterfaceType`). `tableStakesValueClassUnderlying`
  gates on `!valueClassHasExtraSupertype`. An interface-implementing value class (`Ordinal : Comparable<Ordinal>`)
  → refused with a located `FUTURE-05` diagnostic. `unrepresentableReason`/`unrepresentableConstruct`
  signatures byte-unchanged (only new `when` branches).
- **`kotlin.Result` explicit diagnostic** — first branch of `unrepresentableReason` (message contains
  `kotlin.Result<T> is a @JvmInline value class over kotlin.Any?; ...`) and `unrepresentableConstruct`
  (`→ VALUE_CLASS`). Matched by `ref.dottedName == "kotlin.Result"` so it fires regardless of `isValueClass`.
- **Deviation (Rule 1 - Bug):** the naive iface-impl guard refused `kotlin.UInt`/`ULong`/`UByte`/`UShort`
  too — they are stdlib `@JvmInline value class`es that implement `Comparable<T>`. Broke VALCLASS-02 (5
  tests red in the first full gate). Fixed with `SANCTIONED_UNSIGNED_PRIMITIVES` (`Scala3TypeMapping`): the
  guard is `valueClassHasExtraSupertype && dottedName !in SANCTIONED_UNSIGNED_PRIMITIVES`. Their `Comparable`
  supertype is measured-irrelevant to erase+mangle (17-01). Re-ran green (`BUILD SUCCESSFUL in 8m 4s`).
- **Arrow `@JvmInline value class` baseline row is `106`, NOT `111`** — Phase 16 (16-03) re-categorized 5
  `NonEmptyList` `compareTo` refusals to `f-bounded method type parameter`. Plan text's `111` was
  pre-Phase-16 stale. `ValueClassAcceptanceTest` pins `106`; `ARROW-COVERAGE-BASELINE.md` byte-unmoved;
  both Arrow acceptance tests green + unedited. **17-04's FEATURE-PARITY footer should say 106.**
- **`Scala3TreePickler.kt` byte-identical 17-01 → 17-03** (whole phase). Golden-byte / ground-truth /
  readback / Mirror guards green + byte-unmoved (`--rerun`, sequential).
- Still-refused sub-cases + their proof locations are tabulated in `17-03-SUMMARY.md` for 17-04 to cite.
- **Process slip (recovered):** briefly ran two `--rerun` regression guards as concurrent `./gradlew`
  invocations (the documented 08-05/08-10 hazard); caught immediately, killed all daemons, re-ran the two
  guards strictly sequentially → both green, no corruption (the prior full gate had already succeeded).

### Phase 17 close (17-04, 2026-09-04)

**Phase 17 (Value Classes & Unsigned Primitives) is CLOSED on FAST-LEG evidence only**, per the "v1.1 Phases
14-17 — fast-leg-only execution" policy. No `-PscalaTestVersion=3.3.8` invocation ran anywhere in 17-04.

- **Ship-or-refuse fork outcome: FULL SHIP.** Both VALCLASS-01 and VALCLASS-02 round-trip rung-3 on the fast
  leg (17-02 / 17-03). Decided in `17-VALUE-CLASS-VERDICT.md` (`valclass-01 route: ship`, `valclass-02 route:
  rides-01`), executed by 17-02/17-03; 17-04 gathered evidence + worded the tracking files, never re-derived.
- **2 requirement IDs Validated (fast leg): VALCLASS-01, VALCLASS-02** — the ONLY IDs this phase ticks.
  Checkbox `[ ]`→`[x]` (text unchanged) + traceability rows `Pending`→`Validated (fast leg)`; REQUIREMENTS.md
  diff `grep -Ev 'VALCLASS-0[12]|Coverage|tickable|Last updated'` == 0 (no unrelated line moved); Coverage
  "tickable" line annotated (21 Validated, only VALID-01 remains), footer dated 2026-09-04.
- **Regression guard, fast leg, `--rerun`** (26 classes / 209 tests / 0 failures, sequential): `Scala3TreePicklerTest`
  goldens, every `dev.kettle.emitter.*GroundTruthTest` (incl. **Phase 15 `IntersectionBoundGroundTruthTest`**
  and **Phase 16 `Row27GroundTruthTest` / `FBoundGroundTruthTest`**), `NestedClassShapeAcceptanceTest`,
  `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, `ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest`,
  **Phase 16 `GenericConstructorInferenceAcceptanceTest`**, plus every Phase-17 class (`ValueClassIrProbeTest`,
  `ValueClassAcceptanceTest`, `UnsignedPrimitiveAcceptanceTest`, `ValueClassGroundTruthTest`). All green +
  byte-unmoved on disk. **`Scala3TreePickler.kt` byte-identical across the ENTIRE phase (17-01 → 17-04)** —
  last touched by 16-02 (`bd67202`/`2ef0397`). Phase 15's `ANDtype` emission and Phase 16's
  generic-constructor inference explicitly re-confirmed unmoved.
- **Arrow `@JvmInline value class` baseline: `git diff --stat` empty, row = `106`** (NOT 111 — 16-03
  re-categorized 5 `NonEmptyList` `compareTo` refusals to `f-bounded method type parameter`). The plan/verdict's
  original "111" was pre-Phase-16 stale; used 106 in the baseline-unmoved assertion and the FEATURE-PARITY footer.
- **Full fast-leg gate**: `./gradlew build --continue -PscalaTestVersion=3.8.4` — BUILD SUCCESSFUL, 1194 tests
  across all 6 modules, 0 failures (cache-served from 17-03's final gate; underlying on-disk XML is the real result).
- **ROADMAP criterion 4 proven**: `runtimeBacking.skipped.isEmpty()` asserted for every shipped fixture
  (`ValueClassAcceptanceTest` METERS/NAME, `UnsignedPrimitiveAcceptanceTest` — verbatim lines in the gate-evidence
  file); a located `FUTURE-05` diagnostic for every still-refused sub-case (generic/nullable/`Any`, non-primitive
  underlying, nested, interface-impl, `kotlin.Result`), each listed by test name.
- **Both showcases REBUILT (not typechecked) on the 3.8.4 consumer leg** — `feature-showcase` (`backed=34
  skipped=0`) and `arrow-showcase` (`backed=58 skipped=28`, the unchanged out-of-scope FUTURE-02 surface) —
  real verbatim output identical to 16-04's. Neither showcase source edited (that is VALID-01, Phase 18).
- **`.planning/FEATURE-PARITY.md`**: Extended Fidelity `@JvmInline value class` (FUTURE-05) + Unsigned primitives
  (FUTURE-06) rows, and JVM-Interop-Pain-Points rows 3 and 4, moved `🔭 Deferred (v2+)` → `✅ Complete` **in
  place** (not duplicated), rewritten with the erase-everywhere + mangled-name-forwarder mechanism, the executed
  round-trip values, the `valclass scope: functions` scope, and the v2-deferred deep-cut. "roughly 73% (22/30)"
  → "roughly 80% (24/30 Complete rows)", enumeration + arithmetic disclosed. Dated 2026-09-04 footer records
  the target-shape decision (zero pickler change), the mangled-name mechanism, every guard, the 106
  Arrow-baseline confirmation, the phase deviations, and the fast-leg-provisional / Phase-18 handoff.
- **Multi-plan-requirements bookkeeping discipline HELD**: `git log 8b9843c..HEAD -- .planning/REQUIREMENTS.md
  .planning/FEATURE-PARITY.md` shows only the phase-closing commits for Phases 11-16 + roadmap creation — NO
  v1.1 Phase-17 (value-classes) commit touched either file before 17-04. (A naive `grep '17-0'` matches
  `996449e docs(17-01): complete DurationSyntax` — a 2026-04-19 commit from a separate milestone's
  "17-duration-scala-side-ux" phase, predating this REQUIREMENTS.md; not a violation.)
- **`gsd-tools state advance-plan` errored** ("Cannot parse Current Plan or Total Plans in Phase from
  STATE.md" — the file uses a prose Current Position, not the field format the tool expects); STATE.md frontmatter
  + Current Position updated by hand. `state update-progress` worked (25/25, 100%). `roadmap
  update-plan-progress 17` output verified by hand against Phase 15's row (the documented garble bug).
- **Zero production/test code changed by 17-04** (`git status --porcelain -- '*/src/*'` empty throughout);
  `git stash list` empty; no concurrent Gradle build (`./gradlew --status` IDLE + `ps aux` checked before every
  invocation; `kettle-lts` idle; strictly sequential). Deviations: all doc/instruction (Arrow count 106 not 111;
  separate `17-04-GATE-EVIDENCE.md` per user instruction + 16-04 precedent; `MirrorAcceptanceTest` re-run in the
  plugin module; the bookkeeping-grep false positive) — full list in `17-04-SUMMARY.md`.
- **Carried into Phase 18**: VALCLASS-01/02's tick is FAST-LEG-PROVISIONAL — the both-legs (3.3.8) confirmation
  (full gate + full regression guard + both showcases on 3.3.8) is batched into Phase 18 alongside
  DEFARG-01/02/03, BOUNDS-01/02, GENINFER-02. Still deferred to v2 (each with a located diagnostic today): the
  entire value-class deep-cut (see the refused-list above) + unsigned-correct arithmetic (permanently OOS).

### Open Items Carried Into v1.1

- ~~**Retroactive formalization**~~ — DONE (11-03): FIDELITY-01a/02/03/04/05/06/14, FUTURE-07/10/11, GENINFER-01
  are `[x]` Validated in `.planning/REQUIREMENTS.md`.
- **Non-blocking tech debt** (documented, not regressing): parameterized enum cases remain typecheck-only, not
  execution-proven (Phase 4); a pre-existing flaky multi-module parallel-test-execution race unrelated to
  Kettle's own code (Phase 3). See `.planning/milestones/v1.0-MILESTONE-AUDIT.md`.
- **FUTURE-02** (`Raise` DSL surface), **FUTURE-04** (Scala 2 → TASTY), FUTURE-07 DSL-ergonomics residual
  (row 24), FUTURE-10 reflective-handle residual (row 25), FIDELITY-13 Scala→Kotlin `Option.None` identity
  direction — all remain out of v1.1 scope, tracked in `FEATURE-PARITY.md`.
- **NEW (12-03, not yet a requirement ID; generalized by 16-01, still NOT addressed)**: `Scala3TreePickler`
  emits an applied class-path mixin parent (`class X : SomeInterface<Concrete>`) inside-out, causing real
  scalac's `scala.MatchError: 162` while unpickling — found via the generic-supertype interface-delegation
  case. Phase 16 (16-01) confirmed this is ONE instance of a more general defect: `classLevelTypeParam`'s
  bound writer unconditionally uses the tree-position `APPLIEDtpt` (162) tag for ANY class-level applied
  upper bound, where real scalac's class-level `TYPEBOUNDS` slot expects the semantic `APPLIEDtype` (161) tag
  — the SAME root cause. Phase 16 (16-03) added a mapper guard (`CLASS_LEVEL_APPLIED_FBOUND`) that REFUSES
  the f-bound-shaped case before it reaches this broken tag path, but the tag itself, and the mixin-parent
  case specifically, remain unfixed — deferred to v2 alongside BOUNDS-02. **v1.2 relevance:** metadata-sourced
  generics that hit this `class X : Interface<Concrete>` gap are refused with the existing diagnostic, not
  fixed (the pickler stays a "do not touch" boundary). A future phase touching
  `Scala3TreePickler`'s applied-type/mixin-parent/`classLevelTypeParam` handling should fix the tag itself,
  closing both the mixin-parent case and unblocking a real BOUNDS-02 v2 implementation in one change.

## Session Continuity

Last session: 2026-09-06
Resume file: none — v1.2 milestone complete, Phase 24 (7/7 plans) CLOSED
Stopped at: Completed 24-07-PLAN.md — both-legs closing gate green (1492/0/0); CPARITY-06/CVALID-01/CVALID-02
Validated; v1.2 "Consumer-Side TASTY Generation" 22/22 requirements Validated; ready for /gsd:audit-milestone
