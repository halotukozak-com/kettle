# Phase 7: Method-Body IR Translation - Context

**Gathered:** 2026-08-26 **Status:** Ready for planning

<domain>
## Phase Boundary

Method bodies carry real, faithfully-translated control flow so Scala 3 callers get correct typechecking AND runtime
behavior, not just correct signatures. Currently every `Scala3DefDef` Kettle emits is body-less — confirmed by
`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`'s own KDoc: "No body field: Phase 3 emits
signatures only, and a body-less `DEFDEF` was measured to be accepted by both scalac 3.3.8 and 3.8.4. Bodies arrive in
Phase 7 (BODY-01)." This phase adds the `body` field and its IR-to-TASTY translation. Two success criteria: (1) a
Kotlin method with `if`/call control flow, called from Scala 3, typechecks correctly and produces the correct runtime
result; (2) a Kotlin `when` expression over a sealed hierarchy is translated into a genuine Scala 3 `match` with
working exhaustiveness checking.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion

This phase has no user-facing/visual decisions — it's backend compiler-plugin plumbing with concrete, technical success
criteria (same category as Phases 1-6, all of which used Claude's Discretion). All implementation choices are at
Claude's discretion, guided by:

- **A real, load-bearing tension research MUST resolve before planning locks in scope**: `.planning/research/ARCHITECTURE.md`'s
  "Anti-Pattern 4: Full-fidelity method body translation for v1" (written 2026-08-01, before Phase 4's runtime-backing
  work existed) argues that ordinary method bodies in emitted TASTY are NOT executed by Scala 3 consumers — TASTY
  drives typechecking, the real `.class` file (which is Kotlin's own genuinely-compiled bytecode, since Kettle emits
  TASTY as a sidecar alongside kotlinc's normal output) drives execution. Under that reading, a Scala 3 caller invoking
  a non-inline Kotlin method dispatches to Kotlin's real, already-correct bytecode at runtime regardless of what the
  TASTY body tree says — so "produces the correct runtime result" (BODY-01) might already hold today for ordinary
  calls, and the real gap could be narrower than full expression/statement IR translation: e.g., only what's needed
  for scalac to typecheck the body-containing DEFDEF at all (a body-less DEFDEF may stop being valid once other
  signatures reference it in ways that require real body presence), plus BODY-02's `when`→`match` translation
  specifically (which is genuinely TASTY-tree-level, since Scala 3's OWN exhaustiveness checker runs on whatever
  `match` shape is IN the TASTY tree — this part cannot be stubbed). Research should determine, with real
  scalac-compile-and-execute evidence (not assumption), exactly how much body content real Scala 3 callers actually
  need for BODY-01 to hold, and treat "stub what's genuinely unobserved, translate what's genuinely load-bearing" as
  the guiding principle rather than assuming either extreme (full translation, or "bodies don't matter at all")
- Per FEATURES.md: "This is the largest hidden table-stakes item... A `when` expression over a sealed hierarchy needs
  to become a genuine Scala 3 `match` (or the underlying `if`/`isInstanceOf` chain) in the TASTY tree — this is where
  'does downstream Scala code actually get correct exhaustiveness checking and correct runtime behavior' gets decided"
- FEATURES.md also notes: "This mostly falls out 'for free' once (a) sealed-hierarchy translation (table stakes,
  Phase 5, complete) and (b) method-body IR translation (table stakes, this phase) are both correct — Scala 3's own
  compiler performs exhaustiveness checking on `match` against whatever sealed hierarchy TASTY declares... The
  remaining differentiator-tier work is translating Kotlin `when` expressions (which support subject-less boolean
  chains, range checks, multiple labels per branch, and `is` type checks) into the closest faithful Scala 3 `match`
  pattern shape, rather than a generic `if`-chain that would compile but wouldn't get exhaustiveness checking"
- Per PROJECT.md's "Out of Scope": "Byte-for-bit Scala `lazy val` reconstruction..." and coroutines/suspend are
  excluded — this phase's control-flow scope should stay within ordinary `if`/call/`when` constructs explicitly named
  in the ROADMAP success criteria, not attempt full Kotlin-language expression coverage (loops, try/catch, lambdas,
  etc. are not named success criteria and should be treated as likely out of scope unless research finds them
  load-bearing for the two stated criteria)
- Ground-truth empirical measurement before implementing byte-level pickling logic remains this project's core
  discipline (established Phase 2, continued through every phase since) — applies directly here for whatever TASTY
  body-tree shapes get chosen (a real scalac compile-and-dump of hand-written `if`/call/`when`-over-sealed bodies,
  before any pickler code is written)

</decisions>

<code_context>

## Existing Code Insights

### Reusable Assets

- Phase 3's IR extractor, intermediate model (`kettle-model`), semantic mapper (`kettle-mapper`), and pickler
  (`kettle-tasty-emitter`) — this phase adds body-specific extraction/mapping/pickling on top
- Phase 5's sealed-hierarchy TASTY encoding (`SEALED` flag, `@Child` annotations) is the target a `when`-over-sealed
  translation needs to pattern-match against for exhaustiveness — BODY-02 is a direct consumer of Phase 5's work
- `kettle-testkit` (`ScalaOracle`, `TastyInspector`, `KettleEmittedClasspath`) — reuse for acceptance tests; the
  "three rungs of evidence" pattern (typecheck-only → reflection-execution → real-scalac-compile-and-execute) applies
  directly — BODY-01's "produces the correct runtime result" wording specifically demands rung 3 (real execution), not
  just typecheck-only, unlike Phase 6's extension-method acceptance (which was deliberately typecheck-only since
  Phase 6 emitted no bodies at all)

