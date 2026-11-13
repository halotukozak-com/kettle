---
phase: 22-extensions-context-params-mirror-version-skew-policy
plan: 06
subsystem: infra
tags: [mrjar, multi-release-jar, JEP-238, DJAR-04, kettle-consumer, DerivedJarAssembler, TASTY-attribute, versioned-copy]

requires:
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "the real kettle-consumer DerivedJarAssembler (step 6 TastyAttributionPass.run / step 7 deterministic re-jar), DerivedJar result channels, ConsumerJarOracle.assertRoundTrips rung-3 harness"
  - phase: 22-extensions-context-params-mirror-version-skew-policy
    provides: "the parallel-plain-kotlinc-fixture pattern (coreFixture/dataEnumSealedFixture/extContextFixture/signedFixture) + the -PscalaTestVersion Scala-matrix wiring in kettle-testkit; SignedJarHygiene.stripSignature already preserves Multi-Release (22-05)"
provides:
  - "mrjarFixture source set (kettle.mrjar.Coupon, a deliberately plain class) + mrjarFixtureJar (single-release base) + mrjarFixtureMultiReleaseJar (real JEP 238 MRJAR) + mrjarFixtureElements consumable config"
  - "MultiReleaseJarSupport.kt in kettle-consumer/src/main -- patchVersionedCopies: replicates the base .tasty UUID onto every META-INF/versions/N/ class copy TastyAttributionPass's directory-relative-path walk cannot see"
  - "DerivedJarAssembler step 6.5: MultiReleaseJarSupport.patchVersionedCopies(work) right after TastyAttributionPass.run; DerivedJar.multiReleaseVersionedCopies surfaces the Report"
  - "MrjarFixtureHygieneTest (permanent CI guard) + MultiReleaseJarSupportTest (unit + e2e) + MultiReleaseJarAssemblerProofTest (rung-3, both legs)"
affects: [22-07, "phase-22 gate", "DJAR-04 requirement tick (22-07 only)"]

tech-stack:
  added: []
  patterns:
    - "Toy MRJAR built by a Gradle Jar task: two `from(zipTree(baseJar))` blocks -- base entries minus the stub manifest, plus an `include(\"kettle/mrjar/Coupon.class\").into(\"META-INF/versions/9\")` byte-for-byte duplicate -- with `manifest { attributes(\"Multi-Release\" to \"true\") }`"
    - "MRJAR versioned-copy TASTY patching as a post-attribution step: walk META-INF/versions, map <N>/<relpath>.class back to the base <relpath>.tasty, reuse TastyAttributionPass.uuidOf + CompanionClassWriter.addTastyAttributes (never re-parse/re-emit by hand), idempotent, no-op when no META-INF/versions/ entries exist"

key-files:
  created:
    - "kettle-testkit/src/mrjarFixture/kotlin/kettle/mrjar/Coupon.kt"
    - "kettle-testkit/src/test/kotlin/dev/kettle/testkit/MrjarFixtureHygieneTest.kt"
    - "kettle-consumer/src/main/kotlin/dev/kettle/consumer/MultiReleaseJarSupport.kt"
    - "kettle-consumer/src/test/kotlin/dev/kettle/consumer/MultiReleaseJarSupportTest.kt"
    - "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiReleaseJarAssemblerProofTest.kt"
  modified:
    - "kettle-testkit/build.gradle.kts"
    - "kettle-consumer/build.gradle.kts"
    - "kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt"

