# Roadmap: Kettle

## Overview

Kettle builds a Kotlin compiler plugin that emits Scala 3 TASTY, letting a Scala 3 project depend on a Kotlin library
with native fidelity. Because no public TASTY writer exists, the journey started by proving a verification harness and
a standalone emitter could each be trusted in isolation, then built a Kotlin IR pipeline through progressively harder
mappings (core types, data classes, sealed hierarchies, extension functions, method bodies), closed with a real-world
stress test against Arrow, made the Scala/Kotlin version matrix configurable, and finished with context parameters and
`Mirror` support.

## Milestones

- ✅ **v1.0 Kotlin-to-Scala 3 TASTY Bridge** — Phases 1-10 (shipped 2026-08-28) — see
  [`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.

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

Full goals, requirements, success criteria and plan lists: [`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md).

</details>

### 📋 Next Milestone — Not yet planned

Candidate scope (from `.planning/FEATURE-PARITY.md`'s Extended Fidelity table — not yet a committed roadmap):
default/named parameters (FIDELITY-01), operator overloading (FIDELITY-02), nullable types (FIDELITY-03),
delegated properties (FIDELITY-04), companion factory patterns (FIDELITY-05), `internal` visibility
(FIDELITY-06), `@JvmInline value class`/unsigned primitives (FUTURE-05/06), function literals with receiver
(FUTURE-07), functional interfaces/SAM (FUTURE-11), and other `FUTURE-0x` items. Run `/gsd:new-milestone` to
turn this into a real roadmap.

## Progress

| Phase                                        | Milestone | Plans Complete | Status   | Completed  |
|-----------------------------------------------|-----------|-----------------|----------|------------|
| 1. Foundation & Test Harness                  | v1.0      | 5/5             | Complete | 2026-08-01 |
| 2. TASTY Emitter Core                         | v1.0      | 5/5             | Complete | 2026-08-02 |
| 3. Kotlin IR Extraction & Core Type Mapping   | v1.0      | 10/10           | Complete | 2026-08-15 |
| 4. Data Classes & Enums                       | v1.0      | 13/13           | Complete | 2026-08-24 |
| 5. Sealed Hierarchies                         | v1.0      | 6/6             | Complete | 2026-08-25 |
| 6. Extension Functions & Objects              | v1.0      | 6/6             | Complete | 2026-08-26 |
| 7. Method-Body IR Translation                 | v1.0      | 2/2             | Complete | 2026-08-27 |
| 8. Arrow Real-World Validation                | v1.0      | 11/11           | Complete | 2026-08-28 |
| 9. Configurable Scala & Kotlin Versions       | v1.0      | 4/4             | Complete | 2026-08-28 |
| 10. Context Receivers & Mirror Support        | v1.0      | 6/6             | Complete | 2026-08-28 |

**v1.0: 10/10 phases, 68/68 plans, 100% complete.**
