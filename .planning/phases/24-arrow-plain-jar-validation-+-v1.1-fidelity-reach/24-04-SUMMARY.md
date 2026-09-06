---
phase: 24-arrow-plain-jar-validation-+-v1.1-fidelity-reach
plan: 04
subsystem: testing
tags: [version-skew, kotlin-metadata, kotlinc-1.9.25, k2jvmcompiler, javaexec, derived-jar, scalac, ycheck, readLenient, cvalid-02]

# Dependency graph
requires:
  - phase: 24-01
    provides: "MetadataTypeMapper.classifierRef dot-vs-$ fix (unblocks the nested sealed Node.A/Node.B subclasses); -Ycheck:all measured clean on both legs"
  - phase: 24-02
    provides: "ConsumerJarOracle multi-jar path + the real DerivedJarAssembler-over-a-real-published-jar precedent; the ArrowConsumerProofTest rung-3 shape this test mirrors"
  - phase: 21
    provides: "the real production kettle-consumer DerivedJarAssembler this plan drives over two genuinely-different-kotlinc-major jars"
provides:
  - "skewFixture source set (kettle.skew.*) + skewFixtureJar (pinned KGP kotlinc 2.4.0, @Metadata mv=[2,4,0])"
  - "kotlin19Compiler / kotlin19Stdlib resolvable configurations + skewFixtureKt19Classes JavaExec(org.jetbrains.kotlin.cli.jvm.K2JVMCompiler @ 1.9.25) + skewFixtureKt19Jar (@Metadata mv=[1,9,0]) -- a REAL second kotlinc, no KGP, no kctfork single-version pin"
  - "SkewFixtureHygieneTest -- both jars plain/unsigned/single-release, no dev.kettle, and the two Pair2 @Metadata mv arrays genuinely differ ([2,4,0] vs [1,9,0])"
  - "VersionSkewConsumerProofTest -- both kotlinc-major jars through the real DerivedJarAssembler, CONSUMED CORRECTLY (0 diagnostics / 0 skips) on both matrix legs, executing 2|2|7|A3|By, -Ycheck:all green on the kt19 (mv=[1,9,0]) generated TASTY on both legs"
  - "a measured CVALID-02 outcome: readLenient holds across a REAL metadata-format delta (1.9 vs 2.4), not only Phase 19's synthetic -Xmetadata-version patch"
affects: [24-05-fidelity-reach-batch-1, 24-06-fidelity-reach-batch-2, 24-07-closing-gate]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A second REAL kotlinc as a Gradle JavaExec on org.jetbrains.kotlin.cli.jvm.K2JVMCompiler inside kotlin-compiler-embeddable-<v>.jar -- zero KGP/Gradle-compat surface, independent of kctfork's single-version pin, CLI entry point stable across every Kotlin version. -no-stdlib + an explicit matching-version stdlib jar on -classpath, an explicit timeout, deleteRecursively()+mkdirs() the out dir in doFirst."
    - "One fixture SourceSet, two jars: the ordinary KGP Jar task for the pinned major + a JavaExec(K2JVMCompiler) + a plain Jar(from classesDir) for the second major -- both fed to tasks.test as separate -D system properties."

key-files:
  created:
    - kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewSurface.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "Used the REAL kotlinc 1.9.25 route (K2JVMCompiler JavaExec) -- 1.9.25 confirmed HTTP 200 on Maven Central; kotlin-compiler-embeddable + kotlin-stdlib 1.9.25 downloaded cleanly. The synthetic -Xmetadata-version / ASM mv-patch fallback (Phase 19 MetadataVersionGroundTruthTest, permanent, re-run green) was NOT needed and is NOT silently substituted -- asserted explicitly by a dedicated @Test."
  - "Node.A / Node.B made nested `data class`es (not plain nested classes) so the sealed match uses proven pattern extraction (`case Node.A(v)`). A plain nested-class `val` accessor mismatches (`Node$A.n()` in the generated TASTY vs kotlinc's real `getN()` at runtime) -- a genuine CPARITY-06 fidelity-reach gap for nested-class property accessors, but it is orthogonal to metadata-version skew (identical failure on BOTH majors) and is not this plan's (CVALID-02's) concern. Recorded for 24-05/24-06."
  - "kt24 mv measured [2,4,0] (exactly the reader ceiling), not [2,2,0] -- 24-RESEARCH.md's [2,2,0] figure was for Arrow 2.2.3's own older build toolchain, not a fresh kotlinc-2.4.0 compile. Both mv <= [2,4,0] -> readLenient reads both cleanly, zero module-level version diagnostic."
  - "Per-jar outcome asserted as CONSUMED CORRECTLY *or* CLEANLY SKIPPED-WITH-DIAGNOSTIC (located + Java-interop fallback). Both jars hit outcome (a) -- 0 diagnostics, 0 skips, real execution -- on both legs."

