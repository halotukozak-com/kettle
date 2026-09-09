# Roadmap: Kettle

## Overview

Kettle builds a Kotlin compiler plugin that emits Scala 3 TASTY, letting a Scala 3 project depend on a Kotlin library
with native fidelity. Because no public TASTY writer exists, the journey started by proving a verification harness and a
standalone emitter could each be trusted in isolation, then built a Kotlin IR pipeline through progressively harder
mappings (core types, data classes, sealed hierarchies, extension functions, method bodies), closed with a real-world
stress test against Arrow, made the Scala/Kotlin version matrix configurable, and finished with context parameters and
`Mirror` support. **v1.1** deepened per-construct fidelity: formalized the post-v1.0 gap-closure work as tracked
requirements, finished default argument values, added new constructs (`typealias`, interface delegation, `inner class`,
complex type bounds), shipped value-class / unsigned pass-through, and resolved the generic-constructor
type-inference gap — with two genuinely hard sub-cases (BOUNDS-01/BOUNDS-02) formally deferred to v2 rather
than forced. **v1.2** added a third TASTY-generation path: a consumer points Kettle at an already-published,
*plain* Kotlin jar (`.class` + `kotlin-metadata-jvm`, no cooperation from the library author) and gets
Kettle-quality TASTY out — a new `@Metadata`+bytecode extraction front-end feeding the unchanged
`kettle-mapper` / `kettle-tasty-emitter` cores, a derived-jar emitter (the dependency's `.class` files patched
with a `TASTY` attribute + the generated `.tasty` + runtime-backing classes), and a Gradle artifact-transform
delivery step — gated by a measurement-first feasibility spike and validated against Arrow consumed as its own
published jars. **v1.3** extends delivery beyond Gradle: the already build-tool-agnostic `kettle-consumer`
headless CLI (unchanged from v1.2) gets a shared, tool-agnostic classifier/cache-key module, then new sbt and
Mill plugins that hook each tool's own classpath-producing step the way the Gradle artifact transform did, plus
an honest, documented answer for scala-cli (which exposes no post-resolution extension point at all) — gated by
the same measurement-first spike discipline v1.2's Phase 19 established, this time for two new build tools
instead of one.

## Milestones

- ✅ **v1.0 Kotlin-to-Scala 3 TASTY Bridge** — Phases 1-10 (shipped 2026-08-28) — see
  [`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v1.1 Extended Kotlin Fidelity** — Phases 11-18 (SHIPPED 2026-09-04)
- ✅ **v1.2 Consumer-Side TASTY Generation** — Phases 19-24 (SHIPPED 2026-09-06)
- ✅ **v1.3 Build-Tool Delivery Beyond Gradle** — Phases 25-29 (SHIPPED 2026-09-09)

## Phases

<details>
<summary>✅ v1.0 Kotlin-to-Scala 3 TASTY Bridge (Phases 1-10) — SHIPPED 2026-08-28</summary>

- [x] Phase 1: Foundation & Test Harness (5/5 plans) — completed 2026-08-01
- [x] Phase 2: TASTY Emitter Core (5/5 plans) — completed 2026-08-02
- [x] Phase 3: Kotlin IR Extraction & Core Type Mapping (10/10 plans) — completed 2026-08-15
- [x] Phase 4: Data Classes & Enums (13/13 plans) — completed 2026-08-24
- [x] Phase 5: Sealed Hierarchies (6/6 plans) — completed 2026-08-25
- [x] Phase 6: Extension Functions & Objects (6/6 plans) — completed 2026-08-26
- [x] Phase 7: Method-Body IR Translation (2/2 plans) — completed 2026-08-27
- [x] Phase 8: Arrow Real-World Validation (11/11 plans) — completed 2026-08-28
- [x] Phase 9: Configurable Scala & Kotlin Versions (4/4 plans) — completed 2026-08-28
- [x] Phase 10: Context Receivers & Mirror Support (6/6 plans) — completed 2026-08-28

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md).

</details>

<details>
<summary>✅ v1.1 Extended Kotlin Fidelity (Phases 11-18) — SHIPPED 2026-09-04</summary>

- [x] Phase 11: Retroactive Formalization & Row 27 Spike (3/3 plans) — completed 2026-08-30
- [x] Phase 12: Type Aliases & Interface Delegation (3/3 plans) — completed 2026-09-02
- [x] Phase 13: Inner Classes (3/3 plans) — completed 2026-09-03
- [x] Phase 14: Default Argument Values (Full) (5/5 plans) — completed 2026-09-03
- [x] Phase 15: Complex Type-Parameter Bounds (3/3 plans) — completed 2026-09-03 (BOUNDS-01 deferred to v2)
- [x] Phase 16: Generic-Constructor Type Inference & F-Bounds (4/4 plans) — completed 2026-09-03 (BOUNDS-02 deferred to v2)
- [x] Phase 17: Value Classes & Unsigned Primitives (4/4 plans) — completed 2026-09-04
- [x] Phase 18: Milestone Validation (4/4 plans) — completed 2026-09-04

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.1-ROADMAP.md`](milestones/v1.1-ROADMAP.md).

