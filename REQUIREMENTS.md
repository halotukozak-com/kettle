# Requirements: Kettle v2.4 — Engine Bug Fixes

**Defined:** 2026-10-11
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` resolves and
typechecks it directly from Kettle-generated TASTY, with no Java-interop fallback needed. This milestone
closes 3 real, already-diagnosed engine bugs found while validating that bar against real libraries
(http4k, Arrow), none scoped to any prior phase.

## Scope Note

All 3 bugs were found and diagnosed in prior milestones (v1.4/v1.5's http4k work, v1.3's Arrow/sbt delivery
work) but never given an owning phase. A 4th candidate surfaced by the same audit pass
(`.planning/research/post-v2.3-repo-audit.md` §2.A item 4, self-referencing class-level F-bounds) was
re-verified during scoping and found to be a FALSE POSITIVE — already fixed in v2.0 Phase 60 (`BOUNDS-02`
class-level half); the audit's own citation was stale `examples/consumer-showcase/README.md` text, now
corrected (commit `5457720b`). Research skipped for this milestone: each bug already has real, measured
evidence from the phase/session that originally found it.

## v1 Requirements

### Lens companion-factory construction (PATHOF)

- [ ] **PATHOF-01**: `org.http4k.lens.Path.of(...)`'s companion-factory construction no longer throws
  `NoSuchMethodError` at real JVM execution. Same companion-backing-family defect as other Lens findings
  (`QUERYFACADE-01`, Phase 40.1) — likely the same root cause, needs confirming during implementation, not
  assuming.

### Any-candidate-forces-completion crash (JSONCOMPLETION)

- [ ] **JSONCOMPLETION-01**: `json(WsMessage$Companion)` no longer crashes with an any-candidate-forces-
  completion failure. Blocks the non-inline `http4k-format-jackson` alternative; a second, independent
  manifestation of the `okio.ByteString` mechanism already documented for `okhttp3.RequestBody.create(...)`.

### Arrow package-facade overload-matching (ARROWFACADE)

- [ ] **ARROWFACADE-01**: A member reached through a Kotlin package facade, whose signature accepts (or
  default-argument-bridges to) a `kotlin.jvm.functions.FunctionN` parameter, resolves its real runtime-
  backing overload correctly instead of hitting the current overload-disambiguation limit. Reproduced
  identically on both the Gradle and sbt delivery paths against the real Arrow jar
  (`Comparison$package$.sort`, `Either$package$.NicheAPI`/`RedundantAPI`, the whole `Raise` DSL,
  `MemoizedDeepRecursiveFunction` — see `.planning/milestones/v1.3-phases/27-sbt-delivery/27-GATE-EVIDENCE.md`
  §4).

## Out of Scope

| Feature | Reason |
|---------|--------|
| Self-referencing class-level F-bounds (`Sorter<T : Comparable<T>>`) | Already fixed, v2.0 Phase 60 (`BOUNDS-02`) — re-verified false positive during this milestone's scoping |
| `BOUNDS-02` method-level F-bounds (`kotlin-stdlib`'s own `sorted`/`maxOf`/`minOf`) | Pre-existing, deliberately open scope decision (fix the erasure divergence vs. accept it permanently) — not a bug, needs an explicit user decision first, tracked separately in `PROJECT.md`'s Active section |
| `kettle-gradle-plugin:test`'s nested-subprocess Maven Central 429 hazard | Infrastructure/CI hazard, not an engine bug — a different kind of fix (build resilience), tracked separately in the audit's §2.C |
| Documentation drift items (§2.D) | Already handled during the preceding cleanup pass, outside this milestone's bug-fix scope |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|--------------|-------|--------|
| PATHOF-01 | Phase 80 | Pending |
| JSONCOMPLETION-01 | Phase 81 | Pending |
| ARROWFACADE-01 | Phase 82 | Pending |

**Coverage:**
- v1 requirements: 3 total
- Mapped to phases: 3/3
- Unmapped: 0 ✓

---
*Requirements defined: 2026-10-11*
*Last updated: 2026-10-11 after roadmap creation — all 3 v1 requirements mapped to their own single-themed
phase (Phase 80 PATHOF-01, Phase 81 JSONCOMPLETION-01, Phase 82 ARROWFACADE-01), reflecting the three bugs'
confirmed independence (no shared root cause). Zero orphaned requirements.*
