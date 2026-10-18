# Feature Research: v2.6 "Community Build" — Per-Library Acceptance Template

**Domain:** Real-world-library validation sweep (10+ published Kotlin JVM libraries, Kettle-derived TASTY,
real `scalac` compile, real JVM smoke test)
**Researched:** 2026-10-18
**Confidence:** HIGH for the operational template itself (grounded directly in this project's own shipped
test classes and its own `RETROSPECTIVE.md` cost history, not external speculation); MEDIUM for the exact
per-library wall-clock numbers (measured only for Arrow/http4k/the five v2.1 KMP libraries, not for the
specific 10+ libraries this milestone will pick, which are unknown at research time)

## Grounding: what this project has already measured

Three precedents exist and were read in full before drafting the template below:

1. **`ArrowConsumerProofTest.kt`** (1309 lines) and **`Http4kConsumerProofTest.kt`** (1925 lines) — the two
   existing single-library consumer-proof test classes. Both derive a real, unmodified, already-published
   jar through the real production `DerivedJarAssembler`, both **deliberately do NOT assert the skip list is
   empty**, and both record a full derivation report (`frontEndDiagnostics`, `skipped`, `mapperUnsupported`,
   `runtimeBacking.backed`/`.skipped`) via a `deriveRecording`-style helper BEFORE any assertion or rethrow,
   so a red run never destroys its own evidence. `Http4kConsumerProofTest`'s own KDoc states the reasoning
   explicitly: `dev.forkhandles:result4k`/`values4k` are `provided`-scope and legitimately absent, so a
   handful of classes (`BiDiMapping`, `Values4kExtensionsKt`, ...) "legitimately produce skip diagnostics —
   expected and out of scope," the same framing `OkHttpConsumerProofTest` uses for OkHttp's `skipped=261`.
2. **v2.1 Phase 72** — the one existing precedent for sweeping *multiple* real libraries in one phase: five
   real published KMP `-jvm` jars (`kotlinx-atomicfu-jvm`, `kotlinx-serialization-core-jvm`,
   `ktor-client-core-jvm`, plus a re-check of `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm`) consumed
   end-to-end in **one phase, six plans**, with one requirement (KMP-05) honestly left disclosed-PARTIAL
   because the real library no longer exhibited the targeted shape — not forced to a tick.
3. **`.planning/RETROSPECTIVE.md` cost history** — the project's own standing wall-clock facts for
   subprocess/build-heavy phases:
   - "Real subprocess-build-heavy phases (26-29) each carried a substantial wall-clock tax per phase gate
     (~35-41 min per full-suite run, always run twice per phase close per this project's own gate
     discipline)."
   - "A genuinely small, single-requirement phase (29) still needed 3 plans and ~92 minutes of closing-plan
     wall-clock" dominated by two full regression runs.
   - "The milestone-end blanket gate (16 invocations, 2 legs) was the single largest wall-clock cost in the
     milestone's closing phase" (v1.5).
   - Standing pattern, reused v1.2→v2.1: "a dedicated, real-measurement foundation-spike phase pays for
     itself whenever an implementation choice forks by target — settle the shared question once with real
     evidence before forking into parallel target-specific work."