</details>

<details>
<summary>✅ v1.2 Consumer-Side TASTY Generation (Phases 19-24) — SHIPPED 2026-09-06</summary>

- [x] Phase 19: Consumer-Side Feasibility Spike (4/4 plans) — completed 2026-09-04 (GO verdict)
- [x] Phase 20: Core v1.0 Surface Parity from a Plain Jar (7/7 plans) — completed 2026-09-05
- [x] Phase 21: Data / Enum / Sealed + Derived-Jar Assembly (6/6 plans) — completed 2026-09-05
- [x] Phase 22: Extensions / Context Params / Mirror / Version-Skew Policy (7/7 plans) — completed 2026-09-05
- [x] Phase 23: Gradle Artifact-Transform Delivery + Caching (5/5 plans) — completed 2026-09-06
- [x] Phase 24: Arrow Plain-Jar Validation + v1.1 Fidelity Reach (7/7 plans) — completed 2026-09-06
  (CVALID-01/02 + CPARITY-06 closed here — the milestone's falsifiable acceptance bar)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.2-ROADMAP.md`](milestones/v1.2-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.2-MILESTONE-AUDIT.md`](milestones/v1.2-MILESTONE-AUDIT.md).

</details>

<details>
<summary>✅ v1.3 Build-Tool Delivery Beyond Gradle (Phases 25-29) — SHIPPED 2026-09-09</summary>

- [x] Phase 25: Shared Consumer-Support Extraction (3/3 plans) — completed 2026-09-07
- [x] Phase 26: Foundation Spikes — sbt/Mill Scope-Lock (5/5 plans) — completed 2026-09-07
- [x] Phase 27: sbt Delivery (5/5 plans) — completed 2026-09-08
- [x] Phase 28: Mill Delivery (6/6 plans) — completed 2026-09-09
- [x] Phase 29: scala-cli — Honest Answer (3/3 plans) — completed 2026-09-09

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.3-ROADMAP.md`](milestones/v1.3-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.3-MILESTONE-AUDIT.md`](milestones/v1.3-MILESTONE-AUDIT.md).

</details>

## Progress

**Execution order:** Phases execute in numeric order: 1 → 2 → ... → 10 (v1.0, complete); 11 → 12 → ... → 18
(v1.1, complete); 19 → 20 → 21 → 22 → 23 → 24 (v1.2, complete); 25 → 26 → 27 → 28 → 29 (v1.3, complete).

