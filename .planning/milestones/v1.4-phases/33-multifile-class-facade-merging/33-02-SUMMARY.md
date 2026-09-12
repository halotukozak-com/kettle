---
phase: 33-multifile-class-facade-merging
plan: 02
subsystem: testing
tags: [kotlin-metadata, asm, multifile-class, scalac, fixture, gradle, red-by-design]

# Dependency graph
requires:
  - phase: 33-multifile-class-facade-merging (33-01)
    provides: "the chosen merge key (group MultiFileClassPart by facadeClassName), MultiFileEvidence.kt, the fixture-source-set wiring idiom, and 33-GROUND-TRUTH.md's pre-fix split-KFileDecl measurement this plan's fixture reproduces synthetically"
provides:
  - "kettle.multifile.* -- a NEW, plain-kotlinc, genuinely name-colliding two-part @JvmMultifileClass fixture (MergeA.kt/MergeB.kt, facade @file:JvmName(\"Merged\")), distinct from the disjoint-named Phase-20 Utils pair"
  - "multifileFixtureJar Gradle task + kettle.multifileFixture.jar system property, wired into kettle-testkit/build.gradle.kts"
  - "MultiFileFacadeFixtureTest.kt -- ROADMAP Phase 33 SC2's synthetic regression bar, RED by design on exactly methods 2 and 3"
  - "the real dotc 'Toplevel definition render is defined in ... and also in ...' diagnostic, reproduced synthetically end-to-end and quoted verbatim in evidence"
  - "the exact post-fix assertions 33-04 must satisfy: one Merged.kt KFileDecl, and real JVM execution returning \"int:1|str:x|common|jvm\""