Everything below is derived from these three sources plus `docs/FEATURE_PARITY.md`'s existing
Supported/Deferred/Out-of-scope framing (into which this milestone's findings must slot) and
`.planning/PROJECT.md`'s standing "Rung-3, real execution, never typecheck-only" bar.

## Feature Landscape

### Table Stakes (every library's acceptance MUST include these)

Non-negotiable floor for ANY library in the 10+ sweep — missing any of these makes that library's "pass"
unverifiable against this project's own standing bar.

| Requirement | Why Required | Complexity | Notes |
|---|---|---|---|
| Real Gradle dependency resolution of the exact published coordinate (no hand-vendored jar) | Matches the existing `kettle.http4kJvm.files`/`kettle.arrowCoreJvm.files`-style system-property injection pattern; "real, unmodified, already-published" is the milestone's own confirmed selection signal | LOW | Resolve via a dedicated Gradle configuration per library, injected the same way `ArrowConsumerProofTest`/`Http4kConsumerProofTest` already do |
| Full derivation run via the real production `DerivedJarAssembler` entrypoint, never a mock | Consistent with "never typecheck-only" — derivation itself is part of what's being measured | LOW | Reuse `deriveRecording`'s pattern: record the full report BEFORE any assertion, so a crash still leaves evidence |
| Construct at least 2 representative real public objects via the library's OWN real construction idiom (constructor, companion factory, builder, DSL entry point — whatever the library itself actually uses) | "Representative" must mean representative of how real callers actually use the library, not a convenience wrapper Kettle's own test author invents | LOW-MEDIUM | At least one of the two constructed objects must go through a companion/module-facade call site (`object`/companion factory/`invoke`), because that shape concentrates the highest historical defect density (`data object` crash, companion-surface backing, `Path$.of(...)`) |
| At least 2 real method/extension-function calls per constructed object (>=4 total smoke assertions at the floor) | A single call risks exercising only the trivial identity path; two calls per object forces at least one "real work" call, not just construction | LOW | Each call must be one scalac actually resolves through the derived TASTY and the JVM actually executes — not a no-op |
| Every assertion checks the REAL, expected runtime VALUE, not merely "did not throw" | Directly required by the already-confirmed pass bar ("real JVM smoke test... — explicitly NOT compile-only") and by this project's own standing rung-3 discipline | LOW | e.g. `assertEquals(expected, actual)`, not `assertDoesNotThrow { ... }` alone |
| Real `scalac` compile of a Scala 3 fixture against the derived TASTY (both Scala 3 matrix legs — LTS floor + latest) | Every prior real-library validation in this project (Arrow, http4k, all 3 delivery tools, all 5 KMP libraries) was proven on both legs, never one; v2.6 inherits the same bar unless the user explicitly narrows it | LOW | Reuse `ScalaOracle`/the existing dual-leg harness, not a new mechanism |
| Disclosure of the FULL derivation report (skip list, diagnostics, `mapperUnsupported`) in the phase's own evidence file, regardless of outcome | Matches `Http4kConsumerProofTest`'s own documented practice — skip entries are expected and must be visible, never silently absorbed or silently hidden | LOW | One `{N}-GATE-EVIDENCE.md`-style artifact per phase, same convention this project already uses |

### Differentiators (what makes the acceptance scale correctly, library to library)

These are NOT extra work "if there's time" — they are the mechanism that keeps the floor from becoming
either too weak (a trivial library gets credit for depth it doesn't have) or too expensive (a rich library
gets the same 4-assertion treatment as a trivial one and the sweep under-measures it).

| Mechanism | Value Proposition | Complexity | Notes |
|---|---|---|---|
| **Construct-category scaling rule**: for each present category among {sealed hierarchy, data class, enum, companion factory/invoke, generics-heavy public API, `suspend fun`, vararg, default/named arguments, `@JvmInline value class`} that the library's OWN real public API actually exercises, add exactly one extra smoke assertion targeting that category specifically, capped at 8-10 total assertions per library | Ties smoke-test depth to genuine API-shape diversity (where Kettle's own historical defects concentrate per `docs/FEATURE_PARITY.md`'s "Engine fidelity and interop fixes" table) rather than to library popularity, download count, or LOC, none of which correlate with derivation risk | MEDIUM | Answers Q1's "should every library get the same number" — NO; floor of 4, scaled by measured category presence, capped so no single library can balloon phase cost unpredictably |
| **Per-call-site skip-list gating, not whole-jar skip-list gating** | Lets a library with a large, legitimately out-of-scope skip list (e.g. a `provided`-scope dependency absent by design, exactly like http4k's `result4k`/`values4k`) still PASS, while still catching a real defect if it happens to land on a call site the smoke test itself exercises | LOW | Directly reuses the Arrow/http4k precedent; answers Q2 precisely — see "Derivation-success definition" below |
| **4-way failure taxonomy with distinct owning follow-up** (see below) | Lets the milestone's own stated "measure first, fix second" pattern (v2.4 sweep → v2.5 fix milestone) route each finding to the RIGHT follow-up shape instead of lumping every red result into one undifferentiated bucket | MEDIUM | Answers Q3 — each category implies a different severity and a different `docs/FEATURE_PARITY.md` table (Deferred vs. a new "found but not yet triaged" marker) |
| **Phase-A ground-truth spike before any derivation/compile/smoke work is committed per library** | Mirrors the project's own repeatedly-reused pattern (v1.2 Phase 19, v1.3 Phase 26, v2.1 Phase 70) of settling a shared, forking question ONCE with real measurement before committing to N parallel/grouped execution phases | LOW-MEDIUM | For this milestone the "forking question" is simply: does the coordinate resolve via Gradle at all, and roughly how expensive is its derivation+compile+smoke cycle — cheap to measure, expensive to discover mid-sweep |
| **Grouping sweep phases by measured per-library cost/risk, not by alphabetical or popularity order** | Prevents one phase from accidentally bundling every "heavy" library together (worst-case wall-clock) or every "defect-prone" library together (worst-case rediagnosis cost); spreads both risks evenly | MEDIUM | Feeds directly into the phase-granularity recommendation (Q4) below |

### Anti-Features (seem reasonable for this sweep, but actively wrong given the confirmed scope)

| Anti-Feature | Why It Seems Reasonable | Why It's Wrong Here | Do Instead |
|---|---|---|---|
| Porting a slice of the library's own original JVM test suite per library | "More real assertions = more confidence" | Already explicitly ruled out by the user's own confirmed pass bar ("NOT a full port... too much per-library work at 10+ breadth") | The scaled floor above — representative, not exhaustive |
| Compile-only acceptance (drop the JVM smoke test, keep only `scalac -Werror` success) | Much cheaper per library, and this project already treats `-Werror` + `-Ycheck:all` as a strong signal elsewhere | Already explicitly ruled out ("too weak a signal, consistent with this project's own standing Rung-3/real execution bar"); compile success alone has historically missed real defects this project found (COMPANION-01, LENS-01, BYTEARRAY-01 all compiled cleanly and threw at runtime) | Always pair compile with a real executed, value-asserted smoke test |
| Treating ANY non-empty skip list as an automatic FAIL for that library | Feels like the strictest, most defensible bar | Contradicts the project's OWN already-shipped precedent (`ArrowConsumerProofTest`/`Http4kConsumerProofTest` both explicitly accept a non-empty skip list as expected); would make nearly every real-world library with even one legitimately out-of-scope dependency un-passable, defeating the purpose of a breadth sweep | Gate on the smoke test's OWN call sites only (see Derivation-success definition) |
| A fixed, uniform smoke-assertion count across all 10+ libraries (e.g. "exactly 5 assertions, every time") | Simple to apply uniformly, easy to template | Either under-measures a construct-rich library (e.g. one exercising sealed hierarchies, generics, AND suspend functions) or over-budgets a genuinely narrow one, and does not correlate assertion depth with where this project's own defects actually concentrate | The capped, category-scaled floor above |
| One dedicated phase per library (10+ phases) | Maximizes per-library isolation and blast-radius containment | Each phase close pays this project's own largest fixed wall-clock cost (the full regression gate, ~35-41 min x2, already proven to cost ~92 min even for a single trivial requirement at Phase 29) — 10+ phases multiplies the single most expensive recurring cost in this project's history by an order no prior milestone has attempted | Grouped sweep phases, sized by measured cost (see Phase Granularity below) |
| One single "mega sweep" phase covering all 10+ libraries | Minimizes total gate-tax (one gate run pays for the whole sweep) | Creates an unprecedented single-phase size (v2.1 Phase 72's 5-library sweep already needed 6 plans; naively doubling to 10+ would approach ~11-12 plans in one phase, in the same range as Phase 40's unusually large vararg gap-closure wave — which itself needed a secondary Phase 40.1 insert, a cautionary precedent) and means ANY single library's derivation/compile/smoke failure blocks the WHOLE phase's close, re-running everything else on every retry | 2-4 grouped phases, see below |

## Concrete answers to the four research questions

### Q1 — Minimum smoke-test shape, and should it scale?

**Floor (every library, no exceptions):**
- Construct >= 2 representative objects via the library's own real public construction idiom.
- >= 2 real method/extension-function calls per object (>= 4 total assertions).
- >= 1 of the constructed objects/call sites must go through a companion/module-facade entry point
  (highest historical defect density in this codebase).
- Every assertion checks the real expected VALUE on a real JVM, both Scala 3 matrix legs.

**Scaling rule (not uniform across libraries):** +1 assertion per present construct category from the
9-category list above (sealed/data/enum/companion-factory/generics/suspend/vararg/default-args/value-class),
capped at 8-10 total. A library that only exposes plain functions and data classes stays near the 4-6
assertion floor; a library that also exercises sealed hierarchies, suspend functions, and generics earns
the extra assertions needed to actually probe those shapes, up to the cap. This directly answers "should it
scale with surface area" — **yes, by measured construct-category presence, not by popularity or LOC**, with
both a floor (so no library gets under-tested) and a cap (so no library can balloon phase cost
unpredictably).

### Q2 — What does "derivation succeeds" mean with a non-empty skip list?

A library's derivation is **PASS** when:
1. The real `DerivedJarAssembler` run completes without aborting the whole jar (per-unit robustness,
   `ROBUST-01`, already holds this invariant for isolated unit failures), AND
2. **None of the specific types/members the smoke test's own call sites touch appear in `skipped`,
   `frontEndDiagnostics`, or `mapperUnsupported`** — i.e., the exact FQNs and member signatures the smoke
   test constructs or calls must carry zero skip/refuse entries, even though the library's broader skip list
   may be (and very likely will be) non-empty elsewhere.
3. The full, non-empty skip list is still disclosed verbatim in the phase's evidence file — never hidden,
   never asserted empty, matching `Http4kConsumerProofTest`'s own documented practice for http4k's
   `provided`-scope absences.

**Any skip/refuse entry that DOES land on a call site the smoke test exercises is a per-assertion FAIL**,
not an automatic whole-library FAIL. Aggregate to three library-level outcomes (mirroring this project's own
"honest non-tick" pattern, proven at VARARG-01/EXAMPLE-02/KMP-05):
- **FULL PASS** — every planned smoke assertion for that library derives, compiles, and executes correctly.
- **PARTIAL** — derivation succeeds and the jar is usable, but one or more specific smoke assertions hit a
  skip/refuse or a runtime failure at their OWN call site; disclose exactly which ones and why.
- **BLOCKED** — derivation itself aborts for the whole jar, or every planned smoke assertion is unreachable.

A library is never silently rounded up to PASS because "most of it worked," and never silently rounded down
to FAIL because "the skip list isn't empty" — both would misrepresent the measurement.

### Q3 — Should failures be categorized?

Yes — four categories, each with a distinct owning follow-up shape:

| # | Category | Detection | Severity / Owning follow-up |
|---|---|---|---|
| 1 | **Derivation crash** — the whole jar aborts (an exception escapes extraction/assembly entirely, or per-unit isolation itself fails to catch it) | `DerivedJarAssembler.assemble` throws instead of returning a report | Highest severity — same class as v1.4's corrupted-classfile/`data object` crash findings; needs its own urgent, dedicated gap-closure phase in a FOLLOWING milestone, not fixed inline here (per this milestone's own confirmed "measure first, fix second" rule) |
| 2 | **Derivation skip/refuse at a smoke-test call site** — jar derives, but the specific construct is in `skipped`/`mapperUnsupported`/a located `UnsupportedConstruct` | Per-call-site check against the derivation report | Normal severity — becomes a new row in `docs/FEATURE_PARITY.md`'s "Deferred (candidates for future work)" table, same bucket as existing rows like method-level f-bounded type parameters |
| 3 | **Compiles but throws/misbehaves at runtime** — `scalac -Werror` accepts the TASTY, but the JVM smoke assertion fails (wrong value, `NoSuchMethodError`/`VerifyError`/`AbstractMethodError`, unexpected exception) | Real JVM execution of the smoke assertion | Highest practical risk — Kettle silently mis-derived something that LOOKS correct; matches the historical shape of `COMPANION-01`/`LENS-01`/`BYTEARRAY-01`, all of which compiled cleanly and broke at runtime; needs priority placement in the next fix milestone's candidate list |
| 4 | **Transitive-dependency resolution/derivation failure** — a library's OWN dependency (not the library itself) fails to resolve via Gradle, or itself fails to derive | Gradle resolution step, or recursively applying categories 1-3 to the dependency | Not automatically a Kettle gap — if the dependency is legitimately out of scope (e.g. `provided`-scope, matching http4k's `result4k`/`values4k` precedent), disclose as a scope note, not a defect; if the dependency is a required runtime dependency that itself needs deriving, recurse categories 1-3 onto it and record the finding against THAT dependency, not against the library under test |