| Phase                                             | Milestone | Plans Complete | Status      | Completed  |
|---------------------------------------------------|-----------|----------------|-------------|------------|
| 1. Foundation & Test Harness                      | v1.0      | 5/5            | Complete    | 2026-08-01 |
| 2. TASTY Emitter Core                             | v1.0      | 5/5            | Complete    | 2026-08-02 |
| 3. Kotlin IR Extraction & Core Type Mapping       | v1.0      | 10/10          | Complete    | 2026-08-15 |
| 4. Data Classes & Enums                           | v1.0      | 13/13          | Complete    | 2026-08-24 |
| 5. Sealed Hierarchies                             | v1.0      | 6/6            | Complete    | 2026-08-25 |
| 6. Extension Functions & Objects                  | v1.0      | 6/6            | Complete    | 2026-08-26 |
| 7. Method-Body IR Translation                     | v1.0      | 2/2            | Complete    | 2026-08-27 |
| 8. Arrow Real-World Validation                    | v1.0      | 11/11          | Complete    | 2026-08-28 |
| 9. Configurable Scala & Kotlin Versions           | v1.0      | 4/4            | Complete    | 2026-08-28 |
| 10. Context Receivers & Mirror Support            | v1.0      | 6/6            | Complete    | 2026-08-28 |
| 11. Retroactive Formalization & Row 27 Spike      | v1.1      | 3/3            | Complete    | 2026-08-30 |
| 12. Type Aliases & Interface Delegation           | v1.1      | 3/3            | Complete    | 2026-09-02 |
| 13. Inner Classes                                 | v1.1      | 3/3            | Complete    | 2026-09-03 |
| 14. Default Argument Values (Full)                | v1.1      | 5/5            | Complete    | 2026-09-03 |
| 15. Complex Type-Parameter Bounds                 | v1.1      | 3/3            | Complete*   | 2026-09-03 |
| 16. Generic-Constructor Type Inference & F-Bounds | v1.1      | 4/4            | Complete*   | 2026-09-03 |
| 17. Value Classes & Unsigned Primitives           | v1.1      | 4/4            | Complete    | 2026-09-04 |
| 18. Milestone Validation                          | v1.1      | 4/4            | Complete    | 2026-09-04 |
| 19. Consumer-Side Feasibility Spike               | v1.2      | 4/4            | Complete    | 2026-09-04 |
| 20. Core v1.0 Surface Parity from a Plain Jar     | v1.2      | 7/7            | Complete    | 2026-09-05 |
| 21. Data / Enum / Sealed + Derived-Jar Assembly   | v1.2      | 6/6            | Complete    | 2026-09-05 |
| 22. Extensions / Context Params / Skew Policy     | v1.2      | 7/7            | Complete    | 2026-09-05 |
| 23. Gradle Artifact-Transform Delivery + Caching  | v1.2      | 5/5            | Complete    | 2026-09-06 |
| 24. Arrow Plain-Jar Validation + v1.1 Reach       | v1.2      | 7/7            | Complete    | 2026-09-06 |
| 25. Shared Consumer-Support Extraction            | v1.3      | 3/3            | Complete    | 2026-09-07 |
| 26. Foundation Spikes — sbt/Mill Scope-Lock       | v1.3      | 5/5            | Complete    | 2026-09-07 |
| 27. sbt Delivery                                  | v1.3      | 5/5            | Complete    | 2026-09-08 |
| 28. Mill Delivery                                 | v1.3      | 6/6            | Complete    | 2026-09-09 |
| 29. scala-cli — Honest Answer                     | v1.3      | 3/3            | Complete    | 2026-09-09 |

