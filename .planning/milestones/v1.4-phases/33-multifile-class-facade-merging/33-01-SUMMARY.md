---
phase: 33-multifile-class-facade-merging
plan: 01
subsystem: testing
tags: [kotlin-metadata, asm, multifile-class, kotlinx-datetime, ground-truth, gradle]

# Dependency graph
requires:
  - phase: 32-requestbody-fidelity-bytearray-abstract
    provides: "the okhttpProbe/http4kProbe/RequestBodyEvidence probe-and-evidence-recorder idiom this plan mirrors"
provides:
  - "kotlinxDatetimeProbe Gradle configuration resolving the real, unmodified org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0 jar"
  - "MultiFileEvidence.kt, Phase 33's per-matrix-leg evidence recorder"
  - "MultiFileClassGroundTruthTest.kt, the re-runnable measurement behind ROADMAP Phase 33 SC1"
  - "33-GROUND-TRUTH.md, SC1's written gate document with the chosen fix strategy and rejected alternatives"
affects: [33-02, 33-03, 33-04, 33-05, 33-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "kotlinxDatetimeProbe mirrors okhttpProbe/http4kProbe verbatim in shape (resolvable, non-consumable configuration)"
    - "MultiFileEvidence is the fourth structural twin of CorruptEvidence/DataObjectEvidence/RequestBodyEvidence"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileEvidence.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt
    - .planning/phases/33-multifile-class-facade-merging/33-GROUND-TRUTH.md
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "Chosen merge key for 33-04: group MultiFileClassPart entries by metadata.facadeClassName (already decoded, just not used as the grouping key today), synthetic KFileDecl.fileName = facadeInternalName.substringAfterLast('/') + \".kt\", each part's own real SourceFile still threaded into KSourceLocation"
  - "Rejected: a post-hoc merge pass after KFileDecl construction (more code/state, new invariant, zero benefit since the key is available at construction time)"
  - "Rejected: a <Facade>__<Part> classfile-name heuristic or \"Kt\"-suffix stripping (not a stable contract -- @file:JvmName can rename either half arbitrarily)"

patterns-established:
  - "MultiFileClassGroundTruthTest is PERMANENT, MEASUREMENT ONLY -- ships and runs in CI like ContextReceiverTypesMeasurementTest/MetadataVersionGroundTruthTest, carries no requirement ID"

requirements-completed: []  # MULTIFILE-01/02 ticked exclusively by 33-06 (this plan's own frontmatter constraint)

# Metrics
duration: 55min
completed: 2026-09-10
---

# Phase 33 Plan 01: Ground-Truth Gate (SC1) Summary

**Real ASM/@Metadata measurement of kotlinx-datetime-jvm:0.8.0's multi-file-class shape, distinguishing Shape A (genuine `k=4`/`k=5` merges) from Shape B (`LocalDate`'s two ordinary `k=2` facades), pinning today's pre-fix split `KFileDecl` grouping, and writing the gate document (`33-GROUND-TRUTH.md`) that names 33-04's exact one-branch fix before any `kettle-metadata-frontend/src/main` code changes.**

## Performance

- **Duration:** 55 min
- **Started:** 2026-09-10T00:00:00Z (approx; timestamps not separately tracked mid-session)
- **Completed:** 2026-09-10
- **Tasks:** 3/3 completed
- **Files modified:** 5 (1 modified, 4 created — build.gradle.kts, MultiFileEvidence.kt, MultiFileClassGroundTruthTest.kt, 33-GROUND-TRUTH.md, plus one probe-resolution evidence file; four additional per-method evidence files also created)

## Accomplishments

- `kotlinxDatetimeProbe` Gradle configuration resolves the real, unmodified `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` jar (plus `kotlin-stdlib:2.4.0`, its only transitive) from Maven Central — no kotlinx-serialization dependency, confirmed by `dependencies --configuration kotlinxDatetimeProbe`.
- `MultiFileEvidence.kt` — the fourth structural twin of `CorruptEvidence`/`DataObjectEvidence`/`RequestBodyEvidence`, writing into Phase 33's own `evidence/` directory.
- `MultiFileClassGroundTruthTest.kt` — four `@Test` methods, all GREEN on the first run, all recording evidence before asserting: (1) the full real-jar `@Metadata` shape, (2) `LocalDate`'s Shape B pin, (3) facade-to-part `INVOKESTATIC` forwarding, (4) the real production `MetadataModuleExtractor`'s pre-fix `KFileDecl` split, against both the real jar and the Phase-20 `Utils` fixture.
- `33-GROUND-TRUTH.md` — the written SC1 gate document (509 lines), quoting every measured fact verbatim, naming the root cause at its exact source line, the chosen merge key, both rejected alternatives, and the four pre-identified downstream test-edit sites (across three files) 33-04 will make.