This maps cleanly onto `docs/FEATURE_PARITY.md`'s existing two-bucket structure (permanent
out-of-scope vs. deferred candidate) — categories 2 and 3 become new Deferred rows (or, for category 3,
possibly a new "Known gaps and limitations found along the way" entry if it's narrow and already
root-caused during the sweep itself); category 1 findings should be flagged with extra prominence given how
totally blocking they are; category 4 findings get a one-line scope disclosure unless they recurse.

### Q4 — Phase granularity for 10+ libraries

**Recommendation: one foundation/selection phase + 2-4 grouped sweep phases, sized by measured
per-library cost — NOT one phase per library, and NOT one giant sweep phase.**

Reasoning, grounded directly in this project's own cost history:

- **Why not one phase per library (10+ phases):** every phase close in this project pays its single largest
  recurring fixed cost — the full regression gate, measured at ~35-41 minutes per run, always run at least
  twice per close (~70-82 min minimum), and even a "genuinely small, single-requirement phase" (v1.3 Phase
  29) still burned ~92 minutes of closing-plan wall-clock dominated by exactly this tax. Ten-plus phases
  would multiply this project's single most expensive recurring cost by an order of magnitude no prior
  milestone has attempted, for a milestone whose own goal is explicitly breadth-of-measurement, not
  deep-fixing.
