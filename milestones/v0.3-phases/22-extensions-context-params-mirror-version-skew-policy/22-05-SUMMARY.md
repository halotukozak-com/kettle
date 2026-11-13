---
phase: 22-extensions-context-params-mirror-version-skew-policy
plan: 05
subsystem: infra
tags: [jarsigner, keytool, signed-jar, DJAR-04, kettle-consumer, DerivedJarAssembler, manifest, java.util.jar]

requires:
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "the real kettle-consumer DerivedJarAssembler (step-2 copy-first explode), DerivedJar.frontEndDiagnostics/mapperUnsupported channels, ConsumerJarOracle.assertRoundTrips rung-3 harness"
  - phase: 22-extensions-context-params-mirror-version-skew-policy
    provides: "the parallel-plain-kotlinc-fixture pattern (coreFixture/dataEnumSealedFixture/extContextFixture) + the -PscalaTestVersion Scala-matrix wiring in kettle-testkit"
provides:
  - "signedFixture source set (kettle.signed.Ticket) + signedFixtureJar (UNSIGNED base) + signedFixtureSignedJar (real jarsigner-signed copy) + signedFixtureSignedElements consumable config"
  - "SignedJarHygiene.kt in kettle-consumer/src/main -- isSignatureFile + stripSignature (pure, in-memory), DJAR-04's signed-jar half"
  - "DerivedJarAssembler step-2 signed-jar routing: strip signature files + regenerate MANIFEST.MF ONLY when the input jar is genuinely signed; byte-for-byte no-op otherwise"
  - "SignedFixtureHygieneTest (permanent CI regression guard) + SignedJarHygieneTest (unit) + SignedJarAssemblerProofTest (rung-3, both legs)"
affects: [22-06, 22-07, "phase-22 gate", "DJAR-04 requirement tick (22-07 only)"]

tech-stack:
  added: []
  patterns:
    - "Gradle Exec task chain invoking ${java.home}/bin/keytool + ${java.home}/bin/jarsigner to produce a byte-authentic signed fixture jar (no hand-constructed signature bytes)"
    - "Signed-jar hygiene as a conditional no-op: detect signedness once (any META-INF/*.SF|.RSA|.DSA|.EC entry), and only then diverge from the verbatim copy loop"
    - "java.util.jar.Manifest round-trip for attribute-level regeneration (drop *-Digest + Sealed, preserve Multi-Release -- Pitfall 5)"

key-files:
  created:
    - "kettle-testkit/src/signedFixture/kotlin/kettle/signed/Ticket.kt"
    - "kettle-testkit/src/test/kotlin/dev/kettle/testkit/SignedFixtureHygieneTest.kt"
    - "kettle-consumer/src/main/kotlin/dev/kettle/consumer/SignedJarHygiene.kt"
    - "kettle-consumer/src/test/kotlin/dev/kettle/consumer/SignedJarHygieneTest.kt"
    - "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/SignedJarAssemblerProofTest.kt"
  modified:
    - "kettle-testkit/build.gradle.kts"
    - "kettle-consumer/build.gradle.kts"
    - "kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt"

key-decisions:
  - "Fixture generated via the Gradle-task route (generateSigningKeystore -> signedFixtureSignedJar, both Exec tasks), NOT the @BeforeAll fallback -- external-process spawning from the Gradle build worked without issue"
  - "Signature stripping + manifest regeneration activates ONLY when the input jar is genuinely signed; an unsigned jar keeps the verbatim Files.copy path, so its derived-jar output is byte-for-byte unchanged (dataEnumSealedFixture derived-jar SHA-256 still 13fa6cb6...3acabcf, == 21-03-SUMMARY)"
  - "SignedJarHygiene is pure (no Files/ZipFile I/O) so SignedJarHygieneTest exercises it against in-memory byte arrays; the real signed jar is proven end-to-end in kettle-testkit (SignedJarAssemblerProofTest), not kettle-consumer"
  - "isSignatureFile is case-sensitive on the extension and only matches entries DIRECTLY under META-INF/ (no nested path), matching jarsigner's own uppercased output"

patterns-established:
  - "Gradle Exec task producing a real jarsigner-signed fixture jar, exposed as a consumable configuration for a downstream module's test task"

requirements-completed: []