## Task Commits

1. **Task 1: Wire kotlinxDatetimeProbe + the phase's evidence recorder** — `7f1dd1a` (chore)
2. **Task 2: MultiFileClassGroundTruthTest — the real ASM/@Metadata measurement behind SC1** — `4518e37` (test)
3. **Task 3: Write 33-GROUND-TRUTH.md — SC1's gate document** — `579f486` (docs)

_No TDD flow used — this plan is a measurement-only Wave-0 scaffold; every test is GREEN by design, never RED-by-design._

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` — added `kotlinxDatetimeProbe` configuration, its two dependency lines, `inputs.files(kotlinxDatetimeProbe)`, and the `kettle.kotlinxDatetimeJvm.files`/`kettle.multifileEvidence.dir` `-D` properties; every pre-existing line (including all six `okhttpProbe` occurrences) unchanged.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileEvidence.kt` — new evidence recorder, `DIR_PROPERTY = "kettle.multifileEvidence.dir"`.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt` — new permanent measurement test class.
- `.planning/phases/33-multifile-class-facade-merging/33-GROUND-TRUTH.md` — new gate document.
- `.planning/phases/33-multifile-class-facade-merging/evidence/33-01-probe-resolution.txt`,
  `33-01-kotlinx-datetime-metadata-shape-scala-3.8.4.txt`, `33-01-localdate-shape-b-scala-3.8.4.txt`,
  `33-01-facade-forwarding-scala-3.8.4.txt`, `33-01-prefix-grouping-scala-3.8.4.txt` — committed measured evidence.

## Decisions Made

See `key-decisions` above (chosen merge key + two rejected alternatives) — full rationale, backed by measured evidence, is in `33-GROUND-TRUTH.md` § "Chosen merge key, and the alternatives rejected".

## Deviations from Plan

None — plan executed exactly as written. All four ground-truth-test assertions passed on the first run against the real jar; no assertion needed correcting against measured reality (the plan's own contingency for that case was not triggered).

## Issues Encountered

None.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

33-02 (SC2's synthetic colliding-name fixture) and 33-03 (MULTIFILE-02's real-library half, including Open
Question 2's `DayOfWeek` re-measurement) can proceed: the per-part member inventory for `LocalDateTime` and
the fix's exact target branch are both documented. 33-04 (THE FIX) has its exact grouping-key change and all
four pre-identified downstream test-edit sites named in advance.

---

## Measured facts (verbatim record, per this plan's `<output>` spec)

### Evidence files (all under `.planning/phases/33-multifile-class-facade-merging/evidence/`)

- `33-01-probe-resolution.txt`
- `33-01-kotlinx-datetime-metadata-shape-scala-3.8.4.txt`
- `33-01-localdate-shape-b-scala-3.8.4.txt`
- `33-01-facade-forwarding-scala-3.8.4.txt`
- `33-01-prefix-grouping-scala-3.8.4.txt`

### Measured `k=4` facade list with part counts

```
kotlinx/datetime/ClockKt | parts=[kotlinx/datetime/ClockKt__ClockKt] | partCount=1
kotlinx/datetime/DayOfWeekKt | parts=[kotlinx/datetime/DayOfWeekKt__DayOfWeekJvmKt, kotlinx/datetime/DayOfWeekKt__DayOfWeekKt] | partCount=2
kotlinx/datetime/InstantJvmKt | parts=[kotlinx/datetime/InstantJvmKt__InstantKt] | partCount=1
kotlinx/datetime/InstantKt | parts=[kotlinx/datetime/InstantKt__InstantKt] | partCount=1
kotlinx/datetime/LocalDateTimeKt | parts=[kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt, kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt] | partCount=2
kotlinx/datetime/LocalTimeKt | parts=[kotlinx/datetime/LocalTimeKt__LocalTimeJvmKt, kotlinx/datetime/LocalTimeKt__LocalTimeKt] | partCount=2
kotlinx/datetime/MonthKt | parts=[kotlinx/datetime/MonthKt__MonthJvmKt, kotlinx/datetime/MonthKt__MonthKt] | partCount=2
kotlinx/datetime/TimeZoneKt | parts=[kotlinx/datetime/TimeZoneKt__TimeZoneJvmKt, kotlinx/datetime/TimeZoneKt__TimeZoneKt] | partCount=2
```

### Measured colliding-simple-name set (per facade, raw `@Metadata` level)

```
kotlinx/datetime/DayOfWeekKt:
  DayOfWeek declared by: [kotlinx/datetime/DayOfWeekKt__DayOfWeekJvmKt, kotlinx/datetime/DayOfWeekKt__DayOfWeekKt]
  isoDayNumber declared by: [kotlinx/datetime/DayOfWeekKt__DayOfWeekJvmKt, kotlinx/datetime/DayOfWeekKt__DayOfWeekKt]
