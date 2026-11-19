# Proposed roadmap changes (not applied)

ROADMAP.md, STATE.md and REQUIREMENTS.md were not edited. The orchestrator applies the following.

## Requirement lines (v0.32)

- [ ] **ARROW-12**: The optics plugin jars are measured lanes (module list and probe), and the retrofit2/okhttp3 probe dependencies are part of the repo
- [ ] **ARROW-13**: Every cause found by the first full Arrow surface measurement is diagnosed on the emitted output and either fixed with a proof test or documented as a counted real Kotlin limit
- [ ] **ARROW-14**: The widened smoke helper is in the repo, the no-candidate packages have causes, and the arrow-functions arity-23 members compile

Phase 214 plan line (uses existing ARROW-10): `214-02-PLAN.md` classify the causes that appear after the repairs.

## Phase entry

- [ ] **Phase 235: Arrow repair 01 (repair measured surface causes)** - plans below

### Phase 235: Arrow repair 01 (repair measured surface causes)
**Goal**: Each cause of the first measured Arrow surface is diagnosed from emitted output, then fixed test first or documented and kept counted
**Depends on**: Phase 206 (measurement), Phase 217 (parity protocol)
**Requirements**: ARROW-12, ARROW-13, ARROW-14
**Plans**: 8 plans

Plans:
- [ ] 235-01-PLAN.md - retrofit2/okhttp3 probe classpath and optics plugin lanes (wave 1)
- [ ] 235-02-PLAN.md - star projection wildcard for Java and invariant generics; Jackson E056 x17, E141 x6 (wave 1)
- [ ] 235-03-PLAN.md - 28 tasty-unreadable reads (wave 1)
- [ ] 235-04-PLAN.md - 13 copy-not-defined members of nested data classes (wave 2, after 235-03)
- [ ] 235-07-PLAN.md - arrow-collectors Bad superClass diagnosis and fix (wave 2, after 235-03 merged)
- [ ] 235-05-PLAN.md - 2 E050 on resource (wave 3, after 235-03, 235-04)
- [ ] 235-06-PLAN.md - function arity above 22 (wave 4, after 235-02, 235-05, 235-07 merged)
- [ ] 235-08-PLAN.md - widened smoke helper, 16 no-candidate packages, suspendapp, docs, final measurement and totals (wave 5, after all)

Phase 214 gains `214-02-PLAN.md` (wave 2, after 235-02).

## Dependency note

Phase 215 (ratchet and closure) should depend on Phase 235, since its totals must come from the post-repair measurement.

Waves 2 to 5 start only after the pull requests of their dependencies are merged by the user (merge gate, COMMON section I).
