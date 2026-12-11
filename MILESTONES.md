# Milestones

## v0.28 Publishing CI (Shipped: 2026-12-11)

**Phases completed:** 4 phases (195-198), 8 plans with a SUMMARY (198-01 and 198-02 superseded). Audit: tech_debt, no blockers
(`milestones/v0.28-MILESTONE-AUDIT.md`). Timeline: 2026-11-14 → 2026-12-11.

**Delivered:** A release version derived from a `v*` tag by a tested script and a publication checker for the artifact set
(main, sources and javadoc jars, POM, module metadata); signing from an in-memory key and inert Central and plugin-portal
targets; a workflow safety checker, a pull-request publish dry run and a tag-gated `release.yml` (gate job, then an
approval-protected publish job, then a GitHub release). The real `v1.0.0-RC1` and `v1.0.0-RC2` publications proved the path:
Maven Central lists both, and the Gradle plugin portal lists `1.0.0-RC2` of both plugin ids after Gradle's approval.

**Accepted deviations (user):** the staged rehearsal and the release runbook were replaced by the real RC1 and RC2
publications (2026-12-11), so PUBLISH-04 was reworded; no `docs/contributing/release.md` exists.

**Known debt:** the 197 `release.yml` wording deviation is still `pending owner`; two RC1 workflow runs failed at the Central
upload step although RC1 is on Central (cause not read); `docs/contributing/publishing.md` sufficiency for `v1.0.0` not
audited; the `v1.0.0` tag is not pushed; no milestone tag was created because any `v*` tag starts the release workflow.
Archive in `milestones/v0.28-ROADMAP.md` and `milestones/v0.28-REQUIREMENTS.md`.

## v0.24 Public-Ready Documentation & Repository (Shipped: 2026-11-22)

**Phases completed:** 9 phases (145, 148, 165, 166, 168, 169, 170, 226, 237), all plans with a SUMMARY. Audit: tech_debt, no blockers
(`v0.24-MILESTONE-AUDIT.md`). Main run 45051933265 on 4c4fa4516 green.

**Delivered:** three push Scala legs and manual nightlies; ktlint in CI, bumped to 2.0.0-ALPHA-4 with an empty unparseable list;
a reader-first README; docs split into a user guide and contributor internals; LICENSE and NOTICE (Apache-2.0) with community files
inherited from the organisation; a public-readiness audit; publishing coordinates; network-blocked launcher suites with seeded caches.

**Moved out:** Phase 167 (full feature list) to v0.32; backlog 999.8 back to the backlog. Accepted debt: see the audit file.

## v0.30 Idiomatic Kotlin, Inline & Value Classes (Shipped: 2026-11-19)

**Phases completed:** 8 phases (199-204, 224, 227), 31 plans, all with a SUMMARY. Audit: tech_debt, no blockers
(`milestones/v0.30-MILESTONE-AUDIT.md`). Timeline: 2026-11-14 → 2026-11-19.

