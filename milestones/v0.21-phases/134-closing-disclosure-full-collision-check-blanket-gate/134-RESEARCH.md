# Phase 134: Closing -- Disclosure, Full Collision Check & Blanket Gate - Research

**Researched:** 2026-11-09
**Domain:** Milestone-closing phase for Thread A (COMMUNITY2 sweep): disclosure audit of `docs/FEATURE_PARITY.md`, an 8-library cross-sweep collision test in `kettle-testkit`, one blanket gate, zero-engine-fix proof, hand-edited bookkeeping. No new libraries, no engine code.
**Confidence:** HIGH on repo facts (all read from files/git in this session), MEDIUM on gate cost (never measured per test), LOW on exact full names of the 10 baseline failures (docs truncate them; must be captured from XML).

Read-only research: no Gradle was run, nothing was committed, no `gsd-tools` write subcommand was used.

<user_constraints>
## User Constraints (from CONTEXT.md)

No `134-CONTEXT.md` exists (discuss-phase skipped, repo precedent). Constraints come from ROADMAP.md Phase 134 + the Thread A scope override, REQUIREMENTS.md COMMUNITY2-10 and its Out-of-Scope row, and the orchestrator brief.

### Locked Decisions
- Phase 134 is **disclosure only**: no engine fix, Rule 1 / Rule 3 are overridden for Phases 132-134 (ROADMAP.md line 51). "Test-harness authoring (smoke-test code, Scala fixtures, probe wiring) is not an engine fix and stays in scope."
- Single Scala leg 3.9.0 (`kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0`, gradle.properties:18-19). ROADMAP wording "both Scala 3 matrix legs" must NOT be claimed. A Scala nightly leg is a separate, later phase: out of scope.
- The 10 pre-existing `:kettle-testkit:test` failures stay unfixed (fix deferred to the LAST project phase by user decision). The blanket gate treats them as known baseline and proves no NEW failure.
- Milestone v0.21 is NOT closed by this phase (Phases 136, 138-143 remain): no archival, no milestone tag.
- Hard process constraints: never run `gsd-tools` write subcommands (state advance-plan/update-progress/record-session/record-metric, roadmap update-plan-progress, phase complete, milestone complete, commit); hand-edit `.planning/` files; commit with `git add -- <paths>` + `git commit -- <explicit paths>`; trailer `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`; never `git add -A`/`.`; foreign dirty/staged files are off-limits.

### Claude's Discretion
- How to extend/replace the two wave collision tests (recommendation below).
- Whether to fix the vacuous gate in `KotlinxIoCoreRealLibraryConsumerProofTest` (recommendation below).
- Form and location of the ranked gap pool.
- Plan/wave decomposition.

### Deferred Ideas (OUT OF SCOPE)
- Any engine fix for any gap found (dedicated future fix milestone).
- Fixing the 10 pre-existing testkit failures.
- Scala nightly (3.9.1) matrix leg.
- Milestone v0.21 archival.
- Repo-wide repair of the vacuous `declarationNameOf(render())` pattern in the 8 older proof tests (Atomicfu, ExposedCore, KotlinLogging, KotlinxCollectionsImmutable, KotlinxHtml, KotlinxSerializationJson, KtorClientCore, SerializationCore): record it, do not sweep it.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| COMMUNITY2-10 | Every finding from COMMUNITY2-02..09 disclosed in `docs/FEATURE_PARITY.md` Known gaps; cross-library collision check across all this round's derived jars; before/after blanket gate shows zero engine `src/main` changes | Section "Disclosure Audit" (8 bullets already exist; a coverage matrix shows which library-wide refusal categories are still undisclosed), section "Collision Test Design" (new 8-library test), section "Blanket Gate Design" and "Zero-Engine-Fix Verification" (concrete commands) |
</phase_requirements>

## Summary

Phases 132 and 133 each already ran a 4-library collision test, a `:kettle-testkit:test` module gate, and added four `docs/FEATURE_PARITY.md` Known-gap bullets (commits `9d798c1d`, `aa35dcbe`). All eight COMMUNITY2 verdicts are single-leg (Scala 3.9.0): FULL PASS Ktor, MockK, clikt, Kotest, kotlinx-io; PARTIAL arrow-fx-coroutines, Okio, SQLDelight. Phase 134 is the v0.15 Phase 93 pattern re-applied: (1) disclosure re-confirmation, (2) one new all-eight collision test, (3) one reserved blanket gate with failure attribution, (4) a zero-engine-fix proof over the whole Thread A range, (5) hand-edited bookkeeping.

Four findings shape the plan beyond "copy Phase 93". First, the disclosure is NOT yet complete: the eight bullets cover each library's smoke-path gaps, but the per-library evidence files show library-wide refusal categories that no bullet mentions (Kotest: 48 primitive-vararg refusals, 9 member-name collisions, 5 default-argument collisions, 10 value-class refusals; Okio: 12 default-argument + 7 value-class + 2 sealed refusals; SQLDelight: 2 suspend-with-default, 1 sealed, 1 reified, an unresolved `kotlin/Throwable` supertype; kotlinx-io: 3 SEALED-01 entries), and the Ktor bullet cites "entries above (... suspend-with-default, vararg-not-last)" that do not exist as standalone entries. Second, the main working tree is heavily dirty with a foreign cleanup sweep (149 entries at research time) including `docs/FEATURE_PARITY.md`, `KotlinxIoCoreRealLibraryConsumerProofTest.kt`, `Wave1CollisionTest.kt`, `AllLibrariesCollisionTest.kt`, `ZipCollisionHelpers.kt` and `kettle-testkit/build.gradle.kts`; Phase 134 edits must be authored against HEAD in a clean worktree. Third, a phase-tag `--grep` cannot identify Thread A commits (six test commits, e.g. `48957528 test(testkit): derive and smoke-test ktor-server-core-jvm`, carry no `(13x-0N)` tag) and the range is interleaved with Thread B/C commits that DO touch `src/main`; the zero-engine-fix check must be path-keyed (verified command below). Fourth, naively unioning the two waves' sibling lists puts Ktor's plain `kotlinx-io-core-jvm-0.9.1` next to the derived `kotlinx-io-core-jvm-0.9.2` headline on one classpath; the new test must filter headline artifact keys out of the sibling union.

**Primary recommendation:** Three plans: 134-01 disclosure audit + FEATURE_PARITY completion + ranked gap pool (docs only); 134-02 new `Community2AllEightCollisionTest` (+ optional small `KotlinxIoCore` vacuous-gate fix) in `kettle-testkit` (tests only, no build-file change needed); 134-03 the one blanket gate (`./gradlew build --continue` once, in a clean detached worktree at the final HEAD), failure attribution against a frozen baseline, path-keyed zero-engine-fix proof, and hand-edited close.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Disclosure of gaps | Docs (`docs/FEATURE_PARITY.md`) | Planning evidence (`134-GATE-EVIDENCE.md`) | FEATURE_PARITY is the user-facing "Measured, not yet fixed" register; it states it is "not a planning document", so the ranked fix pool belongs in planning docs, not there |
| Ranked gap pool for next fix milestone | Planning (`134-GATE-EVIDENCE.md`, PROJECT.md Active) | Memory file (orchestrator) | Planning artifact that feeds `/gsd:new-milestone` scoping |
| 8-library collision check | Test harness (`kettle-testkit` src/test) | -- | Drives the real `DerivedJarAssembler` + `ConsumerJarOracle` + `ScalaOracle`; harness code, not engine |
| Blanket regression gate | Build tooling (Gradle, detached worktree) | Planning evidence | One `./gradlew build --continue`; verdict from log + JUnit XML |
| Zero-engine-fix proof | Git history inspection | Planning evidence | Path-keyed `git diff-tree` over the Thread A commit set |
| Requirement/roadmap/state bookkeeping | Planning docs, hand-edited | -- | gsd-tools write subcommands forbidden |

## Standard Stack

No new external packages are introduced. Everything below already exists in the repo.

### Core
| Component | Version | Purpose | Why Standard |
|-----------|---------|---------|--------------|
| JUnit Jupiter via `:kettle-testkit:test` | repo-pinned | Hosts every proof/collision test | All 132/133 tests and v0.15 `AllLibrariesCollisionTest` use it [VERIFIED: git show of Wave1CollisionTest.kt] |
| `dev.kettle.consumer.DerivedJarAssembler` | in-repo | Real production derivation of each headline jar | Same entry point every proof test uses |
| `ConsumerJarOracle.compileAgainst` / `ScalaOracle.invokeObjectMethod` | in-repo | `-Werror` Scala 3.9.0 compile + JVM run of the combined probe | Same as both wave collision tests |
| `classAndTastyEntries`, `packageFacadeDirectories` | `ZipCollisionHelpers.kt` (internal, same package) | Duplicate-entry / shared-`$package`-facade detection | Already shared; do not copy |

