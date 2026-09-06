---
phase: 23-gradle-artifact-transform-delivery-caching
plan: 04
subsystem: build-verification
tags: [gradle, purity-gate, checkConsumerPurity, dependency-verification, verification-metadata, artifact-transform, deliver-03]

requires:
  - phase: 23-gradle-artifact-transform-delivery-caching (plan 01)
    provides: "KettleConsumerGradlePlugin (dev.kettle.consumer) + KettleDerivedJarTransform + KettleConsumerSampleProject nested-GradleRunner fixture (flatDir copy of the com.example:kettle-dataenum-fixture:1.0 jar)"
  - phase: 23-gradle-artifact-transform-delivery-caching (plan 02)
    provides: "ConsumerTransformAcceptanceTest — the compileScala-against-the-derived-jar pattern this plan's verification guard reuses"
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "kettle-consumer module (headless DerivedJarAssembler + ConsumerMain) whose org.gradle-free classpath this plan now enforces"
provides:
  - "checkConsumerPurity — a permanent automated gate on kettle-consumer/build.gradle.kts that fails the build if any of :kettle-consumer's four classpaths resolves an org.gradle-owned artifact (DELIVER-03), wired into :kettle-consumer:check"
  - "ConsumerTransformVerificationTest — a permanent regression guard proving a consumer build with dependency verification enabled, pinning ONLY the original fixture jar's SHA-256 and NOT trusting the com.example group, still compiles Scala 3 against the Kettle-transformed derived jar (23-RESEARCH.md Q5)"
affects: [23-05, phase-24]

tech-stack:
  added: []
  patterns:
    - "purity gate = four-classpath (compile/runtime/testCompile/testRuntime) artifact-filename substring scan, denylist keyed on the offending ecosystem's real jar names; identical shape to checkModelPurity / checkFrontendPurity"
    - "dependency-verification regression guard: write gradle/verification-metadata.xml into the nested GradleRunner project AFTER KettleConsumerSampleProject.write() returns; verify-metadata=true, verify-signatures=false, ONE <trust> rule with regex group=\"(?!com[.]example).*\" (Gradle uses String.matches full-match semantics), ONE pinned <sha256> for the original fixture jar"
    - "the derived jar (com.example:kettle-dataenum-fixture:1.0-kettle-derived.jar) is deliberately left OUTSIDE every trust rule — if a future Gradle starts verifying transform outputs the build fails 'not in verification-metadata.xml' and the test turns red"

key-files:
  created:
    - "kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformVerificationTest.kt"
  modified:
    - "kettle-consumer/build.gradle.kts"

key-decisions:
  - "checkConsumerPurity denylist = [gradle-api-, gradle-test-kit-, gradle-installation-beacon-, gradle-core-api-, gradle-base-services-]. The first three are CONFIRMED (measured 2026-09-06 via an --init-script probe) to match the real Gradle 9.6.1 API jar filenames on :kettle-gradle-plugin's own resolved testCompileClasspath: gradle-api-9.6.1.jar, gradle-test-kit-9.6.1.jar, gradle-installation-beacon-9.6.1.jar. The last two are defensive entries for a 'consumer depends on a published org.gradle:* module' shape that does not occur today."
  - "Dropped the plan's proposed literal \"org.gradle\" denylist entry — no Gradle artifact FILENAME contains that substring (the coordinate group is org.gradle, but the jar is named gradle-*.jar), so it would be a rule that can never fire — exactly the anti-pattern the plan's own <action> warns against."
  - "verification-metadata.xml trust rule uses a negative-lookahead regex on group (?!com[.]example).* rather than enumerating every resolved group (scala-lang, jetbrains.kotlin, dev.kettle, ow2.asm, ...). Gradle matches trust-rule regexes with String.matches() (full match), so the lookahead reliably excludes com.example while trusting everything else."
  - "The test asserts compileScala SUCCESS (not a resolve-only task) so the guard also proves the transform actually runs to completion under verification — TransformConsumer.scala uses Money.copy, a TASTY-only shape."