**Delivered:** A tested idiom census with a baseline and a user-approved ranked list; idiom slices (builders, named data
classes, sealed variants, no `!!` or unsafe casts; PRs #92, #139, #140, #142); an inline audit backed by measurements
(`inline fun` 36 to 12; PR #155); a value-class audit with a pilot and the `JvmInternalName`, typed-name and `Descriptor`
migrations (PRs #177, #178, #183, #206, #210); `Scala3SourceUnit` split into sealed variants (PR #203); explicit API mode
with `internal` by default for the published modules (PR #217); detekt in CI with ratcheted baselines (PR #202) and a
closing census. Main CI runs 44524652767 and 44529663196: 37 of 38 jobs green; the red `test-launchers (Scala 3.9.0)`
job is an HTTP 429 from Maven Central.

**Accepted deviations (user, 2026-11-19):** the idiom guard PR #171 was closed and the rules live in `.planning/CONVENTIONS.md`;
the identical-test-counts criterion is waived; the merge of PR #217 counts as approval of the API diff, including the second
narrowing pass (about 78 declarations made internal, no regenerated API-DIFF.md).

**Known debt:** no VERIFICATION.md for phases 200-204, 224, 227; some lenses rose over the 555-commit window from unrelated
feature work (`as?` 31 to 41, `mutable*Of` 87 to 117, `.let {` 105 to 131); one `mutable*Of` point unattributed;
IDIOM-07 had no requirement line. Archive in `milestones/v0.30-ROADMAP.md` and `milestones/v0.30-REQUIREMENTS.md`.

## v0.33 Performance and Algorithmic Analysis (Shipped: 2026-11-20)

**Phases completed:** 4 phases (216-219), 11 plans with a SUMMARY. No audit. Timeline: 2026-11-16 → 2026-11-20.

**Delivered:** A measured census of recursive sites, loops, lookups, I/O, memory, parallelism, tool overhead and
emitted-code cost; the proven superlinear sites fixed test first with emitted bytes unchanged; a per-stage pipeline
measurement at three input sizes; growth guards in the normal suite (PR #239); census closed (fixed 8, accepted 6,
closed 11, open 0). Main CI run 44627184552 on c47e428ce is green.

**Accepted deviations (owner):** `kettleAttachTasty` keeps `upToDateWhen { false }` (about 75 ms per compilation,
2026-11-19); no contributor page in the repository, the PR was closed unmerged.

**Known debt:** no milestone audit. Archive in `milestones/v0.33-ROADMAP.md` and `milestones/v0.33-REQUIREMENTS.md`.

## v0.29 CI Speed-Up (Closed PARTIAL: 2026-11-20)

**Phases completed:** 5 phases (152, 160-163), 17 plans written, 16 with a SUMMARY (152-05 dropped, 152-04 executed then dropped). No audit. Timeline: 2026-11-13 → 2026-11-20.

**Delivered:** A path-based test selector with run-everything fallbacks (PRs #39, #105, #129; main run 44694632598 green on b78a5d9f2); runner labels and `max-parallel` (PR #50); lint gating and pull-request fail-fast (PR #57); relocatable compiler-plugin cache keys (PR #106); the sbt, Mill and scala-cli suites in a nightly workflow (PRs #58, #80, #96, #143); self-hosted run notes (PR #243) and `test-kt` plus `test-gradle-plugin` moved from push to the nightly (PR #245); a wall-clock baseline (median 36m28s, `152-BASELINE.md`).

**Accepted deviations (owner closed the milestone 2026-11-20):** CI-COST-01 partial (path-filter guard dropped, PR #248 closed unmerged, the trigger filter still excludes Markdown files some tests read; no before/after measurement, 152-05 dropped); CI-PROOF-01 partial (live proof PRs dropped 2026-11-16); CI-QUEUE-01 partial (short-job wait not improved); CI-SPEED-01 partial (retry not needed, sharding no-go, post-merge cache hit rate not measured); TEST-ENABLE-01 partial (Kotlin/Native probe off by decision).

**Known debt:** no milestone audit; no green main run recorded yet after #243 and #245 merged. Archive in `milestones/v0.29-ROADMAP.md` and `milestones/v0.29-REQUIREMENTS.md`.

## v0.27 Repository Cleanup (Shipped: 2026-11-19)

**Phases completed:** 3 phases (189-191), 8 plans with a SUMMARY (191-03 dropped by the user). No audit. Timeline: 2026-11-14 → 2026-11-19.

**Delivered:** Tracked files without a consumer found by a reference census and removed group by group; the 28 vendored
Arrow 2.2.3 files replaced by a pinned, cacheable test-time sparse clone (`kettleArrowPin`; PR #199); planning residue
and narration comments removed from code, tests, docs and build files, with a rename table for the renamed tests;
stale worktrees, branches and ignore patterns pruned from the user's approved list. Main CI run 44624177340 on merge
commit 195be5be7 is green.

**Accepted deviations (user):** the residue script PR was closed unmerged (2026-11-16) and the citations were removed by
hand; the CI grep gate (plan 191-03) was dropped (2026-11-19), so the repo keeps no residue checker.

**Known debt:** no milestone audit; no VERIFICATION.md for phases 189-191. Archive in `milestones/v0.27-ROADMAP.md`
and `milestones/v0.27-REQUIREMENTS.md`.

## v0.25 Pins to Zero (Shipped: 2026-11-19)

**Phases completed:** 6 phases (177-182), 11 plans, all with a SUMMARY. No audit. Timeline: 2026-11-14 → 2026-11-19.

**Delivered:** A census of every pin and `@Disabled` test with a one-way CI guard and budget file (PR #64); interface
static forwarders and delegated generic var setters; reduced-arity companion apply (`Point(1)`); companion-nested types
re-homed on the Scala companion and a non-identifier real class refused early; stale and intended-negative pins turned
into documented tests, with the own-work pin budget at 0 and upstream-blocked pins (scala/scala3#27176) counted apart
under `KNOWN-GAP-UPSTREAM`; the Deep nested-object tests re-enabled at a reduced depth after the pickler fix
(PRs #123 and #132; `test-rest` from about 10 min and red on 3.9.0 to about 2 min 30 s and green). Main CI run
44624177340 on merge commit 195be5be7 is green.

**Known debt:** no milestone audit; no VERIFICATION.md for phases 177-182; larger real gaps found by the census are
listed for the next fix milestone. Archive in `milestones/v0.25-ROADMAP.md` and `milestones/v0.25-REQUIREMENTS.md`.

## v0.26 Refactor, Cleanup & Idiomatic Kotlin III (Shipped: 2026-11-19)

**Phases completed:** 5 phases (185-188, 192), 18 plans, all with a SUMMARY. Audit: tech_debt, no blockers
(`milestones/v0.26-MILESTONE-AUDIT.md`). Timeline: 2026-11-14 → 2026-11-19.

**Delivered:** A tested metrics and inspection census with a conflict map; the open duplication list closed (shared
class-loading helper, redundant `jvmOwnerIsStatic`, Gradle probe boilerplate; PR #136); reinvented hex and digest helpers
replaced by the stdlib after equivalence verdicts (PR #138); the largest engine files and functions split along documented
seams (pickler 1767 to 646 lines with an identical TASTY hash snapshot, mapper, model, runtime-backing files and
`RuntimeBackingPass`; PRs #74, #174, #175, #176, #169, #163, #213); every suppress removed or justified with a CI guard and a
one-way ceiling (PR #165). Main CI runs 44524652767 and 44529663196: 37 of 38 jobs green; the red `test-launchers (Scala 3.9.0)`
job is an HTTP 429 from Maven Central.

**Accepted deviation:** the 10 javap differences in the `RuntimeBackingPass*` classes (plan 188-04) are accepted as final by the user.

**Known debt:** headless IDEA inspection not run (recorded fallback); no VERIFICATION.md for phases 186-188 and 192; six files
still above 500 lines and some long functions kept with reasons; javap differences for facade splits recorded as ACCEPTED;
per-module test-count comparison skipped for several 188 plans (CI covers them). Idiomatic Kotlin and the type-driven
migration queue moved to v0.30. Archive in `milestones/v0.26-ROADMAP.md` and `milestones/v0.26-REQUIREMENTS.md`.

## v0.23 Unsupported Constructs to Zero (Closed PARTIAL: 2026-11-17)

**Phases completed:** 1 phase (151), 70 plans, all with a SUMMARY. No audit. Timeline: 2026-11-12 → 2026-11-17.

**Delivered:** Half of the `UnsupportedConstruct` registry is gone: 9 of the 18 original entries are retired, with the
lifted features on `main` (generic type aliases, suspend functions with defaults and value classes, `Array<*>`, non-last and
interface vararg, non-identifier names via `@targetName`, nested and inner shapes, sealed non-public children, name
collisions, value-class bridges and generic value classes in direct position, multi-bound type parameters, the empty
package, marker-free reified functions) and a `reason` for every remaining refusal (plan 151-70).

**Closed PARTIAL (user decision `close-partial`, 2026-11-17):** UNSUP-ZERO-01 is NOT satisfied and NOT ticked. 9 entries
remain: two open (b) lifts (`CLASS_LEVEL_APPLIED_FBOUND`, `FBOUNDED_METHOD_TYPE_PARAMETER`), marker-bearing reified
functions (deferred by the user to the KType-macro milestone), and shapes without a committed pinned-compiler (c) proof.
The 21 candidates in `151-FOLLOWUPS.md` go to follow-ups and separate phases.

**Known debt:** no milestone audit; plan 151-37 closed PARTIAL (KDoc and guide only, CI rows unresolved); 151-38 closed with
a spike verdict and no code. The phase directory stays in `phases/` (active plans reference it). UNSUP-ZERO-01 stays pending
with no owning milestone; archive in `milestones/v0.23-ROADMAP.md` and `milestones/v0.23-REQUIREMENTS.md`.

## v0.22 Repository Move & Rename (Shipped: 2026-11-13)

**Phases completed:** 4 phases (155-158), 14 plans planned, 12 with a SUMMARY. No audit (user decision). Timeline: 2026-11-12 → 2026-11-13.

**Delivered:** The repository moved to `halotukozak-com/kettle` (runners, `MAVEN_MIRROR_URL` survived; CI 24/24 on the new owner);
the package root became `halotukozak.kettle`, the Maven group `com.halotukozak` and the plugin id `com.halotukozak.kettle`
with no alias (PR #33, CI 25/25, identical per-module test counts); `.planning/` moved to its own `planning` branch,
gitignored and purged from master's history after a verified backup; merge settings applied and `master` renamed to `main`.

**Closed PARTIAL (user-approved 2026-11-13):** REPO-SETTINGS-01 points 1-2 are done; point 3 (ruleset, branch protection,
secret scanning, push protection) is blocked by the 403 on a private free-plan repository and deferred to v1.0.0. Auto-merge
reads back `false` on the free plan.

**Known debt:** `158-MEASUREMENT.md`/158-01 summary and `158-PREPUBLIC.md` never produced; 155-02/03 have no per-plan
summaries; `origin/master` still to delete. Carry-over requirements (SCALA-NIGHTLY-01, LINT-01, WARN-ZERO-01 in v0.24,
CI-COST-01 in v0.29, UNSUP-ZERO-01 in v0.23) stay pending; table in `milestones/v0.22-ROADMAP.md`.

## v0.21 Community Build Round 2 & v0.20 Residual Cleanup (Shipped: 2026-11-13)

**Phases completed:** 20 phases (131-144, 146-147, 149-150, 153-154), 176 plans with a SUMMARY. Audit: `tech_debt`
(`milestones/v0.21-MILESTONE-AUDIT.md`). Timeline: 2026-11-07 → 2026-11-13.

**Delivered:** A second community-build sweep (Ktor, MockK, clikt, arrow-fx-coroutines, Kotest, Okio, SQLDelight,
kotlinx-io; 7 of 10 COMMUNITY2 requirements fully passed, Okio, SQLDelight and arrow-fx measured PARTIAL with the gaps
disclosed), the `KTypeRef` sealed-hierarchy remodel, and a large test-code cleanup: ScalaOracle call-site triage and a
new compiler-plugin derive fixture mechanism with bulk migration, comment-citation re-sweep, repo-wide helper
deduplication, Kotest matchers in place of JUnit assertions, uniform null unwrapping in tests, braces syntax for
embedded Scala, parallel CI jobs, `DeepRecursiveFunction` for every recursive method, zero-warning guard
(`allWarningsAsErrors`, `-Werror`) and a triaged pull-request queue.

**Moved out by user decision on 2026-11-13 (not shipped here):** 151 to v0.23; 145, 148, 152, 999.8, 999.9, 999.10 to v0.24;
WARN-ZERO-01 follows 145 and 148. v0.22 is the repository move and rename.

**Known debt:** DEDUP-11's IDE sweep never ran; phases 136, 141, 153, 154 have no VERIFICATION.md; 142-13 and
147-04..06 have no SUMMARY. All listed in the audit.

## v0.20 Idiomatic-Kotlin & Readability Refactor II (Shipped: 2026-11-06)

**Phases completed:** 8 phases (123-130), 30 plans, 128 commits, 202 files changed (18956 insertions, 1684
deletions). Timeline: 2026-11-05 17:12 → 2026-11-06 17:19 (~24 hours).

**Delivered:** A continuation of v0.19's refactor line run with multiple parallel agents — no new Kotlin
construct support, no new tested version, no new engine behavior. Every phase's success criteria required
a real before/after test re-run proving byte-identical pass/fail/skip counts per touched module.

**Key accomplishments:**
1. Consolidated `AnnotationNode.value`/`annotationValue` extraction (9 sites/8 files), the `METADATA_DESC`
   constant (11 files), and 21 real `URLClassLoader(` construction sites/15 files into one shared
   helper/constant/factory, and unified `jvmOwnerIsStatic`, `ModuleMapping.kt`'s facade-name re-derivation,
   and the package/simple-name join logic into single shared definitions (Phases 123-124,
   DEDUP-01/02/03/04/07/08).
2. Remodeled `Scala3TypeRef` from one flat data class with nullable fields and 4 `require()`s into a
   sealed hierarchy (`TopLevel`/`TypeParam`/`Nested`/`Alias`), structurally eliminating all 5
   `ref.packageName!!`/`owner.packageName!!` sites in `Scala3TreePickler.kt` (Phase 125, INVARIANT-01).
3. Decomposed 5 deeply-nested anonymous-object/lambda call chains across `ClassFileFacts.kt`,
   `KotlinJarClassifier.kt`, `DerivedJarAssembler.kt`, and `ModuleMapping.kt` into named helper functions,
   and closed the 4 remaining independent `requireNotNull`/`!!` modeling gaps via named reasons, captured
   values, or a merged helper (Phases 126-127, CALLBACK-01-05, INVARIANT-02-05).
4. Consolidated 2 duplicated Gradle build-script blocks, annotated `DeriveKettleJar.kt` `@CacheableTask`,
   extracted the last "semantic helper over raw check" anti-pattern, and trimmed comment count/length at
   15 worst-offender sites (Phase 128, DEDUP-05/06/BUILD-01/HELPER-01/COMMENT-01).
5. Decomposed `RuntimeBackingPass.kt`'s single 385-line, 10-nesting-level `run()` into 12 named
   `private fun apply<Variant>` functions, one per sealed-subtype branch (Phase 129, DECOMP-01).
6. Closed with a whole-milestone per-commit scope guard (128 commits, 0 unclassified, 6 MIXED `src/main`
   files individually attributed) and a 12-module + buildSrc before/after gate, naming 9 foreign/
   concurrent-session commits by SHA — including the live session's own mid-milestone NES-literal-
   centralization refactor, disclosed rather than silently absorbed (Phase 130).

**Milestone audit:** `tech_debt` — 22/22 requirements satisfied, 8/8 phases independently verified via
retroactive `gsd-verifier` passes, zero critical cross-phase gaps. See
`.planning/milestones/v0.20-MILESTONE-AUDIT.md`.

**Known tech debt (non-blocking, tracked for future milestones):** `INVARIANT-06` (`KTypeRef`'s own
smaller-scale nullable-field tagged-union shape, same pattern as `Scala3TypeRef`), 6 deferred
`URLClassLoader` sites in the concurrent ASM-migration zone, the kept `Scala3TypeRef` flat-shape factory,
comment-citation residuals outside the 15 cited COMMENT-01 sites, still-duplicated local helpers, and two
GSD-tooling artifacts (a `skeleton_diff.py` bug, a gate-evidence step-ordering hazard) — all tracked in
`.planning/PROJECT.md`'s Active section.

## v0.19 Production-Readiness / Idiomatic-Kotlin Refactor Audit (Shipped: 2026-11-05)

**Phases completed:** 9 phases (114-122), 39 plans, 136 commits, 102 files changed (6409 insertions, 5123
deletions). Timeline: 2026-11-04 18:50 → 2026-11-05 13:41 (under 19 hours).

**Delivered:** A pure code-quality refactor pass across `kettle-mapper`, `kettle-tasty-emitter`,
`kettle-compiler-plugin`, `kettle-metadata-frontend`, and `kettle-testkit` — no new Kotlin construct
support, no new tested version, no new engine behavior — seeded by a fresh Pass-1 cleanup audit. Every
phase's success criteria required a real before/after test re-run proving byte-identical pass/fail/skip
counts per touched module, never just a successful compile.

**Key accomplishments:**
1. Eliminated the smallest, most isolated duplication findings: `outerParamName`/`OUTER_BASE_NAME` and
   `splitClassName` unified across front ends, and 6 duplicated `kettle-testkit` test-harness functions
   replaced by one shared helper (Phase 114, DEDUP-01/02/05).
2. Decomposed the three largest functions in scope into named, cohesive helpers with zero behavior change:
   `KFunctionDecl.toScala3` (~510 lines, into 8 helpers), `KClassDecl.mapClassDef`/`mapTopLevelClass`'s
   CLASS/INTERFACE branch, and `resolveNameCollision`'s five independent passes (Phases 115-117,
   REFACTOR-01/02/03/07).
3. Split the 1126-line `ClassDefMapping.kt` into three files under 391 lines each along the seams Phase 116
   created, and extracted the two duplicated companion-synthesis blocks (Mirror-surface synthesis,
   collision-merge) into shared helpers (Phases 116/118, DEDUP-03/04, REFACTOR-08).
4. Unified `Scala3ObjectDef.moduleClass`'s two near-parallel nested-object blocks and decomposed
   `extractClass` in both the IR and metadata front ends into mirroring named helpers (Phase 119,
   REFACTOR-04/05/06).
5. Replaced raw structural/bit-mask checks with named semantic extension predicates (`isScalaArray`, 5 ASM
   access-flag predicates), closing one latent `JvmErasure.kt` gap (a missing `scala`-package check) as a
   disclosed, test-pinned side effect (Phase 120, HELPER-01/02/03).
6. Stripped refactor-history/version-citation comments and trimmed repetitive KDoc volume repo-wide
   (comment-only diffs, zero code/assertion-line changes), then closed with a whole-milestone scope guard
   and 10-module before/after gate across all 136 commits, disclosing and excluding a concurrent peer
   session's `f06e4903` ASM-wrapper migration by SHA throughout (Phases 121-122, COMMENT-01/02/03).

**Milestone audit:** `passed` — 19/19 requirements satisfied, 9/9 phases independently verified, zero
critical cross-phase gaps. See `.planning/milestones/v0.19-MILESTONE-AUDIT.md`.

**Known tech debt (non-blocking, tracked for future milestones):** `ASM-MIGRATION-FOLLOWUP` (the
`kettle-tasty-emitter/.../emitter/{classfile,asm}/` directory needs its own cleanup pass once the concurrent
peer session's migration lands); a stale `DataObjectFixtureTest` wording citation in the
`kettle-gradle-build-hygiene` skill's standing baseline (Phase 119); `kettle-testkit`'s one pre-existing
`MultiFileFacadeFixtureTest` RED marker and `kettle-gradle-plugin`'s 22 pre-existing external-tool failures,
both reproduced identically across every phase gate but not themselves fixed.

---

## v0.18 Kotlin Version Matrix Extension (Shipped: 2026-11-04)

**Phases completed:** 6 phases (108-113), 16 plans, 98 commits, 160 files changed (46536 insertions, 442
deletions). Timeline: 2026-11-03 → 2026-11-04 (under 24 hours).

**Delivered:** Extended Kettle's tested Kotlin version matrix from 2 to 7 real lines (1.9.25/2.0.21/2.1.21/
2.2.21/2.3.21/2.4.21/current 2.5.0-Beta2), matching the rigor v0.11's Kotlin Version Matrix milestone
established for the original 1.9.25/2.0.21/current-line set.

**Key accomplishments:**
1. Corrected stale docs (`docs/COMPATIBILITY.md`'s current-line row, `printResolvedVersions` worked
   example, README toolchain row) to the real, current `gradle.properties` state (Phase 108, KTMATRIX-08).
2. Froze Kotlin 2.4.x as its own permanent representative line (`testKt24`), independent of wherever the
   "current line" slot moves next (Phase 109, KTMATRIX-01).
3. Added Kotlin 2.1.x as a new representative line, and collapsed three hand-duplicated Gradle blocks into
   one shared, parametrized `registerKotlinLineTestTask` helper (Phase 110, KTMATRIX-02/05).
4. Added Kotlin 2.2.x as a new representative line, with an explicit, documented decision on threading
   `-Xcontext-parameters` per line (Phase 111, KTMATRIX-03).
5. Added Kotlin 2.3.x as a new representative line, reusing Phase 111's opt-in-flag decision verbatim
   rather than re-litigating it (Phase 112, KTMATRIX-04).
6. Widened CI's grep-assertion gates to enforce every tested Kotlin line, rewrote `docs/COMPATIBILITY.md`
   with real measured counts for all 7 lines, and honestly disclosed the current line's kctfork/Kotlin
   version skew (no kctfork release targets 2.5.x yet) rather than hiding it (Phase 113, KTMATRIX-06/07/09).

**Milestone audit:** `passed` — 9/9 requirements satisfied, 6/6 phases independently verified, zero
critical cross-phase gaps, 6/6 Nyquist-compliant. A fully independent cross-phase integration re-check
confirmed all 7 Kotlin lines wired end-to-end (fresh `printResolvedVersions`, `testAllKotlinLines
--dry-run`, CI-gate reruns, two fresh detached-worktree test reruns matching baselines byte-for-byte) with
zero drift between code and docs. See `.planning/milestones/v0.18-MILESTONE-AUDIT.md`.

**Known tech debt (non-blocking, tracked for future milestones):** KTMATRIX-09's current-line kctfork skew
remains open by design (KTMATRIX-10/11 queued as v2 requirements); two cosmetic VALIDATION.md frontmatter
staleness items (Phases 108/109); hosted-CI confirmation of the widened "Build and test" step not yet run
(requires a push).

---

## v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes (Shipped: 2026-10-27)

**Phases completed:** 5 phases (103-107), 15 plans, 88 commits, 229 files changed (16583 insertions, 2545
deletions). Timeline: 2026-10-24 → 2026-10-27 (3 days).

**Delivered:** Closed all 5 real Kettle engine gap residuals Phase 102 itself disclosed (but deliberately
did not fix) during v0.16's closure — reaching well beyond each gap's originally-measured scope once fixed.

**Key accomplishments:**
1. Fixed kotlinx-html's generic-receiver default-bridge erasure (`html`/`body`/`div`/`p`/`htmlObject`/
   `htmlVar`), and measured the fix's reach as far broader than previously known: all ~98 kotlinx-html
   tag-builder functions, plus exposed-core, koin-core, and kotlin-logging (Phase 103).
2. Fixed a directly-constructed `HTML` receiver's constructor parameter-type mismatch by keeping
   star-projected type arguments as their sound substitute on both the metadata and IR producer paths —
   measured across 581 substituted star slots in 11 outer classifiers across 7 real libraries (Phase 104).
3. Fixed the top-level property/function cross-file name-split refusal by merging by erased signature
   instead of refusing outright, reaching ktor-client-core's SSE and kotlinx-serialization-core's
   `EmptySerializersModule` beyond the synthetic fixture (Phase 105).
4. Fixed the `html`/FIDELITY-01 curried-call-shape mechanism: Kettle's default-argument-overload derivation
   now generates trailing-block overloads with declared-first collision precedence, restoring kotlinx-html's
   own canonical curried call shape (Phase 106).
5. Measured kotlinx-datetime's `UtcOffset` and ktor-client-core's `HttpClient` co-located-name reachability
   from scratch (previously unmeasured) and confirmed both as non-defects, with permanent regression
   coverage pinning the result (Phase 107).
6. Ran a full milestone audit (first independent `gsd-verifier` pass this milestone ever had) confirming
   5/5 requirements satisfied, 5/5 phases verified, clean cross-phase integration between Phases 105 and
   106's shared edits to `KotlinToScala3Mapper.kt`, and 5/5 Nyquist-compliant validation strategies.

**Known tech debt (non-blocking, tracked for a future milestone):** no test/fixture exercises a single
declaration that is both reachable via Phase 106's trailing-block overload shape and participates in Phase
105's cross-file merge — mechanical analysis says it works, but it is unverified. See
`.planning/milestones/v0.17-MILESTONE-AUDIT.md`.

---

## v0.16 Community Build Gap Fixes (Shipped: 2026-10-24)

**Phases completed:** 9 phases, 41 plans, 235 commits, 768 files changed (52207 insertions, 10623 deletions)

**Delivered:** Closed 10 of the 12 real Kettle engine gaps disclosed (not fixed) during v0.15's Community
Build sweep — the dominant shared-test-infra gap plus nine independent real-library derivation/emission
bugs — leaving exactly two deliberately out of scope (jackson-module-kotlin's reified `readValue<T>`
family, a permanent architectural boundary; `kotlin.time.Instant` mangled-method reachability, a Scala/dotty
limitation, not a Kettle gap).

**Key accomplishments:**
1. Fixed `kettle-testkit`'s shared `ConsumerJarOracle.kotlinStdlibJar` mis-resolution and the derived-stdlib
   `ArrayDeque`/`AbstractMutableList` self-consistency gap it was masking — the chokepoint every other
   phase's real-library consumer-proof test routes through (Phase 94).
2. Fixed `kotlinx.serialization.json.Json.Default`'s name-collision refusal, both bare and explicitly
   imported (Phase 95), and `JsonObject`'s Map-style element access inherited via interface delegation
   (`get`/`containsKey`/`size`) (Phase 96).
3. Fixed exposed-core's two dangling nested-type-reference compile failures: a Scala `Table` subclass's
   self-type completion, and upcasting a derived `Op<Boolean>` result to `ComparisonOp` (Phase 97).
4. Fixed moshi-kotlin's whole-jar derivation abort for jars where every class is plain, with no
   constructor property, companion, enum, or sealed shape to anchor derivation (Phase 98).
5. Fixed kotlinx-collections-immutable's supertype-classifier member invisibility — a member a Kotlin
   interface inherits only through an unresolved generic supertype (Phase 99).
6. Added a runtime-backing forwarder for koin-core's static-only Kotlin `object`s — members that compile
   with zero instance-dispatchable form at all (Phase 100).
7. Root-caused and fixed kotlin-logging's scalac internal-compiler-assertion crash on a mutable `var`
   property assignment against a Kettle-derived `object`, research-gated before any fix was attempted
   (Phase 101).
8. Fixed kotlinx-html's two root causes blocking its canonical receiver-lambda tag-builder DSL from Scala:
   a cross-file duplicate-toplevel-definition merge refusal, and a hyphenated-source-file package-object
   name mismatch — while explicitly scoping out the separate, still-open `html` curried-call-shape overload
   collision (FIDELITY-01) (Phase 102).
9. Retroactively verified three manually-orchestrated phases (100, 101, 102) that had no VERIFICATION.md,
   and ran a full milestone audit confirming 12/12 requirements satisfied, 9/9 phases verified, clean
   cross-phase integration, and 9/9 Nyquist-compliant validation strategies.

**Known tech debt (non-blocking, tracked for a future milestone):** `ArrowModuleCompileSmokeTest`'s Arrow
coverage ratchet baseline is stale by one (34 vs. measured 33) after Phase 102's merge fix correctly
consolidated a genuine pre-existing collision in Arrow's own vendored `arrow.atomic` module; plus five
kotlinx-html gaps explicitly scoped out of Phase 102 (generic-receiver default-bridge erasure, the
`html`/FIDELITY-01 curried-call-shape mechanism, property/function name-split refusal, kotlinx-datetime's
`UtcOffset`/ktor-client-core's `HttpClient` co-location reachability left unmeasured, and a newly-found
`HTML`-receiver constructor-parameter-type mismatch). See `.planning/milestones/v0.16-MILESTONE-AUDIT.md`.

---

## v0.15 Community Build (Shipped: 2026-10-20)

**Phases completed:** 5 phases (89-93), 18 plans
**Timeline:** 2026-10-18 → 2026-10-20 (3 days)
**Scale:** 104 files changed, +20,514/-152 lines over the milestone's git range; 81 commits.

**Delivered:** Swept 10 real, published, Maven-Central-popularity-selected Kotlin/JVM libraries (8
genuinely new, 2 deliberate re-confirmations) through Kettle's real production `DerivedJarAssembler`, each
proven with a real `scalac` compile and a real, value-asserted JVM smoke test on both Scala 3 matrix legs —
or honestly disclosed Partial/Blocked per a 4-way failure taxonomy — under a binding, user-confirmed scope
override: any real engine gap found is disclosed, never fixed inline, mirroring v0.13's Arrow sweep → v0.14
fix-milestone sequencing at 10-library breadth instead of 1-library depth.

**Key accomplishments:**
- A locked, measurement-confirmed 10-library candidate list (8 genuinely new + 2 deliberate
  re-confirmations), each resolved to its correct `-jvm`/variant-selected Maven Central artifact via a real
  Gradle resolution spike, plus one shared acceptance template (floor + construct-category scaling + 4-way
  failure taxonomy) governing every later wave without re-derivation (COMMUNITY-01/02, Phase 89)
- `kotlinx-serialization-json`, `jackson-module-kotlin`, and `exposed-core` each real-derive and pass their
  floor assertions with precisely disclosed PARTIAL residuals (a `Json.Default` name collision, the
  permanent `REIFIED_TYPE_PARAMETER` boundary, and `Table`/`ComparisonOp` compile failures respectively);
  `moshi-kotlin` hits a whole-jar derivation abort, measured and disclosed as BLOCKED rather than chased to
  a fix (COMMUNITY-03..06, Phase 90)
- `kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`, and `koin-core` each measured the same
  way — `koin-core`'s seven expected reified refusals confirmed by exact name, plus two further
  incidentally-found gaps disclosed (`KoinJavaComponent`'s static-only object members, and a cross-cutting
  shared test-infra mis-resolution revealing a real derived-stdlib self-inconsistency) (COMMUNITY-07..10,
  Phase 91)
- `kotlinx-coroutines-core` (version-catalog pin reconciled 1.8.0 → 1.11.0, zero regression against the
  existing 15-test suite) and `kotlinx-datetime` (drifted `kotlin.time.Instant`/`Clock` surface construction
  round trip) both re-confirmed FULL PASS under the harsher v0.15 bar (COMMUNITY-11/12, Phase 92)
- Every one of the 12 disclosed findings re-confirmed present in `docs/FEATURE_PARITY.md`, a full
  10-library cross-collision check (`AllLibrariesCollisionTest.kt`) finding zero package-namespace
  collision, and one reserved full blanket gate holding at exactly the pre-existing failure clusters with
  zero regression (COMMUNITY-13, Phase 93)
- A milestone-wide, 2-source-independent zero-engine-fix check across the whole `b95c2945..HEAD` range (81
  commits) confirmed the binding Rule-1/Rule-3 scope override held with zero exceptions — exactly 3
  pre-existing-bug-fix commits, zero sweep-disclosure fixes
- Milestone audit: `passed` — 13/13 requirements, 5/5 phases, zero critical cross-phase gaps,
  Nyquist-compliant; 2 FULL PASS / 7 honest PARTIAL / 1 BLOCKED verdict, none rounded up

## v0.14 Fidelity Gap Closure (Shipped: 2026-10-18)

**Phases completed:** 6 phases (83-88), 18 plans
**Timeline:** 2026-10-13 → 2026-10-18 (5 days)
**Scale:** 109 files changed, +21,038/-556 lines over the milestone's git range; 92 commits.

**Delivered:** Closed deferred fidelity gaps recorded in `docs/FEATURE_PARITY.md`'s "Deferred" table —
value-class position/member/property/ctor-param reach, bounded vararg element erasure, `Nothing`→`Void`
host-descriptor erasure, arbitrary-subset default-argument omission, and Arrow's `Raise` DSL plus its
`kotlin.Result`-direct-position call sites — after correcting the scope down from an original, substantially
stale 16-requirement/12-phase plan to a verified 8/6.

**Key accomplishments:**
- A `@JvmInline value class` in an `Any`-typed direct function position, a fully constructible nullable
  value-class position, and a nested chain with an interface-implementing intermediate level are all
  consumable from a real Scala 3 caller instead of refused (VALCLASS-09/11, Phase 83)
- A value class used as a class-member, property, or constructor-parameter type is consumable end-to-end —
  a genuine refusal, not just an unmeasured claim, fixed via a new `VALUE_CLASS_ERASURE_BRIDGE` root-direct
  forwarder and a `PlainAccessor` mangled getter/setter fallback (VALCLASS-13, Phase 84)
- A bounded type parameter used as a `vararg` element type now erases to its real bound instead of
  `Object`, unblocking Arrow's `Comparison.sort` family (VARARG-02, Phase 85)
- `Nothing` now erases to `java.lang.Void` on the kotlinc HOST descriptor while the Scala-facing facade
  keeps `scala.runtime.Nothing$` (bridged with a `CHECKCAST`) — a host/facade descriptor split, not a flip
  of the existing scalac-side alias tables, which a planner measurement found insufficient on its own
  (ERASURE-02, Phase 86)
- Any non-empty subset of a method's or primary constructor's non-trailing default-valued parameters,
  optionally with a trailing suffix, can now be omitted from a real Scala 3 caller — the existing
  `RuntimeBackingSpec`/`DefaultForwarderRuntimeBacking` mechanism was already mask-generic; only the
  mapper's overload-enumeration loops needed generalizing, under a 64-candidate budget cap (DEFARG-06,
  Phase 87)
- Arrow's `Raise` DSL (`either`/`ensure`/`raise`/`recover`) and its `kotlin.Result`-direct-position call
  sites (`result`/`toResult`/`bind`) are usable end-to-end against real published Arrow — RAISE-01 needed
  zero engine change (the `CONTEXT_RECEIVER_OR_RAISE` gate research named as the blocker is dead code on
  every real derivation path); VALCLASS-12's real cause was `RuntimeBackingSpec.buildDirectBoxBridge`
  dropping a function's context parameters and extension receiver, fixed via a new
  `Scala3DefDef.directBridgeReceiver` marker (RAISE-01/VALCLASS-12, Phase 88)
- A fresh, cache-cleared end-to-end re-derivation of real `arrow-core-jvm:2.2.3` with all six phases' fixes
  together passes 22/22 `ArrowConsumerProofTest` methods, including an explicit "zero runtime-backing skips"
  assertion — the real Arrow skip list that motivated this milestone is now empty
- Milestone scope corrected BEFORE any phase started: direct code verification found 6 of the original 16
  requirements already shipped in v0.9, 1 (`BOUNDS-02`) blocked on an unreleased upstream `scalac` fix (not
  a Kettle defect), and 1 not an engine gap at all — avoiding wasted phase-level work on non-existent gaps
- Milestone audit: `passed` — 8/8 requirements, 6/6 phases, zero critical cross-phase gaps, two disclosed
  test-coverage residuals (both confirmed structurally independent by code inspection, not bugs)

## v0.13 Engine Bug Fixes (Shipped: 2026-10-13)

**Phases completed:** 3 phases (80, 81, 82), 11 plans
**Timeline:** 2026-10-11 → 2026-10-13 (2 days)
**Scale:** 71 files changed, +10,192/-749 lines over the milestone's git range; 57 commits.

**Delivered:** Closed 3 real, already-diagnosed engine bugs in the shared runtime-backing mechanism, none
sharing a root cause, each surfaced by real-library validation in a prior milestone but never given an
owning phase: `org.http4k.lens.Path.of(...)`'s companion-factory construction, `json(WsMessage.Companion)`'s
any-candidate-forces-completion crash, and Arrow's `MemoizedDeepRecursiveFunction` package-facade
overload-matching limit.

**Key accomplishments:**
- `org.http4k.lens.Path.of(...)` no longer throws `NoSuchMethodError` at real JVM execution — a fourth,
  last-resort super-ctor-arg candidate tier (`ClassFileEditor.SuperCtorArg.HostPrivateField`, a reflective
  private-field read) wired into `ModuleFacadeRuntimeBacking.getterSourcedSuperInit`; `examples/
  consumer-showcase` now exercises a real, constructed, extracting `Path` lens end-to-end (PATHOF-01, Phase 80)
- `json(WsMessage.Companion)` no longer crashes with an any-candidate-forces-completion failure —
  `KotlinToScala3Mapper.withCompanionHandle` declares a member-less nested class plus a field-backed `val`
  for every top-level class/interface/data-class companion, so `Owner.Companion` resolves in both type and
  value position and erases to the real `Owner$Companion` (JSONCOMPLETION-01, Phase 81). Two further
  runtime-backing bugs found and fixed along the way: `CaseClassRuntimeBacking`'s missing `fieldForwarders`
  wiring, and two separate ctor-sibling shapes shadowing module-facade super-init
- A Kotlin package-facade member whose signature default-argument-bridges to a `kotlin.jvm.functions.FunctionN`
  parameter now resolves its real runtime-backing overload — `RuntimeBackingSpec.Companion.buildDefaultForwarder`
  interleaves a non-trailing dropped default parameter at its true original position instead of appending it
  last, fixing Arrow's `MemoizedDeepRecursiveFunction` (ARROWFACADE-01, Phase 82). The phase's own scoping
  correctly narrowed the ROADMAP's original four-symptom grouping down to the one that actually matched the
  literal requirement, recording the other three as distinct, measured `docs/FEATURE_PARITY.md` gaps
- A combined real-JVM acceptance run spanning all three fix areas (34+ tests, both Scala matrix legs), run
  together for the first time, confirmed zero interaction regression between fixes sharing the same files
- Milestone audit: `tech_debt` (no critical blockers) — every accumulated deferred item disclosed and
  measured, feeding directly into the next milestone's confirmed candidate scope rather than silently dropped

## v0.12 Kotlin Reflect Support (Shipped: 2026-10-10)

**Phases completed:** 2 phases (78, 79), 3 plans
**Timeline:** 2026-10-09 → 2026-10-10 (<1 day)
**Scale:** 22 files changed, +3,335/-24 lines over the milestone's git range; 18 commits.

**Delivered:** Made a Kettle-derived member whose own Kotlin-declared type is
`KFunction[0-9]+`/`KProperty[0-2]`/`KMutableProperty[0-2]`/`KClass`/`KCallable` actually usable from Scala —
closing the one real, bounded gap a dedicated feasibility spike found, while proving (not assuming) that the
already-working cases stayed working.

**Key accomplishments:**
- `KFunctionN` (`KFunction0`...`KFunction22`), a Kotlin-compiler-only fictitious source-level marker with no
  physical `.class` file for any arity, now collapses to the real, arity-less `kotlin.reflect.KFunction<R>`
  via one general regex rule in `Scala3TypeMapping.kt`, mirroring the existing `isKotlinFunctionType`
  mechanism almost verbatim (KREFLECT-01)
- An unplanned, mid-plan discovery: the exact same bug shape existed independently in
  `kettle-metadata-frontend/MetadataTypeMapper.kt` on the consumer-metadata-frontend generation path, not
  anticipated by the original research — found and fixed in-band, same conceptual fix applied at a second,
  independent layer
- A permanent acceptance test (`KReflectTypeAcceptanceTest`) confirms `KPropertyN`/`KMutablePropertyN`/
  `KClass`/`KCallable`-typed members already flow through Kettle's existing generic type-mapping fallthrough
  correctly on both generation paths, with zero mapper code change needed — replacing the original research's
  own deleted throwaway proof with a durable regression test (KREFLECT-02)
- A new `kotlinReflectProbe` Gradle detached configuration resolves a version-matched `kotlin-reflect.jar`,
  wired into all three Kotlin-version test legs; a new permanent acceptance test
  (`KReflectRichSurfaceAcceptanceTest`) proves the full rich `kotlin-reflect` introspection surface
  (`members`/`parameters`/`call`/`callBy`) works against a genuinely Kettle-derived class when the jar is
  present, and throws `KotlinReflectionNotSupportedError` when absent (KREFLECT-03)
- `docs/USAGE.md` and `docs/FEATURE_PARITY.md` corrected to the measured per-operation boundary instead of a
  blanket "separate and heavier mechanism" framing — via a surgical `git update-index --cacheinfo` commit
  that preserved the project owner's unrelated, long-standing uncommitted edit to `FEATURE_PARITY.md`
  byte-identical (KREFLECT-04/05)
- Milestone audit PASSED cleanly on the first pass: 5/5 requirements satisfied, zero critical gaps, zero
  orphaned requirements, zero broken cross-phase wiring — every claim independently re-verified against the
  live codebase at phase-verification, cross-phase-integration, and milestone-audit layers, not just trusted
  from agent self-reports

## v0.11 Kotlin Version Matrix (Shipped: 2026-10-09)

**Phases completed:** 4 phases (74, 75, 76, 77), 19 plans
**Timeline:** 2026-10-08 → 2026-10-09 (2 days)
**Scale:** 124 files changed, +18,655/-399 lines over the milestone's git range; 80 commits.

**Delivered:** Replaced the single pinned, overridable-but-only-ever-single-valued `kettleKotlinVersion` with
a genuine, three-real-Kotlin-line test matrix (`1.9.25`/`2.0.21`/current `2.4.x`), crossed with the existing
Scala 3 LTS/latest dimension — proving Kettle actually works across real Kotlin compiler releases, not just
the one currently pinned.

**Key accomplishments:**
- A ground-truth spike (Phase 74) measured, via real `./gradlew` compiles and real kctfork-driven
  differential tests, that `kettle-compiler-plugin`'s own in-process kctfork differential suite genuinely
  fails on both older Kotlin lines — not a kctfork defect, but a classpath/stdlib-metadata-ceiling problem
  (`inheritClassPath=true` leaking the repo's current-version stdlib onto a forced-down older compiler's
  classpath). Verdict: honest NO-GO, precisely scoping Phase 76's real required work (KSPIKE-01..05)
- A mid-milestone, user-identified architecture correction separated "which `kotlinc` compiled the input"
  from "which Kotlin Gradle Plugin version builds Kettle's own tool" — Kettle's own modules always build with
  Kettle's own current/latest pin; two plans executed under the wrong model were cleanly reverted and
  replanned
- The consumer-path's version-skew mechanism extended from 2 to 3 real kotlinc lines via a shared
  out-of-process `JavaExec` helper, covering all seven major construct categories with zero findings, plus
  one genuine pre-existing engine bug found and fixed along the way (`KotlinToScala3Mapper`'s redundant
  value-class alias forwarder) (KOTVER-01..06, KSKEW-01)
- The classpath/stdlib-metadata-ceiling problem genuinely resolved, not just disclosed as unsolvable, on the
  first real attempt — reversing what had been the single biggest scope-reduction risk of the milestone; the
  compiler-plugin's differential suite now passes a disclosed partial subset on both older lines (514/514,
  528/528) (KPLUG-01..03)
- CI finalized with `testKt19`/`testKt20` wired into the EXISTING per-Scala-leg job (no new YAML matrix
  axis), a designed-in Maven Central 429 mitigation (combined invocation, concurrency group, per-leg
  stagger), and a live-enforced, CI-drift-guarded `docs/COMPATIBILITY.md` that never calls `1.9.x`/`2.0.x`
  "currently maintained" (KGATE-01/02, KDOC-01)
- Milestone audit PASSED cleanly on the first pass: 18/18 requirements Validated, zero critical gaps, zero
  orphaned requirements, zero broken cross-phase wiring — including an independently re-verified, genuinely
  fresh (cache-cleared) re-run of Phase 77's heaviest check

## v0.10 Kotlin Multiplatform `expect`/`actual` (JVM-actual-only) (Shipped: 2026-10-08)

**Phases completed:** 4 phases (70, 71, 72, 73), 17 plans
**Timeline:** 2026-10-05 → 2026-10-08 (3 days)
**Scale:** 108 files changed, +19,863/-786 lines over the milestone's git range; 86 commits.

**Key accomplishments:**
- Reversed the standing "JVM-only" Out-of-Scope decision for Kotlin Multiplatform constructs, scoped to the
  JVM `actual` target only — a real, unmodified `./gradlew` build of a real `kotlin("multiplatform") {
  jvm() }` module confirmed `expect`/`actual` resolves away completely before either Kettle front-end
  observes it (KMP-01)
- An `actual fun`'s expect-side-only default parameter value — the roadmap's own motivating bug — measured
  FALSE against the real pinned compiler: kotlinc's own `FunctionDefaultParametersActualizer` already
  backfills it before Kettle's IR hook runs, closed with regression tests and zero production code (KMP-04)
- A real engine fix: an `actual typealias` to a generic platform class now preserves its own name in the
  derived Scala facade, via new jar-local-scoped `KmType.abbreviatedType` handling in
  `kettle-metadata-frontend` — required genuinely new pickler work (a generic alias declaration + name-based
  alias-reference pickling) since Kettle had never emitted either shape before (KMP-05)
- Regression fixtures for all six `actual` declaration kinds, plus a real-library sweep across five
  published Kotlin Multiplatform libraries (`kotlinx-atomicfu`, `kotlinx-serialization-core`,
  `ktor-client-core`, `kotlinx-datetime`, `kotlinx-coroutines-core`) found zero `expect`/`actual`-specific
  defects — and found and fixed one real, previously masked general gap along the way: KMP common-source
  files named `X.common.kt` produced an illegal JVM facade name, silently skipping whole units like
  `kotlinx.coroutines.CompletionHandler` (KMP-02/03/06)
- The `expect class` + companion-object collision risk (KT-59644) investigated and definitively cleared via
  a dedicated real-measurement spike — scoped to the Native klib metadata frontend, fixed upstream in Kotlin
  1.9.20, long before Kettle's pinned 2.4.0 — rather than left as a documented-but-unresolved risk (KMP-07)
- Milestone audit PASSED cleanly on the first pass: 7/7 requirements Validated, zero critical gaps, zero
  orphaned requirements, zero broken cross-phase wiring

## v0.9 Deferred-to-v2 Closure (Shipped: 2026-10-01)

**Phases completed:** 16 phases (56, 57, 58, 59, 60, 61, 62, 62.1, 62.2, 63, 64, 65, 66, 67, 68, 69), 61 plans

**Key accomplishments:**
- Worked through the entire "Deferred to v2" backlog accumulated across v0.2-v0.8 — 20/24 requirements
  Validated across generics/bounds, value-class deep-cut, unsigned arithmetic, mapper/consumer-path
  residuals, tooling-ergonomics spikes, and the milestone's largest item, full `kotlinx-coroutines` primitive
  support
- New `kettle-coroutines-runtime` module (Phase 65) exposes real `Job`/`CoroutineScope`/`Deferred`/
  `Dispatchers`/`Flow` to Scala 3 code, built on v0.8's suspend-fn foundation
- A reverse-direction CPS bridge (Phase 66) lets Scala author the suspend-shaped value Kotlin's `launch`/
  `async` call into — the mirror image of v0.8's forward suspend-fn bridge
- Real `Flow`/`FlowCollector` support (Phase 67) — Scala both collects AND constructs a real Kotlin `Flow`,
  with a non-`reified` operator proven callable and a `reified` operator proven uncallable two ways
- Real parent-cancels-child cancellation (Phase 68) with `CancellationException` correctly distinguished
  from ordinary failure — zero production code change needed, a flagged risk refuted by real measurement
- Value-class deep-cut completed (Phases 61, 62, 62.1, 62.2) — generic/nullable/`Any` position, non-primitive
  underlying type, interface-implementing value classes, `kotlin.Result`, and name-mangled instance members
  all work end-to-end on a real JVM
- F-bounded type parameters' class-level half fixed (Phase 60) via a new `TYPEREFsymbol`+prefix writer;
  unsigned arithmetic semantics made correct at sign-bit/high-bit boundaries (Phase 63)
- Milestone audit: `gaps_found` (FAIL-gate correctly triggered) — 3 coroutines-runtime requirements
  engineering-complete but gate-Pending on an external Maven Central rate limit, 1 pre-existing open scope
  decision (`BOUNDS-02` method-level); completed anyway per the workflow's own "Proceed anyway" path since
  neither gap is a new engineering defect a gap-closure phase could fix

### Known Gaps

- **COROUTINES-02** (Phase 65), **COROUTINES-03** (Phase 66), **COROUTINES-04** (Phase 67): engineering 100%
  complete, every SC-critical test green on both Scala legs, blocked ONLY by an intermittent Maven Central
  HTTP 429 rate-limit condition affecting the full `blanket-gate.sh` regression script (specifically
  `kettle-gradle-plugin:test`'s own nested build-tool subprocess tests) — not a code defect. Re-run
  `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` once the condition clears to close these out.
- **BOUNDS-02** (method-level half, tracked since Phase 59): a genuinely open, deliberately-deferred user
  decision about scope, not an engineering gap — the class-level half was already Validated in Phase 60.

---

## v0.8 Suspend Function Support (Shipped: 2026-09-25)

**Phases completed:** 7 phases (49, 50, 51, 52, 53, 54, 55), 21 plans
**Timeline:** 2026-09-23 → 2026-09-25 (2 days)
**Scale:** 139 files changed, +30,175/-148 lines over the milestone's git range; 125 commits.

**Delivered:** A real Scala 3 facade for any plain Kotlin `suspend fun`, matching the compiled JVM's real
CPS-transformed calling convention — `Continuation[T]` as a trailing `using` parameter, `T |
COROUTINE_SUSPENDED` union return — plus a new, deliberately minimal `kettle-runtime` Scala 3 module (no
`kotlinx-coroutines`, no dependency on any other Kettle module, enforced by a dedicated Gradle purity guard)
so Scala code can actually invoke the derived facade. Covers top-level/member functions, extension
functions, class/interface members (including interface default methods and open/override virtual dispatch
— scope explicitly widened during Phase 53's discuss-phase), and overloaded suspend/non-suspend name pairs.
Closed with a real, purpose-built end-to-end fixture proving the fast path, genuine
`kotlin.coroutines.suspendCoroutine` suspend/resume, and cross-thread `resumeWith(Result.failure(...))` →
`Future.failed` propagation, all on real `scalac`/JVM, both Scala 3 matrix legs. Milestone audit `tech_debt`
(no critical blockers) — 8/8 requirements Validated across three independent sources, 7/7 phases
independently verified, 8/8 checked cross-phase mechanisms wired correctly, zero broken flows.

**Key accomplishments:**
- Ground-truth detection (Phase 49): both front-ends (`IrModuleExtractor`, `MetadataMemberExtractor`) now
  read `isSuspend` and thread it through a new `KFunctionDecl.isSuspend` field instead of silently
  discarding the signal.
- `kettle-runtime` module (Phase 50): real `Continuation[T]`/`COROUTINE_SUSPENDED` bindings (bound to the
  actual `kotlin.coroutines` types, not reimplementations) and a `Future.fromSuspend` adapter correctly
  distinguishing all real CPS outcomes, including cross-thread failure propagation.
- Base ABI mapping (Phase 51): a plain top-level/member `suspend fun` derives a facade matching the real
  compiled JVM ABI, verified against the exact pinned kotlinc version's real output, not assumed.
- Suspend extension functions (Phase 52): correctly composes the existing receiver-as-leading-parameter
  mechanism with the new trailing `Continuation` `using` parameter.
- Suspend class/interface members (Phase 53): concrete, abstract, interface default methods, and
  open/override virtual dispatch all proven on a real JVM — the scope explicitly widened beyond the
  original ROADMAP wording after a discuss-phase user decision, zero new mapper/pickler code needed for the
  open/override case.
- Overloaded suspend/non-suspend pairs (Phase 54): two same-named members — one `suspend fun`, one ordinary
  `fun` — proven to derive as two distinguishable, independently callable Scala members via direct TASTY
  inspection, not assumed from JVM overload resolution alone.
- Milestone acceptance (Phase 55): a purpose-built, honestly-labeled toy warehouse-ledger fixture (not one
  of the four `examples/consumer-showcase` libraries) compiled, derived, and consumed on both Scala 3
  matrix legs, plus the repo-wide `scripts/blanket-gate.sh` closing gate every prior phase deliberately
  deferred here.

**Outcome:** 8/8 v0.8 requirements Validated; milestone audit `tech_debt` (no critical blockers) — see
`v0.8-MILESTONE-AUDIT.md` for the full report. Tech debt carried forward: `kettle-runtime`'s
`Future.fromSuspend` doesn't unbox Kotlin's real `Unit` singleton (single root cause, disclosed identically
across Phases 53/54/55, genuinely out of scope for all three); `JvmErasure.overloadKey` excludes the
suspend `using` parameter (confirmed harmless today, a latent trap for a future feature); one out-of-pipeline
`kettle-gradle-plugin` network-outage-class gate finding (LTS leg only, independently scrutinized and judged
non-blocking).

---

## v0.7 Docs & Test Speed (Shipped: 2026-09-23)

**Phases completed:** 7 phases (42, 43, 44, 45, 46, 47, 48), 25 plans
**Timeline:** 2026-09-17 → 2026-09-23 (6 days)
**Scale:** 149 files changed, +35,910/-378 lines over the milestone's git range; 148 commits.

**Delivered:** Two independent, parallel tracks. Documentation (Phases 42-43): `docs/ARCHITECTURE.md`/
`USAGE.md`/`MODULES.md` brought current through v0.6, and a new, grounded two-table `docs/FEATURE_PARITY.md`
(57 supported rows, 38 unsupported/deferred rows, every citation resolving to a real evidence file). Test
Suite Speed (Phases 44-48): the milestone-end blanket gate consolidated from 8 module commands + root
`check` to one `check` per Scala leg, both legs run concurrently in isolated git worktrees; the
`TargetNameSpikeTest` flake fixed at its root cause; a `dotc` `Context`-reuse canary spike measured a real
5-6x per-compile speedup then correctly REFUSED it when the canary went RED under reuse on both Scala legs;
JUnit5 parallel test execution's real win proven conditional on JVM architecture, zero repo diff; and the
deeper configuration-cache incompatibility fixed at its structural root by deleting `kettleConsumerTool`
entirely and moving its coordinate resolution to test-execution time. First milestone audit returned
`tech_debt` (SPEED-04/05 honestly Pending); the user chose to close the debt with two dedicated gap-closure
phases (47, 48) before shipping rather than accept it. Re-audit returned `passed` — 11/11 requirements
Validated across three independent sources, 7/7 phases independently verified, 6/6 checked cross-phase
mechanisms wired correctly, zero critical gaps. Zero Kettle engine `src/main` files touched anywhere in the
milestone.

**Key accomplishments:**
- Documentation currency (Phase 42): `docs/ARCHITECTURE.md`/`USAGE.md`/`MODULES.md` name all three
  generation paths, all four delivery layers, and all 12 real modules with zero omissions.
- Grounded feature-parity tables (Phase 43): `docs/FEATURE_PARITY.md`'s 57 supported + 38 unsupported/
  deferred rows, every citation resolving to a real evidence file or source path, not planning prose.
- Blanket gate consolidation (Phase 44): one `check` per Scala leg instead of 8 module commands + root
  `check`, both legs concurrent in isolated worktrees.
- Root-cause flake fix (Phase 45): `TargetNameSpikeTest`'s lazy singleton scoped per test class, not per
  JVM — 5/5 green reruns, plus this project's first-ever both-legs-green blanket gate.
- `dotc` Context-reuse canary spike (Phase 46): a real 5-6x per-compile speedup measured, then correctly
  refused (NO-GO) when both canaries went RED under reuse on both Scala legs.
- JUnit5 parallel gap closure (Phase 47): Phase 45's measured "slowdown" proven conditional on JVM
  architecture (x86_64-under-Rosetta vs. native aarch64), a real win found with zero repo diff.
- Configuration-cache gap closure (Phase 48): `kettleConsumerTool` deleted and its coordinate resolution
  moved to test-execution time, re-earning a genuinely persistent `configuration-cache` opt-in proven via a
  real both-legs gate PASS and a genuine cache-reuse replay.

**Outcome:** 11/11 v0.7 requirements Validated; milestone audit `passed` — see `v0.7-MILESTONE-AUDIT.md` for
the full report (superseding a first-pass `tech_debt` audit that the user chose to close via two dedicated
gap-closure phases rather than accept).

---

## v0.6 Engine Gap Closure (Shipped: 2026-09-17)

**Phases completed:** 7 phases (36, 37, 38, 39, 40, 40.1 inserted, 41), 39 plans

**Key accomplishments:**
- Per-unit derivation robustness (Phase 36): `DerivedJarAssembler`'s emit loop isolates each unit's
  derivation failure instead of one bad unit crashing the whole batch.
- Lens & F-bound erasure fixes (Phase 37): LENS-01/FBOUND-01 — method/constructor type parameters
  referencing enclosing-class type parameters now derive correctly.
- Real companion-object backing (Phase 38): COMPANION-01/COMPANION-02 — `Status.OK`-style constants and
  `Response.create(...)`-style factories resolve against real http4k classfiles instead of throwing
  `NoSuchMethodError`.
- Default-parameter bridge exposure (Phase 39): DEFAULTBRIDGE-01 — kotlinx-datetime's
  `atStartOfDayIn`/`toInstant` callable without constructing an internal `OverloadMarker` sentinel.
- Generic-array vararg + Query$ supertype fix (Phase 40/40.1): VARARG-01 — real `routes(vararg ...)` `T*`
  call syntax via `@targetName`-disambiguated overloads. QUERYFACADE-01 — derived `Query$` facade now
  extends the real `BiDiLensSpec` supertype instead of `java.lang.Object`.
- Milestone acceptance (Phase 41): `examples/consumer-showcase` rewritten against the milestone's own
  falsifiable acceptance bar — 3/5 ROADMAP criteria fully closed end-to-end (real derive → real compile →
  real JVM execution, both Scala matrix legs), 2/5 honestly disclosed PARTIAL with two new engine findings
  named and routed forward rather than papered over. EXAMPLE-02 left Pending, matching what was actually
  measured.

**Outcome:** 8/9 v0.6 requirements Validated; EXAMPLE-02 (Phase 41) left honestly Pending — see
`v0.6-MILESTONE-AUDIT.md` for the full tech-debt review (no critical blockers).

---

## v0.5 Engine Hardening (Shipped: 2026-09-12)

**Phases completed:** 7 phases (30, 31, 32, 33, 34, 34.1 inserted, 35), 41 plans
**Timeline:** 2026-09-09 → 2026-09-12 (4 days)
**Scale:** 466 files changed, +69,593/-621 lines over the milestone's git range; commits `7a602ef..cf44511`.

**Delivered:** Fixed all five real Kettle engine gaps found building `examples/consumer-showcase/` during
v0.4 — a genuinely corrupted derived classfile, `data object` derivation, Kotlin JVM multi-file-class
merging, a `ByteArray`-overload-poisoning bug, and wrongly-abstract derived methods — plus a
separately-discovered sixth family, the "A1" TASTY tag-confusion bug (`APPLIEDtpt`/162 vs
`APPLIEDtype`/161), fixed across all four real call sites in `Scala3TreePickler` via an inserted decimal
phase (34.1). Closed by bringing the Scala 3 test matrix current with the newly-released Scala 3.9.0 LTS
and re-validating the entire engine-fix surface on the new matrix, zero regressions, zero Kettle engine
`src/main` drift. First milestone since v0.3 Phase 22 to lift the frozen-engine boundary, deliberately —
every one of the six bugs lived exactly there. All 15 requirements Validated, 0 Pending — real derive →
real scalac compile → real JVM execution held for every fix, never typecheck-only.

**Key accomplishments:**
1. Root-caused and fixed a genuine bytecode-corruption bug (`WebSocketListener.class` crashing scalac's
   own classfile reader) — the most severe of the five original findings, fixed first per this project's
   "root-cause the worst finding first" convention (Phase 30).
2. Kotlin `data object` (the zero-constructor-param singleton) derives correctly, confirmed against real
   `org.http4k.core.BodyMode$Memory` (Phase 31).
3. `okhttp3.RequestBody`'s full overloaded `create(...)` cluster is callable end-to-end; concrete open
   methods with real default bodies are no longer wrongly marked abstract in derived TASTY (Phase 32).
4. Kotlin's own JVM multi-file-class merging (`@JvmMultifileClass`/`@JvmName`) is replicated, unblocking
   kotlinx-datetime's `LocalDateTime`/`DayOfWeek` (Phase 33).
5. `examples/consumer-showcase/` consumes FOUR real, unmodified Kotlin libraries (Arrow, http4k,
   kotlinx-datetime, OkHttp) end-to-end via one `addSbtPlugin` line, zero Kettle involvement in their own
   builds (Phase 34).
6. The "A1" TASTY tag-confusion family — a real `APPLIEDtpt`/162-vs-`APPLIEDtype`/161 tag-selection bug —
   root-caused and fixed via a `semantic` flag threaded through all four real call sites, unblocking the
   real http4k `bind`/`routes` DSL; grew from a planned 7 plans to 8 mid-phase when a genuine 4th call site
   was found by real measurement (Phase 34.1, inserted).
7. The Scala 3 test matrix is current with Scala 3.9.0 LTS (`3.8.4 → 3.9.0` latest leg, `3.3.8` floor
   unchanged), the entire engine-fix surface re-validated on the new matrix with ZERO Kettle engine
   `src/main` drift — stricter than any prior v0.5 phase's own frozen-boundary result (Phase 35).
8. Milestone audit found zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring —
   every engine fix confirmed genuinely wired through to a real runtime proof in
   `examples/consumer-showcase`, at the source level, not just documentation claims. One phase (34.1) needed
   a retroactive independent verification during the audit itself — closed before the audit completed.

---

## v0.4 Build-Tool Delivery Beyond Gradle (Shipped: 2026-09-09)

**Phases completed:** 5 phases (25-29), 22 plans, 56 tasks
**Timeline:** 2026-09-06 → 2026-09-09
**Scale:** 163 files changed, +62,428/-223 lines over the milestone's git range (`v0.3..v1.3`); 102 commits.

**Delivered:** The same Gradle-only "one config line, no manual step" delivery experience v0.3 proved now
also holds for sbt and Mill, plus an honest, proven answer for scala-cli instead of silence or a false
promise. A new tool-agnostic `kettle-consumer-support` module hoists jar-classification and content-hash
cache logic out of `kettle-gradle-plugin` so no build-tool integration copy-pastes its own; real measured
scratch-project spikes locked scope (sbt 1.x, NO-GO on a shared shadow-Maven-repo mechanism) before any
tool-specific code was written; `kettle-sbt-plugin` and `kettle-mill-plugin` each deliver real,
both-scope/both-target classpath substitution, real caching, hostile-neighbour isolation, and real published
`io.arrow-kt:arrow-core` compiling and executing on a real JVM; and `docs/USAGE.md` now states scala-cli's
real architectural limit plus both copy-pasteable `scala-cli export --sbt`/`--mill` redirects, each proven
end-to-end against the real plugins. All 13 requirements Validated, 0 Pending — the milestone's own
"real-tool rung-3 evidence" bar (real build → real derived jar → real scalac compile → real JVM execution)
held for every requirement, never typecheck-only.

**Key accomplishments:**
1. `kettle-consumer-support` extracted `KotlinJarClassifier`/`DerivedJarCache` into one shared,
   tool-agnostic module, with zero regression to the existing v0.3 Gradle delivery mechanism after the
   refactor (Phase 25).
2. Real, measured scratch-project spikes — not documentation assumptions — locked sbt 1.x as the v0.4
   target and returned a NO-GO on a single cross-tool GAV-identical shadow-Maven-repo substitution idea,
   confirming three separate tool-native mechanisms were needed (Phase 26).
3. `kettle-sbt-plugin` shipped: one `addSbtPlugin(...)` line gets automatic Kettle-derived-jar substitution
   on both `Compile` and `Runtime` classpaths, content-hash cached, isolated via a genuine forked
   subprocess, validated against real published Arrow on a real JVM (Phase 27).
4. `kettle-mill-plugin` shipped: the same bar via one trait mixin, `PathRef`-cached Mill targets, isolation
   proven to hold even across Mill's own persistent daemon, validated against real published Arrow (Phase 28).
5. scala-cli users get a correct, documented, and PROVEN-to-work answer: both `export --sbt` and
   `export --mill` redirects measured working end-to-end against the real Phase 27/28 plugins on real
   forked JVMs, closing the loop this milestone opened at Phase 26 (Phase 29).
6. Milestone audit found zero critical gaps, zero orphaned requirements, and zero broken cross-phase
   wiring — every shared-module export is genuinely consumed where the design calls for it, with no
   duplicate classifier/cache logic anywhere in the three delivery-layer plugins.

---

## v0.3 Consumer-Side TASTY Generation (Shipped: 2026-09-06)

**Phases completed:** 6 phases (19-24), 36 plans
**Timeline:** 2026-09-04 → 2026-09-06
**Scale:** 517 files changed, +50,799/-2,024 lines over the milestone's git range (`v0.2..v1.2`); 177 commits.

**Delivered:** A third, architecturally distinct TASTY-generation path — Kettle-quality TASTY from an
already-published, *plain* Kotlin JVM artifact (`.class` bytecode + Kotlin `@Metadata`), with NO cooperation
from the library author and NO Kettle step in that jar's own build. Delivered as a Gradle artifact-transform
pre-step, not a scalac compiler plugin. All 22 requirements Validated, real published `io.arrow-kt:arrow-core`
consumed as its own jars compiling `-Werror` and executing on both Scala 3 matrix legs (3.3.8 LTS and 3.8.4
latest), plus a real two-kotlinc-major version-skew slice (1.9.25 vs 2.4.0) — the milestone's falsifiable
acceptance bar, confirmed with zero pickler-boundary exception at the final two phase closes.

**Key accomplishments:**
1. A measurement-first feasibility spike resolved both foundation blockers (standalone-TASTY/`.class`
   pairing; metadata-version skew) with near-zero production code before any construct-specific work began,
   producing a written GO verdict (Phase 19).
2. A new `kettle-metadata-frontend` extraction front-end (`kotlin-metadata-jvm` + ASM, no kotlinc dependency)
   reconstructs the same `kettle-model` intermediate representation the IR-based front-end produces, proven
   byte-for-byte equivalent via a differential-equivalence harness against that IR-plugin oracle — so
   `kettle-mapper` and `kettle-tasty-emitter`'s pickler + runtime-backing cores are reused unchanged
   (Phase 20).
3. The real, production `kettle-consumer` derived-jar assembler — the single riskiest new integration
   point — ships data classes, enums, and sealed hierarchies (Mirror-derivable, exhaustive matching) from a
   plain published jar, deterministically and substitution-safe, by driving the unchanged
   `RuntimeBackingPass`/`TastyAttributionPass` over `.class` files copied into a Kettle-owned work dir
   (Phase 21).
4. Extension functions, context parameters, `Mirror` derivation, metadata-version-skew tolerance, and
   signed/multi-release-jar hygiene shipped as first-class consumer-path features, with the milestone's one
   pre-blessed pickler-boundary exception (extension-operator-alias routing) (Phase 22).
5. A single Gradle plugin (`dev.kettle.consumer`) delivers derived jars automatically via a
   `@CacheableTransform` artifact transform — one configuration block + a normal `implementation(...)`
   dependency, no manual step, cached by (jar content hash, Kettle version, Scala 3 version) using Gradle's
   own transform cache (Phase 23).
6. Validated end-to-end against real published `io.arrow-kt:arrow-core:2.2.3` (zero Kettle anywhere in
   Arrow's own build) and a real second kotlinc major (1.9.25) — both Scala 3 legs, `-Ycheck:all` clean —
   with the v0.2 fidelity surface layered onto the consumer path additively ("refuse more, ship less" for
   the reach requirement only; the core Arrow validation surface cleared the bar in full, no exceptions)
   (Phase 24).

---

## v0.2 Extended Kotlin Fidelity (Shipped: 2026-09-04)

**Phases completed:** 8 phases (11-18), 29 plans
**Timeline:** 2026-08-28 → 2026-09-04
**Scale:** 222 files changed, +54,156/-1,842 lines over the milestone's git range (`v0.1..v1.1`); 192 commits.

**Delivered:** Deepened Kotlin→Scala 3 TASTY fidelity across every partial feature from v0.1's gap-closure
work plus genuinely new language constructs, closing the milestone's one architectural gap blocking
generic-constructor type inference. All 22 tickable requirements Validated on both Scala 3 matrix legs
(3.3.8 LTS and 3.8.4 latest), real kotlinc → real Kettle plugin → real scalac → real JVM, confirmed via
`examples/feature-showcase`'s falsifiable acceptance bar (Phase 18) with zero regressions found.

**Key accomplishments:**
1. Retroactively formalized 11 post-v0.1 gap-closure requirements (named args, operators, nullable types,
   delegated properties, companion factories, `internal` visibility, mutable `var` properties, function
   literals with receiver, callable references, SAM conversion) as tracked, Validated requirements, plus a
   measurement-only spike that produced a written GO verdict gating Phase 16 (Phase 11).
2. Kotlin `typealias` (monomorphic and alias-to-function-type) and interface delegation (`class X : Y by z`)
   shipped with ZERO new production code — Scala 3's own typer handles both once the underlying shape is
   emitted correctly (Phase 12).
3. Single-level Kotlin `inner class` constructible from Scala via the outer instance folded into the inner
   class's primary constructor as a leading parameter — no pickler change needed (Phase 13).
4. Default argument values completed for `copy()` partial application, non-trailing defaults, and
   constructor defaults via mask-driven forwarder synthesis — caught and fixed two real production bugs in
   the process (a nested-class `copy()` crash in scalac's pattern matcher; a constructor-default forwarder
   built against a nonexistent static method) (Phase 14).
5. Multiple upper-bound type parameters (`where T : A, T : B`) emit as genuine Scala 3 intersection types
   (`T <: A & B`); the runtime round-trip for all-interface bounds hit a real Kotlin↔Scala JVM erasure
   divergence, explicitly deferred to v2 rather than shipped half-working (Phase 15).
6. Generic-constructor type-argument inference (`Box(x)` / `new Box(x)` now infer `T`) shipped via the
   milestone's one deliberate, narrowly-scoped exception to the pickler's "Invariant 1" address-bookkeeping
   rule — plus f-bounded type parameters (`T : Comparable<T>`), both class-level and method-level ultimately
   deferred to v2 after a genuine TASTY tag-selection bug was found and the user chose refuse-and-defer over
   an in-milestone fix (Phase 16).
7. Full `@JvmInline value class` and unsigned-primitive (`UInt`/`ULong`/`UByte`/`UShort`) support via an
   erase-to-underlying mapping plus a real `.class`-scan mangled-name forwarder reaching kotlinc's actual
   compiled method — deep-cut sub-cases (nullable, non-primitive underlying, interface-implementing,
   `kotlin.Result`) safely refused with located diagnostics rather than silently mis-emitted (Phase 17).
8. The milestone's falsifiable acceptance bar: `examples/feature-showcase` extended to demonstrate every
   shipped v0.2 construct in one real Scala 3 consumer program, wired into CI on both Scala 3 matrix legs —
   the first-ever 3.3.8 run of everything Phases 14-17 verified fast-leg-only, with zero regressions found
   (Phase 18).

**Known gaps (deliberately deferred to v2, tracked):** BOUNDS-01 (all-interface intersection-bound runtime
round-trip — Kotlin↔Scala `erasedGlb` erasure divergence) and BOUNDS-02 (both class-level and method-level
f-bounds — a `classLevelTypeParam` TASTY tag bug plus the same erasure-divergence residual) — both explicit,
user-approved v2 deferrals with a located diagnostic in place, not silent gaps. See
`.planning/milestones/v0.2-REQUIREMENTS.md` and `.planning/FEATURE-PARITY.md`'s v2+ residual list.

---

## v0.1 Kotlin-to-Scala 3 TASTY Bridge (Shipped: 2026-08-28)

**Phases completed:** 10 phases, 68 plans
**Timeline:** 2026-04-08 → 2026-08-28
**Scale:** ~45,300 lines of Kotlin/Scala across `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
`kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit`; 459 files changed, +117,340/-45 lines
over the milestone's git range; 908 commits.

**Delivered:** A Kotlin compiler plugin that emits real Scala 3 TASTY, letting a Scala 3 project depend on a
Kotlin library — including Arrow — with native fidelity: case-class `apply`/`unapply`/`copy`, exhaustive
sealed-hierarchy `match`, dot-syntax extension methods, `Mirror`-based `derives` typeclass derivation, and
`given`/`using`-clause context parameters, all real-scalac-compiled and real-JVM-executed, not just
typechecked.

**Key accomplishments:**
1. A three-tier verification harness (structural parse, semantic diff, real-scalac round trip) plus a
   zero-compiler-dependency purity guard enforced by a Gradle task, not manual review (Phase 1).
2. A standalone TASTY pickler proven against real `scalac` (3.3.8 and 3.8.4) before any Kotlin IR involvement
   (Phase 2).
3. A real `KotlinCompilerPluginSupportPlugin` (`dev.kettle`) wiring the full extraction → mapping → emission
   pipeline through a real Gradle build (Phase 3).
4. Kotlin data classes and enum classes translated into genuine Scala 3 case classes/enums, executed on a
   real JVM via a real Scala 3 consumer (Phase 4).
5. Multi-file, nested Kotlin sealed hierarchies exhaustiveness-checked correctly in Scala 3 `match` at every
   level, not just the root (Phase 5).
6. Kotlin extension functions (top-level, object-member, class-member) resolving via Scala 3 dot-syntax, with
   cross-file same-name ambiguity resolved via SIP-54 on the 3.8.4 leg (Phase 6).
7. Method bodies correct at runtime via body-less `DEFDEF` + real kotlinc bytecode dispatch — no expression
   translator needed to satisfy the observable success criteria (Phase 7).
8. End-to-end validation against Arrow's real stable surface (`Either`, `Option`, `Ior`, extension functions,
   generics-with-variance) — the project's own stated acceptance bar — plus same-day fixes for three real
   rung-3 runtime gaps (FIDELITY-09/10/11) and the dominant Kotlin-function-type/collection-erasure gap
   (FIDELITY-07, 239 of 241 measured refusals) found while building `examples/arrow-showcase` (Phase 8).
9. Scala 3 and Kotlin compiler versions made configurable Gradle properties instead of hardcoded, with CI
   matrix generation and a hardcode guard (Phase 9).
10. Kotlin context parameters (`context(name: Type)`) translated into a leading Scala 3 `using` clause,
    invocable via `given` or explicit `using`, plus proof that `scala.deriving.Mirror` already works for
    Kettle-emitted types with zero dedicated Kettle-side code (Phase 10).

**Known gaps (deliberately out of v0.1 scope, tracked for a future milestone):** default/named parameters,
operator overloading, nullable-type semantics, delegated properties, `internal` visibility, `@JvmInline value
class`/unsigned primitives, function literals with receiver, functional interfaces/SAM conversion, and the
`Raise` DSL's own context-receiver-shaped surface — see `.planning/milestones/v0.1-REQUIREMENTS.md` and
`.planning/FEATURE-PARITY.md`'s Extended Fidelity table.

---
