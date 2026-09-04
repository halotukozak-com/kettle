# Phase 10: Context Receivers & Mirror Support - Context

**Gathered:** 2026-08-28
**Status:** Ready for planning

<domain>
## Phase Boundary

Two independent additions to Kettle's Kotlin→Scala 3 fidelity, plus a bookkeeping requirement:

1. **CTXREC-01**: Kotlin context receivers/parameters translated into Scala 3 context functions (`Foo ?=> R`)
   in emitted TASTY, callable from a real Scala 3 caller by supplying the context via `given`. `IrModuleExtractor`
   already recognizes `IrParameterKind.Context` as a distinct IR shape (Phase 6's own `skippedParameterKinds`
   routes it there today, deliberately deferred) — this phase elevates it to a first-class represented shape,
   following the exact precedent Phase 6/EXT-01 set for `ExtensionReceiver` (skipped → `KFunctionDecl.extensionReceiver`
   as a real field). The requirement's exact Kotlin-side syntax target (`context(Foo)`, the older unnamed
   context-receiver clause) needs verifying against what Kotlin 2.4.0 (this project's pinned compiler version)
   actually supports/recommends — Kotlin's context-receiver design evolved into named "context parameters"
   (`context(foo: Foo)`) in more recent Kotlin releases, and this project's own phase text already flags the
   feature as "still experimental/evolving upstream." Concrete Kotlin-side syntax scope is a RESEARCH question,
   not decided here.
2. **MIRROR-01**: Kettle-emitted data classes/sealed hierarchies get real `scala.deriving.Mirror` instances
   usable by a `derives` clause. **Significant prior finding, this same session, empirically proven (not
   speculative)**: `scala.deriving.Mirror` ALREADY WORKS for Kettle-emitted types TODAY, with ZERO dedicated
   Kettle-side support — `summon[Mirror.ProductOf[Point]]` and `summon[Mirror.SumOf[Shape]]` both resolved,
   with correct element/case labels, and `Tuple.fromProductTyped` genuinely read a real instance's real field
   values at runtime, proven via a real `scala-cli` run against a real Gradle-built jar
   (`examples/arrow-showcase/scala-consumer/Main.scala`, committed `27b9f75`). This works because Scala 3's own
   typer synthesizes `Mirror` instances purely from a type's symbol shape (the `isCase` flag, a companion
   `apply`/`unapply` matching product arity) — exactly what Kettle's existing CASE_CLASS/sealed-hierarchy
   encoding (DATA-01/SEALED-01..03) already produces. **This narrows MIRROR-01's real remaining scope**: from
   "build Mirror support" to "prove the ALREADY-WORKING mechanism formally (a real kettle-compiler-plugin
   acceptance test, not just the example script), confirm a `derives`-clause-based typeclass derivation
   specifically (not only raw `summon[Mirror.Of[T]]`) works the same way, and check whether any case this
   session's example did NOT cover (e.g. a generic case class, a deeper nested sealed hierarchy) surfaces a
   gap the simple `Point`/`Shape` case didn't." Only fix code if research/testing finds a genuine gap — the
   core case needs no new Kettle code, only proof.
3. **PARITY-01**: `.planning/FEATURE-PARITY.md` stays current, reflecting this phase's additions. Largely a
   bookkeeping requirement — the document has already been updated repeatedly this session (FIDELITY-07/09
   through 13 fixes) and its own maintenance convention is already established; this phase's job is closing
   the loop on rows 132-135 (Mirror support, currently "Deferred (v2+)") once MIRROR-01 is proven.

</domain>

<decisions>
## Implementation Decisions

### CTXREC-01 scope (Claude's Discretion, research-dependent)
- Exact Kotlin-side syntax to target (`context(Foo)` unnamed receiver clause vs. newer named context
  parameters) is deferred to RESEARCH.md — verify against real Kotlin 2.4.0 compiler behavior, not assumed.
- TASTY encoding for a Scala 3 context function type (`Foo ?=> R`) needs measuring against real dotc output
  (javap/tasty-query/decompiled `.tasty`), following this project's own "measured, not assumed" discipline for
  every new TASTY shape (established since Phase 1).
