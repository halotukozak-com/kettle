# Phase 3: Universal Coverage - Research

**Researched:** 2026-04-08
**Domain:** Kotlin-to-Scala extension generator — end-to-end validation across 4 target jars
**Confidence:** HIGH (primary sources: full codebase audit + prior phase artifacts)

---

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Failure triage strategy**
- Fix heuristics where possible — analyze compile-failures.txt, identify patterns, add new heuristic checks. Compile-test removals are acceptable only for genuinely unpredictable failures.
- Fixed 3 rounds of run → analyze failures → fix heuristics → rerun. After 3 rounds, accept remaining compile-test removals as edge cases.

**Method count target**
- Soft target of 900+ (up from 779 baseline). If the universal generator produces 850+ with zero errors, that's acceptable. Quality over quantity.
- Per-jar expectations: Claude's discretion based on actual jar sizes.

**New method test coverage**
- Compile-test is sufficient — the compile-test guarantees all generated code compiles. No new tests for individual new methods.
- Full suite (`sbt test`) as final gate: Claude's discretion on whether to re-run 526 existing tests.

**End-to-end validation process**
- Zero errors in final output — after compile-test removes failing methods, the shipped .scala files compile cleanly. compile-failures.txt may have entries, but output is clean.
- Use existing sbt build — run `sbt compile` on each module (kotlin, arrow, datetime, example). The sbt plugin already generates extensions per-module. If it compiles, the jar passes.

### Claude's Discretion

- Per-jar method count expectations
- Whether to re-run 526 existing tests as Phase 3 gate
- Which heuristic patterns to fix vs. accept as compile-test removals
- Iteration strategy within the 3 rounds

### Deferred Ideas (OUT OF SCOPE)

None — discussion stayed within phase scope.
</user_constraints>

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| COV-01 | kotlin-stdlib generates zero compilation errors | compile-test + heuristic triage loop on kotlin-stdlib jar |
| COV-02 | arrow-core generates zero compilation errors | compile-test + heuristic triage loop on arrow-core-jvm jar |
| COV-03 | kotlinx-datetime generates zero compilation errors | compile-test + heuristic triage loop on kotlinx-datetime-jvm jar |
| COV-04 | kotlinx-io generates zero compilation errors | compile-test + heuristic triage loop on kotlinx-io-core-jvm jar |
| COV-05 | Generated method count increases from 779 to 900+ | Heuristic improvements reduce false-positive skips; new methods pass compile-test |
</phase_requirements>

---

## Summary

Phase 3 is fundamentally a triage-and-fix loop, not an architecture phase. Phases 1 and 2 already built all the infrastructure: `CompileTestHarness` validates generated Scala and removes failures, `GeneratorMain` writes `compile-failures.txt` alongside output, `SkipReason` tracks every skip with a category, and the `allowedReceivers` whitelist has been removed entirely. The only work remaining is running the four-jar end-to-end pipeline, reading what still fails, improving heuristics to prevent false skips and fix real failures, and iterating — up to 3 rounds — until `sbt example/compile` passes cleanly.

The key integration insight is that all four target jars run through a **single** `generateKotlinExtensions` task in the `example` module of `build.sbt`. The jar filter `f.getName.contains("kotlin") || f.getName.contains("arrow")` already captures all four: kotlin-stdlib, arrow-core-jvm, kotlinx-datetime-jvm, and kotlinx-io-core-jvm. The compile-test runs inside `GeneratorMain` as step 5b; zero compilation errors is guaranteed structurally as long as compile-test is not disabled. The real question for Phase 3 is how many methods survive (vs. being removed by compile-test as `CompileTestFailure`), and whether heuristic improvements can save any of them.

**Primary recommendation:** Run `sbt example/compile`, read `compile-failures.txt` from the sourceManaged output dir, categorize by error pattern, fix heuristics in `CodeGenerator.scala`, and repeat. Three rounds max before accepting remaining failures as edge cases.

---

## Standard Stack

### Core (all already in place — no new dependencies needed)

