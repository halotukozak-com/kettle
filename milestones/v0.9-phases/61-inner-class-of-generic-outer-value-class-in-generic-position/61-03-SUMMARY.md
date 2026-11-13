---
phase: 61-inner-class-of-generic-outer-value-class-in-generic-position
plan: 03
subsystem: kettle-compiler-plugin (test-only), kettle-metadata-frontend (evidence, no code change)
tags: [ground-truth, javap, A10, VALCLASS-06, boxing, override-detection]
requires: []
provides:
  - "Real javap-measured ground truth for A10's parameter-position and nullable-interaction generic-override
    boxing sub-shapes"
  - "A cross-jar override-detection feasibility finding, grounded in direct ClasspathIndex code reading"
  - "Five DECISION lines for plan 61-05's implementation"
affects:
  - "61-05 (A10 fix implementation) reads this plan's evidence file directly"
tech-stack:
  added: []
  patterns:
    - "javap -p -s -c invoked as a real subprocess (java.home/bin/javap) against KettleCompilation.compile's
      real .class output -- no prior test in this codebase shelled out to javap directly (existing
      GroundTruthTest files use ASM read-back or TASTY AST decoding instead)"
key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericOverrideBoxingGroundTruthTest.kt
    - .planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-03-a10-wave0-ground-truth.txt
  modified: []
decisions:
  - "Parameter-position override boxing needs a DISTINCT (narrower) rule than return position -- kotlinc
    keeps the specialized override's parameter descriptor raw-primitive; the synthetic bridge absorbs the
    box/unbox conversion itself"
  - "The nullable-interaction shape composes without conflict -- the existing NULLABLE_PRIMITIVE_BOXES
    trigger alone already produces the correct descriptor for a position that is both nullable and an
    override"
  - "Full override detection (not same-module-only) is feasible with zero new classpath-resolution
    capability on the metadata front end -- ClasspathIndex already spans the full transitive classpath"
  - "The new boxing-trigger's real surface is narrower than every override position: exactly one sub-shape
    (non-nullable, primitive-backed, RETURN-position override of a bare supertype type parameter)"
metrics:
  duration: "~45 minutes"
  completed: 2026-09-29
---

# Phase 61 Plan 03: A10 Ground-Truth Spike (Parameter-Position, Nullable-Interaction, Cross-Jar Feasibility) Summary

Real kotlinc + javap measurement proves the parameter-position generic-override boxing sub-shape is the
OPPOSITE of the already-known return-position case (kotlinc keeps the specialized override's parameters raw
primitive, doing all boxing/unboxing inside the synthetic bridge), and direct `ClasspathIndex` code reading
confirms full cross-jar override detection is feasible on the metadata front end with zero new
classpath-resolution work.

## What Was Built

**Task 1 — `GenericOverrideBoxingGroundTruthTest.kt`** (`kettle-compiler-plugin/src/test`): compiles two ad
hoc fixtures (`GComparator<T>`/`IntComparator`, `GBox<T>`/`IntBox`) through the real, Kettle-pinned kotlinc
2.4.0 via `KettleCompilation.compile`, then shells out to the real `javap -p -s -c` binary
(`${'$'}{System.getProperty("java.home")}/bin/javap`) against the compiled `.class` files -- a new idiom for
this codebase (every prior `GroundTruthTest` file reads bytecode back via ASM or decodes real TASTY, none
invoke the `javap` CLI as a subprocess). Full `javap` output is captured to `<system-out>` and frozen into
constants the test asserts against.

**Measured, not assumed by symmetry:**
- `IntComparator.cmp` (parameter position): the specialized override keeps descriptor `(II)I` -- raw
  primitive, exactly as Kettle's current (unfixed) mapper would already emit for a plain `Int` parameter.
  The synthetic `Object`-erased bridge (`(Ljava/lang/Object;Ljava/lang/Object;)I`) does the unboxing itself
  via `checkcast` to `java.lang.Number` then `Number.intValue()`, then delegates via `invokevirtual` to the
  primitive-taking specialized method. This is the OPPOSITE shape from the already-known return-position
  case (`AppliedIntRepo.of()`, where NEITHER method is raw-primitive-shaped).