**v1.0: 10/10 phases, 68/68 plans, 100% complete.**
**v1.1: 8/8 phases, 29 plans complete — MILESTONE COMPLETE.** (*Phase 15 closed with BOUNDS-01 deferred to v2 —
emission shipped; Phase 16 closed with GENINFER-02 shipped and BOUNDS-02 deferred to v2 in full — both
class-level and method-level f-bounds refused; Phase 17 closed FULL SHIP — VALCLASS-01/02 shipped, value-class
deep-cut deferred to v2 with located diagnostics; Phase 18 ran the milestone's single both-legs gate
(3.3.8 + 3.8.4, zero 3.3.8-only regressions found) and discharged every "fast-leg-provisional" tick from
Phases 14-17 — DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02 all confirmed on both matrix legs, VALID-01
ticked. v1.1 "Extended Kotlin Fidelity" SHIPPED 2026-09-04: 22/22 tickable requirements Validated, BOUNDS-01/02
deferred to v2.)
**v1.2: 6/6 phases, 36 plans complete — SHIPPED 2026-09-06 (started 2026-09-04).** "Consumer-Side TASTY
Generation" — 22/22 requirements Validated, 0 Pending. Phase 24's closing gate (`24-GATE-EVIDENCE.md`): full
downstream gate + 5-class differential-equivalence suite green both legs (1492 tests / 0 / 0), real published
`io.arrow-kt:arrow-core:2.2.3` (zero Kettle in its own build) compiles `-Werror` + executes both legs
(`-Ycheck:all` both legs, CVALID-01), a real two-kotlinc-major version-skew slice (1.9.25 vs 2.4.0) consumed
correctly both legs (`-Ycheck:all` both legs, CVALID-02), the v1.1 fidelity surface layered on additively
("refuse more, ship less" for CPARITY-06 — full detail in `24-REACH-LEDGER.md`), zero pickler-boundary
exception at Phases 23 and 24. Milestone audit PASSED 2026-09-06 (`.planning/milestones/v1.2-MILESTONE-AUDIT.md`):
zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring. Archived to
`.planning/milestones/v1.2-ROADMAP.md` / `v1.2-REQUIREMENTS.md`; git-tagged `v1.2`. Full per-phase detail in
the archived roadmap and each phase's `*-GATE-EVIDENCE.md`.
**v1.3: 5/5 phases, 22 plans complete — SHIPPED 2026-09-09 (started 2026-09-07).** "Build-Tool Delivery
Beyond Gradle" — 13/13 requirements Validated, 0 Pending, mapped across Phases 25-29 (SHARE-01/02/03 → 25;
TSPIKE-01/02 → 26; SBT-01/02/03/04 → 27; MILL-01/02/03 → 28; SCALACLI-01 → 29), zero orphaned requirements.
Extended v1.2's Gradle-only "one config line, no manual step" delivery experience to sbt (`kettle-sbt-plugin`)
and Mill (`kettle-mill-plugin`) via a new shared `kettle-consumer-support` module hoisting jar-classification
and cache-key logic out of `kettle-gradle-plugin` with zero regression (Phase 25); locked scope via real
measured scratch-project spikes (Phase 26: `LOCKED: v1.3 Phase 27 targets sbt 1.x`, NO-GO on a shared
GAV-identical shadow-Maven-repo substitution mechanism); delivered both build tools with real,
both-scope/both-target classpath substitution, real content-hash caching, hostile-neighbour isolation and
out-of-process-fork proofs, and real published `io.arrow-kt:arrow-core` compiling and executing on a real
JVM (Phases 27-28); and gave scala-cli an honest, proven answer instead of silence or a false promise — both
`scala-cli export --sbt` and `export --mill` redirects measured working end-to-end against the real Phase
27/28 plugins on real forked JVMs, with `docs/USAGE.md` stating the architectural reason and both
copy-pasteable recipes (Phase 29). Milestone audit PASSED 2026-09-09
(`.planning/milestones/v1.3-MILESTONE-AUDIT.md`): zero critical gaps, zero orphaned requirements, zero broken
cross-phase wiring (5/5 integration checks, 2/2 E2E flows). Archived to `.planning/milestones/v1.3-ROADMAP.md`
/ `v1.3-REQUIREMENTS.md`; git-tagged `v1.3`. Full per-phase detail in the archived roadmap and each phase's
`*-GATE-EVIDENCE.md` / `26-SPIKE-VERDICT.md`.