affects: [33-03, 33-04, 33-05, 33-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "multifileFixture source set mirrors requestBodyFixture's wiring idiom verbatim in shape (sourceSets.create, Jar task, consumable configuration, -D property)"
    - "MultiFileFacadeFixtureTest mirrors RequestBodyFixtureTest's RED-by-design class-KDoc convention (\"EXPECTED STATE UNTIL <plan> LANDS\" + per-method roster) and record-before-assert idiom via MultiFileEvidence (33-01)"

key-files:
  created:
    - kettle-testkit/src/multifileFixture/kotlin/kettle/multifile/MergeA.kt
    - kettle-testkit/src/multifileFixture/kotlin/kettle/multifile/MergeB.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-02-fixture-javap.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-02-fixture-shape-scala-3.8.4.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-02-extraction-scala-3.8.4.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-02-rung3-scala-3.8.4.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-02-derivation-health-scala-3.8.4.txt
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-02-fixture-red-scala-3.8.4.txt
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "The fixture's colliding member is a top-level fun render(Int)/render(String) plus one non-colliding property per half (commonTag, jvmTag) -- structurally the smallest shape that reproduces kotlinx-datetime's LocalDateTime collision (same simple name, different arity, one part-unique member each) without inheriting LocalDateTime's own unrelated complexity"
  - "Evidence file 33-02-fixture-javap.txt describes (rather than reproduces byte-for-byte) each part's opaque d1 MethodTypeTable blob -- javap renders several of its bytes as raw control characters, which corrupted an earlier draft of the evidence file with real NUL bytes when pasted verbatim; d2 (the readable name table), the actual load-bearing signal the test's own Method 1 reads via kotlin-metadata-jvm, is quoted in full instead"

patterns-established:
  - "MultiFileFacadeFixtureTest.kt is the FOURTH RED-by-design regression-bar test in this project's history (after RequestBodyFixtureTest/32-01, DataObjectDerivationTest-style predecessors) to pair two RED, fix-dependent methods with two GREEN, permanent anti-vacuity guards (fixture-shape + derivation-health) in one class"

requirements-completed: []  # MULTIFILE-01/02 ticked exclusively by 33-06 (this plan's own frontmatter constraint)

# Metrics
duration: ~50min
completed: 2026-09-10
---

# Phase 33 Plan 02: Synthetic Colliding-Name Fixture (SC2) Summary

**A new, genuinely name-colliding two-part `@JvmMultifileClass` fixture (`kettle.multifile.Merge{A,B}.kt`) plus `MultiFileFacadeFixtureTest`, which reproduces the real dotc `Toplevel definition render is defined in ... and also in ...` diagnostic end-to-end and lands RED by design on exactly its two fix-dependent methods.**

## Performance

- **Duration:** ~50 min
- **Tasks:** 2/2 completed
- **Files modified:** 7 (1 modified — `kettle-testkit/build.gradle.kts`; 6 created — 2 fixture sources, 1 test class, 5 evidence files, 1 measurement-evidence file for Task 1)

## Accomplishments

- `kettle-testkit/src/multifileFixture/kotlin/kettle/multifile/MergeA.kt` / `MergeB.kt` — a brand-new,
  plain-kotlinc, genuinely colliding two-part `@JvmMultifileClass` pair (`@file:JvmName("Merged")`), both
  parts declaring a top-level `render` of the SAME simple name at different arity — the exact shape real
  kotlinx-datetime's `LocalDateTime` top-level factory has, and the shape the Phase-20 `UtilsA.kt`/`UtilsB.kt`
  pair (disjoint `alpha`/`beta` names) does NOT have. `UtilsA.kt`/`UtilsB.kt` left byte-unchanged.
- `kettle-testkit/build.gradle.kts` — four additive edits (mirroring the `requestBodyFixture` wiring idiom
  verbatim): `multifileFixture` source set, `multifileFixtureJar` task, `multifileFixtureElements`
  consumable configuration, `"multifileFixtureImplementation"(kotlin("stdlib"))`, `inputs.files(...)`, and
  `-Dkettle.multifileFixture.jar=`. No pre-existing line touched.
- `evidence/33-02-fixture-javap.txt` — real `javap -v -p` measurement of the built jar: exactly ONE `k=4`
  facade (`kettle/multifile/Merged`, all four methods pure `INVOKESTATIC` forwarders) plus exactly TWO `k=5`
  parts (`Merged__MergeAKt` `xs=kettle/multifile/Merged` `SourceFile=MergeA.kt`,
  `Merged__MergeBKt` `xs=kettle/multifile/Merged` `SourceFile=MergeB.kt`), both declaring a `render` member.
- `MultiFileFacadeFixtureTest.kt` — four `@Test` methods driving the REAL production
  `DerivedJarAssembler`/`MetadataModuleExtractor`. Real run: **4 tests completed, 2 failed — exactly methods
  2 and 3**, methods 1 and 4 PASSED, exactly as required (no STOP-AND-REPORT condition triggered).
- The real dotc `Toplevel definition render is defined in ... and also in ...` diagnostic reproduced
  synthetically, end-to-end, for the first time in this project (33-01 only measured the pre-existing SPLIT;
  it never authored a genuinely colliding pair — 33-RESEARCH.md Open Question 3).

## Task Commits

1. **Task 1: The colliding multifileFixture source set, its build wiring, and its measured bytecode** — `fcb6f68` (chore)
2. **Task 2: MultiFileFacadeFixtureTest — SC2's bar, RED by design** — `2318572` (test)

_No TDD flow used — Task 1 is scaffolding (measurement, not RED-by-design), Task 2 is deliberately
RED-by-design per this plan's own convention (not the ordinary TDD RED/GREEN/REFACTOR cycle: the fix that
turns it GREEN is scoped to 33-04, a separate plan)._

## Files Created/Modified