| Component | Location | Purpose |
|-----------|----------|---------|
| `CompileTestHarness` | `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala` | Validates generated .scala files, removes failing defs, returns `CompileTestResult` |
| `GeneratorMain` | `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` | 8-step pipeline; wires compile-test, writes compile-failures.txt |
| `CodeGenerator` | `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` | Heuristic filter chain via `trackFilter`; main target for improvements |
| `SkipReason` | `plugin/src/main/scala/kotlininterop/SkipReason.scala` | 13-category enum; add new cases if new failure categories emerge |
| `TypeMapper` | `plugin/src/main/scala/kotlininterop/TypeMapper.scala` | `toScalaType` / `toScalaTypeBoxed`; extend class name map for new types |
| `build.sbt` `example` module | `build.sbt:64-103` | Triggers generation for all 4 jars via `generateKotlinExtensions` |

### Compile command for end-to-end validation

```bash
sbt example/compile
```

The `example` module depends on `runtime`, `arrow`, `datetime` and declares kotlinx-io as a library dependency. Its `generateKotlinExtensions` task processes all Kotlin/Arrow jars on the compile classpath. If `sbt example/compile` exits 0, COV-01 through COV-04 are met.

### Read compile-failures.txt

After `sbt example/compile`, find failures at:
```
example/target/scala-3.6.4/src_managed/main/kotlin-interop/compile-failures.txt
```

Format: `filename.scala: methodName — error message`

---

## Architecture Patterns

### The 3-Round Triage Loop

```
Round N:
  1. sbt example/compile          → triggers GeneratorMain
  2. Read compile-failures.txt    → categorize by error message pattern
  3. Fix one heuristic category   → add trackFilter or extend TypeMapper
  4. sbt plugin/assembly          → rebuild fat jar (needed before next generate)
  5. Repeat until: no new failure categories OR round 3 exhausted
```

After 3 rounds: accept remaining `CompileTestFailure` entries — output is clean by construction.

### Heuristic Fix Location: CodeGenerator.scala filter chain

The `filtered` val in `generateFilesFull` is a pipeline of `trackFilter` calls (lines 74-124). New skip rules are added as additional `.pipe(trackFilter(...))` stages:

```scala
// Example: new heuristic added in Phase 3
.pipe(trackFilter(_)(ext =>
  if someNewBadPattern(ext)
  then Some(SkipReason.InternalOrUnsupported(s"NewPattern(${ext.name})")) else None))
```

New `SkipReason` cases may be added to `SkipReason.scala` if the failure category is genuinely distinct. Reuse existing cases (`InternalOrUnsupported`, `BoxingMismatch`, etc.) when the semantic fits.

### TypeMapper Extension Pattern

For new Kotlin types not yet in `classNameMap`:

```scala
// TypeMapper.scala, classNameMap
"kotlinx/io/Buffer"       -> "kotlinx.io.Buffer",
"arrow/core/Option"       -> "arrow.core.Option",
// etc.
```

Unmapped types fall through to `parseFqn(cls.replace('/', '.'))` — usually correct for top-level JVM classes but can fail for inner classes or primitives-as-types.

### Build.sbt Jar Filter (already covers all 4 jars)

```scala
val kotlinJars = cp.filter(f =>
  f.getName.endsWith(".jar") && (f.getName.contains("kotlin") || f.getName.contains("arrow"))
)
```

- `kotlin-stdlib-2.1.20.jar` — matches "kotlin"
- `arrow-core-jvm-2.1.2.jar` — matches "arrow"
- `kotlinx-datetime-jvm-0.6.2.jar` — matches "kotlin" (substring of "kotlinx")
- `kotlinx-io-core-jvm-0.6.0.jar` — matches "kotlin" (substring of "kotlinx")

No build.sbt changes needed for jar coverage.

### Anti-Patterns to Avoid

