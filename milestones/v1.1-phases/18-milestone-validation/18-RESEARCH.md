# Phase 18: Milestone Validation - Research

**Researched:** 2026-09-04
**Domain:** Kotlin→Scala 3 TASTY milestone-close validation (showcase extension, both-legs Gradle/scala-cli gate, CI wiring, requirements bookkeeping)
**Confidence:** HIGH (this is entirely a synthesis/verification task over the project's own existing code, tests, and docs — no external library research needed)

## Summary

Phase 18 has four distinct workstreams, and none of them touch Kettle production code except a possible narrow
3.3.8-only regression fix: (1) extend `examples/feature-showcase`'s Kotlin fixtures + `Main.scala` with real,
assertable demos of the 9 in-scope v1.1 constructs (DEFARG-01/02/03, VALCLASS-01/02, TYPEALIAS-01/02, DELEG-01,
INNER-01, GENINFER-02), converting the showcase from print-only to CI-gradeable via `assert(...)`; (2) wire both
showcases into CI on both Scala matrix legs; (3) run the milestone's single both-legs gate (full `./gradlew build`
+ full regression guard + both showcases, on 3.3.8 then 3.8.4); (4) reconcile REQUIREMENTS.md/FEATURE-PARITY.md/
STATE.md/ROADMAP.md to final shipped/deferred status and tick VALID-01.

Every concrete expected value the showcase assertions need already exists, pinned in an existing rung-3 acceptance
test (`CopyPartialApplicationAcceptanceTest`, `ConstructorDefaultAcceptanceTest`, `DefaultArgumentAcceptanceTest`,
`ValueClassAcceptanceTest`, `UnsignedPrimitiveAcceptanceTest`, `TypeAliasAcceptanceTest`,
`InterfaceDelegationAcceptanceTest`, `GenericConstructorInferenceAcceptanceTest`, `InnerClassAcceptanceTest`) — this
research pulls every one of those values into one table below. The showcase gap analysis found the CONTEXT.md scout
notes are accurate and complete: every one of the 9 constructs needs either an extension of an existing `.kt` file
or a new file, and `Main.scala`'s GENINFER-02 workaround comment is confirmed stale and located.

The both-legs gate mechanics are a mechanical re-run of a pattern this milestone has already exercised five times
(Phases 11, 12, 13, plus the "the 3.3.8 side is new information" pattern established at Phase 14/15/16/17 close) —
`-PscalaTestVersion=3.3.8` then `3.8.4`, sequential, never concurrent. One operational finding: **`../kettle-lts` is
NOT currently synced** to master HEAD (worktree at `1a9eafe`, master at `0c5b4f2`) — if the executor wants to use it
for a parallel-leg run, it must first `git -C ../kettle-lts fetch && git -C ../kettle-lts checkout <master-SHA>`.