- `IntBox.getOrNull` (nullable + override interaction): the specialized override is already `Integer`-boxed
  (`()Ljava/lang/Integer;`), driven entirely by the existing `NULLABLE_PRIMITIVE_BOXES` trigger (the return
  type is `Int?`), independent of override status.

**Task 2 — `evidence/61-03-a10-wave0-ground-truth.txt`**: records both javap transcripts verbatim, the
cross-jar feasibility finding (cited to `MetadataModuleExtractor.extractFrom`'s
`ClasspathIndex.of(listOf(target) + classpath)` call site and `ClasspathIndex.kt`'s `resolve`/`kmClassOf`,
confirmed already exercised cross-jar by `Http4kConsumerProofTest`'s own `http4k-core` + `kotlin-stdlib`
classpath split), and five `DECISION` lines.

## New findings

- **Parameter position needs NO new boxing trigger at all** -- the opposite of what symmetry with the
  return-position case would suggest. Real kotlinc's specialized override already carries the exact
  descriptor Kettle's current (naive) mapper would already emit; the synthetic bridge (never targeted by
  Kettle's runtime-backing forwarders) absorbs the conversion. This materially narrows 61-05's own
  implementation surface versus 61-RESEARCH.md's original "compounding sub-shapes" sizing.
- **The nullable-interaction shape needs no new precedence/ordering logic between the two boxing triggers**
  -- for the one measured shape (nullable + override, same position), the existing nullable trigger alone
  already produces the correct result, and the new trigger's own scope (non-nullable return positions only,
  per the parameter-position finding) never overlaps with it.
- **Cross-jar override detection is feasible with zero new classpath-resolution work** -- `ClasspathIndex`
  already indexes the target plus the FULL transitive classpath as one unified table, with no per-jar
  distinction in `resolve`/`kmClassOf`. This was confirmed from direct code reading alone (companion
  `extractFrom`'s `ClasspathIndex.of(listOf(target) + classpath)`, `Http4kConsumerProofTest`'s own real
  multi-jar classpath split) -- no standalone probe was needed, since the reading left no genuine
  uncertainty.

## DECISION lines (verbatim from the evidence file)

```
DECISION parameter-position: needs a distinct rule, because real kotlinc's specialized PARAMETER-position
override keeps the raw primitive descriptor `(II)I` -- the OPPOSITE of the return-position case. The
synthetic Object-erased bridge absorbs the box/unbox conversion itself (`checkcast` + `Number.intValue()`),
never the specialized method Kettle's runtime-backing forwarders actually target. The new override-boxing
trigger must be scoped to RETURN positions only; extending it to parameter positions would incorrectly box
a descriptor real kotlinc never boxes, breaking the specialized method's real, measured signature.

DECISION nullable-interaction: the two triggers compose without conflict. For a position that is BOTH an
override of a bare supertype type-parameter AND nullable (`IntBox.getOrNull(): Int?`), the EXISTING
`NULLABLE_PRIMITIVE_BOXES` trigger alone already produces the correct, real, measured `Integer` descriptor
-- no ordering or precedence rule between the two triggers is needed for this shape, since the new
override-only trigger's own scope (per the parameter-position decision above, RETURN positions of a
NON-nullable primitive-backed override) never overlaps with a position `NULLABLE_PRIMITIVE_BOXES` already
handles. If both triggers were ever asked about the SAME non-nullable override return position, they would
agree (both prescribe the same boxed `java.lang.*` wrapper), so no conflict-resolution logic is required.

DECISION detection-scope: full override detection (research's own default recommendation) -- confirmed
feasible on the metadata front end WITHOUT new resolution capability, per the cross-jar feasibility finding
above (`ClasspathIndex` already spans the full transitive classpath, already resolves cross-jar `KmClass`
values, already proven on a genuinely cross-jar real-world fixture). The IR front end's own path
(`IrSimpleFunction.overriddenSymbols`) was already confirmed a standard, already-available Kotlin compiler
IR API by 61-RESEARCH.md. The only genuinely NEW work on either front end is the signature-matching pass
(matching an implementing member's declared position against the resolved supertype's own declared member,
by name+arity, to find a bare type-parameter reference) -- not classpath/jar resolution, which the metadata
front end already has.

DECISION boxing-mechanism: pickle the boxed type directly at the override position, extending
`NULLABLE_PRIMITIVE_BOXES`'s own established pattern -- but SCOPED, per the parameter-position decision
above, to RETURN positions of a non-nullable override binding to one of the 8 primitive-backed builtins
only. Parameter positions need NO new trigger at all (real kotlinc's own bridge already handles the
conversion); a nullable override return position needs no NEW trigger either (the existing
`NULLABLE_PRIMITIVE_BOXES` trigger alone already covers it). This narrows 61-RESEARCH.md's own size
estimate for 61-05's implementation: the new trigger's real surface is smaller than "every position" --
exactly one sub-shape (non-nullable, primitive-backed, RETURN-position override of a bare supertype type
parameter) needs new mapper logic at all.

DECISION cross-jar-resolution-mechanism: reuse `ClasspathIndex.kmClassOf`/`resolve` unchanged for the
metadata front end's own override-supertype lookup -- no new extraction-layer classpath-resolution
capability is needed; only a new signature-matching function consuming the already-resolved `KmClass`.
```