### Established Patterns

- Ground-truth empirical measurement before implementing byte-level pickling logic
- TDD discipline throughout
- Six-module split with strict dependency direction
- Kotlin IR already exposes full post-typecheck expression trees (`IrExpression`/`IrStatement`/`IrWhen`/`IrCall`/etc.)
  at the `IrGenerationExtension` hook Kettle already uses — no new Kotlin-side extraction mechanism needed, only new
  extraction RULES for expression/statement shapes not yet read

### Integration Points

- Method-body extraction feeds into the same TASTY emission pipeline Phases 3-6 built
- `when`-over-sealed-hierarchy translation is the direct downstream consumer of Phase 5's `SEALED`/`@Child` TASTY
  encoding — test fixtures should reuse Phase 5's sealed-hierarchy acceptance-test patterns
- Runtime-backing (`RuntimeBackingPass`/`ClassFileEditor`, Phase 4) is explicitly NOT expected to need changes here —
  Phase 4/5's established finding (confirmed via `javap`) is that Scala 3 exhaustiveness/dispatch is TASTY-only, with
  no JVM-bytecode-level marker Kettle needs to emit; this phase is about the TASTY body tree, not JVM bytecode

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond what's already captured in PROJECT.md, REQUIREMENTS.md (BODY-01, BODY-02), and the
research documents (`FEATURES.md`, `ARCHITECTURE.md`'s Anti-Pattern 4 — flagged above as needing research resolution,
not blind acceptance either way).

</specifics>

<deferred>
## Deferred Ideas

- Arrow real-world validation of method-body translation at scale (Phase 8) — this phase proves the mechanism works
  with hand-built/synthetic fixtures covering the two named success criteria; Phase 8 stress-tests it against Arrow's
  actual method bodies
- Full Kotlin-language expression/statement coverage (loops, try/catch, lambdas, coroutines) — explicitly out of
  PROJECT.md's v1 scope beyond what's needed for `if`/call/`when`-over-sealed
- Configurable Scala/Kotlin versions — deferred to Phase 9 (added 2026-08-26), unrelated to this phase's scope

</deferred>