patterns-established:
  - "Version-skew evidence = the SAME source compiled by two genuinely different kotlinc majors, both jars through the real DerivedJarAssembler, both asserted consumed-or-cleanly-skipped, -Ycheck on >= 1 leg."

requirements-completed: []

# Metrics
duration: ~40min
completed: 2026-09-06
---

# Phase 24 Plan 04: CVALID-02 Version-Skew Slice — a Real kotlinc 1.9.25 Fixture, Both Legs Summary

**The same small `kettle.skew.*` library compiled to a jar TWICE — by the pinned Kotlin Gradle Plugin kotlinc 2.4.0 (`@Metadata mv=[2,4,0]`) and by a genuinely different REAL kotlinc, 1.9.25, invoked as `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` via a Gradle `JavaExec` (`mv=[1,9,0]`) — is derived through the real `kettle-consumer` `DerivedJarAssembler` with zero front-end diagnostics and zero runtime-backing skips, and a real Scala 3 consumer of a data class, an enum, a generic-with-variance class, and a nested sealed hierarchy compiles `-Werror` and EXECUTES `2|2|7|A3|By` on Scala 3.3.8 AND 3.8.4, with `-Ycheck:all` green on the kotlinc-1.9.25 TASTY on both legs. `readLenient` holds across a real metadata-format delta, not only Phase 19's synthetic `mv`-patch.**

## Performance

- **Duration:** ~40 min
- **Completed:** 2026-09-06
- **Tasks:** 2 (both `type="auto"`)
- **Files:** 4 (3 created, 1 modified — all `kettle-testkit`, no production `src/main` touched)

## Accomplishments

### Task 1 — `skewFixture` built by BOTH kotlinc majors (`2481220`)

- **`kettle/skew/SkewSurface.kt`** — a `data class Pair2(val a: Int, val b: String)`, an `enum class Season { WINTER, SPRING, SUMMER, FALL }`, a `class Box<out T>(val value: T)`, and a `sealed interface Node { data class A(val n: Int) : Node ; data class B(val s: String) : Node }`. Small on purpose so a proto-shape delta between majors would surface.
- **`skewFixture` source set + `skewFixtureJar`** (ordinary KGP, pinned kotlinc 2.4.0) + `skewFixtureElements` + `"skewFixtureImplementation"(kotlin("stdlib"))` — mirrors `coreFixture`.
- **`kotlin19Compiler`** (resolvable) → `org.jetbrains.kotlin:kotlin-compiler-embeddable:1.9.25`; **`kotlin19Stdlib`** (resolvable, non-transitive) → `org.jetbrains.kotlin:kotlin-stdlib:1.9.25`. Both resolved from Maven Central (1.9.25 confirmed HTTP 200), never built.
- **`skewFixtureKt19Classes`** — a `JavaExec` running `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` (classpath = `kotlin19Compiler`), 180s `timeout`, `doFirst { deleteRecursively(); mkdirs() }` on the out dir. Verbatim args:
  ```
  -d <buildDir>/skew-kt19/classes
  -no-stdlib
  -classpath <kotlin-stdlib-1.9.25.jar>
  -jvm-target 1.8
  -language-version 1.9
  -api-version 1.9
  kettle-testkit/src/skewFixture/kotlin
  ```
- **`skewFixtureKt19Jar`** — a plain `Jar` zipping the kotlinc-1.9.25 output → `*-skew-fixture-kt19.jar` + `skewFixtureKt19Elements`.
- Both jars injected into `tasks.test` as `-Dkettle.skewFixture.kt24.jar` / `-Dkettle.skewFixture.kt19.jar`.
- **`SkewFixtureHygieneTest`** (4 `@Test`): both jars carry `kettle/skew/Pair2.class` + `Season`/`Box`/`Node`/`Node$A`/`Node$B`, no `dev/kettle`, no `TASTY` bytes, unsigned, single-release; and — read straight off the ASM `@Metadata` annotation node — **the two `Pair2` `mv` arrays genuinely differ**.

### Task 2 — `VersionSkewConsumerProofTest`, both jars, both legs (`8f23ee8`)

