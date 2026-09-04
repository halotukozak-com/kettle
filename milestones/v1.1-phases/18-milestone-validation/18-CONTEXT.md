# Phase 18: Milestone Validation - Context

**Gathered:** 2026-09-04
**Status:** Ready for planning

> Discussion run autonomously (user instruction 2026-09-04: "zrob to sam, nie czekaj na mnie" —
> run the full milestone lifecycle without pausing; see memory `feedback-kettle-autonomy-scope`).
> Gray areas below were resolved by the orchestrator using accumulated Phase 11-17 context; no
> AskUserQuestion was used. Escalate only a genuine architectural fork (see § 3.3.8-only regression).

<domain>
## Phase Boundary

Prove v1.1 "Extended Kotlin Fidelity" is real: extend `examples/feature-showcase` with real Scala 3
consumer code that exercises **every construct shipped in Phases 12-17** end-to-end (real kotlinc → real
Kettle plugin → real scalac → real JVM execution, asserting concrete returned values), and run the whole
milestone's test surface — the full `./gradlew build` gate, the full mandatory regression guard, and both
showcases — on **both matrix legs (3.3.8 LTS and 3.8.4 latest)** in CI. This is the milestone's single
both-legs gate: Phases 14-17 verified fast-leg-only (3.8.4) per the locked speed decision, and everything
they ticked "Validated (fast leg)" gets its 3.3.8 confirmation here. Tick VALID-01; finalize
REQUIREMENTS.md / FEATURE-PARITY.md to the true shipped/deferred status of every v1.1 requirement.

**Constructs in scope for the showcase** (VALID-01 text, as amended): DEFARG-01/02/03, VALCLASS-01/02,
TYPEALIAS-01/02, DELEG-01, INNER-01, GENINFER-02. **BOUNDS-01 and BOUNDS-02 are NOT demonstrated** — both
deferred to v2; the showcase documents them as deferred rather than exercising them.

NOT in scope: any new Kettle production code (Phase 18 is validation + bookkeeping; a 3.3.8-only
regression fix is the one allowed production change — see below). No new language constructs. No v1.2 work.

</domain>

<decisions>
## Implementation Decisions

### Showcase assertion strategy
- The showcase currently PRINTS computed values (`println(s"... = ${...}")`) and ends with "Done." — a
  human-eyeball artifact. Phase 18 makes it a **CI-gradeable** artifact: every demonstrated construct gets
  an explicit `assert(actual == expected, "<construct>: got <actual>")` so a wrong value fails the run
  with a non-zero exit. Keep the `println` lines too (they stay useful as run output), but the assertion
  is the gate.
- Assertions go in `scala-consumer/Main.scala` (and any new consumer files). This is the "asserting
  concrete returned values" half of ROADMAP success criterion 2 — the existing rung-3 acceptance tests in
  the module test suites are the other half; Phase 18 does NOT re-prove units, it proves integration.

### Which constructs need new Kotlin sources vs extending existing
Scout findings (`examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/`):
- `Defaults.kt` — only trailing defaults today. **Extend** for DEFARG-01 (data-class `copy()` with a
  partial arg set), DEFARG-02 (non-trailing default, `fun f(a: Int = 1, b: Int)`), DEFARG-03 (constructor
  default params). DEFARG-03's secondary-ctor-with-default was refused in Phase 14 — demonstrate the
  primary-ctor default that shipped, note the secondary refusal in a comment.
- `Delegated.kt` — property delegation only (`by lazy`, custom `getValue`/`setValue`). DELEG-01 is
  **interface delegation** (`class X : Y by z`) — NOT present. **New** `InterfaceDelegation.kt` (or extend
  `Delegated.kt`).
- **New `TypeAliases.kt`** — TYPEALIAS-01 (package-level `typealias` → Scala 3 `type`), TYPEALIAS-02
  (the `kotlin.jvm.functions.FunctionN` top-level alias case from Phase 12).
- **New `InnerClasses.kt`** — INNER-01 in the shipped Option B form (outer folded into the inner class's
  primary constructor as a leading param). Demonstrate `new Outer.Inner(outer, ...)` from Scala.