duration: 40m
completed: 2026-09-05
---

# Phase 22 Plan 05: Signed-Jar Hygiene Summary

**A real `jarsigner`-produced self-signed dependency jar is now assembled into a working derived jar -- `META-INF/KETTLE-T.SF` + `META-INF/KETTLE-T.RSA` stripped, `META-INF/MANIFEST.MF` regenerated with per-entry `SHA-384-Digest` and any `Sealed:` removed (Multi-Release preserved) -- and it resolves and executes `Ticket(1, "gold").label.length == 4` on both Scala 3 matrix legs, with zero behavioural change to assembling an ordinary unsigned jar.**

## Performance

- **Duration:** ~40 min
- **Started:** 2026-09-05T19:08:00Z
- **Completed:** 2026-09-05T19:20:00Z
- **Tasks:** 3
- **Files modified:** 8 (2 build scripts, 1 production, 5 new source/test files)

## Accomplishments

- **New `signedFixture` source set** (`kettle.signed.Ticket`, a plain data class), fifth parallel plain-kotlinc fixture. `signedFixtureJar` produces the UNSIGNED base jar exactly like every other fixture.
- **`generateSigningKeystore` + `signedFixtureSignedJar` Gradle `Exec` tasks** invoke the JDK's own `${java.home}/bin/keytool` (throwaway self-signed RSA-2048 keystore, all values as flags, regenerated each run, never committed) and `${java.home}/bin/jarsigner` (against a COPY of the unsigned jar, never signing the Jar task's output in place). `signedFixtureSignedElements` consumable configuration exposes the signed jar; `kettle-consumer/build.gradle.kts` gained a matching `signedFixture` resolvable configuration + `-Dkettle.signedFixture.signedJar.jar` injection.
- **`SignedJarHygiene.kt`** (`kettle-consumer/src/main`, DJAR-04's signed-jar half) — two pure functions:
  - `isSignatureFile(entryName)` — true for `META-INF/<ALIAS>.SF|.RSA|.DSA|.EC` directly under `META-INF/`, any alias, case-sensitive extension; false for `META-INF/MANIFEST.MF`, non-`META-INF` entries, nested paths, lowercase look-alikes.
  - `stripSignature(manifestBytes)` — `java.util.jar.Manifest` round-trip: main + per-entry sections keep every attribute EXCEPT `*-Digest`-suffixed ones and `Sealed:`; `Manifest-Version` synthesized if absent; **`Multi-Release` explicitly preserved (Pitfall 5)**; a per-entry section left with zero attributes is dropped entirely.
- **`DerivedJarAssembler` step 2** now detects signedness once (`entries.any { SignedJarHygiene.isSignatureFile(it.name) }`) and, only if signed, skips signature-file entries and runs `stripSignature` on `META-INF/MANIFEST.MF`. For an unsigned jar the loop is the verbatim `Files.copy` path as before — the COPY-FIRST / never-mutate-the-resolved-artifact guarantee is intact (the original `plainJar` is only ever read via `ZipFile`).
- **Three test classes**, all green: `SignedFixtureHygieneTest` (permanent), `SignedJarHygieneTest` (6 unit tests), `SignedJarAssemblerProofTest` (3 rung-3 tests, both legs).

## Measured Facts (not assumed)

| Fact | Measured value |
| --- | --- |
| Signature-file alias name `jarsigner` produced (alias `kettle-test`) | `META-INF/KETTLE-T.SF` |
| Signature block name | `META-INF/KETTLE-T.RSA` |
| Per-entry digest attribute `jarsigner` wrote into the manifest | `SHA-384-Digest` (JDK 21 `jarsigner` default, **not** SHA-256) |
| Fixture-generation route used | **Gradle `Exec` task chain** (`generateSigningKeystore` -> `signedFixtureSignedJar`); the `@BeforeAll` fallback the plan permits was NOT needed — external-process spawning from the Gradle build worked first try |
| Derived-jar entries after assembling the signed fixture (Scala 3.8.4 leg) | `[META-INF/MANIFEST.MF, META-INF/dev.kettle_kettle-testkit_signedFixture.kotlin_module, kettle/signed/Ticket$.class, kettle/signed/Ticket.class, kettle/signed/Ticket.tasty]` — **no `.SF`/`.RSA` survivor** |

## Byte-for-byte unsigned-input no-op proof

`DeterministicAssemblyTest` (21-03, unmodified assertions) assembles the plain **unsigned** `dataEnumSealedFixture` jar through the post-22-05 `DerivedJarAssembler`:

```
Kettle DJAR-03 evidence: derived jar SHA-256 (both assemblies) = 13fa6cb6c621f82c9831127cebde4fc0771fe62a79ed6e6c9a4cbcfbb3acabcf
Kettle criterion-1 evidence: input jar SHA-256 before = f73cae8f...95bd48, after = f73cae8f...95bd48
```

`13fa6cb6c621f82c9831127cebde4fc0771fe62a79ed6e6c9a4cbcfbb3acabcf` is **byte-identical** to the derived-jar SHA-256 recorded in `21-03-SUMMARY.md` (before this plan's code existed). For an unsigned jar `signed` is `false`, so no entry is skipped and `META-INF/MANIFEST.MF` is copied byte-for-byte via `Files.copy` — the new logic is provably inert. `DeterministicAssemblyTest` + `DerivedJarAssemblerTest` (11 tests total) pass unmodified.

## Both-legs rung-3 evidence (strictly sequential)

| Leg | XML timestamp | Tests | Executed value | Signature survivors in the final derived jar |
| --- | --- | --- | --- | --- |
| `-PscalaTestVersion=3.3.8` | ran ~2026-09-05T17:16Z (`BUILD SUCCESSFUL in 8s`, completed before 3.8.4 launched) | 3/3, 0 failures/0 errors | `Ticket(1, "gold").copy(label="silver")` built; `t.label.length` = **4** (real scalac `-Werror` + real JVM) | none |
| `-PscalaTestVersion=3.8.4` | `2026-09-05T17:17:56.805Z` | 3/3, 0 failures/0 errors | same, = **4** | none |

Leg 3.3.8 finished fully before leg 3.8.4 started; XML timestamps confirm no overlap. `TastyAttributionPass.Report` for the signed fixture: `patched=[Ticket.class]`, `runtimeBacking.skipped=[]`, `mapperUnsupported=[]`, `frontEndDiagnostics=[]`. No per-leg divergence.

## Task Commits

1. **Task 1: real self-signed toy jar fixture, via jarsigner + keytool** — `06245af` (test)
2. **Task 2: signature stripping + manifest regeneration in the assembler** — `c29f692` (test, RED: 6/6 failing against a `TODO()` stub) then `33e512e` (feat, GREEN: 6/6 + zero regression in `DeterministicAssemblyTest`/`DerivedJarAssemblerTest`). No REFACTOR step needed.
3. **Task 3: rung-3 proof — signed jar resolves and executes, both legs** — `7505f09` (test)

**Plan metadata:** _this commit_ (docs: complete plan)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] KDoc/comment `/*` sequence broke Kotlin compilation**
- **Found during:** Task 1
- **Issue:** Writing a literal `META-INF/*.SF` in a `/** ... */` KDoc opens a nested block comment in Kotlin (nested comments are supported), leaving the outer comment unterminated → `Syntax error: Unclosed comment` at EOF in `Ticket.kt` and `SignedFixtureHygieneTest.kt`.
- **Fix:** Reworded both KDocs to `META-INF` signature file (`.SF`, `.RSA`, ...) with no `/*` sequence. No behavioural change.
- **Files modified:** `Ticket.kt`, `SignedFixtureHygieneTest.kt` (both new in this plan).
- **Committed in:** `06245af` (Task 1 commit).

**2. [Rule 1 - Bug] Test assumed SHA-256 digest; JDK 21 jarsigner writes SHA-384**
- **Found during:** Task 1 (first `SignedFixtureHygieneTest` run)
- **Issue:** The initial test asserted `manifest.contains("SHA-256-Digest:")`. Real JDK 21 `jarsigner` defaults to `SHA-384-Digest`. The plan's `must_haves` and `behavior` text also say `SHA-256-Digest` specifically.
- **Fix:** Both `SignedFixtureHygieneTest` and `SignedJarHygieneTest` now match any `<hash>-Digest` attribute (regex `[A-Za-z0-9-]+-Digest`). `SignedJarHygiene.stripSignature`'s drop rule was already generic (`endsWith("-Digest")`), so **no production change** — it strips `SHA-384-Digest` correctly, proven by `SignedJarAssemblerProofTest` (no digest survives).
- **Files modified:** the two test files (this plan's own).
- **Committed in:** `06245af` (Task 1), `c29f692`/`33e512e` (Task 2).

**3. [Note, not a deviation] `signedFixture` wiring into `kettle-consumer/build.gradle.kts` kept despite the escape hatch**
- The plan's Task 1 step 3 (a `signedFixture` resolvable configuration in `kettle-consumer`) was implemented as written even though `kettle-consumer`'s own tests do not consume the signed jar (the `DerivedJarAssembler`-level signed behaviour is proven from `kettle-testkit` in Task 3, per the same "`kettle-consumer` must not depend on `kettle-testkit`" constraint every prior rung-3 proof follows). It is harmless, satisfies the `grep -c "signedFixture" kettle-consumer/build.gradle.kts` acceptance check, and keeps the option open for 22-06/22-07.

---

**Total deviations:** 2 auto-fixed (Rule 3 blocking + Rule 1 bug), both test-scope only, **zero production-code impact**. `SignedJarHygiene`'s digest-stripping was correct as first written.
**Impact on plan:** No scope change. Fixture (real `jarsigner`), hygiene module, and both-legs rung-3 proof delivered exactly as specified.

## Issues Encountered

None beyond the deviations above. The signed jar assembled cleanly on the first attempt once `SignedJarHygiene` was wired in — `frontEndDiagnostics` empty, `skipped` empty, `mapperUnsupported` empty.

## Verification Results

- `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.SignedFixtureHygieneTest"` — 3/3 green.
- `./gradlew :kettle-consumer:test --tests "dev.kettle.consumer.SignedJarHygieneTest" --tests "dev.kettle.consumer.DeterministicAssemblyTest" --tests "dev.kettle.consumer.DerivedJarAssemblerTest" --rerun` — 17/17 green (6 new + 4 + 7, zero regression).
- `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.SignedJarAssemblerProofTest" --rerun -PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4` — 3/3 each, strictly sequential.
- `./gradlew :kettle-testkit:test :kettle-consumer:test --rerun` — green in full (58s).
- `grep -c "keytool"` / `"jarsigner"` across `kettle-testkit/build.gradle.kts` + `SignedFixtureHygieneTest.kt` — 5 / 10 (≥ 1 each). `grep -c "signedFixture" kettle-consumer/build.gradle.kts` — 7. `grep -c "Sealed" SignedJarHygiene.kt` — 2. `grep -c "Multi-Release" SignedJarHygiene.kt` — 5. `grep -c "\.SF\|\.RSA\|\.DSA\|\.EC" SignedJarHygiene.kt` — 3. `grep -c "assertRoundTrips" SignedJarAssemblerProofTest.kt` — 1. `grep -c "\.SF\|\.RSA\|\.DSA" SignedJarAssemblerProofTest.kt` — 3.
- `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'` — EMPTY (only `kettle-consumer/src/main` changed, which is in-scope for this plan — the assembler module).
- `git diff --exit-code -- .planning/REQUIREMENTS.md` — clean (`requirements: []` — DJAR-04 is ticked by 22-07 only).

## Next Phase Readiness

- DJAR-04's signed-jar half is done. 22-06 is the multi-release-jar half; 22-07 ticks `DJAR-04`.
- `SignedJarHygiene.stripSignature` already preserves `Multi-Release` — 22-06 can build a fixture that is both signed AND multi-release without a manifest-regeneration conflict.
- No blockers.

## Self-Check: PASSED

- `kettle-testkit/src/signedFixture/kotlin/kettle/signed/Ticket.kt` — FOUND
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SignedFixtureHygieneTest.kt` — FOUND
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/SignedJarHygiene.kt` — FOUND
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/SignedJarHygieneTest.kt` — FOUND
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/SignedJarAssemblerProofTest.kt` — FOUND
- `22-05-SUMMARY.md` — FOUND
- commits `06245af`, `c29f692`, `33e512e`, `7505f09` — FOUND

---
*Phase: 22-extensions-context-params-mirror-version-skew-policy*
*Completed: 2026-09-05*
