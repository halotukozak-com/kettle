# Phase 72 — Deferred Items

Out-of-scope findings surfaced during this phase's own work, logged here rather than fixed (per this
project's own scope-boundary discipline: only issues directly caused by a phase's own changes get
fixed in that phase).

1. **`:kettle-runtime:compileTestScala` fails to compile `RuntimeTestSupport.DiscardingContinuation`
   against the real, resolved `kotlin.coroutines.Continuation` shape.**
   - **Symptom:** identical to Phase 70's own `deferred-items.md` item 1 and Phase 71's own
     re-confirmation: `value context of type kotlin.coroutines.CoroutineContext misses a target name
     annotation @targetName(getContext)`; `resumeWith(result: Object)` vs. the override's
     `resumeWith(result: kotlin.Result[Any])` parameter-type mismatch; three compile errors total, in
     `kettle-runtime/src/test/scala/dev/kettle/runtime/support/RuntimeTestSupport.scala`, byte-identical
     on both legs of this phase's own gate run (`evidence/72-06-gate-and-scope.txt`'s `## Failure
     triage` item 1).
   - **Re-confirmed, not re-investigated:** `kettle-runtime` is untouched by any Phase 72 commit
     (absent from the phase's own `SCOPE-MAIN-SRC-FILES: 1` frozen-boundary proof — the single
     `/src/main/` file this phase touches is `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`).
   - **Status:** Open, unassigned to any phase (same as Phase 70/71's own open status for this item).
     Not a KMP-02/KMP-03/KMP-06 blocker.

2. **`DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive
   match` and `RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract
   members` (both `kettle-testkit`) recurred, byte-identically, during this phase's own supplemental
   `:kettle-testkit:test` run.**
   - Re-confirmed, not re-investigated: symptom unchanged (`IncompatibleClassChangeError: class
     kettle.dataobj.Dot$ cannot implement sealed interface kettle.dataobj.Shape2`;
     `value kindLike of type String misses a target name annotation @targetName(getKindLike)`),
     exact same two test methods, same classes. See Phase 70's own `deferred-items.md` items 2/3 for
     full original detail; not duplicated here. Full reproduction: `evidence/72-06-gate-and-scope.txt`'s
     `## Supplemental runs` section.
   - **Status:** Open, unassigned to any phase. Not a KMP-02/KMP-03/KMP-06 blocker — neither failure
     mentions an `actual` declaration, a dotted facade, an alias name, or any real-library symbol this
     phase's own sweep targets.

3. **`SbtPluginSubstitutionTest`'s `scala3-sbt-bridge:3.9.0` resolution failure (Phase 71's own
   `deferred-items.md` item 1, `lts` leg only) did NOT recur this run.**
   - This phase's own `lts` leg ran `SbtPluginSubstitutionTest` to completion before being cancelled
     (once the `latest` leg failed on the pre-existing `kettle-runtime` compile error) and it PASSED
     clean. Consistent with Phase 71's own classification of that failure as a transient,
     load-dependent external artifact-resolution hiccup rather than a recurring defect — logged here
     only to close the loop on that open item, not because it recurred.
   - **Status:** Not reproduced this run; no action needed. `kettle-gradle-plugin`/`kettle-sbt-plugin`
     remain untouched by any Phase 72 commit regardless.

4. **The gate's own `check --rerun-tasks` (no `--continue`) again let the pre-existing
   `kettle-runtime:compileTestScala` compile failure blank out JUnit XML coverage for two entirely
   unrelated modules (`kettle-compiler-plugin`, `kettle-testkit`) on BOTH legs this run** — the same
   gate-tooling/task-ordering limitation Phase 71's own `deferred-items.md` item 3 already names.
   Worked around identically: direct supplemental `./gradlew :kettle-model:test
   :kettle-compiler-plugin:test` / `:kettle-testkit:test` invocations on the same commit, on the main
   checkout (not a gate worktree) — full detail in `evidence/72-06-gate-and-scope.txt`'s `## Supplemental
   runs` section. `kettle-coroutines-runtime:test` needed no separate supplemental invocation this
   time: the `lts` leg's own scheduler reached and completed it (4/4 `ExpectActualShapesTest` green)
   before being cancelled.
   - **Status:** Open, unassigned to any phase (same as Phase 71's own open status) — still worth a
     future phase considering whether the gate should pass `--continue`.

5. **A pre-existing compiler deprecation warning** (`'fun fromPath(path: File): SourceFile' is
   deprecated. This will not work reliably with KSP, use `new` instead.`) was observed in
   `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt` during the
   supplemental `:kettle-compiler-plugin:test` run.
   - **Confirmed out of Phase 72's scope:** this file is absent from the phase's own 21-commit file
     list (`evidence/72-06-gate-and-scope.txt`'s `## Scope proof`) — zero Phase 72 commit touches it.
     A compile-time deprecation notice only, zero behavioral effect, zero test failure caused.
   - **Status:** Open, unassigned to any phase. Not a blocker for any Phase 72 requirement.

**Why these are logged but not fixed here:** Phase 72's own scope is KMP-02/KMP-03/KMP-06's three
success-criteria sets (regression fixtures + real-library validation), not a general engine/gate-tooling
hardening pass. Items 1, 2, 4 and 5 are pre-existing or tooling conditions in modules/files this
phase's own commits never touch; fixing any of them here would violate the frozen-boundary discipline
this entire project's gate-evidence convention is built on. Full reproduction detail, triage, and the
both-legs gate run that found/re-confirmed these: `evidence/72-06-gate-and-scope.txt`.