kotlinx/datetime/LocalDateTimeKt:
  LocalDateTime declared by: [kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt, kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt, kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt]
kotlinx/datetime/LocalTimeKt:
  atDate declared by: [kotlinx/datetime/LocalTimeKt__LocalTimeJvmKt, kotlinx/datetime/LocalTimeKt__LocalTimeJvmKt, kotlinx/datetime/LocalTimeKt__LocalTimeKt, kotlinx/datetime/LocalTimeKt__LocalTimeKt, kotlinx/datetime/LocalTimeKt__LocalTimeKt, kotlinx/datetime/LocalTimeKt__LocalTimeKt, kotlinx/datetime/LocalTimeKt__LocalTimeKt]
kotlinx/datetime/MonthKt:
  Month declared by: [kotlinx/datetime/MonthKt__MonthJvmKt, kotlinx/datetime/MonthKt__MonthKt]
  number declared by: [kotlinx/datetime/MonthKt__MonthJvmKt, kotlinx/datetime/MonthKt__MonthKt]
```

(`TimeZoneKt` and the one-part facades carry no raw-metadata-level simple-name collision, since a one-part
facade cannot collide with itself and `TimeZoneKt`'s two parts happen to declare disjoint names.)

### `LocalDate` Shape-B facts

```
kotlinx/datetime/LocalDateKt | k=2 | xs=- | SourceFile=LocalDate.kt | decoded=FileFacade | visibleAnnotations=[Lkotlin/Metadata;]
kotlinx/datetime/LocalDateJvmKt | k=2 | xs=- | SourceFile=LocalDate.kt | decoded=FileFacade | visibleAnnotations=[Lkotlin/Metadata;]
kotlinx/datetime/LocalDate | k=1 | xs=- | SourceFile=LocalDate.kt | decoded=Class | visibleAnnotations=[Lkotlinx/serialization/Serializable;, Lkotlin/Metadata;]

LocalDateKt.SourceFile == LocalDateJvmKt.SourceFile: true (LocalDate.kt vs LocalDate.kt)
```

Verdict recorded: "Shape B is NOT MULTIFILE-01's bug and must NOT be 'fixed' — 33-04 changes the
`MultiFileClassPart` branch ONLY (33-RESEARCH.md Pitfall 3)."

### Pre-fix `SPLIT GROUPS`

**Real jar:**
```
kotlinx/datetime/DayOfWeekKt -> [DayOfWeek.kt, DayOfWeekJvm.kt]
kotlinx/datetime/LocalDateTimeKt -> [LocalDateTime.kt, LocalDateTimeJvm.kt]
kotlinx/datetime/LocalTimeKt -> [LocalTime.kt, LocalTimeJvm.kt]
kotlinx/datetime/MonthKt -> [Month.kt, MonthJvm.kt]
kotlinx/datetime/TimeZoneKt -> [TimeZone.kt, TimeZoneJvm.kt]
```

**Phase-20 `Utils` fixture:**
```
kettle/core/Utils -> [UtilsA.kt, UtilsB.kt]
```

### Per-part member inventory — `LocalDateTime` and `DayOfWeek`

```
kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt (xs=kotlinx/datetime/LocalDateTimeKt):
  functions=[parseOrNull, LocalDateTime]
  properties=[]
kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt (xs=kotlinx/datetime/LocalDateTimeKt):
  functions=[LocalDateTime, LocalDateTime, format, toLocalDateTime, getIsoDateTimeFormat]
  properties=[]
kotlinx/datetime/DayOfWeekKt__DayOfWeekJvmKt (xs=kotlinx/datetime/DayOfWeekKt):
  functions=[DayOfWeek]
  properties=[isoDayNumber]