- For EACH jar (`kt24`, `kt19`): `DerivedJarAssembler.assemble(plainJar = <jar>, classpath = [kotlin-stdlib], workRoot, outJar)`, then asserts one of two outcomes (recording which):
  - **(a) CONSUMED CORRECTLY** — zero non-`<module>` front-end diagnostics, zero runtime-backing skips, and `assertRoundTrips` compiles `-Werror` and executes a concrete value; OR
  - **(b) CLEANLY SKIPPED-WITH-DIAGNOSTIC** — every diagnostic located (`KSourceLocation.fileName` names a real file) + a Java-interop fallback (the un-derived plain jar still carries the class), no crash.
- **Both jars hit outcome (a) on both legs.** The Scala consumer:
  ```scala
  val p = Pair2(1, "x").copy(a = 2)                 // data class apply + copy
  val s: Season = Season.valueOf("SUMMER")          // enum valueOf + ordinal
  val b = new Box[Int](7)                           // generic-with-variance class
  n match { case Node.A(v) => "A"+v; case Node.B(v) => "B"+v }   // nested sealed, exhaustive, no fallback
  ```
- `-Ycheck:all` (the flag `24-01` measured clean on both legs) added to the `kt19` consumer compile in a dedicated `@Test` — **green on both legs**.
- A dedicated `@Test` asserts the real 1.9.25 route was used (`kt19` `Pair2` mv == `[1,9,0]`, `kt24` mv major == 2) — the synthetic `-Xmetadata-version` fallback was not needed / not silently substituted.

## Measured results (both legs, verbatim from the test output)

| Jar | kotlinc | `Pair2` `@Metadata mv` | module-level `readLenient` diagnostics | other front-end diagnostics | runtime-backing skips | Outcome | Executed value (3.3.8 / 3.8.4) |
|---|---|---|---|---|---|---|---|
| `kt24` | pinned KGP 2.4.0 | `[2, 4, 0]` | `[]` | `[]` | `[]` | **(a) CONSUMED CORRECTLY** | `2\|2\|7\|A3\|By` / `2\|2\|7\|A3\|By` |
| `kt19` | real K2JVMCompiler 1.9.25 | `[1, 9, 0]` | `[]` | `[]` | `[]` | **(a) CONSUMED CORRECTLY** | `2\|2\|7\|A3\|By` / `2\|2\|7\|A3\|By` |

`-Ycheck:all` on the `kt19` (`mv=[1,9,0]`) generated TASTY: **PASSED on Scala 3.3.8 AND 3.8.4.**

Both `mv` arrays sit at or below the pinned reader ceiling `[2,4,0]` → `readLenient` reads both cleanly, **zero module-level version-skew diagnostic** for either. "Two genuinely different kotlinc majors" (1.9 vs 2.4) is satisfied by real compilers.

## Real vs. synthetic route

The **real** `K2JVMCompiler` 1.9.25 `JavaExec` route worked on the first attempt — `kotlin-compiler-embeddable:1.9.25` + `kotlin-stdlib:1.9.25` resolved from Maven Central, the compile produced a genuine `mv=[1,9,0]` jar. **The synthetic fallback was NOT used.** Phase 19's `-Xmetadata-version` / ASM `mv`-patch technique remains the permanent, documented alternative in `kettle-metadata-frontend` (`MetadataVersionGroundTruthTest`, re-run green this plan: `./gradlew :kettle-metadata-frontend:test --tests "*MetadataVersionGroundTruthTest*"` — BUILD SUCCESSFUL).

## Decisions Made

- **Real kotlinc 1.9.25 route**, per 24-RESEARCH.md §3 — a genuine metadata-format delta, not a simulated one.
- **`Node.A` / `Node.B` as nested `data class`es** so the sealed match uses proven pattern extraction (`case Node.A(v)`), keeping this plan's executing test inside already-validated construct territory. See Deviation 1.
- **Per-jar outcome branch** (consumed-correctly OR cleanly-skipped-with-diagnostic) exactly per 24-CONTEXT.md — either ticks CVALID-02, and a skip must be located + carry a Java-interop fallback.

## Deviations from Plan

### 1. [Rule 1 - Bug, worked around within scope] Plain nested-class `val` accessor mismatch