- **New `ValueClasses.kt`** — VALCLASS-01 (`@JvmInline value class` over a primitive AND over `String`,
  top-level `fun` param+return) and VALCLASS-02 (`UInt`/`ULong`/`UByte`/`UShort` param+return). Consumer
  sees the underlying type (`Double`/`String`/`Int`/…) — the value-class name never appears (erase-
  everywhere). Raw round-trip only for unsigned (not unsigned-correct arithmetic — that's v2).
- **GENINFER-02** — `Main.scala` currently has a stale workaround comment (`new Box[Circle](...)` "because
  bare `Box(Circle(1.0))` mis-infers"). Phase 16 FIXED that. **Remove the workaround**, demonstrate bare
  `Box(Circle(1.0))` and a two-type-param `Pair(a, b)` inferring, keep `new Box[Circle](...)` as a control.
- Research must produce the authoritative "what's missing vs what to extend" map before planning.

### Both-legs gate execution
- **Sequential, never concurrent** (documented concurrent-Gradle-build corruption hazard — STATE.md
  08-05/08-10/13-03). Run `./gradlew build --continue -PscalaTestVersion=3.3.8` then
  `-PscalaTestVersion=3.8.4` (or trust 17-04's fast-leg run for the 3.8.4 side if HEAD is unmoved — but
  re-run for a clean milestone-close record). The **3.3.8 side is the new information**; 3.8.4 is
  re-confirmation.
- The `../kettle-lts` worktree (detached HEAD, kept synced to the master SHA under test) MAY be used for
  genuine parallel-leg runs — executor's discretion, only if it actually saves wall-clock and stays
  strictly one-build-per-checkout.
- Full mandatory regression guard on BOTH legs (`--rerun`, byte-checked on disk): the Phase-14..17
  closing guards unioned — `Scala3TreePicklerTest` + every `*GroundTruthTest`, `TastyQueryReadBackTest`,
  `MirrorAcceptanceTest` + nested-sealed suite, `Row27GroundTruthTest`, `IntersectionBoundGroundTruthTest`
  + `IntersectionBoundShapeAcceptanceTest`, `GenericConstructorInferenceAcceptanceTest`,
  `FBoundAcceptanceTest`, `ValueClassAcceptanceTest`, `UnsignedPrimitiveAcceptanceTest`, the full Arrow
  acceptance suite + `ARROW-COVERAGE-BASELINE.md` (count 106).
- Both showcases REBUILT (not typechecked) on both consumer legs: `run.sh` (3.3.8) + `scala-cli run
  … --scala 3.8.4` (3.8.4), for `feature-showcase` AND `arrow-showcase`. Real verbatim output recorded in
  a gate-evidence file.

### CI wiring
- `.github/workflows/ci.yml` runs `./gradlew build --continue -PscalaTestVersion=${matrix}` across the
  generated `[3.3.8, 3.8.4]` matrix — but it does **NOT run the showcases** today. Phase 18 adds showcase
  execution to CI (a step or job that runs `examples/feature-showcase/run.sh` and
  `examples/arrow-showcase/run.sh` on the 3.3.8 leg + a `scala-cli … --scala 3.8.4` invocation for the
  latest leg), on both matrix legs, so success criteria 2 & 3 ("in CI") are literally true.
- Keep the "version literals live only in gradle.properties" discipline (the CI has a guard step for it) —
  the showcase's `//> using scala 3.3.8` in `Main.scala` is the one consumer-leg pin; the 3.8.4 run
  overrides it via `--scala`, matching the phases 13-17 pattern. Research: confirm whether `run.sh` works
  unmodified in the CI image (needs JDK 21 + scala-cli; kotlin-lib carries its own Gradle wrapper).

### 3.3.8-only regression handling
- **Fix it in Phase 18** (STATE.md's own directive: "A 3.3.8-only regression found there is fixed there").
  The one allowed production code change in this phase.
- If a construct genuinely cannot work on 3.3.8 (e.g. depends on a SIP absent from the LTS): downgrade
  that requirement to `Validated (3.8.4 only)` with a documented 3.3.8 gap + a v2 note, guard the
  corresponding showcase line so the 3.3.8 run stays green, and record it in FEATURE-PARITY.md.
- **Escalate to the user** only if the fix is a large architectural change. Known low-risk: GENINFER-02
  already confirmed on 3.3.8 (`Row27GroundTruthTest` both legs), DEFARG-03 (`ConstructorDefaultGroundTruthTest`
  both legs), TYPEALIAS/DELEG/INNER all had both-legs ground truth in their phases. The realistic risk
  surface is the value-class `.class`-scan mangled-name forwarder on 3.3.8 and any 3.3.8 TASTY-reader
  strictness on the new showcase code.

### Final requirement-tick reconciliation (the closing plan only)
- Once the both-legs gate + both-legs regression guard + both-legs showcases are all green:
  - `DEFARG-01`, `DEFARG-02`, `DEFARG-03`, `GENINFER-02`, `VALCLASS-01`, `VALCLASS-02`: flip
    `Validated (fast leg)` → `Validated` (drop the qualifier) in BOTH the checkbox list and the
    traceability table.
  - `VALID-01`: `[ ]` → `[x]` **Validated**.
  - `BOUNDS-01`, `BOUNDS-02`: **untouched** — stay `[~]` deferred to v2.
  - Coverage block: 22 tickable, 22 Validated, milestone complete; the 2 deferred (BOUNDS-01/02) stay on
    the v2+ list.
- `FEATURE-PARITY.md`: strip any remaining "fast leg" / "provisional" qualifiers on the now-both-legs-
  confirmed rows; recompute the "roughly N%" figure; dated 2026-09-04 footer recording the both-legs
  milestone close and the verbatim evidence file.
- `STATE.md`: milestone-complete note; `ROADMAP.md`: Phase 18 complete + plan list, progress row
  well-formed (the `gsd-tools roadmap update-plan-progress` column-garble bug — verify by hand).
- This is the ONLY Phase-18 plan that ticks requirement IDs (multi-plan bookkeeping discipline).

### Claude's Discretion
- Exact split of Phase 18 into plans (rough shape: extend showcase sources + assertions →
  wire showcases into CI → the big both-legs gate + regression guard + evidence → closing/tick). Planner
  decides.
- Whether to use the `../kettle-lts` worktree for parallel-leg runs.
- Exact assertion values in the showcase (must be real Kotlin-computed values, never dummies — the
  phases-12-17 acceptance tests are the source of the concrete expected values).
- Whether DELEG-01 / DEFARG gaps extend an existing `.kt` file or get a new one.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Milestone scope & acceptance
- `.planning/ROADMAP.md` § "Phase 18: Milestone Validation" — the 4 success criteria (the falsifiable bar)
- `.planning/REQUIREMENTS.md` — VALID-01 text (~:143), the traceability table (~:180-212), the Coverage
  block (~:213-219), the v2+ list; the "Validated (fast leg)" rows that Phase 18 finalizes
- `.planning/FEATURE-PARITY.md` — the authoritative feature-by-feature status table + the "roughly N%"
  figure + the dated footers (Phase 14/15/16/17 footers are the style to mirror); the final v1.1
  reconciliation target

### The fast-leg-only policy & what must be confirmed on 3.3.8
- `.planning/STATE.md` § "v1.1 Phases 14-17 — fast-leg-only execution, both-legs batched at Phase 18
  (user decision 2026-09-03)" — the definitive statement of what Phase 18 owns
- `.planning/STATE.md` § "Phase 14 close (14-05)", "Phase 15 close (15-02 + descope)", "Phase 16 close
  (16-04)", "Phase 17 close" — each carries a "both legs / #1 Phase-18 item" handoff list
- `.planning/phases/14-default-argument-values-full/14-VERIFICATION.md`
- `.planning/phases/15-complex-type-parameter-bounds/15-VERIFICATION.md`
- `.planning/phases/16-generic-constructor-type-inference-f-bounds/16-04-SUMMARY.md` +
  `16-04-GATE-EVIDENCE.md` — GENINFER-02 is the milestone's one Invariant-1-adjacent pickler-symbol
  change; its both-legs confirmation is the **#1 Phase-18 item**
- `.planning/phases/17-value-classes-unsigned-primitives/17-04-SUMMARY.md` + `17-04-GATE-EVIDENCE.md` +
  `17-VALUE-CLASS-VERDICT.md` — VALCLASS-01/02 mechanism (erase-everywhere + `.class`-scan forwarder),
  what's fast-leg-provisional, the deep-cut refusals

### The showcase
- `examples/feature-showcase/README.md` — what the showcase covers vs deliberately omits
- `examples/feature-showcase/run.sh` — the 3-step publish → build kotlin-lib with the real Kettle plugin →
  run the Scala 3 consumer flow
- `examples/feature-showcase/scala-consumer/Main.scala` — the consumer to extend (has a STALE GENINFER-02
  workaround comment to remove)
- `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/*.kt` — existing feature
  sources (`Defaults.kt`, `Delegated.kt`, `Shapes.kt`, `Variance.kt`, … — extend or add alongside)
- `examples/feature-showcase/kotlin-lib/build.gradle.kts` — how the Kettle compiler plugin is applied
- `examples/arrow-showcase/run.sh` + `examples/arrow-showcase/README.md` — the second showcase that must
  rebuild green on both legs

### CI
- `.github/workflows/ci.yml` — the matrix build (`[LTS, LATEST]` generated from `gradle.properties`);
  where showcase execution steps get added; the "no version literal outside gradle.properties" guard

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `examples/feature-showcase/run.sh` — the publish→build→consume pipeline; the 3.8.4 consumer leg is
  `scala-cli run scala-consumer/Main.scala --scala 3.8.4` (established phases 13-17 pattern). Reuse as-is;
  add a `--scala` override path for the second leg.
- The feature-file-per-topic layout in `kotlin-lib/.../com/example/features/` — new constructs follow the
  same one-file-per-concern convention.
- `Main.scala` is a self-contained `//> using` scala-cli script (Scala version + kotlin-stdlib +
  kotlin-lib all declared inline) — no build file to touch for the consumer.
- Every v1.1 construct already has a rung-3 acceptance test in the module suites (Phases 12-17) — those
  are the source of the concrete expected values for the showcase assertions; Phase 18 does not re-prove
  units.
- The phases-13-17 "both showcases rebuilt on both consumer legs" closing pattern — the exact commands
  and evidence-recording style to mirror for the Phase 18 gate-evidence file.

### Established Patterns
- Sequential-only Gradle (concurrent-build corruption hazard) — every gate/guard invocation serialized.
- Both-legs = `-PscalaTestVersion=3.3.8` then `3.8.4`, run sequentially.
- Closing-plan-only requirement-ID ticks (multi-plan bookkeeping discipline — a real past bug).
- `gsd-tools roadmap update-plan-progress` garbles the progress-table row (drops the `v1.1` cell) — verify
  by hand against a neighbouring row every time (memory `project-kettle-requirements-bug`).
- Kettle stays ADDITIVE to the plain-Java view; runtime-backing forwarders are real bytecode
  (dual-channel `runtimeBacking.skipped.isEmpty()`).

### Integration Points
- `.github/workflows/ci.yml` `build` job — add showcase-run steps (both legs).
- `examples/feature-showcase/scala-consumer/Main.scala` — extend with new construct demos + assertions;
  remove the stale GENINFER-02 workaround.
- New `*.kt` files under `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/`.
- `.planning/REQUIREMENTS.md` + `.planning/FEATURE-PARITY.md` + `.planning/STATE.md` + `.planning/ROADMAP.md`
  — the closing-plan reconciliation targets.

</code_context>

<specifics>
## Specific Ideas

- The showcase's own framing: "Nothing here is Kettle-aware syntax — every construct below is exactly what
  you would write against a hierarchy designed and compiled as native Scala 3 from the start." New demos
  must hold that line — no Kettle-specific workarounds (which is why the GENINFER-02 `new Box[T]` comment
  must go).
- BOUNDS-01/BOUNDS-02 get a short "deferred to v2 — see REQUIREMENTS.md v2+ list" comment block in
  `Main.scala` where an f-bounds / intersection-bounds demo would otherwise sit, so the showcase honestly
  reflects what shipped.
- Value-class demo asserts the concrete round-trip value from `17-VALUE-CLASS-VERDICT.md` /
  `ValueClassAcceptanceTest` (`raw(stretch(3.0)) == 6.0`, `label(greet("bob")) == "hi bob"`,
  `addU(2,3) == 5`, …) — reuse the exact fixtures/values the acceptance tests already pinned.

</specifics>

<deferred>
## Deferred Ideas

- **BOUNDS-01** (intersection-bound runtime round-trip) and **BOUNDS-02** (class-level + method-level
  f-bounds) — both deferred to v2 (user decisions 2026-09-03). Not demonstrated in the showcase; noted as
  deferred. Residuals on the REQUIREMENTS.md v2+ list.
- **Value-class deep-cut** (generic/nullable/`Any` position, non-primitive underlying, nested, interface-
  implementing, `kotlin.Result`) and **unsigned-correct arithmetic semantics** — v2; each refused today
  with a located diagnostic.
- **v1.2** — a consumer-side Scala 3 compiler plugin that reads plain Kotlin artifacts (`.class` +
  `kotlin-metadata-jvm`), no library-author cooperation, reusing `kettle-mapper`. Separate milestone,
  starts via `/gsd:new-milestone` immediately after v1.1 ships (memories `project-kettle-v1-2-intent`,
  `feedback-kettle-autonomy-scope`).

</deferred>

---

*Phase: 18-milestone-validation*
*Context gathered: 2026-09-04*