- **Why not one giant sweep phase:** the only existing multi-library precedent, v2.1 Phase 72, swept 5
  libraries in one phase using 6 plans. Naively doubling breadth to 10+ in the SAME single phase would
  approach ~11-12 plans — in the same range as Phase 40's unusually large generic-array-vararg gap-closure
  wave, which itself needed an inserted Phase 40.1 follow-up because the first attempt didn't fully land. A
  single mega-phase also means any one library's failure (derivation crash, a flaky real subprocess, an
  `ExternalLauncher.launch()` hang — a recurring, previously-diagnosed cost from v1.3's own build-tool
  phases) blocks the ENTIRE phase's close and forces re-running every other library's suite on retry, not
  just the failing one.
- **Recommended shape:**
  1. **Foundation/selection phase** — lock the exact Maven-Central-popularity-ranked list of 10+ libraries;
     run a cheap real-Gradle-resolution spike per candidate (does the coordinate even resolve with its
     transitive deps, roughly how large is the jar, what construct categories does its public API surface
     exercise) BEFORE committing derivation/compile/smoke work to any of them — the same "settle the shared
     question once with real measurement" pattern already reused at v1.2 Phase 19 / v1.3 Phase 26 / v2.1
     Phase 70; lock the shared smoke-test acceptance template (the floor + scaling rule above) and the
     shared test-harness scaffolding (reusable system-property injection, `deriveRecording`-style evidence
     capture, dual-Scala-leg compile harness) so every later sweep phase reuses one mechanism instead of
     reinventing it per library.
  2. **2-4 grouped sweep phases**, each covering roughly 3-4 libraries, grouped by the foundation phase's own
     MEASURED per-library cost/risk (not alphabetical, not popularity rank) — spread the heaviest-to-derive
     and the most construct-diverse (= highest defect-finding potential, the same "a real example project
     surfaces real bugs cheaply" pattern already observed building `examples/consumer-showcase/`) libraries
     across different groups rather than bundling them together, so no single phase carries both worst-case
     wall-clock AND worst-case rediagnosis risk simultaneously. Each library still gets its own sub-plan/test
     class inside its group's phase (the v2.1 Phase 72 shape), so a single library's failure is isolated to
     one plan, not to the whole phase.
  3. **A closing phase** that aggregates every group's findings into `docs/FEATURE_PARITY.md` (new Deferred
     rows per category-2/3 finding, scope notes per category-4 finding) and the milestone audit — consistent
     with this milestone's own confirmed "disclose as Known gap, don't fix inline" rule.