patterns-established:
  - "checkConsumerPurity joins checkModelPurity / checkFrontendPurity as the third v1.2 module-boundary tripwire; 23-05's both-legs gate runs all three"
  - "ConsumerTransformVerificationTest is a permanent guard; 23-05 runs it unmodified"

requirements-completed: []

duration: ~25min
completed: 2026-09-06
---

# Phase 23 Plan 04: DELIVER-03 checkConsumerPurity Gate + Dependency-Verification Regression Guard Summary

**`checkConsumerPurity` turns DELIVER-03's "the headless `kettle-consumer` pipeline has zero `org.gradle` dependencies" bar from true-by-inspection into a permanent automated gate (same four-classpath filename-scan idiom as `checkModelPurity`/`checkFrontendPurity`, denylist keyed on the real Gradle 9.6.1 API jar names), and `ConsumerTransformVerificationTest` turns 23-RESEARCH.md's Q5 measurement into a permanent regression guard: a consumer build with dependency verification enabled, pinning only the original fixture jar and not trusting `com.example`, still compiles Scala 3 against the Kettle-transformed derived jar — the transform output needs no verification-metadata entry of its own.**

## Performance

- **Duration:** ~25 min
- **Completed:** 2026-09-06
- **Tasks:** 2
- **Files modified:** 2 (1 build script, 1 test created; 0 production `src/main`)

## Accomplishments

### Task 1 — `checkConsumerPurity`