key-decisions:
  - "MRJAR OUTCOME: FULL patching (not a refusal). Every META-INF/versions/N/ class copy whose base sibling has a .tasty is patched with that SAME .tasty's 16-byte UUID; versioned entries and Multi-Release: true both survive assembly; a real Scala 3 consumer resolves and executes against the versioned copy (the one JDK 21 loads) on both matrix legs."
  - "The MRJAR fixture is a deliberately PLAIN class `class Coupon(val code: String) { fun codeLength(): Int }` -- NOT the `data class Coupon(val code: String)` the plan's Task 1 literal text showed. Rationale: the plan's own Task 2 read_first cites 22-RESEARCH.md Open Question 2 (\"keep the MRJAR fixture to a PLAIN class ... to bound this to the TASTY-attribute patch only\") and describes the fixture as \"a plain class with no synthesized methods\". `codeLength()` is an ordinary Kotlin method compiled to a plain JVM method in the raw kotlinc bytecode, so the Scala consumer calls it directly with NO runtime-backing forwarder needed on the versioned copy -- keeping step 6.5 genuinely scoped to the TASTY attribute alone."
  - "rung-3 executes `Coupon(\"SAVE10\").codeLength()` == 6 (not the plan's `Coupon(\"SAVE10\").code.length == 7`, which is arithmetically wrong for \"SAVE10\" (6 chars) AND would exercise the `.code` property accessor -- a runtime-backed member the versioned copy would lack under a TASTY-attribute-only step 6.5)."
  - "DerivedJar gained a new field `multiReleaseVersionedCopies: MultiReleaseJarSupport.Report` (default empty) rather than folding counts into the existing report/skipped shape -- a versioned-copy patch or skip is thus never silently dropped from what the caller observes."
  - "NO emitter-module visibility widening. TastyAttributionPass.uuidOf, CompanionClassWriter.addTastyAttributes, and KettleClassFileWriter.emptyClass are all already `public` on `object`s in dev.kettle.emitter.classfile; kettle-consumer already `implementation(project(\":kettle-tasty-emitter\"))`."

patterns-established:
  - "Toy JEP 238 multi-release jar as a Gradle Jar-task fixture, exposed as a consumable configuration for a downstream module's test task"

requirements-completed: []

duration: 40m
completed: 2026-09-05
---

# Phase 22 Plan 06: Multi-Release-Jar Hygiene Summary

**A toy JEP 238 multi-release dependency jar is now assembled into a working derived jar whose every
`META-INF/versions/N/` class copy carries the SAME TASTY UUID as its base counterpart -- proven by reading
real bytes -- with `Multi-Release: true` and every versioned entry preserved, and a real Scala 3 consumer
resolves and executes `Coupon("SAVE10").codeLength() == 6` against the versioned copy (the one JDK 21
actually loads) on both matrix legs.**

## MRJAR outcome: FULL patching

Not a refusal. `TastyAttributionPass.run` / `RuntimeBackingPass.run` match a `.tasty` to its sibling
`.class` by directory-relative path only, so a `META-INF/versions/9/kettle/mrjar/Coupon.class` is
structurally invisible to them (22-RESEARCH.md Finding 6, confirmed by direct code read). New
`kettle-consumer`-level step 6.5 (`MultiReleaseJarSupport.patchVersionedCopies`) closes that gap: after the
base attribution pass, it walks `META-INF/versions`, maps each `<N>/<relpath>.class` back to the base
`<relpath>.tasty`, and replicates that `.tasty`'s UUID onto the versioned copy via the exact primitives the
attribution pass itself uses (`TastyAttributionPass.uuidOf` + `CompanionClassWriter.addTastyAttributes`).

## Measured TASTY UUID bytes (base == versioned, both legs)

| Source | 16-byte UUID (signed decimal, as `ByteArray.toList()`) |
| --- | --- |
| `kettle/mrjar/Coupon.tasty` header (`uuidOf`) | `[0, 69, 81, 125, 22, 117, -12, -4, 0, 0, 0, 0, 0, 0, 0, 0]` |
| base `kettle/mrjar/Coupon.class` (final derived jar) | same 16 bytes appear verbatim |
| versioned `META-INF/versions/9/kettle/mrjar/Coupon.class` (final derived jar) | same 16 bytes appear verbatim |

Identical on the `MultiReleaseJarSupportTest` e2e run (default leg), the 3.3.8 rung-3 leg, and the 3.8.4
rung-3 leg -- the TASTY UUID is a deterministic function of pickled content, so this is expected and
confirmed, not coincidental.

