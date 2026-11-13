---
phase: 19-consumer-side-feasibility-spike
plan: 03
subsystem: testing
tags: [kotlin-metadata-jvm, metadata-version-skew, asm, blocker-b, consumer-jar-spike]

# Dependency graph
requires:
  - phase: 19-01
    provides: kettle-metadata-frontend module skeleton + checkFrontendPurity, the toy fixture's Pair2/Color/Out/describe probe shapes
provides:
  - Blocker B resolved by measurement — the pinned kotlin-metadata-jvm 2.4.0 reader ceiling is [2,4,0], readLenient never aborts across the whole skew matrix (older/pinned/synthetic-too-new/stripped), readStrict demonstrably throws on the too-new point
  - a permanent MetadataVersionGroundTruthTest (6 tests) shipping in CI as the drift tripwire
  - a real older-metadata toy jar point (mv=[2,0,0], via -Xmetadata-version=2.0.0 on the SAME pinned kotlinc — no ASM-patch-down fallback needed)
  - MetadataSurfaceProbeTest (7 tests) — every Audit-1 "measure first" answer recorded with the concrete observed value, ready to paste into 19-SPIKE-VERDICT.md
affects: [19-04-cspike-verdict]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "MetadataFixtures.kt (TEST SCOPE): classNodeOf/metadataAnnotation/readMetadataLenient/metadataVersion/patchMetadataVersion/stripMetadata/classBytesFromJar — the official kotlinlang ASM @Metadata recipe, reused by both permanent and measurement-only tests"
    - "toyFixtureOld sibling source set (kettle-testkit) compiling the SAME sources with -Xmetadata-version=<older> — a real backward-compat skew point instead of only a synthetic ASM patch"
    - "Every MetadataSurfaceProbeTest assertion message embeds the concrete OBSERVED value, so a red run — or 19-04's verdict transcription — never needs to re-run the test to recover the fact"

key-files:
  created:
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataVersionGroundTruthTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataSurfaceProbeTest.kt
  modified:
    - kettle-testkit/build.gradle.kts
    - kettle-metadata-frontend/build.gradle.kts
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReaderCeiling.kt

key-decisions:
  - "The older-metadata point used route (c) (-Xmetadata-version=2.0.0 on the pinned kotlinc, VERSCFG-02 knob unchanged) — the decisive check confirmed the built jar's Point.class actually carries mv=[2,0,0], so the Pitfall-4 ASM-patch-down fallback was never needed. No narrowing to record for the verdict."

patterns-established: []

requirements-completed: []

# Metrics
duration: ~100min
completed: 2026-09-04
---

# Phase 19 Plan 03: Blocker B — Metadata-Version-Skew Ground Truth Summary

**`kotlin-metadata-jvm` 2.4.0's `readLenient` is pinned, permanently, across a REAL kotlinc-version-skew matrix (older `mv=[2,0,0]` / pinned `mv=[2,4,0]` / synthetic too-new `mv=[99,0,0]` / stripped) plus a Java-shape negative control, and every one of Audit 1's "measure first" probes (data-class synthesized members, nullability, variance, typealias expansion, bodied-enum distinguishability, JVM signatures) is answered against the real toy jar with the concrete observed value recorded for 19-04's verdict.**

## Performance

- **Duration:** ~100 min
- **Tasks:** 3/3 complete
- **Files modified:** 6 (3 created, 3 modified)

## Accomplishments