- New `checkConsumerPurity` task in `kettle-consumer/build.gradle.kts`, mirroring `checkModelPurity`'s exact shape: scans `compileClasspath` + `runtimeClasspath` + `testCompileClasspath` + `testRuntimeClasspath`, flat-maps to artifact filenames, filters against `forbiddenConsumerArtifacts`, throws `GradleException("DELIVER-03 violation: ...")` on any hit. Wired into `check` via `tasks.named("check") { dependsOn(checkConsumerPurity) }`.
- **Denylist substrings CONFIRMED against real Gradle API jar filenames** (the plan's Task-1 acceptance criterion). Method: an `--init-script` probe registered a throwaway task on `:kettle-gradle-plugin` (a genuinely `org.gradle`-dependent module via `java-gradle-plugin` + `gradleTestKit()`) that printed each of its four resolved classpaths' `*gradle*` filenames. Measured 2026-09-06 on Gradle 9.6.1:
  - `compileClasspath`: `gradle-api-9.6.1.jar`, `gradle-installation-beacon-9.6.1.jar`
  - `testCompileClasspath` / `testRuntimeClasspath`: the two above **plus** `gradle-test-kit-9.6.1.jar`
  - (`kotlin-gradle-plugin-annotations-2.4.0.jar` and `kotlin-gradle-plugin-api-2.4.0-gradle813.jar` also contain the string "gradle" but are `org.jetbrains.kotlin`-owned — the denylist substrings `gradle-api-` / `gradle-test-kit-` / `gradle-installation-beacon-` do not match them.)
- **Final denylist:** `listOf("gradle-api-", "gradle-test-kit-", "gradle-installation-beacon-", "gradle-core-api-", "gradle-base-services-")` — first three measured-real (the gate genuinely can fire), last two defensive for the published-`org.gradle:*`-module shape that does not occur on this project.
- `./gradlew :kettle-consumer:checkConsumerPurity --stacktrace` → **`BUILD SUCCESSFUL`**, 1 task executed. `:kettle-consumer` genuinely resolves zero `org.gradle` artifacts on all four classpaths.

### Task 2 — `ConsumerTransformVerificationTest`

- One new test class, one `@Test`. Steps: `KettleConsumerSampleProject.write(projectDir)` → compute the real SHA-256 of `projectDir/libs/kettle-dataenum-fixture-1.0.jar` (`MessageDigest.getInstance("SHA-256")` over the file bytes) → write `projectDir/gradle/verification-metadata.xml` → `GradleRunner ... withArguments("compileScala", "--stacktrace").build()` → assert `:compileScala` `SUCCESS`.
- **The verification-metadata XML shape that worked** (schema `dependency-verification-1.3.xsd`):
  ```xml
  <?xml version="1.0" encoding="UTF-8"?>
  <verification-metadata xmlns="https://schema.gradle.org/dependency-verification" ...>
     <configuration>
        <verify-metadata>true</verify-metadata>
        <verify-signatures>false</verify-signatures>
        <trusted-artifacts>
           <trust group="(?!com[.]example).*" regex="true" reason="pin only the original fixture jar; trust every other coordinate"/>
        </trusted-artifacts>
     </configuration>
     <components>
        <component group="com.example" name="kettle-dataenum-fixture" version="1.0">
           <artifact name="kettle-dataenum-fixture-1.0.jar">
              <sha256 value="<computed>" origin="computed by ConsumerTransformVerificationTest over the original fixture jar bytes"/>
           </artifact>
        </component>
     </components>
  </verification-metadata>
  ```
- **The absence is the point:** the generated XML contains no `kettle-derived` substring (asserted in-test), and the `com.example` group is deliberately left un-trusted. The transform's output is `com.example:kettle-dataenum-fixture:1.0` named `kettle-dataenum-fixture-1.0-kettle-derived.jar` — if a future Gradle version started subjecting it to verification, the build would fail `not in verification-metadata.xml` and this test would turn red.
- **Mutation-verified** (recorded, not committed): replacing the pinned SHA-256 with an all-zeros bogus value makes the build fail with `Dependency verification failed for configuration ':compileClasspath' / One artifact failed verification: kettle-dataenum-fixture-1.0.jar (com.example:kettle-dataenum-fixture:1.0) from repository flatDir` — proving (a) dependency verification is genuinely active on the flatDir fixture, (b) the pinned checksum is actually exercised, and (c) **only the ORIGINAL artifact is ever named** — the derived jar never appears in the failure list, verified as `Cannot fingerprint input file property 'inputArtifactDependencies'` (verification fires as the transform reads its `@InputArtifact`, strictly before it writes any output).
- `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransformVerificationTest*" --rerun-tasks` → **`BUILD SUCCESSFUL in 33s`**, `PASSED`.

## Observed facts (per `<output>` request)

- **Confirmed real Gradle-API denylist substrings** (Gradle 9.6.1): `gradle-api-` (→ `gradle-api-9.6.1.jar`), `gradle-test-kit-` (→ `gradle-test-kit-9.6.1.jar`), `gradle-installation-beacon-` (→ `gradle-installation-beacon-9.6.1.jar`). All three measured on `:kettle-gradle-plugin`'s own resolved classpaths.
- **verification-metadata XML that worked:** `verify-metadata=true`, `verify-signatures=false`, one `<trust group="(?!com[.]example).*" regex="true"/>`, one `<sha256>` on `kettle-dataenum-fixture-1.0.jar`. Gradle applies trust-rule regexes with full-match (`String.matches`) semantics, so the negative lookahead reliably keeps `com.example` un-trusted.
- **flatDir IS subject to dependency verification** — the mutation check failed on `... from repository flatDir`, so this is not a false-negative "verification silently skipped flatDir" situation.
- **compileScala outcome:** `SUCCESS` (the transform ran under verification and produced the TASTY-carrying derived jar; `Money.copy` typechecked).

## Task Commits

1. **Task 1: `checkConsumerPurity` — no org.gradle dependency, ever (DELIVER-03)** — `10584be` (feat)
2. **Task 2: `ConsumerTransformVerificationTest` — dependency-verification regression guard** — `c39a710` (test)

**Plan metadata:** _this commit_ (docs)

## Files Created/Modified

- `kettle-consumer/build.gradle.kts` — **modified**: added `forbiddenConsumerArtifacts` + `checkConsumerPurity` task + `check` wiring (55 lines, a build script — NOT `src/main`).
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformVerificationTest.kt` — **created**: the dependency-verification regression guard (99 lines).

## Decisions Made

See frontmatter `key-decisions`. In short: (1) denylist = three measured-real Gradle API substrings + two defensive; (2) dropped the plan's `"org.gradle"` entry as a never-firing rule; (3) negative-lookahead regex trust rule instead of enumerating groups; (4) assert `compileScala` SUCCESS so the guard also exercises the transform end-to-end.

## Deviations from Plan

**1. [Rule 1 - Bug] Dropped the plan's proposed `"org.gradle"` denylist substring.**
- **Found during:** Task 1.
- **Issue:** The plan's `<action>` proposed `forbiddenConsumerArtifacts = listOf("gradle-api-", "gradle-core-api-", "gradle-base-services-", "org.gradle")`. No Gradle artifact *filename* contains the substring `org.gradle` (the Maven group is `org.gradle`, but the jars are named `gradle-*.jar`) — so that entry is a rule that can never match anything, which the plan's own `<action>` explicitly calls out as "not a real gate".
- **Fix:** Replaced `"org.gradle"` with the two measured-real substrings `"gradle-test-kit-"` and `"gradle-installation-beacon-"` (and kept `"gradle-api-"`), plus retained `"gradle-core-api-"` / `"gradle-base-services-"` as documented-defensive.
- **Files modified:** `kettle-consumer/build.gradle.kts`.
- **Commit:** `10584be`.

**2. [Rule 3 - Blocking] verification-metadata trust rule: negative-lookahead regex, not "verify everything".**
- **Found during:** Task 2.
- **Issue:** 23-RESEARCH.md's Q5 measurement used an *empty* `<components/>` "trust nothing" list — which is why that build *failed* (that was the point: to observe which artifacts appear). A regression guard needs the build to *succeed*, but the nested project resolves scala3-compiler/library, the plugin's transform tool classpath (kettle-consumer + kettle-metadata-frontend + kettle-mapper + kettle-tasty-emitter + asm + kotlin-metadata-jvm + ...), kotlin-stdlib, etc. — all of which would need entries or trust rules.
- **Fix:** A single `<trust group="(?!com[.]example).*" regex="true"/>` rule trusts every group except `com.example`, plus one pinned `<sha256>` for the original fixture jar. This keeps the fixture AND the derived jar (both `com.example`) outside every trust rule, so the derived jar's non-appearance in any failure is a real signal.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformVerificationTest.kt`.
- **Commit:** `c39a710`.

Both deviations are test/build-script scope, zero `src/main` impact.

## Issues Encountered

None beyond the two deviations above. Both tasks compiled and passed on the first real run.

## Production-Code Boundary

`git status --porcelain` on `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` `src/main` — **EMPTY** throughout (verified before both commits). `kettle-consumer/src/main` also **untouched** — the only `kettle-consumer` change is to its `build.gradle.kts` build script (explicitly in-scope per the plan and the phase's production-code-boundary note). No exception was taken this phase.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- DELIVER-03's "no `org.gradle` dependency" bar is now an automated, permanent gate (`checkConsumerPurity`), joining `checkModelPurity` / `checkFrontendPurity` as the third v1.2 module-boundary tripwire.
- 23-RESEARCH.md's Q5 finding (dependency verification is unaffected by the Kettle transform) is now a permanent, automated regression guard.
- `.planning/REQUIREMENTS.md` is deliberately **not** ticked (`requirements: []` — DELIVER-01/02/03 tick only in 23-05).
- 23-05 (the both-legs phase gate + `23-GATE-EVIDENCE.md` + the DELIVER-01/02/03 ticks) runs `checkConsumerPurity` and `ConsumerTransformVerificationTest` unmodified, and must run strictly after this plan (concurrent nested-`GradleRunner` hazard).

---
*Phase: 23-gradle-artifact-transform-delivery-caching*
*Completed: 2026-09-06*

## Self-Check: PASSED

- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformVerificationTest.kt` exists on disk; `kettle-consumer/build.gradle.kts` carries `checkConsumerPurity`; `23-04-SUMMARY.md` exists.
- Commits `10584be` (Task 1) and `c39a710` (Task 2) present in `git log`.
- `./gradlew :kettle-consumer:checkConsumerPurity` — GREEN.
- `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransformVerificationTest*" --rerun-tasks` — GREEN.
- `git status --porcelain` on `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` / `kettle-consumer` `src/main` — EMPTY.
- `.planning/REQUIREMENTS.md` untouched (`requirements: []`).