`multiReleaseVersionedCopies` Report on the toy fixture, identical both legs:
`Report(patched=[.../META-INF/versions/9/kettle/mrjar/Coupon.class], alreadyAttributed=[], skippedNoBaseTasty=[])`.
`TastyAttributionPass.Report`: `patched=[Coupon.class]`, `runtimeBacking.backed=[Coupon.class]`,
`runtimeBacking.skipped=[]`, `mapperUnsupported=[]`, `frontEndDiagnostics=[]`.

## Both-legs rung-3 evidence (strictly sequential)

| Leg | XML timestamp | Tests | Executed value |
| --- | --- | --- | --- |
| `-PscalaTestVersion=3.3.8` | `2026-09-05T17:31:56.207Z` | 3/3, 0 failures/0 errors | `Coupon("SAVE10").codeLength()` = **6** (real scalac `-Werror` + real JVM; JDK 21 loads the `META-INF/versions/9/` copy) |
| `-PscalaTestVersion=3.8.4` | `2026-09-05T17:32:15.714Z` | 3/3, 0 failures/0 errors | same, = **6** |

Leg 3.3.8 finished fully before leg 3.8.4 started (`17:31:56Z` strictly precedes `17:32:15Z`); no daemon
overlap. No per-leg divergence -- same UUID, same executed value, same reports.

## Task commits

1. **Task 1: toy multi-release jar fixture (base + API-identical `META-INF/versions/9` copy)** -- `8c92d6c` (test)
2. **Task 2: `MultiReleaseJarSupport` -- patch every versioned copy with the base's TASTY UUID** -- RED (compile-failure: `MultiReleaseJarSupport` / `DerivedJar.multiReleaseVersionedCopies` absent) then GREEN `feat` (`MultiReleaseJarSupportTest` 6/6; `DerivedJarAssemblerTest` / `DeterministicAssemblyTest` zero regression). No REFACTOR step needed.
3. **Task 3: rung-3 proof -- the derived MRJAR resolves and executes on JDK 21, both legs** -- test

**Plan metadata:** _this commit_.

## Deviations from Plan

### Auto-fixed / adjusted

**1. [Rule 1 - Bug in plan fixture spec] MRJAR fixture is a plain class, not a `data class`; rung-3 asserts `codeLength() == 6`, not `code.length == 7`**
- **Found during:** Task 1 (design) / confirmed correct by Task 3.
- **Issue:** The plan's Task 1 step 1 literal showed `data class Coupon(val code: String)` and Task 3 behavior showed `Coupon("SAVE10").code.length` executing to `7`. But (a) `"SAVE10"` is 6 characters, so `== 7` is wrong; (b) `.code` on a data class exercises a Kettle runtime-backed property accessor, which the versioned copy would NOT carry under a TASTY-attribute-only step 6.5 -- so a real JDK 21 consumer (which loads the versioned copy) would hit `NoSuchMethodError`. The plan's OWN Task 2 read_first explicitly scopes this to "the TASTY attribute only, not runtime-backing replication -- the fixture is a plain class with no synthesized methods" (22-RESEARCH.md Open Question 2 recommends exactly a plain class).
- **Fix:** `class Coupon(val code: String) { fun codeLength(): Int = code.length }` -- a plain class; `codeLength()` compiles to an ordinary `public` JVM method present verbatim in the raw kotlinc bytecode, so the Scala consumer calls it directly with no forwarder. rung-3 asserts `Coupon("SAVE10").codeLength() == 6`.
- **Files:** `kettle-testkit/src/mrjarFixture/kotlin/kettle/mrjar/Coupon.kt`, `MultiReleaseJarAssemblerProofTest.kt`.
- **Committed in:** `8c92d6c` (fixture), Task 3 commit (proof).
- **Impact:** none on the plan's intent -- the base `Coupon.class` still gets full runtime backing (`runtimeBacking.backed=[Coupon.class]`), and the MRJAR-specific new logic (versioned-copy TASTY patching) is exercised and proven exactly as specified.

