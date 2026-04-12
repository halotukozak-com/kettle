---
phase: 10-comparison-conditional-regression
plan: 01
subsystem: bytecode-decompiler
tags: [asm, scala-meta, inline-decompiler, kotlin-stdlib, comparison-conditional, if-icmp]

# Dependency graph
requires:
  - phase: 09-chained-call-decompilation
    provides: ChainedCall BodyPattern, InlineBodyVisitor chain tracking, buildChainString logic

provides:
  - BodyPattern.ComparisonConditional(opcode, thenIsParam) enum case in InlineDecompiler
  - visitMethod expansion to accept public static final methods (not just private static)
  - comparisonJumpOpcode and hasTypeCmp tracking in InlineBodyVisitor
  - generateComparisonConditional and opcodeToScalaOp private methods
  - ComparisonConditionalIntegrationTest — 4-test regression gate (40 detected, 16 delta)

affects:
  - CodeGenerator (uses BodyPattern dispatch — must handle ComparisonConditional via generateBody)
  - Any future phases that add new BodyPattern cases or visit additional access modifiers

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Opcode negation: JVM branch opcode describes ELSE condition, Scala condition is negated"
    - "visitEnd outer guard relaxed to also process invokeCount==0 with hasJumps (pure-numeric coerce pattern)"
    - "visitMethod expanded to public static final — Kotlin 2.x stdlib coerce methods are not private"
    - "Two detection sub-patterns: pure IF_ICMP* (no invoke) and compareTo + IFGE/IFLE (Comparable T)"

key-files:
  created:
    - plugin/src/test/scala/kotlininterop/ComparisonConditionalIntegrationTest.scala
  modified:
    - plugin/src/main/scala/kotlininterop/InlineDecompiler.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala (scalafmt whitespace only)

key-decisions:
  - "Remove redundant given Dialect from ComparisonConditionalIntegrationTest: package-level given conflicts with ChainedCallIntegrationTest in same package scope; rely on the single given already declared in ChainedCallIntegrationTest"
  - "visitMethod expansion to isStaticFinal || isPrivateStatic unlocks coerceAtLeast/coerceAtMost (public static final in Kotlin 2.x, not @InlineOnly/private as assumed)"
  - "hasReturn redundant in pure-IF_ICMP* detection guard inside visitEnd (outer guard already requires hasReturn), but included for clarity — no correctness issue"
  - "Delta threshold calibrated at 10 (conservative): actual run shows delta=16, 40 patterns detected"

patterns-established:
  - "Opcode-negation mapping: opcodeToScalaOp maps JVM branch opcode to Scala operator for then-branch (IF_ICMPGE → < because IF_ICMPGE jumps to else when a >= b)"
  - "No-invoke pattern: visitEnd now handles invokeCount==0 with hasJumps for pure primitive comparison methods"

requirements-completed: [COMP-01, COMP-02, COMP-03, COMP-04]

# Metrics
duration: 10min
completed: 2026-04-12
---

# Phase 10 Plan 01: Comparison Conditional Summary

**ComparisonConditional BodyPattern with IF_ICMP*/compareTo detection, opcodeToScalaOp negation mapping, and 4-test integration gate yielding 40 detections and +16 verified inline methods**

## Performance

- **Duration:** ~10 min
- **Started:** 2026-04-12T12:34:59Z
- **Completed:** 2026-04-12T12:39:20Z
- **Tasks:** 2
- **Files modified:** 3 (InlineDecompiler.scala, CodeGenerator.scala fmt, ComparisonConditionalIntegrationTest.scala)

## Accomplishments