- **Disabling compile-test to get a green sbt compile**: The invariant is zero errors in shipped output, not zero calls to the compiler. `kettle.compileTest=false` is for fast iteration only, never for measuring coverage.
- **Adding types to `problematicReceivers`**: This was emptied in Phase 2 deliberately. Prefer heuristic skips with `SkipReason.InternalOrUnsupported` over blacklisting whole receiver types.
- **Adding entries to `unsupportedReceiverTypes` without verification**: Only truly unrepresentable JVM types (KFunction, Continuation, etc.) belong there.
- **Counting methods without regeneration**: The cache mechanism (`.kotlin-interop-cache`) skips generation when jars are unchanged. Delete cache or touch a jar to force regeneration when measuring count.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Detecting compilation errors | Custom parser for error output | `CompileTestHarness.validate()` already exists | Phase 2 built this; it removes failing defs precisely via scalameta |
| Failure categorization | Custom grep on compile-failures.txt | `SkipReason` enum + `formatSkipReport` | Phase 1/2 built complete skip tracking; just add new `SkipReason` cases |
| Type mapping for new Kotlin types | Hardcoded String substitution | `TypeMapper.classNameMap` extension | TypeMapper handles nullable, generic args, function types consistently |
| Re-running after each fix | Custom shell script | `sbt ~example/compile` (watch mode) | sbt already handles incremental rebuild of plugin fat jar on change |

---

## Common Pitfalls

### Pitfall 1: Compiler ICE (Internal Compiler Error)
**What goes wrong:** The Scala 3 compiler crashes outright on some generated patterns — not a compile error, a JVM exception from inside dotc. The ICE is caught by the `try/catch` in `CompileTestHarness` and the whole compile-test pass is aborted with a warning, leaving unvalidated code in output.
**Why it happens:** Some generated extension blocks hit edge cases in Scala 3's type checker (known: see PROJECT.md constraints). Certain receiver/type parameter combinations trigger internal assertions.
**How to avoid:** When a warning like `compile-test infrastructure failure:` appears in stderr, treat it as a heuristic gap, not a passing result. The method that caused it must be heuristically skipped before it reaches compile-test.
**Warning signs:** `CompileTestResult.warning` is `Some(...)` in the output log.

### Pitfall 2: Stale fat jar cache
**What goes wrong:** `sbt example/compile` uses a cached copy of the plugin fat jar. Editing `CodeGenerator.scala` and recompiling without rebuilding the assembly causes the old generator to run.
**Why it happens:** The `generateKotlinExtensions` task depends on `(plugin / assembly).value`, so it does rebuild — but sbt's incremental compilation won't always detect this as a source change for the example module.
**How to avoid:** After modifying any generator source, run `sbt plugin/assembly example/generateKotlinExtensions example/compile` explicitly rather than just `sbt example/compile`.

### Pitfall 3: compile-failures.txt from previous run
**What goes wrong:** Reading a stale `compile-failures.txt` from a prior run leads to fixing already-resolved issues.
**Why it happens:** File is only overwritten (not deleted) when there are new failures; if a run produces zero failures, the file from the previous run remains.
**How to avoid:** Delete `compile-failures.txt` before each run, or check its modification timestamp against the most recent `sbt example/compile` invocation.

### Pitfall 4: Counting generated methods from the wrong source
**What goes wrong:** Method count measured from `lastSkippedMethods` size or from skip report totals instead of from generated file line count, yielding incorrect 900+ baseline comparison.
**Why it happens:** The baseline 779 is the count of generated extension defs in .scala files, not a function of skipped methods.
**How to avoid:** Count `def ` occurrences in generated .scala files, or rely on the skip report's generated count printed to stderr: `Generated N Scala files` combined with per-file def count. The most reliable single number is the count printed from `sbt test` integration tests in the example module.

### Pitfall 5: kotlinx-io buffer and source receiver type ambiguity
**What goes wrong:** `kotlinx.io.Buffer` implements both `Source` and `Sink`. Extensions on `Source` and `Sink` may generate conflicting extension blocks when merged by Scala receiver.
**Why it happens:** The `mergedFnsByScalaReceiver` grouping in `CodeGenerator.renderPackageFile` maps multiple Kotlin receiver classes to the same Scala type. If `Buffer`, `Source`, and `Sink` collapse to the same Scala type via `TypeMapper`, methods may be deduplicated incorrectly.
**How to avoid:** Watch for `<unknown>` entries in compile-failures.txt on kotlinx.io files. This indicates the receiver merging produced conflicts that can't be attributed to individual defs.