**2. [Note, not a deviation] `DerivedJar.multiReleaseVersionedCopies` new field**
- The plan left it to the executor's discretion whether to surface `mrjarReport` as a new field or fold it into the existing shape. Chose a new field (`multiReleaseVersionedCopies: MultiReleaseJarSupport.Report`, default empty) so a versioned-copy patch/skip is never silently dropped.

---

**Total deviations:** 1 adjusted (Rule 1 -- plan fixture spec was internally inconsistent and would have failed rung-3), scoped to the fixture + its own proof test. Production logic (`MultiReleaseJarSupport`, the step 6.5 wiring) delivered exactly as specified. **Zero `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` change; no emitter-module visibility widening.**

## Verification Results

- `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.MrjarFixtureHygieneTest"` -- 4/4 green.
- `./gradlew :kettle-consumer:test --tests "dev.kettle.consumer.MultiReleaseJarSupportTest" --tests "dev.kettle.consumer.DerivedJarAssemblerTest" --tests "dev.kettle.consumer.DeterministicAssemblyTest" --rerun` -- green (6 new + 8 + 4, zero regression -- the no-versioned-entries no-op guarantee).
- `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.MultiReleaseJarAssemblerProofTest" --rerun -PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4` -- 3/3 each, strictly sequential.
- `./gradlew :kettle-testkit:test :kettle-consumer:test --rerun` -- green in full (1m 2s).
- `./gradlew checkFrontendPurity checkModelPurity` -- green.
- Greps: `grep -c "Multi-Release" kettle-testkit/build.gradle.kts` = 3; `grep -c "versions/9"` across `kettle-testkit/build.gradle.kts` + `MrjarFixtureHygieneTest.kt` = 4+4; `grep -c "mrjarFixture" kettle-consumer/build.gradle.kts` = 7; `grep -c "META-INF/versions" MultiReleaseJarSupport.kt` = 7; `grep -c "uuidOf"` = 2; `grep -c "addTastyAttributes"` = 2; `grep -c "assertRoundTrips" MultiReleaseJarAssemblerProofTest.kt` = 1; `grep -c "versions/9"` = 4; `grep -c "Multi-Release"` = 5.
- `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'` -- EMPTY. `kettle-consumer/src/main` changed (in-scope for this plan: the assembler module).
- `git diff --exit-code -- .planning/REQUIREMENTS.md` -- clean (`requirements: []` -- DJAR-04 is ticked by 22-07 only).

## Next Phase Readiness

- DJAR-04's MRJAR half is done (full patching, not a refusal). Both halves (signed 22-05, MRJAR 22-06) are complete; 22-07 runs the both-legs phase gate and ticks EXTRACT-04 / DJAR-04 / CPARITY-04 / CPARITY-05.
- `SignedJarHygiene.stripSignature` already preserves `Multi-Release`, and `MultiReleaseJarSupport` is a no-op for a jar with no `META-INF/versions/` entries -- a jar that is both signed AND multi-release composes without conflict (not exercised by a fixture this plan, noted for 22-07 / future).
- No blockers.

## Self-Check: PASSED

- `kettle-testkit/src/mrjarFixture/kotlin/kettle/mrjar/Coupon.kt` -- FOUND
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/MrjarFixtureHygieneTest.kt` -- FOUND
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/MultiReleaseJarSupport.kt` -- FOUND
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/MultiReleaseJarSupportTest.kt` -- FOUND
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiReleaseJarAssemblerProofTest.kt` -- FOUND
- `22-06-SUMMARY.md` -- FOUND
- commits `8c92d6c` (Task 1), Task 2 RED+GREEN, Task 3 -- FOUND (see `git log`)

---
*Phase: 22-extensions-context-params-mirror-version-skew-policy*
*Completed: 2026-09-05*