- **Found during:** Task 2, first `VersionSkewConsumerProofTest` run.
- **Issue:** With the plan's literal fixture shape (`sealed interface Node { class A(val n: Int) : Node ; class B(val s: String) : Node }`) and a consumer doing `case a: Node.A => a.n`, the `-Werror` + `-Ycheck:all` compile **succeeded on both legs**, but real JVM execution threw `NoSuchMethodError: 'int kettle.skew.Node$A.n()'` — **identically on BOTH the kt24 and the kt19 jar**. Kettle's generated TASTY exposes the nested-class property as a Scala-style bare accessor `Node$A.n()`, but kotlinc (either major) emits `getN()`. Top-level plain-class accessors (`Box.value` → `getValue()`) and data-class components (`Pair2.a`) both work — the gap is specific to a **plain nested class's** property accessor and no prior fixture exercised it.
- **Fix (within this plan's scope):** made `Node.A`/`Node.B` nested `data class`es and switched the consumer to `case Node.A(v)` pattern extraction — the exact idiom `DataEnumSealedProofTest` proves for top-level sealed subclasses, now for nested ones. Green on both legs.
- **Why not a front-end fix here:** the mismatch is **orthogonal to the metadata-version skew this plan (CVALID-02) proves** — it fails identically on both kotlinc majors, so it does not affect the skew comparison at all. It is a **CPARITY-06 fidelity-reach concern** (nested-class member fidelity), owned by 24-05/24-06 (24-06 explicitly owns inner classes and the untested nested-class paths). Fixing it here would duplicate that scope.
- **Files modified:** `kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewSurface.kt`, `.../consumer/VersionSkewConsumerProofTest.kt`
- **Verification:** both skew tests green on 3.3.8 AND 3.8.4; production `src/main` byte-unchanged.
- **Committed in:** `8f23ee8`

### 2. [informational] `kt24` `mv` is `[2,4,0]`, not `[2,2,0]`

24-RESEARCH.md's interface block predicted `mv=[2,2,0]` for the pinned-2.4.0 build; the measured value is `[2,4,0]`. The `[2,2,0]` figure was Arrow 2.2.3's own artifact (built with an older toolchain), not a fresh kotlinc-2.4.0 compile. No impact — both `mv` majors are `<= 2` (the `[2,4,0]` reader ceiling), and the two arrays still genuinely differ (`[2,4,0]` vs `[1,9,0]`), which is all the "two different kotlinc majors" proof needs.

---

**Total deviations:** 2 (1 bug worked around within scope + surfaced for 24-05/24-06, 1 informational)
**Impact on plan:** None on CVALID-02's own bar — every rung-3 assertion executes a real value on both legs, `-Ycheck:all` green on the 1.9.25 TASTY on both legs, both `mv` arrays genuinely different. The nested-plain-class accessor gap is a real, honestly-recorded finding handed to the fidelity-reach plans.

## Issues Encountered

The `NoSuchMethodError` (Deviation 1) cost one debug cycle — resolved by matching `DataEnumSealedProofTest`'s established nested-data-class + pattern-extraction idiom. No unresolved blockers.

## User Setup Required

None — no external service configuration required. (The `skewFixtureKt19Classes` `JavaExec` downloads `kotlin-compiler-embeddable:1.9.25` + `kotlin-stdlib:1.9.25` from Maven Central on first run; cached thereafter.)

## Next Phase Readiness

- **CVALID-02's evidence is complete** for 24-07 to tick: a real two-kotlinc-major skew, both jars derived clean and consumed-and-executed on both legs, `-Ycheck:all` green on the 1.9.25 TASTY on both legs. The synthetic fallback is documented-not-used.
- **Handed to 24-05/24-06:** a plain **nested-class** `val` property accessor is exposed in the generated TASTY as `Owner$Nested.name()` but kotlinc emits `getName()` — `-Werror` + `-Ycheck:all` clean, fails only at execution. Reproduce with a non-`data` nested class; the fix belongs in `kettle-metadata-frontend/src/main` (the nested-class member-extraction path 24-06 owns).
- `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`/`kettle-metadata-frontend` `src/main` byte-unchanged (`git status --porcelain` empty on all five trees, checked before every commit).
- `.planning/REQUIREMENTS.md` untouched (`git diff --exit-code` clean), per this plan's `requirements: []`.
- No blockers for 24-05.

## Self-Check: PASSED

- `kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewSurface.kt` — FOUND
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt` — FOUND
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt` — FOUND
- `kettle-testkit/build.gradle.kts` — MODIFIED
- commit `2481220` — FOUND; commit `8f23ee8` — FOUND

---
*Phase: 24-arrow-plain-jar-validation-+-v1.1-fidelity-reach*
*Completed: 2026-09-06*
