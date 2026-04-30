---
phase: 09-chained-call-decompilation
plan: 01
subsystem: bytecode-decompilation
tags: [asm, scalameta, inline-decompiler, chained-calls, code-generator]

# Dependency graph
requires:
  - phase: 08-result-t-support
    provides: InlineDecompiler with Delegation/Constructor/FieldAccess patterns; CodeGenerator extension and top-level inline paths

provides:
  - ChainLink case class with per-link extraArgs for multi-invoke bytecode chains
  - BodyPattern.ChainedCall(links) enum variant recognizing invokeCount >= 2 patterns
  - buildChainString helper with param-queue-based arg assignment heuristic
  - generateChainedCall extension function body generation (parse[Term] via string interpolation)
  - generateTopLevelChainedCall + buildTopLevelChainString for top-level ChainedCall bodies
  - Per-link extraArgs tracking: pendingExtraArgs resets after each non-lambda non-Intrinsics invoke

affects: [09-02, CodeGenerator, InlineDecompiler, skip-report-counts]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "ChainLink per-link extraArgs: pendingExtraArgs ListBuffer clears after each invoke, captured into ChainLink before clear"
    - "buildChainString param-queue: paramQueue0 list consumed left-to-right across all links; extraArgs appended after fnParams per link"
    - "Static first link: self is first arg, argCount-1 fnParams follow"
    - "Virtual first link: self is implicit receiver, argCount fnParams are explicit"
    - "Static subsequent link: prevExpr is first arg, argCount-1 fnParams follow"
    - "Top-level vs extension: top-level buildTopLevelChainString has no self; first static link consumes argCount params from queue"
    - "IntConstArg on append link: rendered as Char literal (10 -> '\\n')"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/InlineDecompiler.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala

key-decisions:
  - "Per-link extraArgs tracking via pendingExtraArgs ListBuffer that resets on each non-lambda visitMethodInsn: mirrors flat extraArgs for backward compat with Delegation pattern while enabling precise per-link attribution for chained patterns"
  - "buildChainString returns None when paramQueue exhausted: ambiguous chains fall through to None and CompileTestHarness acts as second safety net"
  - "Chain length limit of 3: 2-chains are dominant (85%+ of cases); 3-chains cover Math.max(Math.max(a,b),c); 4+ chains deferred to future phase"
  - "renderExtraArg: IntConstArg on append method emits Char literal; other methods emit integer literal — matches the BIPUSH 10 = newline pattern for StringBuilder/Appendable.append"
  - "Separate buildTopLevelChainString from buildChainString: top-level functions have no self receiver so first static link consumes argCount (not argCount-1) params from queue"

patterns-established:
  - "ChainLink: ordered ListBuffer in visitor, cleared after each detect cycle"
  - "generateChainedCall: string interpolation -> parse[Term].toOption (matches existing generateConstructor/generateDelegation static style)"

requirements-completed: [CHAIN-01, CHAIN-02]

# Metrics
duration: 4min
completed: 2026-04-12
---

# Phase 9 Plan 01: Chained Call Decompilation Summary

**ChainedCall BodyPattern with per-link extraArgs tracking, param-queue arg assignment, and string-interpolation Term generation for both extension and top-level inline functions**

## Performance

- **Duration:** ~4 min
- **Started:** 2026-04-12T08:45:33Z
- **Completed:** 2026-04-12T08:49:56Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments
- Added ChainLink case class with full metadata (owner/name/isStatic/isInterface/argCount/extraArgs) enabling multi-invoke chain reconstruction from bytecode
- Added BodyPattern.ChainedCall detection guard in visitEnd: fires for invokeCount >= 2, !hasJumps, !hasNew, with name filters excluding <init>/-/$ patterns
- Added generateChainedCall/buildChainString in InlineDecompiler with param-queue heuristic covering static-first, virtual-first, static-subsequent, and virtual-subsequent link patterns
- Added generateTopLevelChainedCall/buildTopLevelChainString in CodeGenerator for top-level functions where all args come from fn.parameters (no self receiver)
- All 104 existing plugin tests pass with zero regressions

## Task Commits

1. **Task 1: ChainLink data structure, visitor per-link collection, ChainedCall detection** - `0aa77ea` (feat)
2. **Task 2: generateChainedCall body generation + CodeGenerator top-level handler** - `d0b51d5` (feat)

## Files Created/Modified
- `plugin/src/main/scala/kotlininterop/InlineDecompiler.scala` - ChainLink, BodyPattern.ChainedCall, pendingExtraArgs, chainLinks, visitEnd detection, buildChainString, generateChainedCall, renderExtraArg, escapeChar
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` - generateTopLevelBody ChainedCall case, generateTopLevelChainedCall, buildTopLevelChainString, renderTopLevelExtraArg, escapeCharForChain

## Decisions Made
- Per-link extraArgs tracking uses dual-write pattern: `extraArgs` (flat, for backward compat) and `pendingExtraArgs` (per-link, clears after each invoke) both maintained simultaneously. This avoids touching the Delegation detection which depends on the flat `extraArgs`.
- buildChainString returns None when paramQueue would go negative or run out — ambiguous cases yield None rather than producing wrong code; CompileTestHarness provides secondary filtering.
- Static→static chains use prevExpr as first arg of next link (not as receiver) — matches the Math.max(Math.max(a,b),c) pattern confirmed in research.
- Chain length cap of 3: conservative per research recommendation; can be raised after validating 3-chain math patterns in integration testing.

## Deviations from Plan

None - plan executed exactly as written. The one structural deviation from the plan's pseudocode was renaming the intermediate helper from `generateChainedCall(links, params)` to `buildChainString(links, params)` to avoid a duplicate-method-name conflict (the public method is `generateChainedCall(links, fn: KotlinExtensionFunction): Option[Term]`). This is a naming clarification, not a behavior change.

## Issues Encountered
None - both compilation steps succeeded on first attempt. The non-exhaustive match warning after Task 1 (ChainedCall not yet in generateBody) was expected and resolved in Task 2.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- ChainedCall detection and body generation are fully wired for both extension and top-level functions
- Phase 09-02 can add the integration test (ChainedCallIntegrationTest) that validates method count increases by 300+ and specific chain patterns (trim/trimStart, Math.max, appendLine) produce correct Scala Terms
- The buildChainString helpers in both InlineDecompiler and CodeGenerator share the same structural pattern; if duplication is a concern for maintenance, a shared utility could be extracted in a future cleanup phase

---
*Phase: 09-chained-call-decompilation*
*Completed: 2026-04-12*