kotlinx/datetime/DayOfWeekKt__DayOfWeekKt (xs=kotlinx/datetime/DayOfWeekKt):
  functions=[DayOfWeek]
  properties=[isoDayNumber]
```

### Chosen merge key + two rejected alternatives

**Chosen:** group `MultiFileClassPart` entries by `metadata.facadeClassName` (already decoded into
`facadeInternalName`, just not used as the grouping key today); synthetic
`KFileDecl.fileName = facadeInternalName.substringAfterLast('/') + ".kt"`; each part's own real `fileName`
still threaded into `KSourceLocation` for per-member diagnostics.

**Rejected (a):** a post-hoc merge pass after `KFileDecl` construction — strictly more code/state, a new
"which file wins" invariant, for zero benefit (the key is already available at construction time).

**Rejected (b):** a `<Facade>__<Part>` classfile-name heuristic or `"Kt"`-suffix stripping — not a stable
contract; an explicit `@file:JvmName` can rename either half arbitrarily.

### Every `> CORRECTION:` forced on 33-RESEARCH.md

1. **Facade part-count correction.** 33-RESEARCH.md's "Architecture Patterns" section listed `DayOfWeek`,
   `LocalDateTime`, `LocalTime`, `Month`, `TimeZone`, `Clock`, `Instant` as seven confirmed real multi-part
   `@JvmMultifileClass` merges. MEASURED: `ClockKt`, `InstantJvmKt`, `InstantKt` are real `k=4` facades but
   each carries only ONE part in `0.8.0` (not the two-part common/JVM-specific shape) — narrowing the
   CONFIRMED two-part, colliding-name population to five facades (`DayOfWeekKt`, `LocalDateTimeKt`,
   `LocalTimeKt`, `MonthKt`, `TimeZoneKt`), not seven. Does not change the fix (uniform per-part grouping).

2. **`LocalDateJvmKt` annotation-presence correction.** 33-RESEARCH.md predicted a real
   `kotlin.jvm.JvmName` classfile-level annotation on `LocalDateJvmKt`. MEASURED: `LocalDateJvmKt`'s own
   `visibleAnnotations` is `[Lkotlin/Metadata;]` only — no `kotlin/jvm/JvmName` classfile-level annotation is
   present. `@file:JvmName` renames the facade classfile itself at compile time; it leaves no separate
   runtime-visible marker annotation. Does not change the fix (Shape B remains out of scope regardless).

### Three pre-identified downstream test edits handed to 33-04

1. `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataModuleExtractionTest.kt:26` — the
   5-file-set assertion (`setOf("Shapes.kt", "Variance.kt", "Registry.kt", "UtilsA.kt", "UtilsB.kt")`) shrinks
   to 4 entries post-fix.
2. The same file, `:53` — the `` `UtilsA kt carries alpha, alphaTag, and the FACADE jvmOwnerInternalName on
   both members` `` method's two `.single { it.fileName == "UtilsA.kt" / "UtilsB.kt" }` lookups must be
   rewritten against the merged file's new synthetic name.
3. `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt:102-103` —
   `assertFilesEqual("UtilsA.kt")` / `assertFilesEqual("UtilsB.kt")` need a facade-level comparison strategy
   post-fix, since the metadata path no longer has per-source-file `KFileDecl`s to compare against the IR
   oracle's still-per-source-file grouping.
4. `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt:405` — the
   `backedNames.contains($$"UtilsA$package$.class") && backedNames.contains($$"UtilsB$package$.class")`
   assertion must expect one merged `$package` classfile name, not two.

(Four concrete edit sites across three files — `MetadataModuleExtractionTest.kt` contributes two of the four
sites within one file.)

## Self-Check: PASSED

- FOUND: kettle-testkit/build.gradle.kts (modified, committed in 7f1dd1a)
- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileEvidence.kt
- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt
- FOUND: .planning/phases/33-multifile-class-facade-merging/33-GROUND-TRUTH.md
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-01-probe-resolution.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-01-kotlinx-datetime-metadata-shape-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-01-localdate-shape-b-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-01-facade-forwarding-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-01-prefix-grouping-scala-3.8.4.txt
- FOUND: commit 7f1dd1a (git log --oneline --all)
- FOUND: commit 4518e37 (git log --oneline --all)
- FOUND: commit 579f486 (git log --oneline --all)

---
*Phase: 33-multifile-class-facade-merging*
*Completed: 2026-09-10*