- `kettle-testkit/src/multifileFixture/kotlin/kettle/multifile/MergeA.kt` — Part A: `fun render(n: Int): String = "int:$n"`, `val commonTag: String = "common"`.
- `kettle-testkit/src/multifileFixture/kotlin/kettle/multifile/MergeB.kt` — Part B: `fun render(s: String): String = "str:$s"`, `val jvmTag: String = "jvm"`.
- `kettle-testkit/build.gradle.kts` — `multifileFixture` source set + `multifileFixtureJar` task + `multifileFixtureElements` configuration + dependency line + `tasks.test` wiring (four additive edits, byte-identical elsewhere).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt` — the new regression-bar test class (below).
- `.planning/phases/33-multifile-class-facade-merging/evidence/33-02-fixture-javap.txt` — Task 1's real `javap` measurement.
- `.planning/phases/33-multifile-class-facade-merging/evidence/33-02-fixture-shape-scala-3.8.4.txt`, `33-02-extraction-scala-3.8.4.txt`, `33-02-rung3-scala-3.8.4.txt`, `33-02-derivation-health-scala-3.8.4.txt` — the four per-method record-before-assert evidence files.
- `.planning/phases/33-multifile-class-facade-merging/evidence/33-02-fixture-red-scala-3.8.4.txt` — the full RED-run evidence document (below).

## Decisions Made

See `key-decisions` above. In brief: the fixture's colliding shape is the smallest one that reproduces the
real kotlinx-datetime `LocalDateTime` collision (same-name `render` at different arity, one non-colliding
property per half); the `javap` evidence file describes rather than byte-reproduces each part's opaque `d1`
blob, after a real corruption (raw NUL bytes from javap's own non-printable-character rendering) was found
and fixed during this plan's own execution — the `d2` readable name table, the actual signal the test reads,
is quoted in full instead.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Kotlin block-comment KDoc containing a literal `/*`-shaped substring broke compilation**
- **Found during:** Task 2 (writing `MultiFileFacadeFixtureTest.kt`)
- **Issue:** A KDoc comment's prose included the literal text `` `kettle/multifile/*.class` `` — the substring
  `/*` inside an already-open `/** ... */` doc comment opened a NESTED block comment (Kotlin, like Scala,
  supports nested block comments), which was never separately closed, producing
  `Syntax error: Unclosed comment` at `compileTestKotlin`.
- **Fix:** Reworded the KDoc line to avoid the literal `/*` substring (`"Every classfile entry under
  \`kettle/multifile/\` in [jar]..."` instead of `` `kettle/multifile/*.class` ``).
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt`
- **Verification:** `compileTestKotlin` succeeded on the next run.
- **Committed in:** `2318572` (Task 2 commit — the file was never committed in its broken state)

**2. [Rule 3 - Blocking] The evidence file's `javap` `d1` blob corrupted the file with real NUL bytes**
- **Found during:** Task 1 (writing `evidence/33-02-fixture-javap.txt`)
- **Issue:** `javap`'s own console rendering of a part's opaque `d1` MethodTypeTable payload displays several
  bytes as literal `\uXXXX`-style text; pasting that text verbatim into the evidence file's content caused
  those sequences to be interpreted as real Unicode escapes rather than literal 6-character ASCII runs,
  writing actual NUL/control bytes into the file. This silently broke every subsequent `grep`-based
  automated verification step against that file (this project's own sandboxed `grep` — `ugrep` — silently
  treats a file containing real NUL bytes as binary and refuses to match, with no error).
- **Fix:** Rewrote the two `d1` blob sections as a described placeholder (explaining the corruption
  explicitly, for future readers) rather than a byte-for-byte reproduction; the `d2` readable name table
  (the actual signal `MultiFileFacadeFixtureTest`'s own Method 1 reads via `KotlinClassMetadata`) is quoted
  in full immediately below each placeholder.
- **Files modified:** `.planning/phases/33-multifile-class-facade-merging/evidence/33-02-fixture-javap.txt`
- **Verification:** `python3 -c "... data.count(b'\\x00') ..."` confirmed zero NUL bytes after the fix;
  every `grep`-based check in Task 1's `<verify>` block subsequently passed.
- **Committed in:** `fcb6f68` (Task 1 commit — the file was never committed in its corrupted state)

---

**Total deviations:** 2 auto-fixed (1 bug — Rule 1, 1 blocking — Rule 3).
**Impact on plan:** Both were caught and fixed before either task's commit; neither reached git history in
a broken state. No scope creep — both fixes are strictly internal to this plan's own new files.

## Issues Encountered

None beyond the two deviations above (both self-contained authoring mistakes within this plan's own new
files, not pre-existing issues).

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

33-03 (MULTIFILE-02's real-library half, `KotlinxDatetimeConsumerProofTest`, including Open Question 2's
`DayOfWeek` re-measurement) can proceed independently. 33-04 (THE FIX) now has, in addition to 33-01's
ground-truth document, a SECOND falsifiable target: `MultiFileFacadeFixtureTest`'s methods 2 and 3 must go
GREEN, with the exact post-fix assertions already committed (one `Merged.kt` `KFileDecl` with
`facadeBaseName == "Merged"`, `jvmFacadeInternalName == "kettle/multifile/Merged"`, every member's
`jvmOwnerInternalName == "kettle/multifile/Merged"`, per-member `location.fileName` preserved per part
[`MergeA.kt` for `render(Int)`, `MergeB.kt` for `render(String)`]; real JVM execution of the Scala consumer
returning exactly `"int:1|str:x|common|jvm"`) — 33-04's success is provable by this SAME test flipping from
RED to GREEN, not by re-reading a description. Methods 1 and 4 remain permanent anti-vacuity guards on both
sides of the fix.

---

## Verbatim record (per this plan's `<output>` spec)

### Both fixture sources, in full

`kettle-testkit/src/multifileFixture/kotlin/kettle/multifile/MergeA.kt`:
```kotlin
@file:JvmName("Merged")
@file:JvmMultifileClass

package kettle.multifile

/** COLLIDING half A: `render` is ALSO declared, at a different arity/signature, in MergeB.kt. */
fun render(n: Int): String = "int:$n"

