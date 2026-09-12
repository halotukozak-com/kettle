# Deferred Items — Phase 36 (Per-Unit Derivation Robustness)

## Out-of-scope discovery: `:kettle-testkit:test` writes "refreshed" Scala-3.9.0-leg evidence into OLDER
## phase directories as a side effect of running the suite

**Found during:** 36-02 Task 1 (`./gradlew :kettle-testkit:test`, the mandatory blanket-gate re-run).

**What happened:** Running the full `:kettle-testkit:test` suite created several NEW, untracked files under
`.planning/phases/30-corrupted-classfile-root-cause-fix/evidence/`,
`.planning/phases/31-data-object-derivation/evidence/`,
`.planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/`,
`.planning/phases/33-multifile-class-facade-merging/evidence/`, and
`.planning/phases/34.1-a1-tag-confusion-family-fix/evidence/` — all named `*-scala-3.9.0.txt`, all confirmed
(by file mtime) to have been written during this session's `:kettle-testkit:test` invocation, not present
before it.

**Root cause (inferred, not fixed):** several `kettle-testkit` consumer-proof/oracle test classes
(the same family that produced e.g. `31-02-http4k-derivation-scala-3.8.4.txt`/`-3.3.8.txt`, per
`31-GATE-EVIDENCE.md`'s own evidence index note "refreshed by 31-05/this gate's own runs") write their
real derivation/probe output directly to a `.planning/phases/<N>-.../evidence/<name>-scala-<version>.txt`
path keyed off the CURRENTLY CONFIGURED Scala version, as a side effect of running. Phase 35 (this
milestone's predecessor) bumped the default matrix leg to Scala 3.9.0 (LTS), so running the suite today
naturally refreshes every OLDER phase's own evidence set for the new 3.9.0 leg — a byproduct entirely
unrelated to Phase 36's own `kettle-consumer` scope.

**Why not fixed/committed here:** per this project's SCOPE BOUNDARY discipline, only issues directly caused
by Phase 36's own changes are in scope. This is pre-existing `kettle-testkit` test infrastructure behavior,
untouched by Phase 36, and touches phase directories (30-34.1) that are archived/closed milestones this
plan has no authority to re-open or re-gate. Committing these files would misrepresent them as Phase 36
evidence when they are not.

**Disposition:** left on disk, untracked, NOT added to `.gitignore` (a future session revisiting those
already-closed phases' Scala-3.9.0 leg may legitimately want to commit them as real refreshed evidence,
matching this project's own precedent). Phase 36's own commits (`f14be9f`, `c86f877`) touch only
`kettle-consumer` and this phase's own `.planning/phases/36-per-unit-derivation-robustness/` +
`.planning/{REQUIREMENTS,ROADMAP,STATE}.md` — none of the stray files above were staged or committed by
this plan.

**Verify-script note:** 36-02-PLAN.md's own Task 2 acceptance criterion "`git status --porcelain` shows a
clean tree after the commit" does not hold literally, strictly because of this unrelated side effect (the
tree is clean of everything Phase 36 itself touched, `git status --porcelain -- kettle-consumer .planning`
shows nothing after the closing commit). This is recorded here rather than silently claimed as a full pass.