### Supporting
| Component | Purpose | When to Use |
|-----------|---------|-------------|
| `artifactKey` / `dedupeByHighestVersion` | Union sibling jars to highest version per artifact | Currently `private` and duplicated in 6 collision tests (Wave1, KotestOkio..., AllLibraries, JsonReflective, CoroutinesDatetime, CollectionsLoggingHtmlKoin). Phase 142 ("repo-wide helper deduplication") names `artifactKey`/`dedupeByHighestVersion` x4 in its scope, so a 7th private copy is avoidable debt: recommended is to put them as `internal` in a NEW tiny file used only by the new test and leave the six existing copies for Phase 142 (do not edit the foreign-dirty `ZipCollisionHelpers.kt`) |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| New 8-library test | Extend `Wave1CollisionTest` to add the wave-2 libraries | Rejected: it rewrites a green, verified test whose JUnit XML the verifier already matched, and it is dirty in the main tree (foreign reformat). A new file leaves both wave tests as independent regression guards |
| New 8-library test | Extend `AllLibrariesCollisionTest` (v0.15, 9 libraries) to 17 | Rejected: it is one of the 10 pre-existing failures (`[E018]` at base), so it cannot serve as a green guard |

**Installation:** none. **Version verification:** not applicable (no packages); library versions are those locked in Phase 131 and already resolved by the nine probes in `kettle-testkit/build.gradle.kts` (`ktorServerCoreProbe` ... `cliktProbe`, lines ~947-955 at HEAD).

## Package Legitimacy Audit

No external packages are installed or recommended by this phase. Table intentionally empty.

**Packages removed due to slopcheck [SLOP] verdict:** none (not run: nothing to check)
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```
 Phase 132/133 evidence (GATE-EVIDENCE, EVIDENCE-*.md, SUMMARYs, 8 FEATURE_PARITY bullets)
        |
        v
 [134-01 Disclosure audit] --coverage matrix--> FEATURE_PARITY.md edits (in worktree, from HEAD)
        |                                         + ranked gap pool -> 134-GATE-EVIDENCE.md
        |
 [134-02 Collision test]
   8 probe system properties (kettle.<lib>.files, kettle.ktorServerTestHostJvm.files,
   kettle.ktorGlueFixture.jar)  -- all already passed by kettle-testkit Test task
        |
        v
   DerivedJarAssembler.assemble x8 --> 8 derived jars
        |
        +--> classAndTastyEntries / packageFacadeDirectories  -> duplicates? shared facades?
        +--> (NEW) derived-vs-union-sibling duplicate .class check
        |
        v
   union siblings (artifactKey-dedupe, headline keys REMOVED) + ktorGlueFixture.jar
        + kettle-runtime jar + kotlin-stdlib-derived.jar
        |
        v
   ConsumerJarOracle.compileAgainst (-Werror, one combined Scala source, no "Toplevel definition")
        |
        v
   ScalaOracle.invokeObjectMethod -> COMBINED-E2E string (wave1 string "||" wave2 string)

 [134-03 Blanket gate]
   clean detached worktree @ final HEAD --> ./gradlew build --continue (once, ~50-60 min)
        --> per-module JUnit XML counts --> failure set F(HEAD)
   detached worktree @ phase-134 base --> rerun failing classes --> F(base)
        --> F(HEAD) subset-of F(base) with equal message prefix  => zero regression
   path-keyed Thread A commit set --> git diff-tree --> no */src/main/*, one *.gradle.kts (eb929de9)
        --> hand-edit REQUIREMENTS / ROADMAP / STATE / VALIDATION
```

### Recommended Project Structure
```
.planning/phases/134-closing-disclosure-full-collision-check-blanket-gate/
|-- 134-RESEARCH.md
|-- 134-01-PLAN.md  (disclosure audit, FEATURE_PARITY, gap pool; docs only)
|-- 134-02-PLAN.md  (collision test [+ optional KotlinxIo vacuous-gate fix])
|-- 134-03-PLAN.md  (blanket gate, zero-engine-fix, close)
|-- 134-GATE-EVIDENCE.md  (sections: Disclosure re-confirmation, Cross-library collision check,
|                          Blanket gate, Zero engine fix, Gap pool, PHASE134-GATE verdict)
`-- 134-VALIDATION.md
kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/
|-- Community2AllEightCollisionTest.kt   (new)
`-- CollisionClasspathHelpers.kt         (new, internal artifactKey/dedupeByHighestVersion; optional)
```

### Pattern 1: Phase 93 closing shape (model)
**What:** 93-01 = disclosure re-confirmation (content-search `grep -F`, not line anchors) + new all-library collision test + evidence sections; 93-02 = ONE `./gradlew build --continue`, per-module XML table, attribution table (every failing test reproduced on a disposable base worktree, error text compared), zero-engine-fix over the WHOLE milestone range with per-commit attribution, hand-closed bookkeeping, verdict line `PHASE93-GATE: PASS (...)`. [VERIFIED: 93-01-SUMMARY, 93-GATE-EVIDENCE.md under `.planning/milestones/v0.15-phases/93-*/`]
**When to use:** exactly this phase.
**Divergences required for v0.21:** (a) the range is interleaved with Thread B/C commits, so the zero-engine-fix check cannot be a plain `BASE..HEAD -- '*/src/main/*'` and cannot be a `--grep` on phase tags; (b) the main tree is dirty, so everything runs from worktrees; (c) baseline failures are 10 named testkit tests (plus whatever other modules show), not v0.15's 5 clusters.

### Pattern 2: Per-library gate-evidence row (template section 10)
Copy verbatim from 132/133 GATE-EVIDENCE; Phase 134 does not re-measure libraries. It only cites the eight `*-VERDICT:` lines (all single-leg).

### Anti-Patterns to Avoid
- **Claiming two-leg coverage.** Every verdict is 3.9.0 only. Use the 132/133 carry-forward wording.
- **`git log --grep='(13[1-4]-0'` as the Thread A filter.** Misses `eb929de9`, `48957528`, `d7eb3151`, `7970369e`, `4bdcf530`, `0f9651ce` (no phase tag). Use paths.
- **Raw `git diff BASE..HEAD -- '*/src/main/*'` as "zero engine fix".** Non-empty by construction (Thread B/C: `d4b527dd`, `5a4a64f2`, `093605c4`, `ddadee8d`, `c120fc42`, `0cc8d442` ... are foreign). The 132 and 133 verifiers both recorded this trap.
- **`git commit -- docs/FEATURE_PARITY.md` from the main tree while it carries foreign hunks.** `git commit -- <path>` (the `--only` form) commits the working-tree content of the path, including the foreign cleanup's reformat of table rows. See "Foreign dirty files" below.
- **Stashing/reverting foreign files to unblock a run.** Forbidden by skill `kettle-gradle-build-hygiene` and the brief; use detached worktrees.

## Disclosure Audit (success criterion 1)

### What already exists in `docs/FEATURE_PARITY.md` (committed text at `9d798c1d` / `aa35dcbe`) [VERIFIED: git show]
| Library | Verdict | Bullet (Known gaps section) | Covers |
|---------|---------|------------------------------|--------|
| Ktor | FULL | "Ktor's server routing DSL derives, but its reified and vararg-not-last overloads are refused..." | 0/34/69 counts and the 69-way split, extension props, routing round trip |
| MockK | FULL | "MockK's headline `mockk<T>()` and `mockkClass(...)` are not callable from Scala..." | reified, vararg-not-last, default-arg `verify`, JDK21 self-attach |
| clikt | FULL | "clikt's `by argument()` / `by option()` delegated-property DSL has no Scala spelling..." | non-defect; **count label says 3 `mapperUnsupported`, measured 8 entries across 3 declarations** (132-VERIFICATION F1) |
| arrow-fx-coroutines | PARTIAL | "arrow-fx-coroutines' `parZip` (every overload) is refused..." | SUSPEND-02, NonEmptyList (FUTURE-05), generic type aliases |
| Okio | PARTIAL | "Okio's primitive-`vararg` `ByteString.of(vararg data: Byte)` is refused..." | primitive vararg, `[size]` runtime-backing skip |
| SQLDelight | PARTIAL | two bullets: generic value class `QueryResult.Value<T>`; interface-stub direction (3 sub-gaps: `$init$` NoSuchMethodError for abstract `val`, interface vararg `notifyListeners`, vararg-not-last `addListener`/`removeListener`) | the three named gaps |
| Kotest | FULL | "kotest-assertions-core's reified matcher overloads are refused..." | reified only |
| kotlinx-io | FULL | none (verifier judged correct: no call-site gap) | -- |

