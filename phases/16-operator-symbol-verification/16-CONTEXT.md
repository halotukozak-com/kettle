# Phase 16: Operator Symbol Verification - Context

**Gathered:** 2026-04-19
**Status:** Ready for planning

<domain>
## Phase Boundary

Phase 16 is an investigation-first phase with a branching outcome:

- **Structural verdict:** Document that mangled operator methods on relay-path inline classes (Duration, UInt, ULong, UByte, UShort) intentionally omit Scala operator symbols (+, -, *, /, %) to avoid collision with Long/Int built-ins. Close the question.
- **Bug verdict:** Identify the root cause (likely MetadataReader's HAS_OPERATOR flag not propagating for mangled member functions), implement a fix, and confirm via tests that non-relay inline class receivers now get symbol generation.

**In scope:** SYM-01, SYM-02, SYM-03 (may scale to SYM-04/05 in-flight if additional bugs surface).

**Out of scope (other phases):** NEL wrapper (Phase 18), ULR (Phase 19), @volatile refactor (Phase 20), Duration UX runtime extensions (Phase 17).

</domain>

<decisions>
## Implementation Decisions

### Acceptance criteria for verdict

**Structural verdict requires ALL of:**
- Diagnostic script output showing `fn.isOperator` counts per inline class family (e.g. UInt: 24 operators, 0 with `isOperator=true`)
- Regression test that confirms other operator symbol paths still emit correctly (e.g. `kotlinx.datetime.DateTimePeriod.+` — already generated per Features researcher)
- Written rationale in `.planning/phases/16-.../16-DECISION.md` citing `WrapperGenerator.scala:355` comment + diagnostic numbers
- PROJECT.md Out of Scope section updated with rationale

**Bug verdict requires ALL of:**
- Failing test (grep-based, asserts `def \+` appears in generated source for a specific non-relay inline class) written BEFORE fix
- Fix implemented at root cause (see "Fix strategy" below)
- Failing test now passes
- PROJECT.md Validated Requirements section updated with fix reference

### Investigation time budget

- **Open-ended** — dig until confident. No hard plan/task cap.
- **Mixed diagnostic results** (some operators have `isOperator=true`, others false) → treat as **bug**. Expected behavior: ALL Kotlin `operator fun` methods should have the flag.
- **Wildcard findings** (discover a different problem than `isOperator` flag) → **document + defer** to Phase 16.N decimal phase OR v3 backlog; do NOT rescope Phase 16 mid-flight for wildcards (rescoping is only for extensions of the current bug investigation).

### Fix strategy (if bug confirmed)

- **Root cause first:** fix in `MetadataReader` if HAS_OPERATOR flag isn't propagated for mangled member functions. Do NOT bypass by widening the emission guard in CodeGenerator.
- **Correct layering:** emission (`CodeGenerator.buildMethodDefs:465`) trusts the metadata; metadata layer is responsible for populating `isOperator`.
- **Scaling:** if investigation reveals additional bugs beyond `isOperator` propagation, ADD new requirements (SYM-04, SYM-05, ...) in-flight to Phase 16 scope. Do NOT decimal-split unless the additional work is an entire new problem category.

### Test coverage

- **Unit:** `MetadataReaderTest` — scan a synthetic classfile with a Kotlin `operator fun plus(other: UInt)` + mangled name, assert `isOperator=true` on the resulting `KotlinExtensionFunction`.
- **Integration:** generated-source grep test asserting `def \+` appears in the `_ktInterop` extension block for a specific non-relay inline class family (e.g. `kotlinx.datetime.DateTimePeriod` stays as the positive control; whatever fails → the fix target).
- **No runtime test required** — symbol emission is compile-time only; if generated source compiles and contains `def +`, the feature works.

### Documentation evolution

- **Always update PROJECT.md** at phase end — regardless of verdict:
  - Structural → append to Out of Scope with rationale
  - Bug → append to Validated Requirements with reference
- Don't defer documentation updates to `/gsd:complete-milestone`; capture the decision while context is fresh.

### Claude's Discretion

- Exact shape of the diagnostic script (Scala test vs. Scala CLI runner vs. inline REPL)
- Whether to put diagnostic output in `.planning/phases/16-.../16-DIAGNOSTIC.md` or inline in the plan SUMMARY
- Whether to write the diagnostic as a throwaway in `example/` or as a persistent test in `plugin/test/`
- Exact grep regex for the integration test

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project-level
- `.planning/PROJECT.md` — core invariant + v2.2 milestone
- `.planning/REQUIREMENTS.md` — SYM-01..03 requirement text
- `.planning/STATE.md` — current milestone status

### Research (v2.2 synthesis)
- `.planning/research/SUMMARY.md` — 4-researcher reconciliation; diagnostic-first approach
- `.planning/research/STACK.md` — hypothesis: relay path intentionally suppresses symbols (WrapperGenerator.scala:355 comment)
- `.planning/research/FEATURES.md` — confirms `kotlinx_datetime_extensions.scala:64` DOES generate `def +` for DateTimePeriod (positive control)
- `.planning/research/ARCHITECTURE.md` — identifies MetadataReader isOperator flag as likely root cause
- `.planning/research/PITFALLS.md` — warns verification requires grepping generated source, not just calling `a.plus(b)` in tests

### Key source files Phase 16 will investigate
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — lines 434 (`operatorMap`), 465 + 480 (isOperator gate), 557-565 (buildMethodDef nameOverride)
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` — where KmFunction HAS_OPERATOR flag is translated to `KotlinExtensionFunction.isOperator`
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` — lines 355 (relay path comment explaining symbol suppression), renderConflictingWrapper vs renderConflictingRelay
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlinx_datetime_extensions.scala` — positive control (def + generated)
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlin_time_extensions.scala` — suspect case (Duration extensions, named forms only)

### Phase 11-15 context (carries forward)
- `.planning/phases/14-inlineclassmangledmethod-proxy/14-CONTEXT.md` — original operator symbol spec (never verified against actual output)
- `.planning/phases/14-inlineclassmangledmethod-proxy/14-VERIFICATION.md` — Phase 14 "passed" verification (but did not check symbol emission specifically)

### Tests Phase 16 may add
- `plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala` — new synthetic-classfile test for isOperator
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — grep-based integration test for `def \+` emission
- `.planning/phases/16-operator-symbol-verification/16-DECISION.md` — new doc with verdict + rationale

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **`operatorMap`** at CodeGenerator.scala:434 — Maps Kotlin names to Scala symbols (plus→+, minus→-, times→*, div→/, rem→%). Already exists; emission gated on `fn.isOperator`.
- **`buildMethodDefs`** at CodeGenerator.scala:457 — Two branches (lines 465 impl-path, 480 non-impl-path) both check `if fn.isOperator`. Consistent gate.
- **`nameOverride`** mechanism at CodeGenerator.scala:557-565 — Used to pass Scala operator symbol as method name; ready for use if fix enables more paths.
- **`hasConflictingKotlinClassfile`** at WrapperGenerator.scala:402 — Determines relay vs non-relay path; comment at :355 documents relay suppression of symbols.

### Established Patterns
- **Root-cause fixes in correct layer**: Phase 11 @deprecated bug (hotfix c6c4dcc) was fixed in CodeGenerator where the emission happens, not upstream. Phase 16 is the opposite: if isOperator flag is wrong, fix in MetadataReader where the flag is set.
- **RED/GREEN TDD**: all prior v2.1 phases used failing test → fix → passing. Phase 16 continues this.
- **Positive controls**: `kotlinx_datetime_extensions.scala` line 64 (`def +` on DateTimePeriod) confirms one path works; use as baseline for regression checks.

### Integration Points
- MetadataReader → Model.KotlinExtensionFunction.isOperator (field populated by ASM/metadata scan)
- CodeGenerator.buildMethodDefs reads `fn.isOperator` → operatorMap lookup → nameOverride emission
- No other integration points for Phase 16 — investigation scope is narrow

</code_context>

<specifics>
## Specific Ideas

- Diagnostic should output a small table: one row per inline class family (UInt, ULong, UByte, UShort, Duration, DateTimePeriod) × one column per operator name × {isOperator=true, false}. Enables at-a-glance triage.
- The positive control case (DateTimePeriod gets `def +`) is documented at `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlinx_datetime_extensions.scala:64` — use this as anchor.
- If the fix lands in MetadataReader, the companion test should synthesize (via ASM) a minimal classfile that mimics an inline class operator method with a mangled name, rather than depending on kotlin-stdlib (keeps unit test fast and isolated).
- Rename `16-DECISION.md` to `16-VERDICT.md` if the file conflicts with verification convention; either is fine.

</specifics>

<deferred>
## Deferred Ideas

- Operator symbols on RELAY types (Duration, UInt, etc.) — structural per WrapperGenerator.scala:355 comment; will stay in Out of Scope regardless of Phase 16 verdict
- Widening emission guard beyond isOperator check — explicitly rejected as layering violation; correct fix is in MetadataReader
- Runtime tests for `a + b` syntax — not needed; compile-time grep is sufficient proof
- Extending operator generation to unary symbols / compareTo-derived relational ops — out of Phase 16 scope (covered by v2.1 Phase 14 if they're missing)

</deferred>

---

*Phase: 16-operator-symbol-verification*
*Context gathered: 2026-04-19*