### Pitfall 6: Arrow's raise/effect DSL types
**What goes wrong:** Arrow 2.x introduces `Raise` context receivers and `Effect` types that depend on `arrow/core/raise/RaiseAccumulate` — already listed in `unsupportedTopLevelTypes`. Extensions on `Raise`-receiver types will likely fail compile-test or be heuristically skipped.
**Why it happens:** `Raise<E>` is a Kotlin context receiver pattern; it has no direct Scala 3 equivalent in the current generator.
**How to avoid:** If `arrow/core/raise/Raise` or related types appear in compile-failures.txt, add them to `unsupportedReceiverTypes` rather than spending rounds trying to generate them. This is a known limitation (v2 deferred).

---

## Code Examples

### Reading compile-failures.txt output format

```
// Example compile-failures.txt entry (actual format from GeneratorMain.writeFile):
kotlin_collections_extensions.scala: sortedWith — value sortedWith is not a member of ...
arrow_core_extensions.scala: traverse — type mismatch; found: arrow.core.Option[T], required: ...
kotlinx_io_extensions.scala: <unknown> — ... (cannot attribute to specific def)
```

### Adding a new heuristic skip (CodeGenerator.scala pattern)

```scala
// Source: CodeGenerator.scala, generateFilesFull filtered pipeline
.pipe(trackFilter(_)(ext =>
  if ext.receiverType.className.startsWith("arrow/core/raise/")
  then Some(SkipReason.InternalOrUnsupported(s"ArrowRaise(${ext.name})")) else None))
```

### Triggering regeneration (clearing cache)

```scala
// The cache file is in the output dir:
// example/target/scala-3.6.4/src_managed/main/kotlin-interop/.kotlin-interop-cache
// Delete it to force regeneration:
rm example/target/scala-3.6.4/src_managed/main/kotlin-interop/.kotlin-interop-cache
sbt example/compile
```

### Measuring method count from generated files

```bash
# Count def declarations in generated extension files
grep -r "^\s*def " example/target/scala-3.6.4/src_managed/main/kotlin-interop/*.scala | wc -l
```

### Disabling compile-test for fast heuristic iteration