### Coverage matrix: library-wide refusal categories from the evidence files that NO bullet names [VERIFIED: counts parsed from `133-EVIDENCE-*.md`; Phase 132 libraries are already count-complete in their bullets]
| Library | Category (tracked as) | Entries | At a call site? | In FEATURE_PARITY? |
|---------|----------------------|---------|-----------------|--------------------|
| Kotest | vararg with JVM-primitive element type (v1 limit) | 48 (32 `expected`, 16 `ts`) | no | NO |
| Kotest | member name collision with synthesized member (v1 limit; cross-file same erased signature, e.g. `Uint$package.between`) | 9 | no | NO |
| Kotest | default argument (FIDELITY-01) | 5 (+2 runtime-backing `skipped`: `ExponentialIntervalFn$.defaultMax` value-class mangled getter) | no | NO |
| Kotest | suspend + `@JvmInline value class` (SUSPEND-02) / `@JvmInline value class` (FUTURE-05) | 6 / 4 | no | NO |
| Kotest | type alias, applied generic type, vararg-not-last | 1 / 1 / 1 | no | NO |
| Okio | default argument (FIDELITY-01) | 12 | no | NO |
| Okio | `@JvmInline value class` (FUTURE-05) | 7 | no | NO |
| Okio | sealed hierarchy with unemittable child (SEALED-01) | 2 | no | NO |
| Okio | front-end: extension property 9, unresolved supertype classifier (`kotlin/Cloneable`, `kotlin/Comparable`) 3 | 14 | no | NO |
| SQLDelight | suspend with default (SUSPEND-02) 2, SEALED-01 1, reified 1; front-end unresolved `kotlin/Throwable` 1 | 11 + 1 | no (the 3 call-site skips are in the existing bullets) | NO |
| kotlinx-io | SEALED-01 (`Sink`, `Source`, `files.FileSystem`) | 3 | no | NO (no bullet at all) |
| kotlinx-io / Kotest / Okio / arrow-fx | front-end: annotation classes out of scope (kotlinx-io 4 classes, Kotest 1, Okio 1, arrow-fx 4) | 9 / 2 / 2 / (4) | no | NO |
| MockK | `mockk-dsl-jvm` measurement: 213 `mapperUnsupported`, 3 `skipped` (operator members `times`/`get`) | -- | no | only `internalMockk`/`internalVerify` named |
| Ktor | "Same family as the entries above (reified generics, suspend-with-default, vararg-not-last)" | -- | -- | **dangling cross-reference**: no standalone suspend-with-default or vararg-not-last entry exists in the doc |

**Prescriptive plan for 134-01:** (1) re-confirm each of the eight bullets by `grep -F` of a distinctive term (Phase 93 method, table `| # | Gap | grep term | found? |`); (2) add the missing material in place, as sentences appended to the owning library's bullet (Kotest, Okio, SQLDelight) plus ONE new short bullet for kotlinx-io (SEALED-01 x3, front-end annotation-class diagnostics; "no call-site gap; verdict FULL PASS"); (3) add two small family bullets so the Ktor/MockK cross-references resolve: "A suspend function with a default-valued parameter is refused (SUSPEND-02)" (Ktor 24, arrow-fx most of 44, SQLDelight 2, Kotest 6) and "A `vararg` that is not last, or whose element is a JVM primitive, is refused" (not-last: Ktor, MockK, SQLDelight, Kotest 1; primitive: Kotest 48, Okio 1); (4) correct the clikt count to "8 entries across 3 declarations"; (5) match the existing bullet style (bold lead sentence, backticked coordinates, `Measured, not yet fixed.`, trailing test path). Re-read `docs/` for the same symptoms per skill `kettle-gsd-phase-workflow` ("grep every docs page"); 132/133 found no other page needing change.

**Do NOT** put the ranked pool into FEATURE_PARITY.md: its header says "not a planning document".

### Open user decision surfaced (d)
132-05 and 133-05 ticked PARTIAL libraries `[x]` "Complete (measured PARTIAL)" in REQUIREMENTS (COMMUNITY2-05/07/08) and ROADMAP Phase 132/133 `[x]`, although 132-05-PLAN's own rule said "tick only if FULL PASS, otherwise leave `[ ]` and mark Partial" (132-VERIFICATION decision items D1/D2). Phase 134 must stay consistent with the shipped convention (tick `[x]`, traceability `Complete (PARTIAL)`), COMMUNITY2-10 is ticked only when its three pieces pass, and the plan should state the convention in one line and flag it to the user as unresolved rather than silently re-deciding. [ASSUMED] that the user is content with the shipped convention (A1).

## Gap Pool for the Next Fix Milestone (draft ranking data)

Method: count distinct v0.21 libraries blocked (8 swept) plus still-open v0.15/earlier libraries; "call-site" = blocks an entry point a smoke test actually needed. Entry counts are refused declarations, not libraries. v0.15's own pool was mostly closed by v0.16/v0.17 (PROJECT.md "Resolved in v0.16": all except the two permanent boundaries), so the still-open v0.15 side contributes mainly permanent boundaries and the extension-property refusal. [VERIFIED: PROJECT.md lines ~1396-1400; FEATURE_PARITY.md line 189]