- Added `BodyPattern.ComparisonConditional(opcode, thenIsParam)` enum case and full pipeline support (detection + body generation)
- Expanded `visitMethod` to accept `ACC_PUBLIC | ACC_STATIC | ACC_FINAL` methods, unlocking `coerceAtLeast`/`coerceAtMost` and similar stdlib functions that are NOT `@InlineOnly`/private in Kotlin 2.x
- Implemented `opcodeToScalaOp` with correct JVM branch opcode negation (IF_ICMPGE → `<` produces `if (self < min) min else self`)
- All 4 integration tests pass: 40 patterns detected, 66 bodies generated, delta +16 verified inline methods, 0 malformed terms
- Full plugin suite passes: 112 tests (108 existing + 4 new), zero regressions

## Task Commits

1. **Task 1: Add ComparisonConditional BodyPattern with detection and body generation** — `adad557` (feat)
2. **Task 2: ComparisonConditionalIntegrationTest — 4-test regression gate** — `94e2e0b` (test)

**Plan metadata:** (docs commit to follow)

## Files Created/Modified

- `plugin/src/main/scala/kotlininterop/InlineDecompiler.scala` — ComparisonConditional enum case, visitMethod expansion, comparisonJumpOpcode/hasTypeCmp fields, visitJumpInsn/visitInsn expansion, visitEnd guard relaxation + two new detection entries, generateBody dispatch, generateComparisonConditional + opcodeToScalaOp methods
- `plugin/src/test/scala/kotlininterop/ComparisonConditionalIntegrationTest.scala` — 4-test regression gate (detection count, body generation, delta verified-inline, syntax validity)
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — scalafmt whitespace reformatting only (pre-existing drift)

## Decisions Made

- **Remove given Dialect duplicate:** `ComparisonConditionalIntegrationTest` initially declared `given scala.meta.Dialect = scala.meta.dialects.Scala3` at package level, conflicting with the identical given in `ChainedCallIntegrationTest`. Removed from new file — single package-scope given suffices.
- **visitMethod expansion scope:** Changed from `ACC_PRIVATE && ACC_STATIC` to `(ACC_STATIC && ACC_FINAL) || (ACC_PRIVATE && ACC_STATIC)`. This is safe because existing detection guards (`!hasJumps` for Delegation, `isLambdaInvoke` for ConditionalSelf etc.) prevent false positives from newly-visited methods.
- **Delta threshold:** Set at 10 conservatively per research guidance. Actual delta is 16.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Removed duplicate given Dialect declaration**
- **Found during:** Task 2 (ComparisonConditionalIntegrationTest compilation)
- **Issue:** New test file declared `given scala.meta.Dialect` at package level, but `ChainedCallIntegrationTest` already declares the same given in the same package. Scala 3 compiler reported ambiguous implicit: "both given_Dialect and given_Dialect$1 match scala.meta.Dialect"
- **Fix:** Removed the `given` declaration from `ComparisonConditionalIntegrationTest.scala`; the given from ChainedCallIntegrationTest is sufficient for the whole package
- **Files modified:** plugin/src/test/scala/kotlininterop/ComparisonConditionalIntegrationTest.scala
- **Verification:** All 4 tests compile and pass
- **Committed in:** 94e2e0b (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 - compile bug in test file)
**Impact on plan:** Minimal — the plan's code template included the given declaration without anticipating the package-scope conflict with ChainedCallIntegrationTest. Fix is straightforward and does not change test semantics.

## Issues Encountered

- `scalafmt` flagged `InlineDecompiler.scala` and `CodeGenerator.scala` as unformatted before the task 1 commit. Applied `sbt plugin/scalafmt` to auto-format. CodeGenerator.scala changes are whitespace-only (line-wrapping two long method signatures). Both files compiled cleanly after formatting.

## Next Phase Readiness

- ComparisonConditional support is complete; Phase 10 plan 01 is the only plan in this phase
- All success criteria met: 40 detections (>= 10), +16 delta (>= 10), 0 malformed, 112 plugin tests green
- COMP-04 was calibrated in research to ~16 — actual count is exactly 16 after CodeGenerator filtering; delta gate of 10 is a robust regression floor

---
*Phase: 10-comparison-conditional-regression*
*Completed: 2026-04-12*