```bash
# Disable compile-test to iterate heuristics without waiting for dotc
sbt -Dkettle.compileTest=false example/compile
# Then re-enable to validate final output:
sbt example/compile
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `allowedReceivers` whitelist (~40 types) | No whitelist — all receivers pass heuristic checks | Phase 2 | All 4 jars now processed unconditionally |
| `problematicReceivers` with 4 unsigned array types | `problematicReceivers = Set.empty` | Phase 2 plan 02-02 | Unsigned arrays pass compile-test |
| Static `genericTypes` set (~30 entries) | Dynamic `hasUnboundTypeParams` check | Phase 1 | Catches raw generics without manual maintenance |
| No validation — compile errors in output | `CompileTestHarness` removes failing defs | Phase 2 plan 02-01 | Zero compilation errors guaranteed structurally |
| No skip reporting | `formatSkipReport` writes categorized stderr summary | Phase 2 plan 02-01 | Visibility into what gets skipped and why |

**Already done (no Phase 3 action needed):**
- `kotlin/Array` removed from `problematicReceivers` — Phase 1
- `toScalaTypeBoxed` wired for boxing detection — Phase 1
- `isDeprecatedWithAlternative` ASM-based detection — Phase 1
- `buildEffectiveClasspath` for sbt test environment — Phase 2
- `formatSkipReport` as `private[kotlininterop]` for unit testing — Phase 2

---

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | munit 1.0.3 (sbt TestFramework) |
| Config file | `build.sbt` (testFrameworks setting in `plugin` and `example` projects) |
| Quick run command | `sbt plugin/test` (526 unit tests, ~2 min) |
| Full suite command | `sbt test` (all modules) |
| Compilation gate | `sbt example/compile` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COV-01 | kotlin-stdlib generates zero compilation errors | smoke (compile) | `sbt example/compile` | ✅ (build task) |
| COV-02 | arrow-core generates zero compilation errors | smoke (compile) | `sbt example/compile` | ✅ (build task) |
| COV-03 | kotlinx-datetime generates zero compilation errors | smoke (compile) | `sbt example/compile` | ✅ (build task) |
| COV-04 | kotlinx-io generates zero compilation errors | smoke (compile) | `sbt example/compile` | ✅ (build task) |
| COV-05 | Method count >= 850 (soft 900+) | manual count | `grep -r "^\s*def " .../kotlin-interop/*.scala \| wc -l` | ✅ (generated files) |

Note: COV-01 through COV-04 are validated collectively via `sbt example/compile`. The `generateKotlinExtensions` task processes all four jars in a single invocation; `CompileTestHarness` removes failures before writing output, so the compile step passing == zero errors in output.

### Sampling Rate
- **Per heuristic fix:** `sbt plugin/assembly example/compile` (regenerate + validate)
- **Per round completion:** `sbt plugin/test` (verify 526 existing tests still pass)
- **Phase gate:** `sbt test` full suite green before `/gsd:verify-work`

### Wave 0 Gaps

None — existing test infrastructure covers all phase requirements. The compile-gate (`sbt example/compile`) and existing 526 unit tests collectively validate all COV requirements. No new test files need to be created before implementation.

---

## Open Questions

1. **Actual current failure count per jar**
   - What we know: The generator produces zero compilation errors structurally (compile-test removes them), but we don't know how many methods are currently removed by compile-test vs. heuristic skips.
   - What's unclear: Whether the existing heuristics already produce 850+ methods, or whether Phase 3 work is needed to reach that target.
   - Recommendation: Run `sbt example/compile` as the first act of the plan to establish baseline. This is the primary discovery step.

2. **Arrow 2.x Raise/Effect DSL receiver coverage**
   - What we know: `arrow/core/raise/RaiseAccumulate` is in `unsupportedTopLevelTypes` for top-level functions. `Raise` receiver types are not explicitly filtered.
   - What's unclear: Whether Arrow 2.x introduces enough `Raise`-receiver extensions to show up as a significant compile-failure category.
   - Recommendation: In round 1 triage, check for `arrow/core/raise/` prefixed classes in failures and add to `unsupportedReceiverTypes` if needed.

3. **kotlinx-io Source/Sink receiver merge conflicts**
   - What we know: `Buffer` implements both interfaces; the `mergedFnsByScalaReceiver` grouping may collapse these.
   - What's unclear: Whether this causes `<unknown>` compile failures that can't be attributed to individual defs.
   - Recommendation: If `<unknown>` entries appear for kotlinx.io files, investigate the receiver merge logic in `CodeGenerator.renderPackageFile` (lines 174-178).

---

## Sources

### Primary (HIGH confidence)
- Full codebase audit: `plugin/src/main/scala/kotlininterop/*.scala` — direct reading of all implementation files
- `build.sbt` — module structure, jar filtering logic, test framework setup
- `.planning/phases/03-universal-coverage/03-CONTEXT.md` — locked decisions and phase constraints
- `.planning/REQUIREMENTS.md` — COV-01 through COV-05 definitions
- `.planning/PROJECT.md` — constraints, key decisions, validated state post Phase 2
- `.planning/STATE.md` — accumulated decisions and blockers (Scala 3 ICE note)

### Secondary (MEDIUM confidence)
- `.planning/phases/02-validation-architecture/02-CONTEXT.md` — Phase 2 design decisions (compile-test, skip report)
- Example test files (`KotlinxIOTest.scala`, `ArrowKtTest.scala`) — demonstrates what currently works

### Tertiary (LOW confidence)
- None required — all research grounded in direct codebase inspection.

---

## Metadata

**Confidence breakdown:**
- Phase domain: HIGH — Phase 3 is entirely internal; no external libraries or APIs to research
- Standard stack: HIGH — all components already exist; verified by direct file reading
- Architecture: HIGH — pipeline structure read directly from `GeneratorMain.scala` and `CodeGenerator.scala`
- Pitfalls: MEDIUM — ICE and kotlinx.io receiver merge are inferred from code structure + PROJECT.md warnings; actual failure patterns will only be known after first run

**Research date:** 2026-04-08
**Valid until:** Stable (no external dependencies; valid until codebase changes)