- Scope this to the SAME boundary EXT-01 used for extension receivers: represent the shape faithfully, prove
  it real-pipeline (a real Kotlin `context(Foo)` function, a real Scala 3 caller supplying the context via
  `given`, EXECUTED not just typechecked) — do not attempt to also translate `Raise`'s own DSL usage of context
  receivers (that's FIDELITY-07's already-noted residual gap, a compound of CTXREC-01 + the function-type work
  already done; out of this phase's scope unless research finds it trivial once CTXREC-01 lands).

### MIRROR-01 scope (Claude's Discretion, verification-first)
- Do NOT write new production Kettle code for the core case unless a real gap is found — the empirical
  finding above already proves it works. Effort here is proof, not implementation: a dedicated
  `kettle-compiler-plugin` acceptance test (real pipeline, not the example script) covering (a) `Mirror.Product`
  for a data class, (b) `Mirror.Sum` for a sealed hierarchy, (c) a `derives`-clause-based typeclass derivation
  specifically, executed with real values, not just compiled.
- If research/testing surfaces a genuine gap (a case the `Point`/`Shape` example didn't cover — e.g. a generic
  case class's `Mirror.Product`, or a deeply nested sealed hierarchy's `Mirror.Sum` ordinal consistency),
  scope a real fix for that specific gap, not a speculative general one.

### PARITY-01 scope (Claude's Discretion)
- Update FEATURE-PARITY.md rows 132-135 (Mirror support) from "Deferred (v2+)" to "Complete" once MIRROR-01
  is proven, citing the acceptance test. Update the enum Mirror-adjacent row too if MIRROR-01's proof subsumes
  it. Add a CTXREC-01 row/section once that lands. This requirement closes itself as a byproduct of doing 1/2
  properly and keeping the document's own footer-update convention going.

### Claude's Discretion (general)
All implementation-detail choices not covered above are at Claude's discretion, informed by RESEARCH.md.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `IrModuleExtractor.kt` already recognizes `IrParameterKind.Context` and currently routes it into
  `skippedParameterKinds` (line ~303) — the exact extraction point CTXREC-01 needs to change, following the
  Phase 6 `ExtensionReceiver` precedent (`KFunctionDecl.extensionReceiver`, elevated from skipped to a real
  field, `extractFunction`/`receiverName`).
- `examples/arrow-showcase/scala-consumer/Main.scala`'s own Mirror section (committed `27b9f75`) is a real,
  working, tested reference for exactly what MIRROR-01's acceptance test needs to prove — reuse its shape
  (`summon[Mirror.ProductOf[Point]]`/`summon[Mirror.SumOf[Shape]]`/`Tuple.fromProductTyped`) as the starting
  point for a formal `kettle-compiler-plugin` test, extended with an actual `derives`-clause typeclass.
- `Scala3TypeMapping.kt`'s `isKotlinFunctionType`/`BUILTINS` pattern (FIDELITY-07, this session) is the
  precedent for "map a Kotlin-only marker type to the REAL JVM/TASTY shape it needs" — context functions may
  need an analogous real-vs-fictional-name translation.

### Established Patterns
- Every new TASTY shape in this project is MEASURED against real dotc/scalac output before being pickled
  (Phase 1's founding discipline, reconfirmed every phase since) — CTXREC-01's context-function-type encoding
  must follow this, not be guessed from Scala language-spec prose alone.
- Real-pipeline (rung 3: real kotlinc → real Kettle plugin → real scalac → real JVM execution) acceptance
  tests are this project's evidentiary bar for a requirement tick — typecheck-only success is explicitly
  documented (Phase 8's own KDoc comments) as insufficient and historically how gaps like the `MODULE$` bug
  survived undetected.

### Integration Points
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/` (`KFunctionDecl`, `KValueParam` or equivalent)
  for a new context-parameter representation, mirroring `extensionReceiver`'s own shape.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` for mapping the new IR shape to a
  Scala3 tree shape.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` for the actual TASTY
  encoding of a context function type.
- `.planning/FEATURE-PARITY.md` rows 132-135 (Mirror support) and the "Context Receivers & Mirror Support
  (Phase 10)" section header.

</code_context>

<specifics>
## Specific Ideas

The Mirror empirical finding (see `<domain>` above) is not a guess — it is a proven, committed result from
this same session (`examples/arrow-showcase`, commit `27b9f75`), and should anchor MIRROR-01's plan rather
than be re-derived from scratch.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope. (`arrow.core.raise`'s own context-receiver-shaped DSL usage is
explicitly named as OUT of this phase's scope above, not deferred to a future phase beyond what's already
tracked in FIDELITY-07's own note.)

</deferred>
