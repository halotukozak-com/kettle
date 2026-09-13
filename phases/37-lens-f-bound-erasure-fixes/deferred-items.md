# Deferred Items -- Phase 37 (Lens & F-Bound Erasure Fixes)

Out-of-scope discoveries found during plan execution, logged per this project's own deviation-tracking
convention. None of these were fixed -- they are pre-existing and unrelated to the current task's changes.

## 37-03: stale `kettle.dataObjectEvidence.dir` Gradle property regenerates an archived directory

**Found during:** Task 3, running `./gradlew :kettle-testkit:test --tests
'dev.kettle.testkit.consumer.Http4kConsumerProofTest' --rerun-tasks`.

**Issue:** `kettle-testkit/build.gradle.kts`'s `kettle.dataObjectEvidence.dir` system property still points
at `.planning/phases/31-data-object-derivation/evidence` (the pre-archival path). v1.4's milestone
archival (`chore: archive phase directories from completed milestones`, commit `149f010`) moved that whole
phase directory to `.planning/milestones/v1.4-phases/31-data-object-derivation/evidence/`, but the Gradle
wiring was never updated to match. Any `Http4kConsumerProofTest`/`DataObjectEvidence.record` run (including
this plan's own Task 3 verification run) regenerates a stray, untracked `.planning/phases/
31-data-object-derivation/` directory containing duplicate evidence files at the old, archived-away path.

**Why not fixed here:** Pre-existing, unrelated to LENS-01/`ENCLOSING_CLASS_TYPE_PARAM_BOUND`; fixing it
means editing `kettle-testkit/build.gradle.kts`'s Gradle wiring for an unrelated evidence-recording sink,
outside this plan's frozen-boundary scope (`kettle-mapper`/`kettle-testkit` test-assertion changes only).

**Mitigation applied:** Added `.planning/phases/31-data-object-derivation/` to `.gitignore` so the stray,
regenerated directory does not create untracked-file noise on future test runs. No source, build, or
`.planning` phase-history content was otherwise touched.

**Suggested follow-up (not actioned):** Update `kettle-testkit/build.gradle.kts`'s
`kettle.dataObjectEvidence.dir` (and any sibling `*Evidence.dir` properties pointing at other archived v1.4
phase directories, if any) to the archived `.planning/milestones/v1.4-phases/...` path, or to a
non-phase-specific scratch directory, in a future housekeeping plan.