| Rank | Gap (tracker) | v0.21 libs blocked | Earlier open libs | Total | Call-site blocker? | Source evidence |
|------|---------------|--------------------|-------------------|-------|--------------------|-----------------|
| -- | Reified type parameter (FUTURE-01) -- PERMANENT boundary, not a fix candidate | Ktor 25, Kotest 52, MockK (`mockk<T>`, `internalMockk`), SQLDelight 1 = 4 | jackson-module-kotlin 19, koin-core 7 | 6 | yes (MockK `mockk<T>`, Kotest `shouldBeInstanceOf<T>`) | 132-GATE, 133-EVIDENCE-kotest/sqldelight, FEATURE_PARITY |
| 1 | Extension property refused by metadata front-end ("has a receiver type") | Ktor 31, clikt 7, Okio 9, arrow-fx 1 = 4 (MockK's 56 front-end diagnostics unclassified: planner should classify) | ktor-client-core (FEATURE_PARITY:189) | 5 | no | 132-GATE-EVIDENCE, 133-EVIDENCE-okio |
| 2 (tie) | Default-argument omission collides with another overload (FIDELITY-01) | Ktor 7, MockK (`verify`/`internalVerify`), Kotest 5, Okio 12 = 4 | -- | 4 | no (MockK worked around) | 132-02-SUMMARY, 133-EVIDENCE-kotest/okio |
| 2 (tie) | `vararg` not last (v1 limit) | Ktor 6, MockK `mockkClass`, SQLDelight 4 (incl. `LogSqliteDriver`), Kotest 1 = 4 | -- | 4 | yes (SQLDelight `addListener`/`removeListener`, MockK `mockkClass`) | 133-EVIDENCE-sqldelight |
| 2 (tie) | `@JvmInline value class` family (FUTURE-05, incl. SUSPEND-02-compounding) | Kotest 4+6, Okio 7, SQLDelight 3, arrow-fx (`NonEmptyList`) = 4 | -- | 4 | yes (SQLDelight `QueryResult.Value`) | 133-EVIDENCE-*, 132-04-SUMMARY |
| 2 (tie) | Suspend function with default-valued parameter (SUSPEND-02) | Ktor 24, arrow-fx (most of 44, all 8 `parZip`), SQLDelight 2, Kotest (value-class variant 6) = 4 | -- | 4 | yes (arrow-fx `parZip`; reached via plain Java `ParZipKt`) | 132-04-SUMMARY, 133-EVIDENCE-sqldelight |
| 6 | Sealed hierarchy with unemittable child (SEALED-01) | kotlinx-io 3, Okio 2, SQLDelight 1 = 3 | exposed-core `ForUpdateOption` | 4 | no | 133-EVIDENCE-*, FEATURE_PARITY:342 |
| 7 | Unresolved supertype classifier on the classpath (`kotlin/Throwable`, `Cloneable`, `Comparable`) | Okio 3, Kotest 1, SQLDelight 1 = 3 | (v0.15 collections-immutable, since fixed) | 3 | no | 133-EVIDENCE-* |
| 7 | Type alias / generic type alias needing a type lambda | Ktor 3, arrow-fx 2, Kotest 1 = 3 | -- | 3 | no | 132-GATE, 132-04-SUMMARY |
| 9 | Primitive-element `vararg` (v1 limit) | Kotest 48, Okio 1 = 2 | -- | 2 | yes (Okio `ByteString.of`) | 133-EVIDENCE-okio/kotest |
| 9 | Generic `@JvmInline value class` box/unbox ABI (FUTURE-05 subset) | SQLDelight, arrow-fx = 2 | -- | 2 | yes | 133-EVIDENCE-sqldelight |
| 11 | Kotlin interface abstract `val` implemented from Scala -> `$init$` NoSuchMethodError | SQLDelight (`QueryResult`) | v0.14 "abstract-member defaults" pool | 1(+) | yes | 133-EVIDENCE-sqldelight |
| 11 | Interface `vararg` has no Seq-to-array runtime forwarder | SQLDelight (`notifyListeners`) | -- | 1 | yes | 133-EVIDENCE-sqldelight |
| 11 | Cross-file toplevel same-erased-signature collision ("member name collision") | Kotest 9 | -- | 1 | no | 133-EVIDENCE-kotest |
| 11 | Nested class / nested-class type reference; class-level applied f-bound (BOUNDS-02 residual, upstream-blocked scala/scala3#27176) | Ktor 2+1; Ktor 1 | exposed-core nested enums | 1-2 | no | 132-GATE |

Not engine gaps (do not rank): clikt `by` delegation has no Scala spelling; Okio `ByteString` `[size]` runtime-backing skip logs but reads correctly; MockK JDK21 self-attach prints a warning only; sibling version skew (coroutines 1.10.2 vs 1.11.0, kotlin-reflect 2.2.21 vs 2.3.21, kotlinx-io 0.9.1 vs 0.9.2) -- observed, not a collision.

Recommended recording: a `## Gap pool for the next fix milestone` section in `134-GATE-EVIDENCE.md` (this table, re-verified fresh by the executor), plus a one-paragraph Active-section note in `.planning/PROJECT.md`. The orchestrator should also create a memory file for the v0.21 pool (outside the repo; not done here). The ranking is a DRAFT: counts mix entries and libraries and the "earlier open libs" column is [ASSUMED] from FEATURE_PARITY text, not re-measured (A3).

## Collision Test Design (success criterion 2)

### How the two wave tests work [VERIFIED: git show HEAD of both files]
- Plain JUnit class (no base class), one `@Test` with `@Timeout(40, MINUTES)` and `@TempDir`.
- Jars come from Gradle system properties set once on the `kettle-testkit` Test task (`-Dkettle.<lib>.files=<resolvable-probe classpath>` for each probe; `build.gradle.kts` lines ~1342-1362 at HEAD): `kettle.ktorServerCoreJvm.files`, `kettle.ktorServerTestHostJvm.files`, `kettle.kotestAssertionsCoreJvm.files`, `kettle.mockkJvm.files`, `kettle.okioJvm.files`, `kettle.sqldelightRuntimeJvm.files`, `kettle.arrowFxCoroutinesJvm.files`, `kettle.kotlinxIoCoreJvm.files`, `kettle.cliktJvm.files`, and `kettle.ktorGlueFixture.jar`. All eight libraries are therefore reachable from one test class with NO build-file change.
- Headline jar chosen by exact filename: `ktor-server-core-jvm-3.6.1.jar`, `mockk-jvm-1.14.11.jar`, `clikt-mordant-jvm.jar`, `arrow-fx-coroutines-jvm-2.3.0.jar`, `kotest-assertions-core-jvm-6.2.6.jar`, `okio-jvm-3.18.2.jar`, `runtime-jvm-2.4.1.jar`, `kotlinx-io-core-jvm-0.9.2.jar`; the rest of each probe's file list are siblings (classpath only, never derived).
- Steps: `DerivedJarAssembler.assemble(plainJar, classpath=siblings, workRoot, outJar)` per library; duplicate-entry check (`classAndTastyEntries` across derived jars); shared-facade check (`packageFacadeDirectories`); union siblings via `dedupeByHighestVersion`; one combined Scala source compiled `-Werror` via `ConsumerJarOracle.compileAgainst`; assert success and absence of the literal `Toplevel definition`; run `Combined.run` via `ScalaOracle.invokeObjectMethod` and assert the exact concatenated string.
- Wave-1 extra runtime classpath: `kettle.ktorGlueFixture.jar`, the `kettle-runtime` jar (found via `FutureContinuation`'s code source) and the single `kotlin-stdlib-derived.jar` on `java.class.path` (needed by `Future.fromSuspend`). Wave-2 needs none of these.
- Printed contract lines: `WAVE1-DUPLICATE-ENTRIES: []`, `WAVE1-SHARED-FACADE-PACKAGES: []`, `WAVE1-COMBINED-E2E: ...`; stdout is in the JUnit XML `system-out`, not the Gradle console (default testLogging does not echo passing output).
- Expected strings: wave 1 `admin|hello, kettle||stubbed-value|verifyFailed=false|wrongCountFailed=true||kettle|hi|smoke||ExitCase$Completed$,Cancelled,Failure,Failure|Cancelled(exception=java.util.concurrent.CancellationException: c)|2,1,0`; wave 2 `alpha,alpha|5,hello|Hearts,Spades|65,true`.
- Cost: not recorded in any 132/133 artifact. Reference points: v0.15 `AllLibrariesCollisionTest` (9 derivations + 1 compile + 1 run) measured 22.7 s test body, 27-33 s per Gradle invocation, although its VALIDATION estimated 60-120 min (the estimate was pessimistic by two orders of magnitude); full `:kettle-testkit:test` took 19m51s (407 tests) and 10m45s (397 tests) in the 132/133 gates. Expect the new test to be minutes, not hours; the plan must record the measured time and leave `@Timeout(40, MINUTES)` alone unless exceeded.

### Recommendation (e)
Write ONE new class `Community2AllEightCollisionTest` in `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/`, flat (no base class), modelled on `AllLibrariesCollisionTest`. Reuse both waves' probe objects verbatim; they are all distinctly named (`KtorCombinedProbe`, `MockkCombinedProbe`, `Props`, `CliktSmokeCommand`, `CliktCombinedProbe`, `ArrowFxCombinedProbe`, `Suit`, `KotestCombinedProbe`, `OkioCombinedProbe`, `SqldelightCombinedProbe`, `KotlinxIoCombinedProbe`), so only the two `Combined` objects collide and become one. Use package `kettle.consumer.community2`. Expected value = wave-1 string + `"||"` + wave-2 string. Leave `Wave1CollisionTest` and `KotestOkioSqldelightKotlinxIoCollisionTest` untouched as per-wave guards.

Mandatory design points (measured hazards, not style):
1. **Remove headline artifact keys from the sibling union.** Ktor's probe resolves plain `kotlinx-io-core-jvm-0.9.1` as a sibling (132-GATE-EVIDENCE "kotlinx-io-core-jvm 0.9.1 here vs 0.9.2 in the other wave"), while kotlinx-io 0.9.2 is a derived HEADLINE in wave 2. `dedupeByHighestVersion(all siblings)` would keep 0.9.1 and put plain `kotlinx.io.*` classes on the classpath beside the derived jar's. Filter: `union.filterNot { artifactKey(it.fileName.toString()) in headlineKeys }`, where `headlineKeys = derived headline file names mapped through artifactKey`. Record the dropped jar in the printed `UNION-SIBLINGS` line. (`kotlinx-io-core-jvm` is the one overlap found; re-check by printing before filtering.)
2. **Add a derived-vs-sibling duplicate check** the wave tests lack: for each derived headline jar, `classAndTastyEntries(derived) intersect classAndTastyEntries(sibling)` over the union siblings must be empty (excluding `kotlin-stdlib-derived.jar`, which legitimately mirrors the plain stdlib). Print `COMMUNITY2-DERIVED-VS-SIBLING-DUPLICATES: []`. A non-empty result is a disclosure finding, not an engine fix.
3. **Run-time classpath = union of both waves' recipes:** `derivedJars + unionSiblings + [ktorGlueFixtureJar, kettleRuntimeJar, derivedStdlibJar]`, for both compile and run.
4. **Print before asserting** (red run must not destroy its evidence), same `COMMUNITY2-*` print lines as the wave tests: `DERIVED-JARS`, `DUPLICATE-ENTRIES`, `SHARED-FACADE-PACKAGES`, `UNION-SIBLINGS`, `COMBINED-E2E`.
5. **Keep Scala source multi-line.** The 9 pre-existing `[E018]` failures are embedded Scala collapsed to one line (`def run: String =     val ...`) by an IDE reformat. Copy the probe text with newlines intact, keep `//language=Scala` and `.trimIndent()`, and run `grep -n 'def run: String = ' <file>` on the finished file (a body on the same line is the E018 shape).
6. **Version skew is expected, not a finding:** `kotlinx-coroutines-test-jvm-1.10.2` (Kotest sibling) beside `kotlinx-coroutines-core-jvm-1.11.0` (highest wins). Neither wave called into it; if the combined run throws `NoSuchMethodError` in coroutines, classify as taxonomy-4 (transitive dependency), not a namespace collision.
7. Iteration is likely on the first run (new union of 8 siblings lists); budget one measurement run before the committed one, run in a clean worktree.

## Vacuous Gate in `KotlinxIoCoreRealLibraryConsumerProofTest` (f)

[VERIFIED: file read at HEAD + working tree, lines ~21, 85-112] `forbiddenDeclarations` holds slash-form member names (`kotlinx/io/Buffer.<init>`, `kotlinx/io/Utf8Kt.writeString`, ...). The test applies `declarationNameOf(it.render())` to `d.mapperUnsupported`. `UnsupportedFeature.render()` is `"$declarationKind $declarationName: $reason ..."` (UnsupportedFeature.kt:164), so the first space-delimited token is the declaration kind (`function`, `sealed`), never an FQN: that half of the check can never fail. The `d.skipped` half is only partly meaningful: runtime-backing skip text is member-qualified for member-level skips (`kettle: io/kotest/.../ExponentialIntervalFn$.defaultMax expected ...`) but class-qualified for whole-class skips (`kettle: okio/Buffer has ...`, which Okio's test gates per owner). The FULL PASS verdict presently rests on a hand-check of the three printed entries (133-GATE-EVIDENCE). The same pattern exists in 8 older proof tests (listed under Deferred); only kotlinx-io is a Phase 133 artifact.

**Recommendation: fix it in Phase 134, test-only, as a separate small task in 134-02 (after the collision test).** Rationale: it is harness authoring (in scope per the override), tiny, and it converts a manual-check FULL PASS into an automated one before the milestone's closing gate runs. Constraint: do it in a worktree from HEAD, because the main-tree copy has foreign uncommitted edits (10 changed lines) and Phase 143 will later rewrite the same assertions.

Concrete sketch (mirror Okio, which already did this and passes):
```kotlin
// mapperUnsupported entries carry Kettle's dotted declaration name; class-level SEALED-01 entries are
// named for the sealed type itself.
val mapperNames = d.mapperUnsupported.map { it.declarationName.toString() }
val forbiddenOwners = ["kotlinx.io.Buffer", "kotlinx.io.Utf8Kt"]
forbiddenOwners.forEach { owner ->
    assertTrue(
        mapperNames.none { it == owner || it.startsWith("$owner.") },
        "an unsupported entry names '$owner': $mapperNames",
    )
}
// positive control: the three measured SEALED-01 entries are still seen, so the check can fail
assertEquals(
    setOf("kotlinx.io.Sink", "kotlinx.io.Source", "kotlinx.io.files.FileSystem"),
    mapperNames.toSet(),
)
// skipped: gate per owner (skip text is class-qualified) AND per member
val forbiddenSkipOwners = ["kotlinx/io/Buffer", "kotlinx/io/Utf8Kt"]
forbiddenSkipOwners.forEach { owner ->
    assertTrue(d.skipped.none { declarationNameOf(it).let { n -> n == owner || n.startsWith("$owner.") } }, ...)
}
```
Delete the slash-form `fqn` loop for `mapperUnsupportedText`. Keep `mapperUnsupportedText` only for the print. The positive control's exact set is from `133-EVIDENCE-kotlinx-io.md` lines 76-79 (`sealed interface kotlinx.io.Sink`, `...Source`, `...files.FileSystem`). If the positive-control `assertEquals` seems too strict, the weaker form is `assertTrue(mapperNames.any { it == "kotlinx.io.Sink" })`. Verification: `./gradlew :kettle-testkit:test --tests '*KotlinxIoCoreRealLibraryConsumerProofTest' --rerun` must stay 4/4 green; also run once with a deliberately wrong owner (`kotlinx.io.Sink` as forbidden) in the worktree to prove the gate can fail, then revert that edit before committing.

If the user prefers no test edit in a closing phase, the fallback is record-only: add one line to `134-GATE-EVIDENCE.md` Carry-forward ("kotlinx-io FULL PASS rests on a manual check of 3 printed entries"). Surface this choice; default recommendation is FIX.

## Blanket Gate Design (success criterion 3)

### What 132/133 recorded as the baseline [VERIFIED: 132-GATE-EVIDENCE, 133-GATE-EVIDENCE]
Both closings ran `./gradlew :kettle-testkit:test --rerun --console=plain` in a detached worktree at master plus the new test file, got `BUILD FAILED`, and tabulated the SAME 10 failing tests (class > truncated display name):
1. `NativeScalaRuntimeShapeTest` > "a consumer of a native case class and enum reaches for exactly the frozen member set" (E018)
2. `NativeScalaRuntimeShapeTest` > "the native consumer executes and returns a real value" (E018)
3. `ActualTypeAliasConsumerProofTest` > "a real Scala 3 consumer compiles -Werror ..." (E018)
4. `MonomorphicActualTypeAliasConsumerProofTest` > "a real Scala 3 consumer names both monomorphic aliases ..." (E018)
5. `AllLibrariesCollisionTest` > "all nine derivable sweep libraries ..." (E018)
6. `CollectionsLoggingHtmlKoinCollisionTest` > "the four derived jars ..." (E018)
7. `CoroutinesDatetimeCollisionTest` > "the two wave-3 derived jars ..." (E018)
8. `JsonReflectiveLibrariesCollisionTest` > "the four derived jars ..." (E018)
9. `KotlinLoggingRealLibraryConsumerProofTest` > "setting KotlinLoggingConfiguration's derived var property ..." (**E045 Cyclic Error**; the only non-E018)
10. `KotlinxSerializationJsonRealLibraryConsumerProofTest` > "JsonObject's Map-style element access ..." (E018)
Method: each failure reproduced in a detached worktree at the phase's own base (`57ad9676` for 132, `ddadee8d` for 133), the nine classes re-run with `--rerun` (132: "20 tests completed, 10 failed"), failure messages compared by first 160 characters programmatically from JUnit XML. Totals at the gate: 132: 407 tests/1 skipped/10 failures; 133: 397/1/10. The table's test names are truncated ("..."), so **no artifact holds the full names**; the baseline file must be regenerated from XML.

Module-gate numbers from other modules are NOT in these two documents (they ran only `:kettle-testkit:test`). The latest all-module baselines on record are Phase 130's whole-milestone gate (v0.20): `kettle-runtime` 4 failures (`DoubleResumeWithTest`), `kettle-gradle-plugin` 22 (`DerivedJarCache.Companion`), `kettle-testkit` 1 SKIP; and Phase 141's note that `kettle-gradle-plugin`'s own `:test` plus `kettle-sbt-plugin`/`kettle-mill-plugin` compile checks are blocked identically on base and head by a pre-existing environment gap. [CITED: STATE.md history lines; unverified at current HEAD] These must be re-measured, not assumed (A2).

### Recommended gate (one blanket run, as reserved)
1. **Preflight (read-only, minutes):** `git status --short | wc -l` twice a few seconds apart (skill: launch only when counts match, and never build in the dirty main tree); `git worktree list` and `ps aux | grep -i "[G]radleDaemon"` (three daemons and seven scratch worktrees were live at research time; expect contention). Create the gate worktree: `git worktree add --detach <scratchpad>/p134-head <final-HEAD>` (HEAD must already contain 134-01 and 134-02 commits). Create the base worktree at the commit before Phase 134's first commit (`P134_BASE`, = HEAD at planning time `f28d087c` unless more commits land).
2. **Blanket run (once):** in `p134-head`, `./gradlew build --continue --console=plain` launched bare with `run_in_background: true` (no trailing `&`, no `| tee` that hides the exit code), logged to the scratchpad; decide only from `grep -n '^BUILD' LOG`. Budget 50-60 min (v0.15 gate 51m36s; skill "50 to 60 minutes"). No `-PscalaTestVersion` flag. Do not edit the tree while it runs.
3. **Counts:** per module from fresh `build/test-results/test/*.xml` (`tests/failures/errors/skipped`), plus a table of `BUILD` per module task. Confirm XML timestamps are fresh.
4. **Failure set:** extract `classname#name` of every failing `<testcase>` (a `python3 -I` script in the scratchpad, not in the worktree) into `F_head`.
5. **Baseline freeze (do this first, in 134-03 Task 1 or 134-01):** in `p134-base`, run the nine failing classes (`./gradlew :kettle-testkit:test --tests '*NativeScalaRuntimeShapeTest' --tests '*ActualTypeAliasConsumerProofTest' --tests '*MonomorphicActualTypeAliasConsumerProofTest' --tests '*AllLibrariesCollisionTest' --tests '*CollectionsLoggingHtmlKoinCollisionTest' --tests '*CoroutinesDatetimeCollisionTest' --tests '*JsonReflectiveLibrariesCollisionTest' --tests '*KotlinLoggingRealLibraryConsumerProofTest' --tests '*KotlinxSerializationJsonRealLibraryConsumerProofTest' --rerun --console=plain`, ~5m15s in 132) and write the exact `classname#name<TAB>first-160-chars-of-message` list as `F_base_testkit` (expected 10). Also reproduce, in the same base worktree, any failing test in other modules that appears in `F_head`.
6. **Verdict rule:** zero regression iff every element of `F_head` is in the base-reproduced set with an equal 160-char message prefix, AND `F_head` contains no test from a class that Thread A added (`*RealLibraryConsumerProofTest` for the eight libraries, the three collision tests). `BUILD FAILED` is expected and is not a regression (skill: "A red blanket gate does not block a tick when every success criterion passes and each failure reproduces on the pre-phase commit"). Any failure not reproducing on base is a new finding until attributed (skill: "a sixth cluster is a new finding until proven otherwise").
7. **Cleanup:** `git worktree remove --force <dir>` for both, confirm `git worktree list`, check for leftover daemons of YOUR runs only (never `--stop`, never kill the shared daemon).

Why "before/after" is satisfied this way: Thread A's diff contains no `src/main` change (proof below) and exactly one build-script change (`eb929de9`, `kettle-testkit/build.gradle.kts` +30: the `ktorGlueFixture` source set). It can therefore only alter results inside `kettle-testkit`; the gate shows no new failure anywhere. COMMUNITY2-10's wording ("before/after blanket gate shows zero engine src/main changes") is met by combining gate + the path-keyed proof. Optional stronger variant, not recommended by default (two extra ~10-20 min testkit runs): a counterfactual worktree at HEAD with the Thread A test files and `eb929de9` reverted, comparing per-testcase output with the HEAD run (identical apart from Thread A's added tests). Offer it to the user as an upgrade, surface only.

Skill reference caution: the v0.20 per-testcase two-tree diff (skill "For a phase-wide before/after proof") is the most rigorous pattern in the repo but it compares PHASE_BASE vs PHASE_HEAD of one phase's own diff; Thread A's base is 3 days and ~150 commits of other threads behind HEAD, so a base-vs-head per-testcase diff would drown in Thread B/C changes. Use the failure-set diff above.

## Zero-Engine-Fix Verification (success criterion 4) (h)

### Thread A commit range
- **First Thread A commit:** `bcb9f651` `docs(131): research COMMUNITY2 candidate lock & harness phase` (2026-11-07 09:57). Its parent is `a0b8c9b7` = `THREAD_A_BASE`. [VERIFIED: git log]
- The range `a0b8c9b7..HEAD` is 156 commits, interleaved with Thread B/C and unrelated commits (`d4b527dd`, `5a4a64f2`, `093605c4`, `ddadee8d`, `025f811e`, `c120fc42`, `2d1a2469`, `dbd77185`, `0cc8d442`, `30fd9008`, ...) that DO touch `*/src/main/*` and several `*.gradle.kts`. A raw diff is therefore non-empty and meaningless, and `--grep` on `(131-`..`(134-` misses six untagged Thread A test commits.
- **Thread A footprint (path-keyed):** `.planning/phases/13[1-4]-*`; the eight library proof tests (`KtorServerCore*`, `Mockk*`, `Clikt*`, `ArrowFxCoroutines*`, `KotestAssertions*`, `OkioReal*`, `Sqldelight*`, `KotlinxIoCore*`); `Wave1CollisionTest.kt`; `KotestOkio*`; the new `Community2AllEightCollisionTest.kt`/helper file; `kettle-testkit/src/ktorGlueFixture`; `docs/FEATURE_PARITY.md`.

### Verified command (run in this session, read-only; result: 58 commits, exactly one flagged build file)
```bash
cd <repo-or-worktree>
BASE=a0b8c9b7
PATHS=(".planning/phases/131-*" ".planning/phases/132-*" ".planning/phases/133-*" ".planning/phases/134-*"
  "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KtorServerCore*"
  "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Mockk*"
  "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Clikt*"
  "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowFxCoroutines*"
  "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotestAssertions*"
  "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkioReal*"
  "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Sqldelight*"
  "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxIoCore*"
  "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Wave1CollisionTest.kt"
  "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotestOkio*"
  "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Community2*"
  "kettle-testkit/src/ktorGlueFixture" "docs/FEATURE_PARITY.md")
git log --format=%h $BASE..HEAD -- "${PATHS[@]}" | wc -l          # 58 at research time
for s in $(git log --format=%h $BASE..HEAD -- "${PATHS[@]}"); do
  git diff-tree --no-commit-id --name-only -r $s \
    | grep -E '/src/main/|^buildSrc/|\.gradle\.kts$|^gradle' | sed "s/^/$s /"
done                                                                  # expected: only "eb929de9 kettle-testkit/build.gradle.kts"
```
Second pass (every file a Thread A commit touches is inside the allow-list; output must be empty except `eb929de9 OTHER kettle-testkit/build.gradle.kts`): pipe each commit's `diff-tree` names through `grep -vE '^\.planning/|consumer/(Ktor|Mockk|Clikt|ArrowFx|Kotest|Okio|Sqldelight|KotlinxIo|Wave1|Community2)|ktorGlue|FEATURE_PARITY'`. Result at research time: only `eb929de9 OTHER kettle-testkit/build.gradle.kts`. [VERIFIED: ran both passes]

### Definitions
- **Engine** = every `*/src/main/*` path in any module (kettle-model, -metadata-frontend, -mapper, -tasty-emitter, -consumer, -consumer-support, -compiler-plugin, -runtime, -coroutines-runtime, -gradle-plugin, -sbt/-mill plugin, -util) plus `buildSrc/`.
- **`kettle-testkit/src/main`** is harness (ConsumerJarOracle, ScalaOracle, ClassFileFacts) and not engine; report it separately and expect none in the Thread A set (the pass above shows none). Foreign dirt in the main tree includes new `kettle-testkit/src/main/.../ClassFactsAssertions.kt` and edits to `ClassFileFacts.kt`/`ScalaOracle.kt`: Phase 143 work, not Thread A.
- **Allowed build-file change:** `eb929de9` (`kettle-testkit/build.gradle.kts`, `ktorGlueFixture` source set + `KtorGlue.kt`), test-harness wiring. State it explicitly with the same justification 132 used. 133's `git log ... --grep='(133-0' -- '*.gradle.kts'` returned none.
- Also confirm per-commit scope for the Phase 134 commits themselves (they are inside the path set automatically).
- Run the check at the end of 134-03 so the 134 commits are in range, and from a clean worktree/HEAD (the check reads only committed history; the dirty main tree is irrelevant to it).

## Bookkeeping Close (g, i)

- Hand-edit only: `REQUIREMENTS.md` (COMMUNITY2-10 `[ ]` -> `[x]`, traceability row `| COMMUNITY2-10 | 134 | Pending |` -> `Complete`, footer date line 298), `ROADMAP.md` (line 554 Phase 134 `[ ]` -> `[x]`; the `**Plans**: TBD` line under `### Phase 134` -> `N plans` plus ticked plan bullets; Progress row line 1079 `0/? | Not started` -> `N/N | Complete | <date>`; success-criteria correction notes for "both Scala 3 matrix legs" in the style Phase 129 used), `STATE.md`, `134-VALIDATION.md` (`status: complete`, `nyquist_compliant: true`, `wave_0_complete: true`).
- **STATE.md:** `## Current Position` is at about line 3779 and the frontmatter `status:` is on line 6 (the file is ~5,600 lines; `stopped_at:` at ~3349). Replace the existing bold Phase 132 paragraph and its NEXT STEP in `## Current Position` with a short Phase 134 paragraph (phase, plan count, requirement ID, gate verdict, pointers to GATE-EVIDENCE/VERIFICATION/SUMMARYs, NEXT STEP). Do NOT add a "Previously:" link (132-05 set this precedent: replaced the stacked chain; 8,670 -> 5,613 lines). Edit also the frontmatter `status:` first paragraph only, as 132-05 did. Do not attempt to fix the unparseable YAML (`milestone_name` contains an unquoted `: ` at line 5; pre-existing, F4 in 132-VERIFICATION) and make no step depend on parsing it.
- Do NOT: archive v0.21, create a tag, touch Threads B/C rows, edit `PROJECT.md` beyond one dated gap-pool note, or run `phase complete`/`milestone complete`.
- COMMUNITY2-10 tick rule: all three pieces must hold (disclosure matrix clean, `COLLISION-CHECK: ZERO COLLISION` for 8 libraries, blanket gate zero regression + path-keyed zero-engine-fix). If the collision test finds a real collision, disclose it, the requirement still ticks (the check ran and reported), and nothing is fixed.
- Skill `kettle-gsd-phase-workflow` rules apply: only the closing plan ticks the multi-plan requirement; keep closure prose short; never hand-write `Self-Check: PASSED` before running the checks; launch the async `gsd-verifier` after the closing commit.

## Foreign Dirty Files (risk for execution) [VERIFIED: `git status --short` at research time, 149 entries]
Modified and untracked in the main tree and overlapping Phase 134's authoring surface: `docs/FEATURE_PARITY.md` (48 insertions/104 deletions: whitespace/row reformat of existing tables), `kettle-testkit/build.gradle.kts` (+7), `KotlinxIoCoreRealLibraryConsumerProofTest.kt` (+9/-3), `Wave1CollisionTest.kt` (`toPath()` rewrite), `AllLibrariesCollisionTest.kt`, `ZipCollisionHelpers.kt`, about 50 more testkit test files, new untracked `kettle-testkit/src/main/.../ClassFactsAssertions.kt` and `ClassFactsAssertionsTest.kt`, `.planning/phases/142-*/142-near-duplicate-scan.py`. Phase 143 (25 plans, 143-05 = `kettle-testkit` Kotest matchers) and Phase 140 will rewrite the same test files; ordering matters.

Rules for the plan:
1. Author every file edit in a detached worktree from `git rev-parse HEAD`, never in the dirty main tree; run all Gradle there.
2. To land commits on master without capturing foreign hunks: for files with NO main-tree dirt (new `Community2*` test, `.planning/phases/134-*`, REQUIREMENTS/ROADMAP/STATE/VALIDATION if clean at that moment) `git add -- <path>` + `git commit -- <path>` works. For `docs/FEATURE_PARITY.md` and `KotlinxIoCoreRealLibraryConsumerProofTest.kt`, which are dirty, `git commit -- <path>` would sweep the foreign content in. Use `git diff HEAD -- <path>` from the worktree to build a patch, `git apply --cached <patch>` in the main repo (index only; confirm `git diff --cached --stat` lists exactly the intended hunks and nothing else is staged), then plain `git commit -m ...` (no pathspec, no `--amend`). If a patch does not apply because the foreign sweep already committed or changed those lines, stop and ask rather than forcing. Alternative with the same effect: wait for the cleanup sweep to commit or land before Wave 2 of Phase 134.
3. Confirm before each commit that `git diff --cached --name-only` equals the intended list (skill: gsd-tools commit `--files` is not scoped; do not use it).
4. `.claude/` is gitignored; skill edits are not committable (skill `kettle-gsd-phase-workflow`).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Duplicate class/tasty entry detection | A new zip walker | `classAndTastyEntries` (ZipCollisionHelpers.kt) | Shared, internal, identical to every wave test |
| `$package` facade collision detection | A TASTY parser | `packageFacadeDirectories` | Same |
| Combined compile/run | A custom scalac invocation | `ConsumerJarOracle.compileAgainst`, `ScalaOracle.invokeObjectMethod` | Same `-Werror` flags as every proof |
| Extracting failures from a gate | Parsing console output | JUnit XML `build/test-results/test/TEST-*.xml` | Console does not echo passing output; XML is authoritative (skill: "Confirm counts from the JUnit XML") |
| Zero-engine-fix | Phase-tag grep or raw `BASE..HEAD` diff | Path-keyed `git log -- <paths>` + `git diff-tree` | See Anti-Patterns |
| STATE/ROADMAP/REQUIREMENTS updates | `gsd-tools` write subcommands | Hand edits | Forbidden by the brief |

**Key insight:** every mechanism needed here already exists and was exercised by 132/133/93; the risk is in the two classpath/range subtleties (headline-key filter, path-keyed range), not in missing tooling.

## Common Pitfalls

### Pitfall 1: Dangling disclosure cross-references
**What goes wrong:** Ktor/MockK/Kotest bullets say "same family as the entries above (suspend-with-default, vararg-not-last)", but no such standalone entries exist, so the register looks complete and is not.
**How to avoid:** the coverage matrix above; add the two family bullets.
**Warning signs:** `grep -n "entries above" docs/FEATURE_PARITY.md` and checking each cited family exists as its own bold lead sentence.

### Pitfall 2: Duplicate classes between a derived headline and a plain sibling
**What goes wrong:** union of siblings keeps Ktor's `kotlinx-io-core-jvm-0.9.1` beside the derived 0.9.2 headline; compile/run may bind to either, giving false pass or false fail.
**How to avoid:** design point 1-2 above.
**Warning signs:** `UNION-SIBLINGS` print containing `kotlinx-io-core-jvm-0.9.1.jar`.

### Pitfall 3: Counting the blanket-gate failures as Phase 134 regressions (or hiding new ones as "pre-existing")
**What goes wrong:** 10 known failures make `BUILD FAILED` the normal outcome; a new failure can hide among them, or a pre-existing-label can be applied without reproduction.
**How to avoid:** frozen `F_base` list with 160-char message prefixes, reproduce every other failure on `p134-base`, cite the 132/133 table only for the names, never as proof (skill: "an unverified claim").
**Warning signs:** a failure in `kettle-runtime`, `kettle-gradle-plugin`, sbt/mill modules that the 132/133 docs never mention (expected; these modules were not in those gates).

### Pitfall 4: Environment-gated modules
**What goes wrong:** Phase 141's gate found `kettle-gradle-plugin :test` and sbt/mill checks blocked identically on both trees (missing `kettle-util` dependency fixed only in the live tree, global-vs-pinned mill version). A clean-worktree blanket run may show whole-module failures unrelated to Thread A.
**How to avoid:** treat as "blocked identically on base", prove with the base worktree, name it; do not let it block the tick (skill rule). A cheap preflight (`:kettle-gradle-plugin:compileTestKotlin` in the head worktree) tells early. [ASSUMED] that it is still blocked at current HEAD (A2).

### Pitfall 5: A stale or moving gate
**What goes wrong:** 50-60 min run on a tree that moves, or parallel agents' Gradle runs contend (three daemons live at research time).
**How to avoid:** clean detached worktree (committed state only), launch only after two equal `git status --short | wc -l` reads, never edit the gate tree, run the long gate once.

### Pitfall 6: Wildcard `--tests` on a brand-new class
**What goes wrong:** Phase 93 saw `No tests found for given includes` once for `--tests "*NewClass*"` right after the class first compiled.
**How to avoid:** use the fully qualified class name for the first run: `--tests 'dev.kettle.testkit.consumer.Community2AllEightCollisionTest'`; a rerun with the wildcard worked afterwards.

### Pitfall 7: Editing a foreign-dirty file via `git commit -- path`
See "Foreign Dirty Files".

### Pitfall 8: Prose-vs-XML count drift
132/133 verifiers found assertion counts vs test-method counts (Kotest "6/6" vs 5 tests, Okio `8/6` order), and the clikt `3` vs `8` label. The 134 evidence should always cite JUnit XML test counts for test classes and say "entries" vs "declarations" for refusals.

## Code Examples

### Extract failing test IDs from JUnit XML (for `F_head` / `F_base`)
```python
# Source: this research (pattern); run with `python3 -I script.py <results-dir>`; keep the script in the scratchpad, not the worktree
import sys, glob, xml.etree.ElementTree as ET
for f in sorted(glob.glob(sys.argv[1] + "/**/TEST-*.xml", recursive=True)):
    for tc in ET.parse(f).getroot().iter("testcase"):
        bad = tc.find("failure") if tc.find("failure") is not None else tc.find("error")
        if bad is not None:
            print(f"{tc.get('classname')}#{tc.get('name')}\t{(bad.get('message') or '')[:160]}")
```

### Combined expected value for the 8-library test
```kotlin
// Source: composed from Wave1CollisionTest and KotestOkioSqldelightKotlinxIoCollisionTest (HEAD)
assertEquals(
    "admin|hello, kettle||stubbed-value|verifyFailed=false|wrongCountFailed=true||kettle|hi|smoke||" +
        $$"ExitCase$Completed$,Cancelled,Failure,Failure|" +
        "Cancelled(exception=java.util.concurrent.CancellationException: c)|2,1,0" +
        "||alpha,alpha|5,hello|Hearts,Spades|65,true",
    value,
)
```

### Headline-key filter
```kotlin
val headlineKeys = derivedHeadlineJars.map { artifactKey(it.fileName.toString()) }.toSet()
val unionSiblings = dedupeByHighestVersion(allSiblings)
    .filterNot { artifactKey(it.fileName.toString()) in headlineKeys }
```
(`derivedHeadlineJars` = the plain headline file names, not the `-derived.jar` outputs.)

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Per-wave 4-library collision tests only | One test across all swept libraries of a milestone round | v0.15 Phase 93 pattern | Wave tests cannot see cross-wave collisions |
| Phase-tag `--grep` for "zero engine fix" | Whole-range unfiltered diff with per-commit attribution (Phase 93) | v0.15 | Needed because tag filters start after earlier fixes |
| v0.21: interleaved threads | Path-keyed commit set | this research | Whole-range raw diff is polluted by Threads B/C |
| Gate in the shared main tree | Detached worktree per gate | v0.16+ (skill `kettle-gradle-build-hygiene`) | Build-dir races and dirty-tree failures |

**Deprecated/outdated:** the roadmap phrase "both Scala 3 matrix legs" (Phase 132/133/134 wording): the repo has one leg today.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | The user accepts the shipped convention of ticking PARTIAL libraries `[x]` "Complete (measured PARTIAL)" (open decision d) | Disclosure Audit / Bookkeeping | If the user wants PARTIAL left open, REQUIREMENTS rows 05/07/08 and ROADMAP 132/133 ticks need reversing |
| A2 | kettle-runtime (4), kettle-gradle-plugin (22) and sbt/mill gating failures from Phases 130/141 still hold at current HEAD | Blanket Gate | Different baseline; must be re-measured on the base worktree, no tick on assumption |
| A3 | "Earlier open libs" column of the gap pool (ktor-client-core ext-prop, exposed-core sealed/nested, jackson/koin reified) is taken from FEATURE_PARITY text, not re-measured | Gap Pool | Ranking totals off by one or two; ranking order of the 4-way tie could shift |
| A4 | Per-test cost of the new 8-library test is minutes (v0.15 analog 22.7 s) | Collision Test | Could exceed the 40-minute `@Timeout`; measure |
| A5 | `kotlinx-io-core-jvm-0.9.1` really is in the union (Ktor sibling) | Collision Test | If absent, the headline-key filter is harmless but the finding is moot; print before filtering |
| A6 | MockK's 56 front-end diagnostics include extension properties | Gap Pool | Ext-prop count of libraries could be 4 not 5 in v0.21 terms; classify from the printed list |

## Open Questions (RESOLVED)

1. **Fix the kotlinx-io vacuous gate now or record only?**
   - Known: harmless to the verdict (hand-checked), 7 older tests share the pattern, main-tree copy is foreign-dirty, Phase 143 will rewrite assertions.
   - Recommendation: fix (small, test-only, positive control); fall back to record-only if the user wants no test edits in a closing phase.
   - RESOLVED: fix the vacuous gate in 134-02 Task 2 (D-06); the 8 older tests are recorded, not swept.
2. **PARTIAL tick convention (d).** Keep shipped convention; surface to user once in the SUMMARY.
   - RESOLVED: keep `[x]` "Complete (measured PARTIAL)"; surfaced as an open user decision in 134-03/134-04 (D-07).
3. **Where does the user want the ranked pool kept?** Recommendation: `134-GATE-EVIDENCE.md` + PROJECT.md Active note; orchestrator adds a memory entry.
   - RESOLVED: pool in 134-GATE-EVIDENCE.md + PROJECT.md note, not FEATURE_PARITY.md (D-04).
4. **Blanket-gate scope.** Recommended: whole-repo `./gradlew build --continue` once (as reserved, as 93). If the user wants a cheaper gate, the Thread A footprint only needs `:kettle-testkit:test`, but the roadmap's "blanket" wording and the phase title say whole repo.
   - RESOLVED: whole-repo `./gradlew build --continue` once, in 134-03 (D-02).
5. **When does the foreign cleanup sweep land?** Determines whether FEATURE_PARITY.md/KotlinxIo edits need the index-only commit technique.
   - RESOLVED: use the `git apply --cached` index-only technique regardless (D-09).

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK | Gradle, tests | yes | OpenJDK 21.0.10 | -- |
| Gradle wrapper | all gates | yes (repo `./gradlew`, 9.x pinned) | not probed (no Gradle run allowed) | -- |
| git worktrees | isolated gate runs | yes | 7 scratch worktrees from other agents exist in the scratchpad | create new dirs with unique names |
| Maven Central / Gradle cache for the nine probes | `kettle-testkit` test task configuration | assumed cached from 132/133 runs | -- | first resolution needs network; 429 mitigation from Phase 131 (combined invocation + concurrency group) |
| Idle Gradle capacity | 50-60 min blanket gate | partially: 3 daemons live at research time | -- | wait, or run in own worktree and accept contention |
| python3 | XML extraction script | assumed (not probed) | -- | `xmllint`/grep |

**Missing dependencies with no fallback:** none identified.
**Missing dependencies with fallback:** none identified.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter (JUnit 5) driven by Gradle, `kettle-testkit` module; blanket gate uses the whole repo's mixed JUnit/ScalaTest suites |
| Config file | `kettle-testkit/build.gradle.kts` (probe configurations + `tasks.test` system properties); `gradle.properties` (single Scala leg 3.9.0) |
| Quick run command | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Community2AllEightCollisionTest' --rerun --console=plain` (in a detached worktree) |
| Full suite command | `./gradlew build --continue --console=plain` (the ONE reserved blanket gate; run once, in 134-03) |

`workflow.nyquist_validation` is `true` in `.planning/config.json`.

### Phase Requirements -> Test Map
| Req ID / SC | Behavior | Test Type | Automated Command | File Exists? |
|-------------|----------|-----------|-------------------|--------------|
| COMMUNITY2-10 / SC1 | Every Phase 132/133 outcome has a Known-gap row | grep audit | `for t in 'Ktor.s server routing' 'MockK.s headline' 'clikt.s .by argument' 'arrow-fx-coroutines. .parZip' 'Okio.s primitive' 'SQLDelight.s generic' 'A Scala class cannot yet usefully implement SQLDelight' 'kotest-assertions-core.s reified' ; do grep -cE "$t" docs/FEATURE_PARITY.md; done` (each >= 1) plus new-category terms (`primitive-element`, `SEALED-01` near kotlinx-io, `SUSPEND-02`) | docs edit: Wave 1 |
| COMMUNITY2-10 / SC1 | No dangling "entries above" family reference | grep | the cited family names each appear as a bold lead sentence | Wave 1 |
| COMMUNITY2-10 / SC2 | All 8 derived jars together: zero duplicate entries, zero shared facade package, derived-vs-sibling duplicates empty, `-Werror` compile without `Toplevel definition`, exact E2E string | integration (JUnit) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Community2AllEightCollisionTest' --rerun --console=plain`; then read `COMMUNITY2-*` lines from `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.Community2AllEightCollisionTest.xml` | NO, Wave 0 (new) |
| (f) | kotlinx-io mapperUnsupported gate is non-vacuous and still FULL PASS | unit/integration | `./gradlew :kettle-testkit:test --tests '*KotlinxIoCoreRealLibraryConsumerProofTest' --rerun` (4/4 green) + one temporary negative control | exists |
| COMMUNITY2-10 / SC3 | Blanket gate: failure set subset of baseline | gate | `./gradlew build --continue` in `p134-head`; extract `F_head`; diff vs `F_base` | NO, Wave 0 (baseline file) |
| COMMUNITY2-10 / SC4 | Zero engine change in Thread A commits | git | the two-pass command in "Zero-Engine-Fix Verification" | n/a |
| Regression guard | Wave tests still green | integration | `./gradlew :kettle-testkit:test --tests '*Wave1CollisionTest' --tests '*KotestOkioSqldelightKotlinxIoCollisionTest' --rerun` | exists |

### Sampling Rate
- **Per task commit:** the task's own targeted command (grep audit for docs tasks; the single-class Gradle run for test tasks); check `git diff --cached --name-only` equals the intended list.
- **Per wave merge:** Wave 1 (134-01 docs, 134-02 tests) independent, validated separately; Wave 2 (134-03) starts only after 134-02's test is green and committed.
- **Phase gate:** `PHASE134-GATE:` line in `134-GATE-EVIDENCE.md` reads PASS with all five sections present (Disclosure, Collision, Blanket, Zero engine fix, Gap pool); then async `gsd-verifier` with fresh runs in its own worktree.
- Max feedback latency: the 50-60 min blanket gate; everything else under about 25 minutes.

### Wave 0 Gaps
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Community2AllEightCollisionTest.kt` -- covers COMMUNITY2-10 SC2
- [ ] (optional) `CollisionClasspathHelpers.kt` -- internal `artifactKey`/`dedupeByHighestVersion`
- [ ] Frozen baseline list `F_base` (full `classname#name` + 160-char message prefix for the 10 failures; held in `134-GATE-EVIDENCE.md`) -- covers SC3
- [ ] `134-VALIDATION.md` -- nyquist contract (create at planning, finalize at close)
- [ ] No framework install needed.

## Security Domain

`security_enforcement` is not set in config (treated as enabled), but this phase writes Markdown, test code and git history only.

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | -- |
| V3 Session Management | no | -- |
| V4 Access Control | no | -- |
| V5 Input Validation | no (test code consumes pinned, Gradle-resolved jars) | -- |
| V6 Cryptography | no | -- |

### Known Threat Patterns
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Supply chain: new dependency | Tampering | None introduced; all eight libraries and probes were locked and legitimacy-checked in Phase 131 |
| Accidentally committing foreign working-tree edits | Tampering (repo integrity) | Worktree authoring, explicit paths, `git diff --cached --name-only` check, index-only patch application for dirty files |
| Test downloads from Maven Central | Information disclosure (none) | Existing probes only; no project-identifying data sent externally by this phase |

## Sources

### Primary (HIGH confidence) -- files and git read in this session
- `.planning/ROADMAP.md` (Phase 132/133/134 sections, scope override line 51, Progress table), `.planning/REQUIREMENTS.md` (COMMUNITY2-02..10, Out-of-Scope row, traceability), `.planning/STATE.md` (top, `## Current Position`)
- `.planning/phases/132-*/` (132-GATE-EVIDENCE, 132-VERIFICATION, 132-0[1-5]-SUMMARY, 132-05-PLAN), `.planning/phases/133-*/` (133-GATE-EVIDENCE, 133-VERIFICATION, 133-EVIDENCE-{kotest-assertions-core,okio,sqldelight-runtime,kotlinx-io}.md, 133-05-PLAN)
- `.planning/milestones/v0.15-phases/93-*/` (93-01-SUMMARY, 93-GATE-EVIDENCE, 93-VALIDATION, 93-02-PLAN tasks)
- `git show HEAD:` of `Wave1CollisionTest.kt`, `KotestOkioSqldelightKotlinxIoCollisionTest.kt`, `ZipCollisionHelpers.kt`, `kettle-testkit/build.gradle.kts` (probe/property lines); working-tree `KotlinxIoCoreRealLibraryConsumerProofTest.kt`, `OkioRealLibraryConsumerProofTest.kt`; `kettle-model/.../UnsupportedFeature.kt` (`render()` at line 164, `UnsupportedConstruct` tracker IDs)
- `git show 9d798c1d` / `aa35dcbe` (FEATURE_PARITY hunks), `git log` of Thread A commits and path-keyed read-only verification runs
- Project skills: `kettle-gradle-build-hygiene`, `kettle-gsd-phase-workflow` (blanket gate, attribution, worktree, STATE rules)

### Secondary (MEDIUM confidence)
- `.planning/PROJECT.md` Active/Resolved text for the v0.15 pool status; memory files `project_kettle_v2_6_community_build_gap_candidates.md`, `project_kettle_v2_5_fidelity_gap_candidates.md`

### Tertiary (LOW confidence)
- Phase 130/141 baseline numbers for other modules (cited from STATE.md prose, not re-measured)

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH -- nothing new; every component read from source
- Architecture / collision test design: HIGH for recipe and hazards, MEDIUM for runtime behavior of the combined 8-library classpath (never executed)
- Disclosure coverage matrix: HIGH (counts parsed from committed evidence files)
- Gap ranking: MEDIUM (draft; v0.15-side columns assumed)
- Blanket gate cost and other-module baselines: LOW-MEDIUM
- Pitfalls: HIGH (each from a recorded 132/133/93 incident)

**Research date:** 2026-11-09
**Valid until:** about 2026-11-16 (the main tree is changing fast: Threads B/C and the Phase 142/143 sweep are live; re-run `git status --short`, `git log --oneline -5` and the path-keyed commit count at planning time)