## Deviations from Plan

### Auto-fixed Issues

None -- plan executed exactly as written for both tasks' own scope.

### Concurrent-execution disclosure (not a deviation from THIS plan's own work, but required disclosure)

**Git-index race with a sibling Wave-1 plan (61-01 or 61-02), matching this project's own established
"disclosed, not reverted" precedent** (see prior phases' `*-GATE-EVIDENCE.md`/SUMMARY entries for the same
pattern, e.g. Phase 57/58's DOCTOR-01 sweep). Task 2's commit (`ef921842`) unintentionally also swept in two
files this plan never touched and does not own:
- `.planning/phases/61-.../evidence/61-02-inner-02-wave0-ground-truth.txt` (a sibling plan's own evidence
  file, fully-formed, not a partial write)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt` (a sibling plan's own
  extension to that file -- two new fixtures, two new tests, fully-formed, not a partial write)

Root cause: a `git add <two explicit paths>` followed by a plain `git commit` in a working tree three
plans are executing in concurrently -- `git commit` commits the FULL index at that moment, not just the
paths most recently `git add`ed, and a concurrent sibling process's own `git add` interleaved between my
`add` and my `commit`. Both swept-in files were inspected and are complete, coherent, already-passing
content (not corrupted or mid-write) belonging to a sibling plan's own Wave 0 spike (INNER-02's
shadowed-type-parameter and dangling-bare-type-parameter-return measurements). Per this project's own
established convention for this exact class of concurrent-execution artifact, this is disclosed here rather
than reverted, to avoid destroying or conflicting with the sibling plan's own in-flight work.

### Auth gates

None encountered.

## Self-Check: PASSED

- FOUND: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericOverrideBoxingGroundTruthTest.kt`
- FOUND: `.planning/phases/61-.../evidence/61-03-a10-wave0-ground-truth.txt`
- FOUND commit `76525a88` (Task 1)
- FOUND commit `ef921842` (Task 2)
- `grep -c "^DECISION" evidence/61-03-a10-wave0-ground-truth.txt` = 5 (matches acceptance criteria)
- `git diff --stat HEAD~2 HEAD -- '*/src/main'` = empty (zero production-code change, matches acceptance
  criteria and this plan's own explicit "NOT the implementation plan" scope)
- `GenericOverrideBoxingGroundTruthTest` ran green 4/4 times via
  `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.GenericOverrideBoxingGroundTruthTest"`
  (one run before assertions were finalized, three after) -- the wrapping Gradle `:test` task itself FAILED
  on the second/third/fourth attempts due to an unrelated, disclosed concurrent-execution race on the
  shared `kettle-compiler-plugin/build/test-results/test/binary/` output directory (three Wave-1 plans
  running `:kettle-compiler-plugin:test` in parallel against the same build output dir --
  `java.io.EOFException` then `NoSuchFileException` on Gradle's own binary results writer), never a failure
  of this test itself, whose own JUnit report consistently printed `PASSED`