- **A real older-metadata toy jar** (`kettle-testkit`'s new `toyFixtureOld` source set, `-Xmetadata-version=2.0.0` on the SAME pinned kotlinc) — the decisive check confirmed the built `Point.class` genuinely carries `mv=[2,0,0]`, so Blocker B's skew matrix has a real backward-compat point, not only a synthetic ASM patch.
- **`MetadataFixtures.kt`** (test scope): the official kotlinlang ASM recipe for extracting/patching/stripping/leniently-reading `@kotlin.Metadata` off raw `.class` bytes — `classNodeOf`, `metadataAnnotation`, `readMetadataLenient`, `metadataVersion`, `patchMetadataVersion`, `stripMetadata`, `classBytesFromJar`, plus `PINNED_TOY_JAR`/`OLDER_TOY_JAR` accessors. Zero `KModule` mapping logic.
- **`MetadataVersionGroundTruthTest`** (PERMANENT, ships in CI, 6 tests, no requirement ID) pins:
  - **Reader ceiling** `MetadataReaderCeiling.LATEST_STABLE_SUPPORTED = [2, 4, 0]`; `MetadataReaderCeiling.kt` gained a `PINNED` doc comment recording it.
  - **Older point** (`mv=[2,0,0]`): reads leniently and cleanly — `kettle/sample/Point`, ctor params `x`/`y`.
  - **Pinned point** (`mv=[2,4,0]`): identical declaration surface to the older point (same class name, ctor param names, function names).
  - **Synthetic too-new** (`mv=[99,0,0]`): `readLenient` succeeds with a usable model (class name + ctor params still readable) — never aborts. `readStrict` on the SAME bytes throws `IllegalArgumentException: "Provided Metadata instance has version 99.0.0, while maximum supported version is 2.5.0."` — the measured contrast justifying "readLenient always".
  - **Stripped class**: `metadataAnnotation() == null` and `readMetadataLenient() == null` — mechanically detectable.
  - **Java-shaped class vs. stripped Kotlin class**: both produce the identical `null` result at this single-class ASM-read layer — the two are indistinguishable here; telling them apart needs jar-level heuristics (Phase 22, DJAR-04), recorded descriptively.
- **`MetadataSurfaceProbeTest`** (measurement only, 7 tests) answers every genuinely-uncertain Audit-1 row against the real toy jar (see "Audit-1 Probe Answers" below), then the full both-legs gate ran green.

## Audit-1 Probe Answers (for 19-SPIKE-VERDICT.md, verbatim)

1. **Data-class synthesized members**: `data class Pair2(val a: Int, val b: String)` → `KmClass.functions` = **exactly** `{copy, component1, component2, equals, hashCode, toString}` — ALL SIX appear. `KFunctionDecl.isSynthesizedDataClassMember` is a pure NAME filter on the metadata path (no IR-style synthesized flag needed or available).
2. **Constructor value parameters**: primary-ctor parameter names `["a", "b"]`, both `declaresDefaultValue == false`.
3. **Nullability, per-position**: `describe(name: Name, n: Int?)` — `name`'s `KmType.isNullable == false`, `n`'s `KmType.isNullable == true`. First-class, per-position, lossless.
4. **Declaration-site variance**: `Out<out T>`'s single type parameter has `variance == KmVariance.OUT`, carried verbatim.
5. **Typealias expansion**: `typealias Name = String` — `KmTypeAlias.underlyingType.classifier` AND `.expandedType.classifier` both `Class(kotlin/String)` (a direct, non-chained alias, so nothing further to expand). A USE of the alias (`describe`'s `name` parameter) reports `classifier = Class(kotlin/String)` (fully expanded) while `abbreviatedType.classifier = TypeAlias(kettle/sample/Name)` — the alias reference survives ONLY in `abbreviatedType`.
6. **Bodied enum entry distinguishability**: `Color.kmEnumEntries` lists `[RED, GREEN]`; `Color.nestedClasses` is **EMPTY** and `Color.functions` carries only the base `label` — nothing at the `@Metadata` level distinguishes `GREEN` (bodied) from `RED`. The ASM fallback works: `Color.class`'s bytecode `InnerClasses` attribute DOES list `kettle/sample/Color$GREEN`. This confirms `KEnumEntry.hasBodyOverride` needs the ASM nested-class-name-pattern fallback (`<Owner>$<EntryName>`), exactly as `KotlinDecls.kt`'s own documented verdict anticipated.
7. **JVM signatures for free**: `Pair2.component1.signature.toString() == "component1()I"`; `Pair2.copy.signature.toString() == "copy(ILjava/lang/String;)Lkettle/sample/Pair2;"`; property `a`'s `fieldSignature == "a:I"`, `getterSignature == "getA()I"`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Produce an older-metadata toy jar and write the ASM @Metadata read/patch/strip helpers** - `7439e2b` (feat)
2. **Task 2: MetadataVersionGroundTruthTest — pin readLenient across the skew matrix (PERMANENT, ships)** - `a5cbf9d` (test)
3. **Task 3: MetadataSurfaceProbeTest — answer Audit 1's 'measure first' list, then run the both-legs gate** - `b78027a` (test)

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` - `toyFixtureOld` source set (compiles the same `src/toyFixture/kotlin` with `-Xmetadata-version=2.0.0`), `toyFixtureOldJar` task, `toyFixtureOldElements` consumable configuration
- `kettle-metadata-frontend/build.gradle.kts` - cloned `toyFixture` resolvable configuration as `toyFixtureOld` targeting `toyFixtureOldElements`; added `-Dkettle.toyFixtureOld.jar` sysprop wiring
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt` - the ASM `@Metadata` read/patch/strip/reconstruct helpers + `PINNED_TOY_JAR`/`OLDER_TOY_JAR` accessors (TEST SCOPE, no `KModule` mapping)
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataVersionGroundTruthTest.kt` - PERMANENT, 6 tests, pins the reader ceiling + the four-point skew matrix + the stripped/Java-shape negative controls
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReaderCeiling.kt` - `PINNED` doc comment recording the observed `[2, 4, 0]` ceiling
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataSurfaceProbeTest.kt` - MEASUREMENT ONLY, 7 tests, every Audit-1 probe answer

## Decisions Made

- The older-metadata point used the plan's route (c) — `-Xmetadata-version=2.0.0` on the SAME pinned kotlinc, `VERSCFG-02`'s single Kotlin-version knob left untouched. The plan's own DECISIVE CHECK (read `mv` back out of the built `Point.class` and confirm it starts with `[2, 0]`) passed on the first attempt, so the Pitfall-4 ASM-patch-down fallback was never invoked — there is no narrowing to record for `19-SPIKE-VERDICT.md` on this point.

## Deviations from Plan

None beyond one intra-task grep-collision fix (not user-facing, no behavior change):

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `grep -c 'KModule'` acceptance criterion required exactly `0`, but a KDoc line contained the literal string `KModule`**
- **Found during:** Task 1 acceptance-criteria check
- **Issue:** `MetadataFixtures.kt`'s file KDoc said "no `KotlinClassMetadata` -> `KModule` mapping lives here", which itself contains the forbidden substring the acceptance check is guarding against.
- **Fix:** Reworded to "no `KotlinClassMetadata`-to-intermediate-model mapping lives here" — identical meaning, no literal `KModule` string.
- **Files modified:** `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt`
- **Committed in:** `7439e2b`

**2. [Rule 1 - Bug] An unclosed nested Kotlin block comment**
- **Found during:** Task 1, first `compileTestKotlin` attempt
- **Issue:** A KDoc line contained the literal text `` `kettle/sample/*` `` — Kotlin's lexer treats `/*` inside a block comment as the start of a NESTED comment (Kotlin block comments nest), so this opened an inner comment that consumed the rest of the file, producing "Unclosed comment".
- **Fix:** Reworded to `` `kettle.sample` classes `` (dotted form, no `/*` substring).
- **Files modified:** `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt`
- **Committed in:** `7439e2b`

**3. [Rule 1 - Bug] `KmClassifier.Class` vs `KmClassifier.TypeAlias` mix-up in the first draft of the typealias probe test**
- **Found during:** Task 3, first test run of `MetadataSurfaceProbeTest`
- **Issue:** Asserted `abbreviatedType.classifier == KmClassifier.Class("kettle/sample/Name")`; the real observed value is `KmClassifier.TypeAlias("kettle/sample/Name")` (a type alias classifier, not a class classifier) — this is exactly the fact the probe exists to measure.
- **Fix:** Corrected the expected value to `KmClassifier.TypeAlias(...)`, matching the measured reality.
- **Files modified:** `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataSurfaceProbeTest.kt`
- **Committed in:** `b78027a`

---

**Total deviations:** 3 auto-fixed (2 Rule 1 bug/lexer fixes, 1 Rule 3 acceptance-check collision). All mechanical; no scope creep, no architectural change.
**Impact on plan:** None on the plan's substance — every fix was discovered and resolved within the SAME task before its commit, and none altered what was measured or asserted about `kotlin-metadata-jvm`'s real behaviour.

## Issues Encountered

- A throwaway `ScratchProbeTest.kt` was used mid-Task-3 to dump `KmClass`/`KmPackage` shapes for `Pair2`/`Color`/`Out`/`ProbesKt` before writing the final assertions (mirroring 19-02's own scratch-probe pattern) — deleted before the final commit, never staged, `git status --short` confirmed clean.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Blocker B is closed by measurement: the reader ceiling, the four-point skew matrix, and the stripped/Java-shape negative controls are all pinned by a permanent CI test that will fail loudly the moment a `kotlinMetadataJvm` bump changes the reader's tolerance.
- All seven Audit-1 "measure first" probes have a recorded, concrete answer — 19-04 can transcribe the "Audit-1 Probe Answers" section above directly into `19-SPIKE-VERDICT.md`'s field-by-field table without re-measuring.
- 19-03 is independent of 19-02 (Blocker A); both are now closed, leaving only the three audits + the verdict document itself for 19-04.
- No blockers. Full `./gradlew build --continue` green on BOTH legs (3.8.4 then 3.3.8, strictly sequential); `checkFrontendPurity` + `checkModelPurity` both green; zero `src/main` changes in `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`; `.planning/REQUIREMENTS.md` untouched (this plan ticks nothing — only 19-04 ticks CSPIKE-01).

---
*Phase: 19-consumer-side-feasibility-spike*
*Completed: 2026-09-04*

## Self-Check: PASSED

All 3 created test files + this SUMMARY.md confirmed present on disk; all 3 task commits (`7439e2b`,
`a5cbf9d`, `b78027a`) confirmed in `git log`.