This bounds the total regression-gate tax to roughly (1 foundation + 2-4 sweep + 1 closing) ≈ 4-6 phase
closes total, versus 10+ if phased per-library, while keeping each individual phase's blast radius small
enough that one library's real-subprocess flakiness or a genuine engine crash doesn't block the whole
sweep's progress — directly addressing the quality gate's requirement that "the phase-granularity
recommendation must account for real per-library wall-clock cost, not assume it's free."

## Feature Dependencies

```
Foundation/selection phase (lock library list + resolve-spike each candidate + lock shared template)
    └──requires──> nothing new (reuses existing DerivedJarAssembler, ScalaOracle, deriveRecording pattern)

Grouped sweep phase N (per-library derive + compile + smoke test, 3-4 libraries)
    └──requires──> Foundation phase's locked library list AND locked shared acceptance template
                       └──requires──> the per-library construct-category inventory (to size that
                                        library's own scaled smoke-assertion count before planning starts)

Closing/aggregation phase (docs/FEATURE_PARITY.md update + milestone audit)
    └──requires──> every grouped sweep phase's own disclosed derivation report + categorized findings
```

### Dependency Notes

- **Grouped sweep phases require the foundation phase's locked template:** without a single, shared
  floor+scaling rule decided once, each sweep phase's planner would independently re-derive "how many
  assertions does this library need," producing an inconsistent bar across the 10+ libraries — exactly the
  inconsistency the roadmapper needs to avoid when stamping one acceptance template across 10+
  success-criteria sets.
