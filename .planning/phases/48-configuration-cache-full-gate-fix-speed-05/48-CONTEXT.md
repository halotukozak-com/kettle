# Phase 48: Configuration-Cache Full-Gate Fix (SPEED-05) - Context

**Gathered:** 2026-09-22
**Status:** Ready for planning

<domain>
## Phase Boundary

Close SPEED-05's remaining gap from Phase 45: Phase 45 fixed all 18 configuration-cache problems Gradle's
own report originally named, but the project's own real full blanket-gate run (both Scala legs,
`--configuration-cache`) surfaced a DIFFERENT, deeper, structural configuration-cache incompatibility in
`:kettle-gradle-plugin:test` — a `jvmArgumentProviders` field (`$kettleConsumerToolFiles`) that cannot
survive configuration-cache serialization because `kettleConsumerTool` resolves `dev.kettle:kettle-consumer`
by Maven coordinate from `build/kettle-test-repo`, which is only populated by
`:kettle-consumer:publishAllPublicationsToKettleTestRepoRepository` at execution time. Phase 45 reverted the
repo-wide persistent opt-in to flag-only after finding this broke every fresh checkout. This phase fixes the
root cause and re-establishes a genuinely durable, persistent configuration-cache opt-in. This is a
gap-closure phase created from the v1.6 milestone audit (`v1.6-MILESTONE-AUDIT.md`, status `tech_debt`),
not a fresh feature phase.

</domain>

<decisions>
### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure phase, matching Phase 44/45/46's
own treatment. Every ROADMAP success criterion is a technical, mechanically-verifiable outcome (a real fix,
a real zero-problem forced-execution check, a real persistent both-legs gate PASS, a real cache-reuse proof
on a second invocation). No user-facing behavior. The exact fix mechanism (configuration-time file
collection capture, a project dependency instead of a coordinate-based resolution, or another approach) is a
technical judgment call for research/planning, grounded in what actually works when measured — this phase
is NOT permitted to conclude "no fix is possible" without exhausting real, concrete candidates first, unlike
Phase 47's honest-negative-result allowance, because Phase 45's own summary already named a credible fix
direction (changing how `kettleConsumerTool` sources its classpath) rather than finding an architectural
dead end the way Phase 46 did for dotc Context reuse.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-gradle-plugin/build.gradle.kts:145-149` (approximate — confirm exact lines): `kettleConsumerTool`
  configuration resolves `dev.kettle:kettle-consumer:${project.version}` by Maven coordinate from
  `build/kettle-test-repo`, deliberately NOT a project dependency (per a comment there, load-bearing for
  `SbtToolClasspathIsolationProbeTest`/FC-1.2 — read it before changing anything, this isolation is
  intentional and must be preserved even while fixing the CC violation).
  `:kettle-consumer:publishAllPublicationsToKettleTestRepoRepository` fills that repo at execution time —
  this is the real root cause: an execution-time-only artifact being referenced from a task's cached input
  state.
  - Full real failure transcript: `.gate-worktrees/logs/{lts,latest}.log` (if still present — Phase 45 kept
    these worktrees for debugging) or `.planning/phases/45-.../evidence/45-04-blanket-gate.txt`'s attempt-1
    section: `Configuration cache state could not be cached: field $kettleConsumerToolFiles of
    Build_gradle$7$5 bean found in field jvmArgumentProviders ... Could not find
    dev.kettle:kettle-consumer:0.1.0-SNAPSHOT`.
  - Phase 45's own 45-04 executor tried and measured THREE candidate fixes fail: (A) `.incoming.files`
    instead of `files(...)` — fails against `ResolutionBackedFileCollection`; (B) a documented CC-friendly
    `CommandLineArgumentProvider` class with `@get:Classpath val classpath: FileCollection` — still fails
    against that class's own `classpath` field; (C) removing the `jvmArgumentProviders` entry entirely,
    leaving only `inputs.files(kettleConsumerTool)` — STILL fails, against `DefaultLegacyConfiguration`.
    **This means the configuration itself is unserializable however it's referenced from task state** — the
    real fix likely needs to change WHAT gets resolved (not how it's wrapped), e.g. deferring to a real file
    path list captured only after the publish task has run, or restructuring so the test task depends on
    the publish task's OUTPUT directory as a `DirectoryProperty`/`Provider<Directory>` rather than resolving
    a `Configuration` against a Maven coordinate at all.
- `evidence/45-03-cc-optin.txt` / `evidence/45-03-cc-problems.txt` document the original 18 problems and
  their fixes (a useful pattern reference: `files(...)` wrapping already worked for a `List<Configuration>`
  elsewhere in this same build file — that earlier, successful fix is NOT applicable here per (A) above,
  worth understanding why it worked there but not here).
- `gradle.properties` currently has configuration-cache OFF by default (flag-only,
  `GATE-CC-OPTIN-MODE: flag-only`) — this phase's SC3 requires turning it back on persistently, but only
  once genuinely earned.

### Established Patterns
- "Measured, not forced": SC3/SC4 require a REAL both-legs gate PASS with real cache reuse — do not persist
  the opt-in speculatively; only do so once a real forced-execution check proves zero problems repo-wide.
- The `kettle.*Evidence.dir` stale-directory regeneration hazard (archived phases 38/39/40/40.1) will very
  likely fire again during this phase's own full-gate runs — clean with `diff -rq` + targeted `rm -rf`,
  never `git clean -fd`, per the now-established protocol from Phases 45/46.
- Gradle's build cache can serve `FROM-CACHE` instead of really executing a task if the same config was
  already run recently (bit Phase 46's 46-02) — use `--rerun`/`--rerun-tasks` for any invocation meant to
  produce real, fresh evidence.

### Integration Points
- Independent of Phase 47 (different subsystem). Touches `kettle-gradle-plugin/build.gradle.kts` (and
  possibly `kettle-consumer/build.gradle.kts` if the fix requires exposing a different output) — verify no
  file overlap with Phase 47's `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend` build files before
  running concurrently; this session's convention has been to serialize execution regardless.
- Must preserve `SbtToolClasspathIsolationProbeTest`'s isolation guarantee (FC-1.2) — the fix must not
  accidentally turn `kettleConsumerTool` into a project dependency that would leak Kettle's own build
  classpath into the isolated classpath-resolution test this configuration exists to support.

</code_context>

<specifics>
## Specific Ideas

No specific requirements — open to standard approaches, grounded in the three already-measured-failing
candidates above (don't re-try A/B/C as originally shaped; a genuinely different approach is needed).

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope (infra/gap-closure phase, no discussion held).

</deferred>

---

*Phase: 48-configuration-cache-full-gate-fix-speed-05*
*Context gathered: 2026-09-22*
