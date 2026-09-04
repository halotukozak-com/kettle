---
phase: 06-extension-functions-objects
plan: 03
subsystem: testing
tags: [tasty, scala3, extension-methods, sip-54, pickler, kettle-tasty-emitter]

# Dependency graph
requires:
  - phase: 06-extension-functions-objects
    provides: "06-01's frozen EXTENSION_MODIFIER_TAG/EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS/EXTENSION_WITH_OWN_PARAMS_CLAUSE_TAGS ground truth, and 06-02's Scala3DefDef.receiverParam model field"
provides:
  - "Scala3TreePickler.defDef() emits the receiver PARAM clause, the conditional SPLITCLAUSE separator, and the trailing EXTENSION modifier byte, matching 06-01's frozen constants exactly"
  - "ExtensionShapeAcceptanceTest: real-scalac proof (both matrix legs) that a Kettle-emitted extension method resolves via dot-syntax, that the untagged negative control is genuinely rejected, and that two same-named extensions on different receivers import together per the measured per-version SIP-54 capability"
affects: [06-06-acceptance]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Receiver clause computed before the own-params clause so its name is interned first (Kotlin val top-to-bottom evaluation order), mirroring the 03-03 intern-order lesson"
    - "Trailing Modifier* flags block for defDef(), mirroring pickleClass()'s CASE/ENUM/SEALED/TRAIT/ABSTRACT idiom"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionShapeAcceptanceTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt

key-decisions:
  - "defDef() reads def.receiverParam directly off the model (no signature change, no call-site edits) per 06-RESEARCH.md Open Questions item 3"
  - "ClassPickler.kt stayed a zero-line diff; GOLDEN_BOX_ASTS and SOLO_PRE_ENUM_ASTS both remain byte-identical, proving non-extension defs are unaffected"
  - "ExtensionShapeAcceptanceTest's EXT-02 rung asserts the TRUE per-version-measured SIP-54 outcome (rejection on 3.3.8, success on 3.8.4) via ExtensionGroundTruthTest.MEASURED_SIP54_MINIMUM_SCALA_MINOR, rather than the plan's original literal 'always succeeds' wording -- consistent with 06-01's own measurement-wins correction"

requirements-completed: []  # EXT-01/EXT-02 deliberately remain [ ] Pending -- only 06-06 may close them

# Metrics
duration: ~35min (across a session-limit interruption; Task 1 committed in a prior session, Task 2 completed and verified in this session)
completed: 2026-08-26
---

# Phase 06 Plan 03: Extension-method pickler + real-scalac shape acceptance Summary

**`Scala3TreePickler.defDef()` now emits the measured extension-method TASTY shape (receiver `PARAM` clause, conditional `SPLITCLAUSE`, trailing `EXTENSION` byte), proven live by a 5-test real-scalac acceptance suite that resolves a Kettle-emitted extension method via dot-syntax on both CI matrix legs and genuinely rejects the same method when untagged.**

## Performance

- **Duration:** ~35 min of active work (Task 1 committed 2026-08-26T13:25Z in a prior session that was killed by a usage limit; Task 2 resumed, verified, and committed 2026-08-26T16:03Z in this session)
- **Tasks:** 2/2 completed
- **Files modified:** 3 (1 production file, 2 test files, 1 of which is new)

## Accomplishments

- `Scala3TreePickler.defDef()` writes `PARAM(receiver) [SPLITCLAUSE PARAM*|EMPTYCLAUSE] <returnType> EXTENSION` for a
  `Scala3DefDef` carrying a `receiverParam`, exactly matching 06-01's frozen `ExtensionGroundTruthTest` constants
  (`EXTENSION_MODIFIER_TAG`, `EXTENSION_ZERO_OWN_PARAMS_CLAUSE_TAGS`, `EXTENSION_WITH_OWN_PARAMS_CLAUSE_TAGS`) — the
  receiver clause is written first (interning its name before any own parameter's name, mirroring the 03-03
  intern-order lesson), `SPLITCLAUSE` is written only when the own clause is non-empty, and `EXTENSION` is the LAST
  child, written after the return-type tree.
- Zero-diff guarantee held: a `Scala3DefDef` with `receiverParam == null` still pickles byte-identically —
  `GOLDEN_BOX_ASTS`/`SOLO_PRE_ENUM_ASTS` guard tests in `Scala3TreePicklerTest` stayed green, and `ClassPickler.kt`
  stayed a zero-line diff.