- **The per-library construct-category inventory must happen before sizing a sweep phase's plan count,**
  not during execution — this is cheap (read the library's own public API surface) and avoids mid-phase
  scope surprises, mirroring the "foundation spike settles the forking question before parallel work starts"
  pattern already proven three times in this project's history.
- **Closing/aggregation depends on every sweep group's own disclosed report,** not just a pass/fail boolean
  — the per-call-site skip-list and the 4-way failure taxonomy are what make the `docs/FEATURE_PARITY.md`
  update meaningful rather than a bare checklist.

## MVP Definition

### Launch With (the minimum viable sweep)

- [ ] Foundation phase: locked 10+-library list (Maven Central popularity ranked, Arrow/http4k excluded),
      per-library real-Gradle-resolution spike, locked shared acceptance template (floor + scaling rule +
      4-way failure taxonomy) — essential because every later phase's plan sizing and consistency depends on
      it existing first.
- [ ] At least one grouped sweep phase fully closed end-to-end (derive → compile both Scala legs → real JVM
      smoke test → disclosed report) to PROVE the shared template actually works against a real library
      before committing to the remaining groups — essential risk-reduction, mirrors this project's own
      "prove the mechanism once before scaling it" discipline.

### Add After Validation

- [ ] Remaining grouped sweep phases (the rest of the 10+ libraries), each reusing the now-proven template
      and harness — trigger: the first sweep phase closes clean (or with only honestly-disclosed PARTIALs,
      no undiagnosed crashes in the shared harness itself).
- [ ] Closing/aggregation phase updating `docs/FEATURE_PARITY.md` with every group's categorized findings —
      trigger: all sweep phases closed.

### Future Consideration

- [ ] Recursing the same acceptance template onto a transitively-pulled dependency that itself needed
      deriving (category-4 findings that aren't legitimately out-of-scope) — defer until the sweep itself
      surfaces a real instance; don't pre-build machinery for a hypothetical.
- [ ] Any engine-gap FIX work surfaced by category 1/2/3 findings — explicitly deferred to a dedicated
      follow-up milestone per this milestone's own confirmed "measure first, fix second" scope decision,
      the same sequencing v2.4's Arrow sweep → v2.5 fix milestone already established.

## Stamped Per-Library Acceptance Template (for the roadmapper)

For library **L**, with measured construct-category set **C** (subset of {sealed, data, enum, companion,
generics, suspend, vararg, defaultArgs, valueClass}):

- **SC-L.1 (Derive):** Real `DerivedJarAssembler` run over the real, unmodified, Gradle-resolved `L` jar
  completes without whole-jar abort; full report (skip list, diagnostics, `mapperUnsupported`) disclosed in
  the phase's evidence file, non-empty skip list NOT treated as failure on its own.
- **SC-L.2 (Smoke-test construction):** >= 2 representative objects constructed via `L`'s own real public
  construction idiom, >= 1 through a companion/module-facade entry point; zero skip/refuse entries at these
  specific call sites.
- **SC-L.3 (Smoke-test calls):** >= 2 real method/extension calls per constructed object, plus one additional
  assertion per category present in `C` (capped at 8-10 total); every assertion checks the real expected
  value.
- **SC-L.4 (Compile):** Real `scalac -Werror` compile of the Scala 3 fixture against the derived TASTY,
  both Scala 3 matrix legs (LTS floor + latest).
- **SC-L.5 (Execute):** Real JVM execution of every smoke assertion in SC-L.3, both Scala 3 matrix legs,
  all assertions passing for a FULL PASS verdict; any individual failure categorized per the 4-way taxonomy
  and disclosed, library-level verdict recorded as FULL PASS / PARTIAL / BLOCKED (never silently rounded).

## Sources

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` (project source,
  read in full header/structure) — HIGH confidence, the shipped, currently-passing precedent for "non-empty
  skip list is not a failure."
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` (project source,
  read lines 1-150) — HIGH confidence, same precedent plus the `deriveRecording` evidence-capture pattern.
- `.planning/RETROSPECTIVE.md` (project source, lines 230-300, 500-525, and the milestone-summary table) —
  HIGH confidence, this project's own measured wall-clock costs for subprocess/build-heavy phases and
  milestone-closing gates.
- `.planning/PROJECT.md` (project source, v2.6 scope section plus full shipped-milestone history) — HIGH
  confidence, the confirmed pass bar and the "measure first, fix second" sequencing precedent (v2.4 → v2.5).
- `docs/FEATURE_PARITY.md` (project source, read in full) — HIGH confidence, the existing
  Supported/Deferred/Out-of-scope framing this milestone's findings must slot into, and the historical
  defect shapes (companion-surface backing, data object crash, runtime-vs-compile-time divergence) that
  motivate the companion-facade and category-3 ("compiles but throws") emphasis above.
- `.planning/milestones/v2.1-ROADMAP.md`/directory listing (project source) — MEDIUM confidence (phase/plan
  counts inferred from file listing, not a full read of every plan file), the one existing multi-library
  real-world-sweep precedent (Phase 72, 5 libraries, 6 plans, one honest non-tick outcome).

---
*Feature research for: v2.6 Community Build per-library acceptance template*
*Researched: 2026-10-18*