CI wiring needs a `scala-cli` install step (not currently present) — `VirtusLab/scala-cli-setup@main` is the
maintained GitHub Action (forked from `coursier/setup-action`) and is the natural fit, needing no Coursier-cache
step of its own beyond what `gradle/actions/setup-gradle` already does not provide. JDK 21 is already set up in the
existing `ci.yml` job (`actions/setup-java@v4`, `java-version: '21'`), so no new JDK step is needed — the showcase
`run.sh` steps can be appended directly to the existing `build` job, after `./gradlew build --continue`, gated on
the matrix's own `${{ matrix.scala3-version }}` for the `--scala` override on the second leg. Both showcases must
run for BOTH legs: the LTS leg via `run.sh` unmodified (it uses `Main.scala`'s own pinned `//> using scala 3.3.8`),
the LATEST leg via `scala-cli run scala-consumer/Main.scala --scala 3.8.4` after the same publish steps — this is
the exact pattern already used by every 14-17 phase-close plan for local (non-CI) evidence gathering; Phase 18 is
the first phase to run it *in CI*.

**Primary recommendation:** Structure Phase 18 as 4 plans — (1) extend showcase sources + `Main.scala` assertions
+ remove the stale GENINFER-02 comment; (2) wire showcase execution into `ci.yml` for both legs (does not depend on
plan 1's content, only its existence, so could run in parallel in principle, but sequential Gradle-hazard policy
still applies to the *closing* gate); (3) the milestone-wide both-legs gate (full build + regression guard + both
showcases, both legs) + a `18-0X-GATE-EVIDENCE.md`; (4) the closing bookkeeping plan (REQUIREMENTS.md,
FEATURE-PARITY.md, STATE.md, ROADMAP.md) — the ONLY plan that ticks requirement IDs.

## User Constraints (from CONTEXT.md)

### Locked Decisions

- **Showcase assertion strategy**: the showcase currently PRINTS computed values and ends with "Done." — a
  human-eyeball artifact. Phase 18 makes it CI-gradeable: every demonstrated construct gets an explicit
  `assert(actual == expected, "<construct>: got <actual>")` so a wrong value fails the run with a non-zero exit.
  Keep the `println` lines too; the assertion is the gate. Assertions go in `scala-consumer/Main.scala` (and any new
  consumer files). Phase 18 does NOT re-prove units — the module test suites' rung-3 acceptance tests are the other
  half of "asserting concrete returned values"; Phase 18 proves integration.
- **Which constructs need new Kotlin sources vs extending existing** (scout findings, verified below — see
  "Showcase Gap Analysis"):
  - `Defaults.kt` — extend for DEFARG-01 (`copy()` partial args), DEFARG-02 (non-trailing default), DEFARG-03
    (constructor default params, primary-ctor form only — secondary-ctor-with-default stays a documented, located
    refusal, not demonstrated).
  - `Delegated.kt` — property delegation only exists; DELEG-01 is INTERFACE delegation, NOT present. New
    `InterfaceDelegation.kt` (or extend `Delegated.kt`) — executor's discretion.
  - New `TypeAliases.kt` — TYPEALIAS-01 (package-level `typealias` → Scala 3 `type`), TYPEALIAS-02 (function-type
    alias).
  - New `InnerClasses.kt` — INNER-01, shipped Option B form (outer folded as leading ctor param). Demonstrate `new
    Outer.Inner(outer, ...)`.
  - New `ValueClasses.kt` — VALCLASS-01 (value class over a primitive AND over `String`, top-level `fun`
    param+return) and VALCLASS-02 (`UInt`/`ULong`/`UByte`/`UShort` param+return). Consumer sees the underlying type
    only — the value-class name never appears. Raw round-trip only for unsigned.
  - GENINFER-02 — `Main.scala` has a stale workaround comment (`new Box[Circle](...)` "because bare
    `Box(Circle(1.0))` mis-infers"). **Confirmed located at `Main.scala` lines 54-61** (see Gap Analysis). Phase 16
    fixed this. Remove the workaround comment, demonstrate bare `Box(Circle(1.0))` and a two-type-param
    `Pair(a, b)` inferring, keep `new Box[Circle](...)` as a control.
- **Both-legs gate execution**: sequential, never concurrent. Run `./gradlew build --continue
  -PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4` (or trust 17-04's fast-leg run for the 3.8.4 side if
  HEAD is unmoved — but re-run for a clean milestone-close record). The 3.3.8 side is the new information; 3.8.4 is
  re-confirmation. `../kettle-lts` worktree MAY be used for genuine parallel-leg runs — executor's discretion, only
  if it actually saves wall-clock and stays strictly one-build-per-checkout. **Full mandatory regression guard on
  BOTH legs** (`--rerun`, byte-checked on disk): the Phase-14..17 closing guards unioned — see "Mandatory Regression
  Guard List" below for the exact union. Both showcases REBUILT (not typechecked) on both consumer legs: `run.sh`
  (3.3.8) + `scala-cli run … --scala 3.8.4` (3.8.4), for `feature-showcase` AND `arrow-showcase`. Real verbatim
  output recorded in a gate-evidence file.
- **CI wiring**: `.github/workflows/ci.yml` runs `./gradlew build --continue -PscalaTestVersion=${matrix}` across
  `[3.3.8, 3.8.4]` — does NOT run the showcases today. Phase 18 adds showcase execution to CI (both legs) so success
  criteria 2 & 3 ("in CI") are literally true. Keep the "version literals live only in gradle.properties"
  discipline — the showcase's `//> using scala 3.3.8` in `Main.scala` is the one consumer-leg pin; the 3.8.4 run
  overrides it via `--scala`, matching the phases 13-17 pattern. Confirm whether `run.sh` works unmodified in the CI
  image (needs JDK 21 + scala-cli).
- **3.3.8-only regression handling**: fix it in Phase 18 (the ONE allowed production code change in this phase). If
  a construct genuinely cannot work on 3.3.8: downgrade to `Validated (3.8.4 only)` with a documented 3.3.8 gap + a
  v2 note, guard the showcase line so 3.3.8 stays green, record in FEATURE-PARITY.md. Escalate to the user only for
  a large architectural fix. Known low-risk (both-legs ground truth already exists): GENINFER-02
  (`Row27GroundTruthTest` both legs), DEFARG-03 (`ConstructorDefaultGroundTruthTest` both legs), TYPEALIAS/DELEG/
  INNER all had both-legs ground truth in their phases. **Realistic risk surface: the value-class `.class`-scan
  mangled-name forwarder on 3.3.8** (never run on 3.3.8 before) and any 3.3.8 TASTY-reader strictness on the new
  showcase code.
- **Final requirement-tick reconciliation (closing plan only)**: once both-legs gate + both-legs regression guard +
  both-legs showcases are all green: flip `DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02` from `Validated (fast
  leg)` → `Validated` (checkbox list + traceability table). `VALID-01`: `[ ]` → `[x]` Validated. `BOUNDS-01,
  BOUNDS-02`: untouched, stay `[~]` deferred to v2. Coverage block: 22 tickable, 22 Validated, milestone complete;
  2 deferred (BOUNDS-01/02) stay on v2+ list. FEATURE-PARITY.md: strip remaining "fast leg"/"provisional"
  qualifiers on now-both-legs-confirmed rows; recompute "roughly N%"; dated 2026-09-04 footer. STATE.md:
  milestone-complete note; ROADMAP.md: Phase 18 complete + plan list, progress row well-formed (verify the
  `gsd-tools roadmap update-plan-progress` column-garble bug by hand — it has occurred at every prior phase close
  in this milestone). This is the ONLY Phase-18 plan that ticks requirement IDs.

### Claude's Discretion

- Exact split of Phase 18 into plans (rough shape: extend showcase sources + assertions → wire showcases into CI →
  the big both-legs gate + regression guard + evidence → closing/tick). Planner decides — see "Primary
  recommendation" above for this research's suggested 4-plan shape.
- Whether to use the `../kettle-lts` worktree for parallel-leg runs (NOTE: currently unsynced, see "Both-Legs Gate
  Mechanics" below — must be resynced first if used).
- Exact assertion values in the showcase (must be real Kotlin-computed values, never dummies — see "Concrete
  Expected Values" table below, sourced from the phases-12-17 acceptance tests).
- Whether DELEG-01 / DEFARG gaps extend an existing `.kt` file or get a new one.

### Deferred Ideas (OUT OF SCOPE)

- **BOUNDS-01** (intersection-bound runtime round-trip) and **BOUNDS-02** (class-level + method-level f-bounds) —
  both deferred to v2 (user decisions 2026-09-03). NOT demonstrated in the showcase; the showcase gets a short
  "deferred to v2 — see REQUIREMENTS.md v2+ list" comment block where an f-bounds / intersection-bounds demo would
  otherwise sit, so the showcase honestly reflects what shipped. Residuals stay on the REQUIREMENTS.md v2+ list.
- **Value-class deep-cut** (generic/nullable/`Any` position, non-primitive underlying, nested, interface-
  implementing, `kotlin.Result`) and **unsigned-correct arithmetic semantics** — v2; each already refused today with
  a located diagnostic. Not part of the showcase's positive demo set.
- **v1.2** — consumer-side Scala 3 compiler plugin reading plain Kotlin artifacts, no library-author cooperation.
  Separate milestone, starts via `/gsd:new-milestone` immediately after v1.1 ships. Zero relevance to Phase 18's own
  work.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| VALID-01 | `examples/feature-showcase` demonstrates every new v1.1 construct (DEFARG-01..03, VALCLASS-01/02, TYPEALIAS-01/02, DELEG-01, INNER-01, GENINFER-02), real kotlinc → real Kettle plugin → real scalac → real JVM, both matrix legs, in CI | Gap analysis (below) pins exactly what each construct needs added to `kotlin-lib` + `Main.scala`; "Concrete Expected Values" table gives every assertion value sourced from an existing rung-3 acceptance test; "Both-Legs Gate Mechanics" + "CI Wiring" sections give the exact commands/wiring; "Final Tick Reconciliation" gives the exact REQUIREMENTS.md/FEATURE-PARITY.md edits that close VALID-01 itself |

</phase_requirements>

## Showcase Gap Analysis

Verified by reading every file in `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/*.kt`
(11 files) and `examples/feature-showcase/scala-consumer/Main.scala` (139 lines) in full. The CONTEXT.md scout notes
are accurate; this table is the authoritative confirmation plus exact detail (no discrepancies found).

| Construct | Kotlin fixture today | Scala consumer demo today | Gap | What Phase 18 adds |
|---|---|---|---|---|
| DEFARG-01 (`copy()` partial) | `data class Point(x, y)` in `Shapes.kt`; `Main.scala` line 23 already calls `p1.copy(x = 10, y = p1.y)` — full-arity, not partial | Full-arity copy only | No PARTIAL-argument `copy()` call anywhere | Add a partial-arg `copy()` call, e.g. `p1.copy(x = 10)` (Point's own same-JVM-type collision limitation means only the TRAILING drop survives — see below), assert against Point's own semantics OR introduce a 2-distinct-JVM-type data class (mirroring `Person(name: String, age: Int)`) so BOTH a leading and trailing partial-copy can be demonstrated cleanly |
| DEFARG-02 (non-trailing default) | `Defaults.kt` has only `greet(name, greeting = "hello")` (trailing) and `Rect.resize(newWidth, newHeight = 5)` (trailing) | `greet("Bob")` (trailing omission only) | No NON-trailing default parameter exists in any fixture | Extend `Defaults.kt` with a non-trailing-default function (mirror `middleDefault(a: Int, b: Int = 1, c: Int)` from the acceptance test), call it omitting `b` positionally and/or by name |
| DEFARG-03 (ctor default) | None — no class in the showcase has a defaulted CONSTRUCTOR parameter | None | No `new Foo(x)` omitting a ctor default anywhere | Extend `Defaults.kt` (or a new class) with a class carrying a defaulted primary-ctor parameter (mirror `Sized(w: Int, h: Int = 5)`), construct via `new Sized(3)`; add a comment noting the secondary-ctor-with-default case is refused (DEFARG-03's own scoped gap, not a showcase omission) |
| VALCLASS-01 (value class, primitive/String) | Not present anywhere | Not present | No `@JvmInline value class` fixture at all | New `ValueClasses.kt`: a value class over a primitive (mirror `Meters(val v: Double)`) and one over `String` (mirror `Name(val s: String)`), each with a top-level function taking/returning it |
| VALCLASS-02 (unsigned primitives) | Not present anywhere | Not present | No `UInt`/`ULong`/`UByte`/`UShort` fixture at all | Same new `ValueClasses.kt` (or a sibling file): functions over `UInt`/`ULong`/`UByte`/`UShort` (mirror `addU`/`wideU`/`byteU`/`shortU`) |
| TYPEALIAS-01 (monomorphic alias) | Not present anywhere | Not present | No `typealias` at all | New `TypeAliases.kt`: `typealias Alias = <SomeExistingOrNewClass>`, used in a consumer signature + a `Mirror` derivation + a pattern match through the alias (mirror `TypeAliasAcceptanceTest`'s 3-clause proof) |
| TYPEALIAS-02 (function-type alias) | Not present anywhere | Not present | No function-type `typealias` | Same `TypeAliases.kt`: `typealias Handler = (Int) -> String`, used as an ordinary function value |
| DELEG-01 (interface delegation) | `Delegated.kt` has only PROPERTY delegation (`by lazy`, custom get/set) — NOT interface delegation | Not present | `class X : Y by z` does not exist in the showcase | New `InterfaceDelegation.kt` (or extend `Delegated.kt` — discretion): an interface with a method + a `val` + a `var`, a backing impl, `class Store : Repo by backing`; demonstrate the delegated method, the delegated val, the delegated var (read AND write), and `Store` used where `Repo` is expected (mirror `InterfaceDelegationAcceptanceTest`'s 4 proofs) |
| INNER-01 (inner class) | Not present anywhere | Not present | No `inner class` in the showcase | New `InnerClasses.kt`: `class Outer(label) { inner class Inner(n) { ... } }`, consumer writes `new Outer.Inner(outer, n)` reading BOTH outer and inner state (mirror `InnerClassAcceptanceTest`'s headline case) |
| GENINFER-02 (generic ctor inference) | `Variance.kt`'s `Box<out T>` already exists; `Main.scala` lines 54-61 use `new Box[Circle](...)` EXPLICITLY, with a comment explaining the (now-fixed) mis-inference | `new Box[Circle](Circle(1.0))` explicit-type-arg only | **Stale workaround comment confirmed at `Main.scala` lines 56-59**: *"Scala 3's own \"Creator Applications\" (bare `Foo(args)` for ANY class, not just a case class) currently mis-infers the type argument against a Kettle-emitted GENERIC plain class (`Required: Nothing & Box#T`) -- a real, newly-found gap..."* — Phase 16 (16-02) fixed this; the comment is now factually wrong | Remove/rewrite the stale comment; add `Box(Circle(1.0))` (bare, Creator Applications) and `new Box(Circle(1.0))` (inferred, no explicit arg) demonstrations; keep `new Box[Circle](...)` as an explicit-arg control (still works); add a 2-type-param generic class (mirror `Pair<A, B>`) inferring both type args from `Pair(a, b)` |
| BOUNDS-01/02 (NOT in scope) | Not present | Not present | N/A — deliberately not demonstrated | Add a short comment block in `Main.scala` (or a dedicated small comment near the generics section) noting BOUNDS-01/BOUNDS-02 are deferred to v2, per CONTEXT.md's "Specific Ideas" instruction |

**`README.md`'s feature-map table** (`examples/feature-showcase/README.md`) also needs its own update pass once the
new rows land — rows 11 (defaults), 24 (`@JvmInline value class`), 25 (unsigned primitives) currently say
"🔭 Deferred (v2+)" / "🚧 Partial", and rows for typealias/delegation/inner-class/generic-inference don't exist in
that table at all (it predates Phases 12-17). This table is explicitly a "snapshot" per its own closing line
("`.planning/FEATURE-PARITY.md` is the authoritative, continuously-updated source") but should still be kept
roughly in sync — not a blocking correctness item, but a real doc-debt the closing plan should at least flag if not
fixed.

## Concrete Expected Values (pulled from existing rung-3 acceptance tests)

Every value below is copied verbatim from a passing acceptance test already in the tree — do not invent new values,
reuse these exactly (per CONTEXT.md's own "Claude's Discretion" instruction: "must be real Kotlin-computed values,
never dummies").

| Construct | Source test | Fixture / call | Expected value |
|---|---|---|---|
| DEFARG-01 (trailing drop) | `CopyPartialApplicationAcceptanceTest` | `Person("ann", 30).copy(name = "bob")` | `"bob:30"` (age unchanged) |
| DEFARG-01 (leading drop, distinct JVM types) | same | `Person("ann", 30).copy(age = 31)` | `"ann:31"` (name unchanged) |
| DEFARG-01 (zero-arg) | same | `Person("ann", 30).copy()` | equal to original (`"ann:30\|true"`) |
| DEFARG-01 (same-JVM-type limitation) | same | `Point(1, 2).copy(x = 10)` works → `"10:2"`; `Point(1, 2).copy(y = 20)` **must NOT compile** (documented limitation, not a bug — do not "fix" in the showcase) | — |
| DEFARG-02 (non-trailing, positional) | `DefaultArgumentAcceptanceTest` | `middleDefault(1, 3)` where `fun middleDefault(a: Int, b: Int = 1, c: Int)` | `5` (= 1 + real default 1 + 3) |
| DEFARG-02 (non-trailing, named) | same | `middleDefault(a = 1, c = 3)` | `5` |
| DEFARG-02 (non-commutative proof, distinct-typed) | same | `tag("a", "z")` where `fun tag(prefix: String, sep: String = "-", suffix: String)` | `"a-z"` |
| DEFARG-03 (ctor default, trailing) | `ConstructorDefaultAcceptanceTest` | `new Sized(3).area()` where `class Sized(val w: Int, val h: Int = 5) { fun area() = w*h }` | `15` (= 3 * real default 5) |
| DEFARG-03 (ctor default, non-trailing) | same | `new Middle(1, 3).total()` / `new Middle(a=1, c=3).total()` where `class Middle(val a: Int, val b: Int = 1, val c: Int)` | `5` |
| VALCLASS-01 (primitive-underlying) | `ValueClassAcceptanceTest` | `raw(stretch(3.0))` where `value class Meters(val v: Double)`, `stretch(m) = Meters(m.v*2.0)`, `raw(m) = m.v` | `6.0` |
| VALCLASS-01 (String-underlying) | same | `label(greet("bob"))` where `value class Name(val s: String)`, `greet(n) = Name("hi " + n.s)`, `label(n) = n.s` | `"hi bob"` |
| VALCLASS-02 (UInt) | `UnsignedPrimitiveAcceptanceTest` | `addU(2, 3)` where `fun addU(a: UInt, b: UInt): UInt = a + b` | `5` (raw round-trip, NOT unsigned-correct semantics) |
| VALCLASS-02 (ULong) | same | `wideU(2L, 3L)` | `5L` |
| VALCLASS-02 (UByte) | same | `byteU(7.toByte).toInt` | `7` |
| VALCLASS-02 (UShort) | same | `shortU(9.toShort).toInt` | `9` |
| TYPEALIAS-01 (signature) | `TypeAliasAcceptanceTest` | `take(Box(11))` through `def take(a: Alias): Int = unbox(a)`, `typealias Alias = Box` | `11` |
| TYPEALIAS-01 (Mirror) | same | `summon[Mirror.ProductOf[Alias]].fromProduct(Tuple1(5)).asInstanceOf[Box].x` | `5` |
| TYPEALIAS-01 (pattern match) | same | `(a: Alias = Box(8)) match { case Box(v) => v }` | `8` |
| TYPEALIAS-02 (function-type alias) | same | `applyHandler((n: Int) => "n=" + n.toString, 3)` where `typealias Handler = (Int) -> String`, `fun apply(h: Handler, n: Int) = h(n)` | `"n=3"` |
| DELEG-01 (method) | `InterfaceDelegationAcceptanceTest` | `new Store(new Backing()).find(7)` | `"row7"` |
| DELEG-01 (val) | same | `new Store(new Backing()).count` | `3` |
| DELEG-01 (var, read+write) | same | before=`0`, `s.cursor = 9`, after=`9` → `"0->9"` | — |
| DELEG-01 (supertype-typed use) | same | `use(r: Repo) = r.find(1) + ":" + r.count.toString`, `use(new Store(new Backing()))` | `"row1:3"` |
| INNER-01 (headline) | `InnerClassAcceptanceTest` | `new Outer.Inner(new Outer("L"), 5).describe()` where `describe() = label + ":" + n` | `"L:5"` |
| INNER-01 (identity control, optional) | same | two outers `"A"`/`"B"`, `i1.describe() + "\|" + i2.describe()` | `"A:1\|B:2"` |
| GENINFER-02 (explicit control) | `GenericConstructorInferenceAcceptanceTest` | `new Box[Circle](new Circle(1.0)).value.radius` | `1.0` |
| GENINFER-02 (inferred via `new`) | same | `new Box(new Circle(1.0)).value.radius` | `1.0` |
| GENINFER-02 (bare, Creator Applications) | same | `Box(new Circle(1.0)).value.radius` | `1.0` |
| GENINFER-02 (two-type-param) | same | `Pair(Tag("k"), Circle(2.0))`; `p.a.name + ":" + p.b.radius` | `"k:2.0"` |

Note the showcase's own existing `Box`/`Sink` fixture (`Variance.kt`) already has `Box<out T>(val value: T)` — the
GENINFER-02 demo can reuse it directly, no new Kotlin source needed for GENINFER-02 (only a `Main.scala` change).
A 2-type-param class (`Pair<A, B>`) does NOT exist in the showcase yet and needs adding to some `.kt` file if the
2-type-param inference case is to be demonstrated (CONTEXT.md's "Specific Ideas" implies it should be).

## Both-Legs Gate Mechanics

**How `-PscalaTestVersion` works** (from `gradle.properties` + `ci.yml`): `kettleScalaLtsVersion=3.3.8` and
`kettleScalaLatestVersion=3.8.4` in `gradle.properties` are the single source of truth. `-PscalaTestVersion=<X>`
overrides which Scala 3 version the `kettle-testkit` module's `scalaOracle` configuration resolves for that single
Gradle invocation; omitting the flag defaults to `kettleScalaLatestVersion`. Every module's test suite that
compiles/executes Scala consumer fixtures (`ScalaOracle.compile`/`invokeObjectMethod`) runs against whichever Scala
3 compiler that configuration resolved — so a full `./gradlew build --continue -PscalaTestVersion=3.3.8` genuinely
recompiles/re-executes every rung-3 acceptance test's Scala-side fixtures against the LTS compiler, not just a
partial re-check.

**Timing** (from prior phase-close gate-evidence files, same repo, same test count order of magnitude):
- Phase 11 close (11-03): 3.3.8 leg took **6m28s** (693 tests, before Phases 12-17 added more tests); 3.8.4 leg was
  cache-served.
- Phase 13 close (13-03): 3.3.8 leg **6m58s**, 3.8.4 leg **6m45s** (0 failures each).
- Phase 17 close (17-04, most recent, most tests): 3.8.4 leg (cache-served) **11s**; the underlying REAL execution
  (from 17-03's own prior run) was **8m 4s** for a from-scratch invocation; total test count at Phase 17 close was
  **1194 tests** across 6 modules.
- **Extrapolation for Phase 18**: expect a from-scratch (non-cached) `-PscalaTestVersion=3.3.8` full build to take
  roughly **8-12 minutes** (test count similar to or slightly above 1194, since Phase 18 adds no new production
  test suites, only showcase sources which are NOT part of the Gradle test suite — they're separate `run.sh`/
  `scala-cli` invocations). The 3.3.8 leg has NEVER been run since Phase 13 (Phases 14-17 were fast-leg-only), so
  it will NOT be cache-served — budget for the full ~8-12 min, twice (once for the full build, once again if the
  regression guard `--rerun`s trigger a second real execution pass; in practice `--continue` + `--rerun` together
  in one invocation avoids a second full pass — see the exact command below).

**Exact commands** (mirroring the phases-11/13 close pattern, which is the only precedent that actually ran BOTH
legs from a phase-closing plan in this milestone):
```bash
# Leg 1: 3.3.8 (the NEW information for Phases 14-17's provisional ticks)
./gradlew build --continue -PscalaTestVersion=3.3.8

# Leg 2: 3.8.4 (re-confirmation; may reuse 17-04's own last green run if HEAD is unmoved since, but the
# CONTEXT.md decision explicitly favors a clean re-run for the milestone-close record)
./gradlew build --continue -PscalaTestVersion=3.8.4
```
Both MUST run sequentially, never concurrently — check `./gradlew --status` (daemon `IDLE`) and `ps aux` before
each invocation, per the documented 08-05/08-10/13-03 concurrent-Gradle-build corruption hazard. This is not a
theoretical risk: 13-03 hit it for real (a stale duplicate background agent), and 17-03 self-inflicted it briefly
(caught immediately, no corruption).

**`../kettle-lts` worktree status — VERIFIED NOT CURRENTLY SYNCED.** `git worktree list` shows:
```
/Users/bartlomiejkozak/IdeaProjects/kettle      0c5b4f2 [master]
/Users/bartlomiejkozak/IdeaProjects/kettle-lts  1a9eafe (detached HEAD)
```
Different SHAs — the worktree is stale relative to current master HEAD. If the executor chooses to use it for a
genuine parallel-leg run (CONTEXT.md leaves this to discretion), it MUST first be resynced:
```bash
git -C ../kettle-lts fetch origin
git -C ../kettle-lts checkout <current-master-SHA>
```
before running `-PscalaTestVersion=3.3.8` there while `-PscalaTestVersion=3.8.4` runs in the primary checkout (or
vice versa) — each checkout still runs strictly one Gradle build at a time internally, only the TWO checkouts run
concurrently relative to each other. Given the ~8-12 min-per-leg estimate above, using the worktree could roughly
halve total gate wall-clock (one ~10min run instead of two sequential ~10min runs) — worth doing if the executor
wants to save time, but the two prior phase closes that ran genuine both-legs gates (11, 13) did NOT use the
worktree and simply ran sequentially in the primary checkout; either approach is acceptable to CONTEXT.md.

**Mandatory Regression Guard List** (the union of every phase-14-through-17 closing guard, per CONTEXT.md's own
explicit union list, cross-verified against each phase's own gate-evidence file):

*Pickler / ground-truth (kettle-tasty-emitter module, `--rerun`):*
- `Scala3TreePicklerTest` (golden bytes, 65 tests as of Phase 17)
- Every `dev.kettle.emitter.*GroundTruthTest` — as of Phase 17 this is 15 classes: `ArrowShapeGroundTruthTest`,
  `AuxConstructorGroundTruthTest`, `CaseClassGroundTruthTest`, `ContextParameterGroundTruthTest`,
  `EnumGroundTruthTest`, `ExtensionGroundTruthTest`, `FBoundGroundTruthTest`, `InnerClassGroundTruthTest`,
  `IntersectionBoundGroundTruthTest`, `MutablePropertyGroundTruthTest`, `Row27GroundTruthTest`,
  `Scala3ShapeGroundTruthTest`, `SealedGroundTruthTest`, `TastyGroundTruthTest`, `TypeAliasGroundTruthTest`,
  `ValueClassGroundTruthTest` (17-01) — 16 total including ValueClass.
- `NestedClassShapeAcceptanceTest` (the `NESTED_CLASS_TYPEDEF_TAGS` triple)
- `IntersectionBoundShapeAcceptanceTest`, `NestedSealedExhaustivenessAcceptanceTest`,
  `AppliedGenericShapeAcceptanceTest` (all live in `kettle-tasty-emitter`, not `kettle-compiler-plugin` — a
  documented past mis-grouping in the 16-04 plan, corrected there)

*Read-back (kettle-testkit module, `--rerun`):*
- `TastyQueryReadBackTest`

*Acceptance (kettle-compiler-plugin module, `--rerun`):*
- `MirrorAcceptanceTest` (generic + nested sealed)
- `ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest`, `ArrowOptionAcceptanceTest`,
  `ArrowExtensionFunctionAcceptanceTest`, `ArrowModuleCompileSmokeTest` — the full Arrow acceptance suite
- `NestedSealedHierarchyAcceptanceTest`, `NestedSubtypeAcceptanceTest`, `MultiFileSealedHierarchyAcceptanceTest`,
  `GenericSignatureAcceptanceTest`
- `GenericConstructorInferenceAcceptanceTest` (Phase 16, GENINFER-02's own acceptance test)
- `FBoundAcceptanceTest` (Phase 16, BOUNDS-02's own — proves the refusal stays refused)
- `ValueClassAcceptanceTest`, `ValueClassIrProbeTest`, `UnsignedPrimitiveAcceptanceTest` (Phase 17)
- `TypeAliasAcceptanceTest`, `InterfaceDelegationAcceptanceTest` (Phase 12)
- `InnerClassAcceptanceTest` (Phase 13)
- `CopyPartialApplicationAcceptanceTest`, `ConstructorDefaultAcceptanceTest`, `DefaultArgumentAcceptanceTest`,
  `DefaultArgumentCollisionAcceptanceTest` (Phase 14)
- `ARROW-COVERAGE-BASELINE.md` count check (currently pinned at **106**, `@JvmInline value class` row —
  `ValueClassAcceptanceTest`'s own dedicated test asserts this)

This is a large list (union across 5 phases) — expect this regression guard alone to add real wall-clock beyond
the plain full-build gate if run with separate `--tests` filters per class; batching by module (as every prior
phase close has done: one `:module:test --rerun` invocation per module, letting Gradle re-run everything in that
module rather than filtering to named classes) is faster and is the established pattern (see the exact per-module
commands in `16-04-GATE-EVIDENCE.md` / `17-04-GATE-EVIDENCE.md`).

## Showcase Run Mechanics

**`examples/feature-showcase/run.sh`** does exactly 3 steps, unconditionally requiring `scala-cli` on `PATH` and a
JDK (21 recommended) — no other local toolchain, since `kotlin-lib` carries its own Gradle wrapper and `scala-cli`
resolves the Scala 3 compiler + kotlin-stdlib itself:
1. `./gradlew :kettle-model:...:kettle-gradle-plugin:...publishAllPublicationsToKettleTestRepoRepository` at repo
   root — publishes Kettle's 5 modules to `build/kettle-test-repo`.
2. `(cd kotlin-lib && ./gradlew publishIvyPublicationToIvyLocalRepository)` — builds+publishes the Kotlin lib jar
   (real kotlinc + real Kettle plugin) to `~/.ivy2/local`.
3. `scala-cli run scala-consumer/Main.scala` — compiles+runs with real scalac. `Main.scala`'s own `//> using`
   directives declare the Scala version (`3.3.8`, hardcoded in the file itself — this is the ONE sanctioned
   consumer-leg version pin per the CONTEXT.md decision), `kotlin-stdlib`, and the `kotlin-lib` dependency itself.
   Coursier already searches `~/.ivy2/local` by default; no `--repository` flag needed.

`run.sh` exits non-zero if `scala-cli` is not found on `PATH` (explicit check), and will propagate a non-zero exit
from any of its 3 steps (via `set -euo pipefail`) — **once `Main.scala` gains real `assert(...)` calls, a failed
assertion throws `AssertionError` at runtime, `scala-cli run` exits non-zero, and `run.sh` (and any CI step calling
it) fails** — exactly the CI-gradeable mechanism CONTEXT.md's "Showcase assertion strategy" decision requires. No
`run.sh` change is needed to make this work; the CI-gradeable-ness comes entirely from `Main.scala`'s own content.

**The 3.8.4 leg** is NOT run by `run.sh` itself — every prior phase-close plan (11 through 17) runs the SAME 3
publish steps, then substitutes step 3 with `scala-cli run scala-consumer/Main.scala --scala 3.8.4`, which
overrides `Main.scala`'s own `//> using scala 3.3.8` pin via the explicit CLI flag (Coursier/scala-cli's own
override precedence — confirmed working, real output recorded verbatim in every `*-GATE-EVIDENCE.md` file to date).
This IS `run.sh`'s exact publish-step content, just re-invoked with a substituted final command — CI wiring should
mirror this: run `run.sh` unmodified for the 3.3.8 leg, and either (a) a near-duplicate script/step sequence for
the 3.8.4 leg, or (b) refactor `run.sh` to accept an optional `--scala <version>` passthrough argument. Given
CONTEXT.md doesn't mandate touching `run.sh`'s own code, the simplest CI approach is to NOT modify `run.sh` and
instead have the CI workflow do steps 1+2 (which are leg-independent — the compiled `.tasty`+`.class` artifacts
don't change between legs, only the CONSUMER's compiler does) once, then run step 3 twice (`scala-cli run
Main.scala` for 3.3.8, `scala-cli run Main.scala --scala 3.8.4` for 3.8.4) — this is more efficient than running
`run.sh` fully twice, since it doesn't republish Kettle/kotlin-lib redundantly per leg.

**`arrow-showcase`** has the IDENTICAL `run.sh` structure (confirmed by diff — the two `run.sh` files are
byte-for-byte structurally identical except the working directory / package name context) and its own
`scala-consumer/Main.scala` similarly pins `//> using scala 3.3.8`. The same "run steps 1+2 once, run step 3 twice"
CI approach applies.

**Does `run.sh` work unmodified in the CI image?** The existing `ci.yml` `build` job already sets up JDK 21
(`actions/setup-java@v4`, `java-version: '21'`) — satisfying `run.sh`'s own JDK requirement. `scala-cli` is NOT
currently installed by any step in `ci.yml` — this is the one missing CI prerequisite (see "CI Wiring" below). Once
`scala-cli` is on `PATH`, `run.sh` needs nothing else: Coursier (bundled with `scala-cli`) resolves the Scala 3
compiler, `kotlin-stdlib`, and finds `kotlin-lib` in `~/.ivy2/local` (a plain local directory, `ubuntu-latest`
runners have a writable `$HOME`) with no extra CI-side repository configuration.

## CI Wiring

**Current `ci.yml` structure** (`.github/workflows/ci.yml`, 109 lines): a `matrix` job generates
`[3.3.8, 3.8.4]` from `gradle.properties` (VERSCFG-03's "no YAML literal duplication" discipline), then a `build`
job (matrixed on that list) does: checkout → JDK 21 setup → Gradle setup → 3 version-literal/version-resolution
assert steps → `./gradlew build --continue -PscalaTestVersion=${{ matrix.scala3-version }}` → upload test reports.
**No showcase step exists today.**

**Recommended addition** — append steps to the existing `build` job (same job, same matrix — reuses the already
set-up JDK 21 and the just-built Kettle modules' local Maven artifacts is NOT required, since the showcase's own
`run.sh` step 1 independently re-publishes Kettle to `build/kettle-test-repo`, decoupled from the `./gradlew build`
step's own artifacts):

```yaml
      - name: Set up scala-cli
        uses: VirtusLab/scala-cli-setup@main

      - name: Build and run feature-showcase (this leg)
        run: |
          set -euo pipefail
          cd examples/feature-showcase
          ( cd ../.. && ./gradlew \
              :kettle-model:publishAllPublicationsToKettleTestRepoRepository \
              :kettle-mapper:publishAllPublicationsToKettleTestRepoRepository \
              :kettle-tasty-emitter:publishAllPublicationsToKettleTestRepoRepository \
              :kettle-compiler-plugin:publishAllPublicationsToKettleTestRepoRepository \
              :kettle-gradle-plugin:publishAllPublicationsToKettleTestRepoRepository )
          ( cd kotlin-lib && ./gradlew publishIvyPublicationToIvyLocalRepository )
          scala-cli run scala-consumer/Main.scala --scala ${{ matrix.scala3-version }}

      - name: Build and run arrow-showcase (this leg)
        run: |
          set -euo pipefail
          cd examples/arrow-showcase
          ( cd ../.. && ./gradlew \
              :kettle-model:publishAllPublicationsToKettleTestRepoRepository \
              :kettle-mapper:publishAllPublicationsToKettleTestRepoRepository \
              :kettle-tasty-emitter:publishAllPublicationsToKettleTestRepoRepository \
              :kettle-compiler-plugin:publishAllPublicationsToKettleTestRepoRepository \
              :kettle-gradle-plugin:publishAllPublicationsToKettleTestRepoRepository )
          ( cd kotlin-lib && ./gradlew publishIvyPublicationToIvyLocalRepository )
          scala-cli run scala-consumer/Main.scala --scala ${{ matrix.scala3-version }}
```

This single-line `--scala ${{ matrix.scala3-version }}` templating is the cleanest CI approach — it needs no
per-leg branching logic at all, reuses the exact same matrix already resolved by the `matrix` job, and requires no
`if:` conditional: the 3.3.8 matrix job runs with `--scala 3.3.8` (a no-op override matching `Main.scala`'s own
pinned `//> using scala 3.3.8` directive — confirmed safe, since an explicit CLI flag matching the file's own
directive is a no-op, and every existing `--scala 3.8.4` override already proves the flag mechanism itself works),
the 3.8.4 matrix job runs with `--scala 3.8.4` (overriding the file's pin, exactly like every prior phase-close's
local evidence-gathering run). Each matrix iteration proves exactly its own leg, mirroring what `./gradlew build
-PscalaTestVersion=${{ matrix.scala3-version }}` already does one section above it — no redundant double-leg
execution per job.

**"Version literals live only in `gradle.properties`" guard compliance**: the existing guard step
(`Assert no Kotlin or Scala 3 version literal is hardcoded outside gradle.properties`) greps
`settings.gradle.kts build.gradle.kts gradle/libs.versions.toml .github/workflows/ci.yml kettle-*/build.gradle.kts`
— it does **NOT** currently scan `examples/**` at all, so `Main.scala`'s own `//> using scala 3.3.8` literal is
ALREADY outside this guard's scope (pre-existing, not something Phase 18 introduces or must fix) and a templated
`--scala ${{ matrix.scala3-version }}` in `ci.yml` itself is NOT a literal (it's a matrix-variable reference,
already how the `./gradlew build` step avoids the same problem) — fully compliant, no guard-step change needed.

**`scala-cli` GitHub Action**: `VirtusLab/scala-cli-setup` (forked from `coursier/setup-action`) is the maintained,
official action for this — `uses: VirtusLab/scala-cli-setup@main` with no required inputs installs `scala-cli` +
Coursier onto `PATH`. Confidence: MEDIUM (WebSearch-verified against the project's own GitHub README and the
project's own `scala-cli.virtuslab.org` cookbook page; not independently re-verified via Context7, since this is a
GitHub Action, not a library with API docs — Context7 doesn't index GitHub Actions).

## The Final Tick Reconciliation — Exact Edits

**`.planning/REQUIREMENTS.md`** (current state read in full; exact line numbers as of this research):
- Line 82-85 (GENINFER-02 checkbox text): currently `**Validated (fast leg), 2026-09-03** — verdict was GO...` →
  strike the `(fast leg)` qualifier, becomes `**Validated, 2026-09-04**` (or keep the GO-verdict prose, just drop
  the fast-leg qualifier and update the date).
- Lines 50-56 (DEFARG-01/02/03 section text) — these don't currently carry an inline "(fast leg)" qualifier in the
  section prose itself (only the traceability table does, see below) — no edit needed here beyond the traceability
  table.
- Lines 65-69 (VALCLASS-01/02 section text) — same, no inline qualifier in the section prose.
- Line 143-146 (VALID-01 checkbox): `- [ ] **VALID-01**: ...` → `- [x] **VALID-01**: ...` (text can stay identical
  — it already correctly excludes BOUNDS-01/02).
- **Traceability table (lines 186-211)** — exactly 6 rows change their Status cell:
  - Line 203: `| DEFARG-01    | Phase 14 | Validated (fast leg) |` → `| DEFARG-01    | Phase 14 | Validated |`
  - Line 204: `| DEFARG-02    | Phase 14 | Validated (fast leg) |` → `| DEFARG-02    | Phase 14 | Validated |`
  - Line 205: `| DEFARG-03    | Phase 14 | Validated (fast leg) |` → `| DEFARG-03    | Phase 14 | Validated |`
  - Line 207: `| GENINFER-02  | Phase 16 | Validated (fast leg) |` → `| GENINFER-02  | Phase 16 | Validated |`
  - Line 209: `| VALCLASS-01  | Phase 17 | Validated (fast leg) |` → `| VALCLASS-01  | Phase 17 | Validated |`
  - Line 210: `| VALCLASS-02  | Phase 17 | Validated (fast leg) |` → `| VALCLASS-02  | Phase 17 | Validated |`
  - Line 211: `| VALID-01     | Phase 18 | Pending |` → `| VALID-01     | Phase 18 | Validated |`
  - `BOUNDS-01` (line 206) and `BOUNDS-02` (line 208) stay UNTOUCHED (`Deferred to v2 (...)`).
- **Coverage block (lines 213-219)**: currently reads "21 Validated as of 2026-09-04 — VALCLASS-01/02 ticked
  ... only VALID-01 (Phase 18) remains" → rewrite to "22 Validated" / "22 tickable, 22 Validated — milestone
  complete" (22 tickable = 24 total minus BOUNDS-01/02's 2 deferred; all 22 now plain `Validated`, no qualifier).
- **Footer (line 242)**: `*Last updated: 2026-09-04 — Phase 17 closed...*` → new dated footer recording Phase 18's
  both-legs confirmation and milestone completion.
- Exact numstat to expect: 7 lines changed in the traceability table (6 status-cell edits + VALID-01's Pending→
  Validated), 1 line changed in the checkbox list (VALID-01), 1-2 lines changed in the Coverage block, 1 footer
  line replaced — mirroring the tight, reviewed-line-by-line diff discipline every prior closing plan in this
  milestone has held (`git diff .planning/REQUIREMENTS.md` reviewed for EXACTLY the expected numstat, no other
  phase's row touched — Phase 17's own closing plan explicitly did this with a `grep -Ev` check).

**`.planning/FEATURE-PARITY.md`** (740 lines total; exact rows identified by content match, since line numbers
shift as the file grows — search by the literal strings below):
- Row containing `Default/named parameters` (line 69 as of this research) — currently says `✅ Complete (fast-leg
  evidence, 2026-09-03)` → strip to `✅ Complete (both-legs evidence, 2026-09-04)` or similar, and strip/rewrite the
  "fast-leg" framing in the cell's own long prose.
- Row containing `@JvmInline value class` (Extended Fidelity table, line 78) — same: strip `(fast-leg evidence,
  2026-09-04)` framing, strip the "Fast-leg-provisional — 3.3.8 confirmation is a Phase-18 item" sentence entirely
  (it's now done).
- Row containing `Unsigned primitives` (line 79) — same treatment, strip "Fast-leg-provisional (Phase 18)".
- Row 27 / `Type-argument INFERENCE` (line 127, GENINFER-02) — strip "fast-leg evidence" / "Fast-leg-provisional —
  the 3.3.8 leg is confirmed at Phase 18 (the #1 priority item...)" sentence — replace with a plain both-legs-
  confirmed statement citing the Phase 18 gate-evidence file.
- Pain-points table rows 3/4 (`@JvmInline value class`, `Unsigned primitives`, lines 103-104) — same "fast-leg
  evidence" → both-legs treatment.
- Row 8 (`Default argument values`, line 108) — same "fast-leg evidence" framing throughout the long cell — strip.
- **"Reading this table" recompute** (lines 132, 138-145): the "roughly N%" figure — currently "roughly 80%
  (24/30 Complete rows)" as of Phase 17's footer. Phase 18 does NOT add new Complete rows to this table (VALID-01
  is a validation-only requirement, not a new construct-to-shape mapping) — so the percentage figure itself likely
  stays 80% (24/30) UNLESS the executor decides the "fast-leg-provisional" qualifier removal itself warrants a
  footnote-only update (no denominator/numerator change). Verify this assumption against the live file at
  execution time — do not assume the percentage changes without checking whether Phase 18 adds any new ROW (it
  should not, per CONTEXT.md's own "NOT in scope: any new Kettle production code... No new language constructs").
- **New dated 2026-09-04 (or later) footer**: records the both-legs gate (full build + regression guard on 3.3.8,
  re-confirmation on 3.8.4), the both-legs showcase rebuilds (both `feature-showcase` and `arrow-showcase`, both
  legs), the exact test counts, any 3.3.8-only regression found+fixed (or "none found"), and explicitly closes out
  every "Fast-leg-provisional" sentence added by Phases 14-17's own footers — this is the milestone-closing
  footer, should be the most complete one in the file's history (mirroring the density of Phase 17's own footer,
  which is itself ~30 lines).

**`.planning/STATE.md`**: add a "### Phase 18 close" section (mirroring the format of every prior "### Phase NN
close" section already in the file) + update the YAML frontmatter (`status`, `stopped_at`, `last_activity`,
`progress.completed_phases: 8`, `progress.total_plans`) + a milestone-complete banner, since Phase 18 is the LAST
phase of v1.1 (per ROADMAP.md, "Phases 11-18").

**`.planning/ROADMAP.md`**: tick Phase 18's own checkbox (`- [ ] **Phase 18: Milestone Validation**` →
`- [x] ...`), fill in its Plans list (currently `**Plans**: TBD`), and update the Progress table's Phase-18 row
(`0/TBD` → `N/N`, status `Complete`, a completion date) — **verify by hand against a neighboring row** (the
`gsd-tools roadmap update-plan-progress` column-garble bug has occurred at EVERY phase close so far in this
milestone: 13, 17, and is called out by name in STATE.md's own "Established Project-Wide Disciplines" — budget for
a manual fix). Also update the milestone summary line ("**v1.1: 7/8 phases, 25 plans complete.**" → "**v1.1: 8/8
phases, N/N plans complete — MILESTONE COMPLETE.**") and the `🚧 v1.1 Extended Kotlin Fidelity — Phases 11-18 (In
Progress)` header → `✅ ... (SHIPPED <date>)`, mirroring the v1.0 milestone's own archived-summary treatment
(`.planning/milestones/v1.0-ROADMAP.md` / `.planning/MILESTONES.md` — Phase 18's closing plan should consider
whether a `.planning/milestones/v1.1-ROADMAP.md` archive + a `.planning/MILESTONES.md` entry is expected, matching
the v1.0 precedent, though CONTEXT.md does not explicitly require this and it may be a `/gsd:new-milestone`-time
concern instead — flag as an open question for the planner, not a certainty).

## 3.3.8 Risk Surface (both-legs ground-truth status per construct)

| Construct | Both-legs ground truth already exists? | Risk |
|---|---|---|
| GENINFER-02 | YES — `Row27GroundTruthTest` runs on both legs (confirmed in every phase-11/16/17 gate-evidence file: "green both legs") | LOW — CONTEXT.md itself calls this "already confirmed on 3.3.8" |
| DEFARG-01/02/03 | PARTIAL — `ConstructorDefaultGroundTruthTest` (DEFARG-03's ABI freeze) runs both legs per 14-01; `CopyPartialApplicationAcceptanceTest` (DEFARG-01) and `ConstructorDefaultAcceptanceTest` (DEFARG-03) themselves ALSO already ran on both legs as a bonus inside 14-03/14-04 (per STATE.md's own Phase-14-close carry-forward note) — only `DefaultArgumentAcceptanceTest`/`DefaultArgumentCollisionAcceptanceTest` (DEFARG-02 specifically) genuinely remain unconfirmed on 3.3.8 | LOW-MEDIUM — DEFARG-02 is the one genuinely new-information case here |
| TYPEALIAS-01/02, DELEG-01 | YES — Phase 12 close (12-03) ran the FULL both-legs gate (`./gradlew build --continue -PscalaTestVersion=3.3.8` AND `3.8.4`, both showcases rebuilt on both consumer legs) — this predates the "fast-leg-only" policy (which started at Phase 14) | LOW — already fully both-legs proven |
| INNER-01 | YES — Phase 13 close (13-03) ran the FULL both-legs gate too (also pre-fast-leg-only-policy) | LOW — already fully both-legs proven |
| BOUNDS-01/02 | N/A — both deferred to v2, not part of the showcase's demonstrated set | N/A |
| **VALCLASS-01/02** | **NO — genuinely never run on 3.3.8.** All of 17-01/02/03/04 ran fast-leg-only (3.8.4) exclusively; the `.class`-scan mangled-name forwarder mechanism (`ModuleFacadeRuntimeBacking`'s kotlinc `-<hash>` suffix resolution) has NEVER been exercised against a 3.3.8-compiled consumer | **HIGHEST RISK ITEM IN THE PHASE** — per CONTEXT.md's own risk assessment: "The realistic risk surface is the value-class `.class`-scan mangled-name forwarder on 3.3.8". Nothing about the mechanism is Scala-version-dependent in principle (the mangled name comes from kotlinc's own compiled `.class`, which doesn't change per Scala consumer leg; the erase-everywhere pickled shape is a plain `Double`/`Int`/`String` TASTY type, which both legs already read identically for every OTHER erased-primitive case in the codebase) — so a priori this SHOULD be low-risk too, but it is UNMEASURED, not merely low-risk-by-inference. Treat the first 3.3.8 run of `ValueClassAcceptanceTest`/`UnsignedPrimitiveAcceptanceTest` as a genuine "new information" event, not a formality. |

**Overall assessment**: 7 of the 9 in-scope constructs already have solid or full both-legs ground truth from their
own originating phase (either because that phase predated the fast-leg-only policy, or because a bonus both-legs
run happened incidentally). The two genuinely open questions are DEFARG-02 (medium confidence it's fine — the
underlying mechanism, mask-driven dummy interleaving, is architecturally identical to the already-both-legs-proven
trailing-drop path) and VALCLASS-01/02 (the correct #1 priority to watch during the 3.3.8 gate run, though there is
no specific reason to expect a divergence — no known 3.3.8-vs-3.8.4 SIP difference touches erased-primitive-type
TASTY reading, and this project's OWN "erase-everywhere" design means the pickled shape for a value-class function
is indistinguishable from any ordinary `Double`/`Int`/`String` function, which every other feature already proves
round-trips fine on 3.3.8).

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle `test` tasks across 6 modules |
| Config file | none (standard Gradle Kotlin JVM test setup per-module `build.gradle.kts`) |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.<NewOrEditedTest>' -PscalaTestVersion=3.8.4` (fast leg, single class, for iterating on new showcase-adjacent source if any test-level guard is added) |
| Full suite command | `./gradlew build --continue -PscalaTestVersion=<3.3.8\|3.8.4>` |

Phase 18 itself does NOT add new JUnit test classes in the ordinary sense — its "tests" are (a) the showcase's own
`Main.scala` `assert(...)` calls (verified by `scala-cli run` exit code, not JUnit) and (b) the EXISTING acceptance
test suite, re-run on the 3.3.8 leg for the first time in this milestone's fast-leg-only window (Phases 14-17).

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| VALID-01 | Every v1.1 construct demoed + asserted in `examples/feature-showcase`, both legs, in CI | integration (showcase) | `cd examples/feature-showcase && ./run.sh` (3.3.8) + `scala-cli run scala-consumer/Main.scala --scala 3.8.4` (3.8.4) | ✅ `run.sh` exists; ❌ `Main.scala`'s assertions for the 9 new constructs — Wave 0/Plan 1 of Phase 18 |
| VALID-01 (regression) | Every existing rung-3 acceptance test stays green on both legs | integration (JUnit) | `./gradlew build --continue -PscalaTestVersion=3.3.8` then `3.8.4` | ✅ all tests exist today |
| VALID-01 (CI) | Both showcases run in CI, both legs | CI workflow step | GitHub Actions `build` job, per-matrix-leg `scala-cli run ... --scala ${{ matrix.scala3-version }}` | ❌ Wave 0 — `.github/workflows/ci.yml` needs new steps + a `scala-cli` setup step |

### Sampling Rate
- **Per task commit** (during showcase-extension plan): `scala-cli run scala-consumer/Main.scala` locally (fast,
  no full Gradle rebuild needed unless `kotlin-lib` sources changed — re-run `run.sh` from step 2 if they did).
- **Per wave merge**: the relevant leg's `./gradlew build --continue -PscalaTestVersion=<leg>` for whichever plan
  touched Gradle-tested code (the showcase-extension plan itself touches NO Gradle-tested module code — only
  `examples/**` — so it does not require a full module-test re-run, only the showcase's own `run.sh`/`scala-cli`
  execution; the CI-wiring plan touches only `.github/workflows/ci.yml`, verified by a real CI run, not locally
  reproducible in full but the `scala-cli` commands can be dry-run locally).
- **Phase gate**: the full both-legs gate (full build + regression guard + both showcases, both legs) described
  above, run once by the dedicated gate/evidence plan, is the actual phase-close verification — equivalent to (and
  larger than) `/gsd:verify-work`'s normal per-phase check, per this milestone's own established "both-legs gate
  batched to Phase 18" precedent.

### Wave 0 Gaps
- `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/{ValueClasses,TypeAliases,
  InterfaceDelegation,InnerClasses}.kt` — new Kotlin fixture files (see Gap Analysis table).
- `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/{Defaults.kt,Delegated.kt}` —
  extensions to existing files (DEFARG-01/02/03; DELEG-01 if extending rather than new-filing).
- `examples/feature-showcase/scala-consumer/Main.scala` — the assertion-bearing consumer additions themselves
  (this IS the phase's primary deliverable, not a "gap" in the traditional sense but the Wave-0-equivalent
  scaffolding every other requirement in this milestone would call a missing test).
- `.github/workflows/ci.yml` — `scala-cli` setup step + showcase-execution steps (both legs, both showcases).
- Framework install: none needed — JUnit 5 / Gradle / scala-cli are all already used elsewhere in the repo; only
  the CI IMAGE needs `scala-cli` added (local dev machines already have it, per every prior phase's local gate
  runs).

*(No JUnit-level gaps — the existing acceptance test suite already covers every requirement's rung-3 evidence bar;
Phase 18's only genuine gaps are the showcase source additions and the CI wiring, both listed above.)*

## Sources

### Primary (HIGH confidence — direct reads of this repo's own files)
- `.planning/phases/18-milestone-validation/18-CONTEXT.md` — locked decisions, canonical refs, scout findings
- `.planning/REQUIREMENTS.md` (full read) — VALID-01 text, traceability table, coverage block, v2+ list
- `.planning/ROADMAP.md` (full read) — Phase 18 success criteria, all prior phase summaries + progress table
- `.planning/STATE.md` (full read, both halves) — every "Phase NN close" handoff, the fast-leg-only policy section
- `.planning/FEATURE-PARITY.md` (grepped for every relevant row + footer) — current fast-leg-provisional framing
- `.github/workflows/ci.yml` (full read) — matrix generation, version-literal guard, existing build job steps
- `examples/feature-showcase/run.sh`, `examples/feature-showcase/README.md`,
  `examples/feature-showcase/scala-consumer/Main.scala`, all 11 `kotlin-lib/.../features/*.kt` files (full reads)
- `examples/arrow-showcase/run.sh`, `examples/arrow-showcase/scala-consumer/Main.scala` header (confirmed
  structurally identical pattern)
- 9 acceptance test classes, full reads: `CopyPartialApplicationAcceptanceTest.kt`,
  `ConstructorDefaultAcceptanceTest.kt`, `DefaultArgumentAcceptanceTest.kt`, `ValueClassAcceptanceTest.kt`,
  `UnsignedPrimitiveAcceptanceTest.kt`, `TypeAliasAcceptanceTest.kt`, `InterfaceDelegationAcceptanceTest.kt`,
  `GenericConstructorInferenceAcceptanceTest.kt`, `InnerClassAcceptanceTest.kt`
- `.planning/phases/16-generic-constructor-type-inference-f-bounds/16-04-GATE-EVIDENCE.md` and
  `.planning/phases/17-value-classes-unsigned-primitives/17-04-GATE-EVIDENCE.md` (full reads) — exact both-legs
  gate command patterns, timing, per-module test counts, showcase rebuild verbatim output
- `git worktree list` output (verified `../kettle-lts` sync status), `gradle.properties` (verified pinned versions)

### Secondary (MEDIUM confidence)
- `VirtusLab/scala-cli-setup` GitHub Action — WebSearch-verified against the action's own GitHub repo description
  and the official `scala-cli.virtuslab.org` cookbook page; not cross-verified via Context7 (GitHub Actions are
  not Context7-indexed library docs)

### Tertiary (LOW confidence)
- None — this research had no findings that could only be sourced from a single unverified source; every claim
  above traces to a file this research directly read in this repository, or a two-source-corroborated web search.

## Metadata

**Confidence breakdown:**
- Showcase gap analysis: HIGH — every file read in full, cross-checked against CONTEXT.md's own scout notes with
  zero discrepancies found (the stale GENINFER-02 comment's exact location was independently re-located and
  confirmed).
- Concrete expected values: HIGH — every value copied verbatim from a passing, currently-green acceptance test in
  the tree, not derived or estimated.
- Both-legs gate mechanics / timing: HIGH for the mechanism (directly observed in 5 prior gate-evidence files in
  this repo); MEDIUM for the specific time estimate for Phase 18's own run (extrapolated from historical data, not
  yet measured for this exact test count).
- CI wiring: HIGH for what's missing and why (direct `ci.yml` read); MEDIUM for the specific recommended
  GitHub Action choice (WebSearch, not Context7 — no official docs API to verify against beyond the project's own
  README, which was itself the search result).
- 3.3.8 risk surface: HIGH for which constructs have prior both-legs evidence (traced to specific test classes and
  specific STATE.md carry-forward notes); the VALCLASS-01/02 risk assessment itself is a reasoned inference (never
  independently benchmarked on 3.3.8 by this research — that measurement IS Phase 18's own job).

**Research date:** 2026-09-04
**Valid until:** Effectively for the life of Phase 18's execution (a few days at most) — this research is entirely
a snapshot of THIS repository's own current state; if any Phase-18-adjacent file changes before planning/execution
(e.g. someone else edits `Main.scala` or `ci.yml`), re-verify the specific section affected rather than trusting
this snapshot verbatim.