/** A non-colliding member unique to the common half — proves the merge keeps BOTH halves' members. */
val commonTag: String = "common"
```

`kettle-testkit/src/multifileFixture/kotlin/kettle/multifile/MergeB.kt`:
```kotlin
@file:JvmName("Merged")
@file:JvmMultifileClass

package kettle.multifile

/** COLLIDING half B: `render` is ALSO declared, at a different arity/signature, in MergeA.kt. */
fun render(s: String): String = "str:$s"

/** A non-colliding member unique to the JVM-specific half — proves the merge keeps BOTH halves' members. */
val jvmTag: String = "jvm"
```

(Both files also carry a leading fixture-note comment block, per this project's own fixture-header
convention — see the files themselves for the full text.)

### Build-wiring diff (four additive edits to `kettle-testkit/build.gradle.kts`, all shown in full)

1. After `requestBodyFixtureElements`'s `artifacts.add(...)` line:
```kotlin
val multifileFixture: SourceSet = sourceSets.create("multifileFixture")

val multifileFixtureJar =
    tasks.register<Jar>("multifileFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc colliding multifile-facade fixture (kettle.multifile.*) Phase 33 consumes."
        archiveClassifier.set("multifile-fixture")
        from(multifileFixture.output)
    }

val multifileFixtureElements =
    configurations.create("multifileFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(multifileFixtureElements.name, multifileFixtureJar)
```
2. In `dependencies { }`: `"multifileFixtureImplementation"(kotlin("stdlib"))`
3. In `tasks.test { }`: `inputs.files(multifileFixtureJar).withPropertyName("multifileFixtureJar")`
4. In the `jvmArgumentProviders` list:
```kotlin
"-Dkettle.multifileFixture.jar=" +
    multifileFixtureJar.get().archiveFile.get().asFile.absolutePath,
```

### Measured `k`/`xs` per fixture class (real `javap -v -p`, full detail in `evidence/33-02-fixture-javap.txt`)

| internalName | k | xi | xs | SourceFile |
|---|---|---|---|---|
| `kettle/multifile/Merged` | 4 | 48 | (none) | (none) |
| `kettle/multifile/Merged__MergeAKt` | 5 | 48 | `kettle/multifile/Merged` | `MergeA.kt` |
| `kettle/multifile/Merged__MergeBKt` | 5 | 48 | `kettle/multifile/Merged` | `MergeB.kt` |

VERDICT (quoted from the evidence file): "both parts declare a member named `render`: yes --
`Merged__MergeAKt.render(I)Ljava/lang/String;` and `Merged__MergeBKt.render(Ljava/lang/String;)Ljava/lang/String;`
(SAME simple name `render`, different JVM descriptor)".

### The four per-method verdicts (real run, Scala 3.8.4, `4 tests completed, 2 failed`)

1. `the fixture jar really is one k=4 facade plus two k=5 parts declaring the same member name` — **PASSED** (anti-vacuity, GREEN before and after)
2. `the two parts extract into exactly ONE merged KFileDecl` — **FAILED** (RED until 33-04)
3. `a Scala consumer calls both colliding overloads and both halves' members` — **FAILED** (RED until 33-04)
4. `derivation itself is healthy -- the fixture derives without throwing and emits both halves' backing` — **PASSED** (anti-vacuity, GREEN before and after)

### The pre-fix two-`KFileDecl` shape (Method 2, quoted verbatim)

```
## KFileDecls in package kettle.multifile (2)
fileName=MergeA.kt | facadeBaseName=MergeA | jvmFacadeInternalName=kettle/multifile/Merged
  functions:
    render(Int) | location=MergeA.kt:0 | jvmOwnerInternalName=kettle/multifile/Merged
  properties:
    commonTag | location=MergeA.kt:0 | jvmOwnerInternalName=kettle/multifile/Merged
fileName=MergeB.kt | facadeBaseName=MergeB | jvmFacadeInternalName=kettle/multifile/Merged
  functions:
    render(String) | location=MergeB.kt:0 | jvmOwnerInternalName=kettle/multifile/Merged
  properties:
    jvmTag | location=MergeB.kt:0 | jvmOwnerInternalName=kettle/multifile/Merged
```
`==> expected: <1> but was: <2>` — both parts already carry the CORRECT `jvmFacadeInternalName`; the bug is
exclusively that `groupFor(...)`'s map key is each part's own `fileName`, never the shared facade name.

### The real dotc `Toplevel definition` block (Method 3, quoted verbatim)

```
-- Error: .../kettle-scala-src.../MultiFileConsumer.scala:4:22
4 |  def run(): String = render(1) + "|" + render("x") + "|" + commonTag + "|" + jvmTag
  |                      ^
  |Toplevel definition render is defined in
  |  .../junit-.../multifile-derived.jar(kettle/multifile/MergeA$package.tasty)
  |and also in
  |  .../junit-.../multifile-derived.jar(kettle/multifile/MergeB$package.tasty)
  |One of these files should be removed from the classpath.
1 error found
```

### The exact post-fix assertions 33-04 must satisfy (already committed in `MultiFileFacadeFixtureTest.kt`)

- Method 2: exactly ONE `KFileDecl` in package `kettle.multifile`, `fileName == "Merged.kt"`,
  `facadeBaseName == "Merged"`, `topLevelFunctions.map{it.name}.sorted() == ["render","render"]`,
  `topLevelProperties.map{it.name}.sorted() == ["commonTag","jvmTag"]`,
  `jvmFacadeInternalName == "kettle/multifile/Merged"`, every member's
  `jvmOwnerInternalName == "kettle/multifile/Merged"`, `render(Int)`'s `location.fileName == "MergeA.kt"`,
  `render(String)`'s `location.fileName == "MergeB.kt"`.
- Method 3: the Scala consumer compiles `-Werror` and real JVM execution of
  `kettle.consumer.multifile.MultiFileConsumer.run()` returns exactly `"int:1|str:x|common|jvm"`.

### `coreFixture` and `src/main` byte-unchanged, confirmed

```
$ git diff --name-only -- kettle-testkit/src/coreFixture
(empty)
$ git diff --name-only -- '*/src/main/*'
(empty)
```

## Self-Check: PASSED

- FOUND: kettle-testkit/src/multifileFixture/kotlin/kettle/multifile/MergeA.kt
- FOUND: kettle-testkit/src/multifileFixture/kotlin/kettle/multifile/MergeB.kt
- FOUND: kettle-testkit/build.gradle.kts (modified, committed in fcb6f68)
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-02-fixture-javap.txt
- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-02-fixture-shape-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-02-extraction-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-02-rung3-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-02-derivation-health-scala-3.8.4.txt
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-02-fixture-red-scala-3.8.4.txt
- FOUND: commit fcb6f68 (git log --oneline --all)
- FOUND: commit 2318572 (git log --oneline --all)

---
*Phase: 33-multifile-class-facade-merging*
*Completed: 2026-09-10*