- `ExtensionShapeAcceptanceTest` (5 tests, `kettle-tasty-emitter`) hand-builds `Box`/`Money` receiver classes and
  `BoxExt`/`MoneyExt`/`BoxPlain` extension-method objects, then proves through a REAL scalac (both
  `-PscalaTestVersion=3.3.8` and `=3.8.4`):
  - a zero-arity extension method (`double()`) and a one-own-parameter extension method (`plus(3)`) both resolve via
    real dot-syntax on the receiver type, compiling clean under `-Werror`
  - the consumer source never names the enclosing `BoxExt` object (proving the call is genuinely dot-syntax, not a
    qualified static call that would pass even without the `EXTENSION` tag)
  - the load-bearing negative control — the SAME receiver-as-first-parameter shape but with NO `receiverParam` and
    therefore no `EXTENSION` byte (`BoxPlain.doubled`) — is genuinely rejected as NOT dot-callable
  - two extension methods sharing the name `describe` on different receiver types (`Box`/`Money`), wildcard-imported
    together, resolve per the TRUE per-version-measured SIP-54 capability: rejected with a plain import-ambiguity
    error on 3.3.8 (SIP-54 architecturally absent below 3.4.0, per 06-01's finding), clean/zero-warning/non-ambiguous
    on 3.8.4
- Whole `kettle-tasty-emitter` module green on both matrix legs; the downstream gate
  (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test`) is green on both
  matrix legs (one `:kettle-compiler-plugin:test` run on the 3.3.8 leg hit a known Gradle test-results-writer harness
  flake — see Issues Encountered — reproduced clean on a standalone retry).
- `EXT-01`/`EXT-02` remain `[ ]` Pending in `.planning/REQUIREMENTS.md`, per this plan's own scope — only 06-06, after
  a full green two-leg real-Kotlin-through-real-pipeline downstream gate, may close them.

## Task Commits

Each task was committed atomically:

1. **Task 1: defDef() emits receiver clause, SPLITCLAUSE, and trailing EXTENSION byte** - `ca2aad6` (feat) — committed
   in a prior session before a usage-limit interruption
2. **Task 2: ExtensionShapeAcceptanceTest — real scalac resolves a Kettle-emitted extension by dot-syntax** - `50b0f08`
   (test) — the test file existed uncommitted/unverified at the start of this session; verified against real scalac
   on both matrix legs, confirmed to satisfy every one of the plan's acceptance criteria, and committed as-is (no
   changes needed)

**Plan metadata:** (this commit, docs: complete plan)

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `defDef()` gained the
  receiver clause, conditional `SPLITCLAUSE`, and trailing `EXTENSION` flags block; call sites and signature unchanged
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` — new tests per `<behavior>`
  bullet, referencing `ExtensionGroundTruthTest`'s constants by name, plus the two golden-byte regression guards
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionShapeAcceptanceTest.kt` (new, 247 lines) — 5
  real-scalac acceptance tests: dot-syntax resolution (zero-arity and one-param), the "no qualified-call" discriminator,
  the negative control, and the hand-built EXT-02 same-name/different-receiver rung

## Decisions Made

- `defDef()` reads `def.receiverParam` directly off the model rather than taking a new parameter, per
  06-RESEARCH.md's own recommendation — zero call-site edits needed.
- The receiver clause's `val` is declared before the own-params clause's `val` specifically so Kotlin's top-to-bottom
  `val` evaluation interns the receiver's name first — the same intern-order defect class that 03-03 fixed once
  before, guarded against here by construction and a code comment.
- `ExtensionShapeAcceptanceTest`'s EXT-02 test asserts the version-conditional SIP-54 outcome (via
  `ExtensionGroundTruthTest.MEASURED_SIP54_MINIMUM_SCALA_MINOR`/`currentScalaHasSip54()`) rather than a uniform
  "always succeeds" expectation — this is the same measurement-wins correction 06-01 already made to
  06-RESEARCH.md's original claim, applied consistently here rather than re-litigated.

## Deviations from Plan

None beyond what 06-01 already corrected and this plan's own test explicitly inherits (see Decisions Made above) —
Task 1's production code and Task 2's acceptance test both matched the plan's literal `<action>` spec once verified;
no Rule 1-4 fixes were needed during this session's resumption.

## Issues Encountered

- One Gradle harness flake on the first full five-... four-module downstream gate run
  (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test`,
  `-PscalaTestVersion=3.3.8`): `:kettle-compiler-plugin:test` failed with
  `java.nio.file.NoSuchFileException: .../build/test-results/test/binary/in-progress-results-generic.bin` after every
  individual test had already reported PASSED in the console output — the same class of concurrent-Gradle-daemon test
  -results-writer flake documented in 06-02-SUMMARY.md and 06-04-SUMMARY.md, not a real test failure. Confirmed by a
  standalone re-run of `:kettle-compiler-plugin:test -PscalaTestVersion=3.3.8` immediately after, which reported
  `BUILD SUCCESSFUL` with all tests (including `PluginRegistrarTest`, unedited) passing.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- `Scala3TreePickler` is now the only place in the codebase that knows TASTY's `EXTENSION` byte, ready for 06-06's
  real-Kotlin-through-real-pipeline acceptance round.
- `ExtensionShapeAcceptanceTest` already establishes the exact version-conditional SIP-54 assertion idiom 06-06's
  `ExtensionAmbiguityAcceptanceTest` (per the STATE.md RESOLVED decision: scope EXT-02 to the 3.8.4/"Next" leg only,
  keep 3.3.8 as the documented LTS floor) should reuse or reference.
- `EXT-01`/`EXT-02` deliberately remain `[ ]` Pending in `.planning/REQUIREMENTS.md` — confirmed unchanged by this
  plan. Only 06-06 may close them.
- No blockers for 06-06.

---
*Phase: 06-extension-functions-objects*
*Completed: 2026-08-26*

## Self-Check: PASSED

- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionShapeAcceptanceTest.kt
- FOUND: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
- FOUND: commit ca2aad6
- FOUND: commit 50b0f08
