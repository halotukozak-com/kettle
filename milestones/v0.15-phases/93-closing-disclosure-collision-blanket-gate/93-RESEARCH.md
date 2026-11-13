# Phase 93: Closing — Disclosure, Full Collision Check & Blanket Gate - Research

**Researched:** 2026-10-20
**Domain:** Milestone closing bookkeeping (docs disclosure audit, cross-library collision testing, full
regression gate) for Kettle v0.15 "Community Build"
**Confidence:** HIGH (every claim below is verified directly against this repo's own files/git history at
HEAD, not inferred from training data — this is a documentation/process phase, not a new-library domain)

## Summary

Phase 93 is pure closing bookkeeping: it writes no new engine code. Its three jobs are (1) confirm
`docs/FEATURE_PARITY.md` already discloses every skip/Partial/Blocked finding from Phases 90-92 — it does,
I cross-checked every wave's own `*-EVIDENCE-*.md` "Gaps found" section against the live file and found
zero gaps missing; (2) build ONE cross-library collision check spanning all 10 locked libraries together
(something no single wave did — each wave only combined its own 3-4), reusing the exact pattern of the
three existing `*CollisionTest.kt` files; (3) run the one full, unscoped `./gradlew build --continue`
blanket gate reserved for this phase — a command none of Phases 90-92 ran (each only ran the narrower
`:kettle-testkit:test`).

The single most important, non-obvious finding of this research: a full `git diff --stat` across the
entire milestone range (Phase 89's base commit to HEAD) is **NOT empty** — three commits touch 8
`*/src/main/*` production files. This is a real finding every one of Phases 90/91/92's own narrower,
phase-tagged "zero engine fix" checks structurally could not see (two started their own range AFTER these
commits; the third filters by `--grep='(90-0'`, which these commits don't match). I traced all three commits
by hand: they fix two of the five pre-existing baseline failure clusters named in
`kettle-gradle-build-hygiene`'s SKILL.md (dated 2026-10-17, Phases 83-87) — `DataObjectFixtureTest` and
`RequestBodyFixtureTest` — bugs that predate Phase 89 entirely and were never found by the v0.15 sweep. They
do not violate the milestone's scope override (which only covers gaps the sweep itself found), but they DO
mean the "zero regression" baseline for this phase's own full blanket gate has shrunk from 5 clusters to 3,
and the planner/executor must not do a naive "is the diff empty" check for success criterion #4 — it must
trace each commit and confirm none fixes a Phase-90-92 sweep finding, exactly as this research already did.

**Primary recommendation:** 2 plans. Plan 1: FEATURE_PARITY completeness re-confirmation (already verified
clean by this research, so this plan's job is to make that verification reproducible/citable in the phase's
own artifacts, not to add new rows) + the full-10-library collision test. Plan 2: the closing plan — full
blanket gate, the corrected zero-engine-fix verification (tracing the 3 non-empty-diff commits, not just
asserting emptiness), COMMUNITY-13 tick, and milestone-close bookkeeping.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COMMUNITY-13 | Every per-library finding from COMMUNITY-03 through COMMUNITY-12 disclosed in `docs/FEATURE_PARITY.md` as a Known gap (not fixed inline); a dedicated cross-library integration/collision check across ALL 10 derived libraries together confirms or discloses package-namespace collisions; one full blanket-gate run (reserved for this phase only) confirms zero regression | This file's "FEATURE_PARITY.md completeness audit" section confirms the disclosure half is already done (cites the exact existing bullets); the "Full 10-library collision check design" section gives the concrete mechanism to build the collision half; the "Blanket gate" section gives the exact command and the corrected 3-cluster zero-regression baseline |

</phase_requirements>

## Binding Scope Override (quoted verbatim)

From `.planning/ROADMAP.md`'s v0.15 overview (the paragraph immediately above the Phase 89 section):

> "**Scope override — confirmed with the user 2026-10-18, stated here because it governs every sweep-wave
> phase below:** this project's standing executor conventions (Rule 1, "a bug found mid-plan is in scope,
> fix it"; Rule 3, "a blocking issue gets an auto-fix") are explicitly OVERRIDDEN for this milestone. Any
> real Kettle engine gap found while deriving, compiling, or smoke-testing a swept library in Phases 90, 91,
> or 92 is NOT in scope to fix under Rule 1 or Rule 3 — it gets disclosed as a Known gap in
> `docs/FEATURE_PARITY.md` and recorded in the owning phase's own closing evidence, exactly as the 4-way
> failure taxonomy requires, and left for a dedicated future fix milestone. This is a deliberate,
> user-confirmed scope decision (matching v0.13 → v0.14's precedent), not an oversight, and a plan-checker/
> executor encountering a real gap in Phases 90-92 must not silently fall back to the standing auto-fix
> convention."

Note its precise scope: it only covers gaps "found while deriving, compiling, or smoke-testing a swept
library in Phases 90, 91, or 92." It does NOT cover — and therefore does not forbid fixing — a pre-existing
engine bug from an earlier milestone that happens to get fixed during the same calendar window (see "Zero
engine fix, independently verified" below; this is exactly the situation found).

Restate this override verbatim in every Phase 93 planner/plan-checker/executor prompt — subagents do not
inherit it (`kettle-gsd-phase-workflow` skill, "Sweep milestones: scope override").

## The locked 10-library list and final verdicts (independently verified against REQUIREMENTS.md)

Verified by reading `.planning/REQUIREMENTS.md`'s own COMMUNITY-03..12 bullets and its Traceability table
(lines 137-146), and cross-checked against `.planning/phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md`'s
locked candidate table (§1) for exact coordinates/phase ownership. All 10 match the task's own list exactly
— verified, not assumed:

| # | Library | Exact Maven coordinate | Owning phase | Verdict |
|---|---------|------------------------|--------------|---------|
| 1 | `kotlinx-serialization-json` | `org.jetbrains.kotlinx:kotlinx-serialization-json-jvm:1.11.0` | 90 | PARTIAL |
| 2 | `jackson-module-kotlin` | `com.fasterxml.jackson.module:jackson-module-kotlin:2.22.4` | 90 | PARTIAL |
| 3 | `moshi-kotlin` | `com.squareup.moshi:moshi-kotlin:1.15.2` | 90 | BLOCKED |
| 4 | `exposed-core` | `org.jetbrains.exposed:exposed-core:1.6.0` | 90 | PARTIAL |
| 5 | `kotlinx-collections-immutable` | `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.5.2` | 91 | PARTIAL |
| 6 | `kotlin-logging` | `io.github.oshai:kotlin-logging-jvm:8.0.4` | 91 | PARTIAL |
| 7 | `kotlinx-html` | `org.jetbrains.kotlinx:kotlinx-html-jvm:0.12.0` | 91 | PARTIAL |
| 8 | `koin-core` | `io.insert-koin:koin-core-jvm:4.2.2` | 91 | PARTIAL |
| 9 | `kotlinx-coroutines-core` | `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.11.0` | 92 | FULL PASS |
| 10 | `kotlinx-datetime` | `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` | 92 | FULL PASS |

8 PARTIAL/BLOCKED, 2 FULL PASS. `moshi-kotlin` is the ONE library whose own headline jar aborts whole-jar
derivation (`DerivedJarAssembler.assemble` throws before returning a report) — it contributes ZERO derived
jar to any collision check, by design, not a bug in Phase 93's own check (see below).

## FEATURE_PARITY.md completeness audit (performed now, result: clean)

I cross-referenced every one of the three waves' own `90/91/92-EVIDENCE-*.md` "Gaps found" sections against
`docs/FEATURE_PARITY.md`'s "Known gaps and limitations found along the way" section (lines 263-519) line by
line. Every gap has a corresponding bullet, with matching symptom text and the same real evidence-file
citation:

| Gap (wave evidence file) | FEATURE_PARITY.md bullet (line anchor at HEAD) |
|---|---|
| exposed-core: `Table` subclass compile failure (`UuidVersion` dangling reference) | line 328 |
| exposed-core: `ComparisonOp` upcast compile failure (`OpBoolean` dangling reference) | line 341 |
| kotlinx-serialization-json: `Json.Default` unreachable (package name collision) | line 352 |
| kotlinx-serialization-json: `JsonObject` Map-delegation members invisible | line 365 |
| jackson-module-kotlin: entire reified-generics family unreachable | line 375 |
| moshi-kotlin: whole-jar derivation abort | line 387 |
| kotlinx-collections-immutable: unresolved-supertype-classifier member loss | line 401 |
| kotlin-logging: `var` property assignment crashes `scalac` | line 420 |
| kotlinx-html: 3 independent reasons the receiver-lambda DSL is unreachable | line 433 |
| koin-core: 7 reified refusals + `KoinJavaComponent` static-only-object gap | lines 455, 465 |
| koin-core (incidental): `ConsumerJarOracle.kotlinStdlibJar` cross-cutting infra gap | line 480 |
| kotlinx-coroutines-core / kotlinx-datetime re-confirmation (zero new gap; one disclosed non-Kettle `Instant.plus`/`minus` dotty-codegen limitation) | line 500 |

**Result: zero gaps found in any wave's own evidence file are missing from `docs/FEATURE_PARITY.md`.** The
planner should NOT budget a task for "find and add missing disclosures" — there is nothing to add. The
closing plan's job for success criterion #1 is to RECORD this cross-check (so it is citable, reproducible
evidence in the phase's own artifacts, e.g. `93-GATE-EVIDENCE.md` or a dedicated disclosure-audit file), not
to edit `docs/FEATURE_PARITY.md` itself. Do not assume a gap is missing and go looking for one to invent —
there genuinely is none.

One minor, optional polish item (not a disclosure gap, and NOT required by COMMUNITY-13's wording): two
unrelated engine fixes landed mid-milestone (see "Zero engine fix" section below) that are not yet reflected
in `docs/FEATURE_PARITY.md`'s existing "data object" (line 194) and "Concrete `open` methods" (line 196)
rows. These predate the v0.15 sweep and are out of COMMUNITY-13's scope; flag them to the user as a
candidate line item for the post-milestone audit (see "What happens after Phase 93 closes" below), not as
a Phase-93 task.

## Full 10-library collision check: concrete design

### Why this needs its own new test, not a reuse of an existing one

Each of the three existing collision tests (`JsonReflectiveLibrariesCollisionTest.kt`,
`CollectionsLoggingHtmlKoinCollisionTest.kt`, `CoroutinesDatetimeCollisionTest.kt`, all in
`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/`) only combines its OWN wave's 3-4 jars (3, 4,
and 2 respectively — moshi-kotlin is excluded from wave 1's count because it never derives). None combines
all 9 derivable jars together. Package-namespace collisions are a cross-cutting, classpath-wide property
(Arrow's `Either.kt`/`Result.kt` cross-file `flatMap` merge failure and http4k's two routing modules already
proved this is a real, repeatable failure mode — see `docs/FEATURE_PARITY.md` line 277-ish and the kettle-
toplevel-name-collisions skill) — a pairwise-within-wave check cannot rule out a collision between, say,
`kotlinx-serialization-json`'s package facade and `kotlinx-html`'s (different waves, never checked together
until now).

### Exact mechanism (mirror, don't reinvent)

All three existing collision tests share one shape (verified by reading all three files in full): a flat
JUnit class, file-private helpers (`classAndTastyEntries`, `packageFacadeDirectories`, `artifactKey`,
`dedupeByHighestVersion`), one `@Test` method that:

1. Reads each library's resolved-file system property (e.g. `kettle.kotlinxSerializationJsonJvm.files`),
   selects the exact headline jar by filename, keeps the rest as siblings.
2. Calls `DerivedJarAssembler.assemble(plainJar, classpath = siblings, workRoot, outJar)` once per library,
   independently (not reaching into another module's own derivation, per `CoroutinesDatetimeCollisionTest`'s
   own KDoc rationale).
3. Collects every derived jar's `.class`/`.tasty` entries (excluding `META-INF/`) and asserts zero entry
   path is shared by more than one jar.
4. Collects every derived jar's `$package.tasty`-bearing directories (= Scala packages receiving a package
   facade) and asserts zero directory is shared by more than one jar.
5. De-duplicates the union of every library's own resolved siblings by artifact name, keeping the highest
   version (`dedupeByHighestVersion` — handles e.g. `kotlin-stdlib`/`annotations` appearing in multiple
   libraries' sibling lists at the same or different versions).
6. Writes ONE small Scala source combining one already-passing call per library (reusing the exact call
   shape each library's own proof test already demonstrated PASS — never one of a library's own disclosed
   gaps), compiles it with `ConsumerJarOracle.compileAgainst(...)` against all derived jars + de-duplicated
   siblings, asserts `-Werror` success AND that the compiler output does not contain the literal string
   `"Toplevel definition"` (Dotty's own exact package-merge-collision wording).
7. Executes the combined call via `ScalaOracle.invokeObjectMethod(...)` and asserts the exact expected
   concatenated string.

### What changes for a full-10 version (`AllLibrariesCollisionTest.kt`, new file)

- **9 `DerivedJarAssembler.assemble` calls, not 10** — `moshi-kotlin` is explicitly excluded: its headline
  jar aborts whole-jar derivation (confirmed, same `RuntimeBackingPass would silently no-op` message
  `90-05`/`JsonReflectiveLibrariesCollisionTest` already pinned). State this explicitly in the test's own
  KDoc and in the collision-check narrative: moshi contributes zero jar, by design, not a check failure.
  Wave 1's own collision test already set this precedent (`JSON-WAVE-DERIVED-JARS` lists only 3 of its 4
  libraries) — Phase 93 extends the identical precedent to 9 of 10.
- **Combine the 9 libraries' own resolved-file system properties**, one `filesFor(...)`/`selectHeadline(...)`
  pair per library, reusing the exact property names and exact headline filenames already locked in
  `89-ACCEPTANCE-TEMPLATE.md` §1 (table above) — these never change between waves.
- **`koin-core`'s classpath-only `koinModuleFixture` jar** must be carried into the combined classpath too
  (needed only for the koin-core half of the combined probe call, exactly as `CollectionsLoggingHtmlKoinCollisionTest`
  already does) — read it via `System.getProperty("kettle.koinModuleFixture.jar")`.
- **`kotlinx-coroutines-core`'s combined probe call needs `kettleRuntimeJar`** on the classpath too (same
  `Class.forName("dev.kettle.runtime.FutureContinuation").protectionDomain...` trick
  `CoroutinesDatetimeCollisionTest` already uses) — suspend-fn-shaped members reference Kettle's
  `CoroutineSuspended` marker type even for a non-suspending call site.
- **The combined Scala source is the union of all three waves' own existing `combinedSrc` objects** — one
  object per library, each body copied verbatim from the corresponding existing collision test (or from
  that library's own `*RealLibraryConsumerProofTest.kt`/proof test if simpler), concatenated in one
  `Combined.run` that concatenates all 9 (never include moshi — there is no derived jar to call into).
  Do not invent new call shapes; every one of the 9 already has an established PASS from its own wave.
- **Sibling de-duplication across all 9 libraries at once** is the real new risk this check validates that
  no per-wave check could: `kotlin-stdlib-2.4.20.jar` and `annotations-13.0.jar`/`annotations-23.0.0.jar`
  appear as siblings across multiple waves (confirmed: wave 1 uses `annotations-23.0.0.jar`, waves 2/3 use
  `annotations-13.0.jar` — a genuinely different version string for the same artifact across waves,
  something no single wave's own collision check could see). `dedupeByHighestVersion` already handles this
  by construction (keeps the lexicographically-highest file name per artifact key), but the executor should
  explicitly print and inspect the de-duplicated union list and confirm no runtime failure traces to this
  choice (a taxonomy-4 scope note per the locked acceptance template §6, not a collision finding, if one
  ever surfaces — none is expected based on the 3 per-wave runs already showing "no version clash
  observed").
- **Expected positive result:** `ALL-LIBRARIES-DUPLICATE-ENTRIES: []`, `ALL-LIBRARIES-SHARED-FACADE-PACKAGES: []`,
  a clean `-Werror` combined compile with no `"Toplevel definition"` string, and a combined execution
  returning the exact concatenation of all 9 libraries' own already-passing values (in order: serialization-
  json's sealed-polymorphic round trip, jackson's reflective-construction round trip, exposed-core's
  QueryBuilder DSL call, collections-immutable's `persistentListOf`/`add` round trip, kotlin-logging's
  logger-factory name resolution, kotlinx-html's `createHTML()` Boolean-default equality, koin-core's
  non-reified `GlobalContext`/`Koin.get` retrieval, coroutines-core's `CompletableDeferred` round trip,
  datetime's `LocalDate` common+jvm round trip).
- **Timeout:** the three existing tests all use `@Timeout(value = 40, unit = TimeUnit.MINUTES)` on this one
  method (9 real derivations + one combined compile + one JVM execution). A 9-library version is likely to
  need a timeout at least as large; measure the actual wall-clock on the first run rather than guessing.

### Candidate file location and name

New file: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/AllLibrariesCollisionTest.kt` — flat
class, no base class, matching every project convention already established (`kettle-gsd-phase-workflow`
skill explicitly declined a shared JUnit base class for this sweep's test files at scoping time; honor
that). Before creating it, Glob `consumer/` to confirm no such file already exists (it does not, as of this
research).

## Blanket gate: command and "zero regression" definition (concrete, with a corrected baseline)

### The reserved command

`./gradlew build --continue` — the single-leg full build (confirmed: `kettleScalaLtsVersion` =
`kettleScalaLatestVersion` = `3.9.0` in `gradle.properties`, so there is no second leg; do not pass
`-PscalaTestVersion`). This is the exact command every prior phase's own closing gate has used (Phases
84-88, confirmed by reading their own `*-GATE-EVIDENCE.md`/`*-VALIDATION.md` files) and the one the
`kettle-gradle-build-hygiene` skill names as taking "about an hour" on this single-leg matrix. None of
Phases 89-92 ran it — each only ran the narrower `./gradlew :kettle-testkit:test --rerun --console=plain`
(confirmed in all three `*-GATE-EVIDENCE.md`'s own "Module gate" sections) — so Phase 93 is genuinely the
first and only run of this command in the whole v0.15 milestone, exactly matching ROADMAP SC3's own wording
("reserved for this phase only, not run per-wave").

CI's own combined invocation additionally runs `:kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20`
(the two older-Kotlin-line legs) alongside `build` — reuse that too if reproducing the exact CI gate is
wanted, but every prior phase's own closing-gate precedent used `./gradlew build --continue` alone, so that
is the minimum bar this phase must match.

### The baseline has changed mid-milestone — use 3 clusters, not the stale 5

`kettle-gradle-build-hygiene`'s own SKILL.md documents a "standing baseline (dated 2026-10-17, gate runs of
Phases 83-87)" of 5 pre-existing failure clusters. Phase 87's own `87-GATE-EVIDENCE.md` (the most recent
full-gate run before v0.15 started, 2026-10-17) names all 5 with exact error text:

1. `kettle-runtime:compileTestScala` — Continuation SPI mismatch (`resumeWith` signature/`@targetName`)
2. `KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements` — `IllegalArgumentException: Required value was null`
3. `DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match` — `IncompatibleClassChangeError: class kettle.dataobj.Dot$ cannot implement sealed interface kettle.dataobj.Shape2`
4. `RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members` — missing `@targetName` on `kindLike`; this test's OWN assertion message literally states "Before the fix this is the required RED", naming an in-flight fix
5. `MillPluginArrowValidationTest` / `SbtPluginArrowValidationTest` — `kotlin-stdlib` jar sha256 mismatch (already disclosed, cross-environment, unrelated)

**Clusters 3 and 4 are now fixed.** I verified this directly: two commits land in the repo mid-milestone —

- `6aa5b064` (2026-10-18 19:11, "fix(emitter): add object facades to sealed interfaces' PermittedSubclasses")
  fixes exactly cluster 3's symptom (`Dot$`/`Shape2`/`PermittedSubclasses`, verbatim match to the error text
  above).
- `864fe43c` + `0a8a5aff` (2026-10-19 16:38-39, "feat(metadata-frontend): tell inherited abstract properties
  from fresh ones on jar input" + "fix(mapper,emitter): bridge a fresh abstract class property instead of
  aliasing it") fixes exactly cluster 4's symptom (`kindLike`/`@targetName`/`getKindLike`, verbatim match).

Confirmation: Phase 90's own `90-GATE-EVIDENCE.md` already independently observed both tests now PASS in its
own scoped `:kettle-testkit:test` run, but mischaracterized it ("whatever made them historically flaky is
not reproducing on this run") rather than identifying the actual fix commits — because Phase 90's own
"Zero engine fix" check used `git log 0a8a5aff..HEAD --grep='(90-0'`, a range that starts AFTER these two
commits (excluding them from its own view by construction) and additionally filters by a phase-tag grep
that neither commit's message matches anyway. Phase 91 and 92's own equivalent checks use base commits
(`cc61b4c2`, `661b646a`) that are chronologically after all three fix commits, so they could never have seen
them either. **Phase 93 is the first check with a wide-enough range (Phase 89's own base, `b95c2945`, to
HEAD) and no phase-tag filter to surface them at all** — exactly matching the task's own prediction that
each per-phase check "only covered its own wave's 3-4 libraries"/"only checked their own phase's range."

**Corrected zero-regression baseline for Phase 93's own full gate: expect exactly 3 pre-existing clusters**
(1, 2, 5 above), confirmed still-present as of HEAD only to the extent that nothing in Phases 89-92's own
commits touched `kettle-runtime/src/test`, `KettleKmpGroundTruthDualTargetTest`, or the Mill/Sbt Arrow
validation tests (confirmed: none of the 8 changed `*/src/main/*` files in this milestone's diff touch
those areas). If the full gate shows `DataObjectFixtureTest`/`RequestBodyFixtureTest` failing again, OR any
NEW failure beyond these 3 named clusters, that is a genuine regression requiring investigation before
`/gsd:verify-work` — not something to wave through as "matches the old baseline," because the old baseline
is now stale. Re-confirm each of the 3 remaining clusters the same way Phase 87 did: reproduce fresh on a
disposable worktree at Phase 89's own base commit (`b95c2945`) with `--rerun`, and diff the error text
byte-for-byte.

### Success criterion #3 ("zero regression") — precise operational definition

PASS when: `./gradlew build --continue` is red with EXACTLY the 3 named pre-existing clusters (byte-for-byte
matching error text reproduced on a disposable worktree at commit `b95c2945`), AND zero additional failing
test beyond those 3. FAIL (regression) when any other test fails, or when a previously-passing test now
fails, or when one of the 3 named clusters' error text has changed shape (a different exception/message than
previously recorded — that would mean something ELSE broke it, not the same pre-existing cause).

## Zero engine fix (success criterion #4) — independently verified right now

I ran this myself, as the task required, rather than trusting any per-phase verifier:

```
BASE89=b95c29455c8a45963051cb05e0391f037fa3f4c7   # parent of Phase 89's own first commit (f13991ab~1)
HEAD=e5d89500b5ca5bbf892b69e068503dee281107ae       # at research time
git diff --stat $BASE89..HEAD -- '*/src/main/*'
```

Result: **NOT empty.** 8 files, 3 commits, 210 insertions / 43 deletions:

| Commit | File(s) | What it fixes |
|---|---|---|
| `6aa5b064` (2026-10-18 19:11) | `kettle-tasty-emitter/.../classfile/ClassFileEditor.kt`, `RuntimeBackingPass.kt` | Sealed-interface `PermittedSubclasses` patching for module facades — fixes baseline cluster 3 (`DataObjectFixtureTest`) |
| `864fe43c` (2026-10-19 16:38) | `kettle-metadata-frontend/.../InheritedPropertyNames.kt` (new), `MetadataClassExtractor.kt` | Tells inherited-vs-fresh abstract properties apart on jar input |
| `0a8a5aff` (2026-10-19 16:38) | `kettle-mapper/.../KotlinToScala3Mapper.kt`, `kettle-tasty-emitter/.../DirectBoxBridgeRuntimeBacking.kt`, `RuntimeBackingSpec.kt`, `pickle/Scala3TreePickler.kt` | Bridges a fresh abstract class property instead of aliasing it — together with `864fe43c`, fixes baseline cluster 4 (`RequestBodyFixtureTest`) |

**None of these three commits is a fix for a gap found by Phases 90-92's own sweep.** I confirmed this two
ways: (a) their commit dates/positions — `6aa5b064` lands ONE MINUTE before Phase 90's own research commit
even starts (`3e93a0b9` at 19:12 same day), and `864fe43c`/`0a8a5aff` land before any of Phase 90's own
per-library findings were measured (the earliest sweep verdict, exposed-core's, isn't recorded until
`c57464bc` at 17:20 the next day); a fix cannot disclose-and-then-secretly-fix a finding that didn't exist
yet. (b) their content — both fixes are about sealed-interface `object` facades and abstract-property
aliasing, mechanisms that appear nowhere in any of the 10 libraries' own disclosed Known-gap text (verified
by grep against `docs/FEATURE_PARITY.md`'s Known-gaps section — zero mention of `PermittedSubclasses`,
`data object`+sealed-interface matching, or abstract-property `@targetName` bridging among any of the 10
libraries' disclosures). Both commits instead fix the two pre-existing Phase-83-87 baseline failures named
above — bugs that predate Phase 89 and the v0.15 milestone's own scope override entirely.

**Conclusion: success criterion #4 holds TRUE** — zero engine fix exists for any gap the v0.15 sweep itself
found — but a literal, un-nuanced "is `git diff --stat $BASE..HEAD -- '*/src/main/*'` empty" check would
wrongly report FALSE. **The planner must write this as an explicit, two-step verification task**: (1) run
the full-range diff and enumerate every changed file/commit (it will NOT be empty); (2) for each one,
confirm by commit message + content inspection that it fixes a PRE-EXISTING, pre-Phase-89 bug (name it) and
not a Phase-90-92 sweep disclosure (grep `docs/FEATURE_PARITY.md`'s Known-gaps section for the fix's own
symptom terms and confirm zero match). Do not let the executor shortcut this to "diff is empty, PASS" —
that would be a false claim contradicted by `git diff --stat` itself, and do not let it shortcut to "diff
is non-empty, FAIL" either — that would be a false regression report for an unrelated, legitimate fix.

## Recommended plan breakdown: 2 plans

**Plan 1 — Disclosure re-confirmation + full-10 collision check.**
- Task: record this research's own FEATURE_PARITY.md completeness cross-check as phase evidence (no doc
  edits needed — see above; this is a re-confirmation task, not a fix-the-gaps task).
- Task: write `AllLibrariesCollisionTest.kt` per the concrete design above, run it, record
  `93-GATE-EVIDENCE.md`'s own "Cross-library collision check" section (mirroring the exact format of the
  three prior waves' own sections).

**Plan 2 — Blanket gate + zero-engine-fix verification + closing bookkeeping.**
- Task: run `./gradlew build --continue` fresh (expect ~1 hour), reproduce the 3 corrected pre-existing
  clusters on a disposable worktree at `b95c2945` exactly as Phase 87 did, record `93-GATE-EVIDENCE.md`'s
  "Module gate"/full-gate section.
- Task: run the corrected two-step zero-engine-fix verification (full-range diff + per-commit attribution,
  not a naive emptiness check), record it in `93-GATE-EVIDENCE.md`.
- Task: tick COMMUNITY-13 in REQUIREMENTS.md, update the Traceability table, hand-edit ROADMAP.md/STATE.md
  per the `kettle-gsd-phase-workflow` skill's tooling-hazard rule (never run `gsd-tools` write subcommands;
  never run `milestone complete`/`phase complete`), archive the milestone (ROADMAP, REQUIREMENTS, PROJECT,
  MILESTONES, STATE, git tag — all hand-edited).

**Why 2, not 1 or 3:** The collision-check build (Plan 1) and the ~1-hour full blanket gate (Plan 2) are
sequenceable but independent pieces of work with very different wall-clock profiles; splitting them lets
the collision-test authoring/debugging happen without blocking on or contending with the long gate's shared
`build/` state (per `kettle-gradle-build-hygiene`'s "Parallel builds" guidance — a new test file touching
`kettle-testkit` would contend with a concurrent full-repo `build` in the same tree). A 3rd plan is not
justified: the disclosure audit found nothing to fix (folds into Plan 1 as a cheap recording task) and the
zero-engine-fix verification is a natural companion to the gate itself (same evidence file, same closing
plan). This matches the milestone's own stated intent to bound itself to "5 phase closes total" and avoid
"the full blanket gate" as a recurring fixed cost — one gate run, done once, in the closing plan.

## What happens after Phase 93 closes

Per the `kettle-gsd-phase-workflow` skill's "Post-milestone audit (major versions only)" section: before
scoping the next milestone, run a read-only three-pass audit into
`.planning/research/post-v0.15-repo-audit.md` — (1) cleanup/refactor candidates with file:line, (2) bugs and
non-working things including scope constraints that blocked fixes, (3) parity ideas from the work just
shipped. v0.15 is a minor-but-substantial ("Community Build") milestone in the same class as v0.13/v0.14, so
this audit applies (skip only applies to point releases). The user's own
`project_kettle_v2_6_community_build_gap_candidates` memory note already tracks a growing pool of real
engine gaps disclosed-not-fixed during v0.15's own sweep (Phases 90-92) — this is exactly the seed list the
post-milestone audit's "bugs and non-working things" pass should start from and extend, and it is exactly
the pool the NEXT milestone (a dedicated fix milestone, mirroring the v0.13 → v0.14 precedent the ROADMAP
itself cites) should scope from. Two additional items for that audit's "bugs" pass, found incidentally by
this research and NOT part of v0.15's own scope: the `data object`/sealed-interface and abstract-class-
property fixes (commits `6aa5b064`, `864fe43c`, `0a8a5aff`) landed without their own dedicated FEATURE_PARITY.md
rows — the existing "data object" (line 194) and "Concrete `open` methods" (line 196) rows could be
sharpened to cite them, a small polish item for the audit's "cleanup" pass, not a Phase-93 blocker.

## Sources

### Primary (HIGH confidence — direct repo inspection at HEAD)
- `.planning/ROADMAP.md` (milestone overview, scope override, Phase 93's own ROADMAP section)
- `.planning/REQUIREMENTS.md` (COMMUNITY-01..13, Traceability table)
- `docs/FEATURE_PARITY.md` (full read, both the supported-constructs tables and the Known-gaps section)
- `.planning/phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md`, `89-RESOLUTION-EVIDENCE.md`
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-GATE-EVIDENCE.md` and all 5 `90-EVIDENCE-*.md` files
- `.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-GATE-EVIDENCE.md` and all 4 `91-EVIDENCE-*.md` files
- `.planning/phases/92-sweep-wave-3-coroutines-datetime-reconfirmation/92-GATE-EVIDENCE.md` and both `92-EVIDENCE-*.md` files
- `.planning/phases/87-default-argument-arbitrary-subset-omission/87-GATE-EVIDENCE.md` (the most recent pre-v0.15 full-gate baseline)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JsonReflectiveLibrariesCollisionTest.kt`,
  `CollectionsLoggingHtmlKoinCollisionTest.kt`, `CoroutinesDatetimeCollisionTest.kt` (full file reads)
- `.github/workflows/ci.yml` (full-gate command precedent)
- `.claude/skills/kettle-gsd-phase-workflow/SKILL.md`, `.claude/skills/kettle-gradle-build-hygiene/SKILL.md`
- `git log`/`git diff`/`git show` run directly against this repo at HEAD (commit `e5d89500`), base `b95c2945`

### Secondary / Tertiary
None used — this phase's domain is entirely this repo's own history and documents; no external library or
web-search claim was needed.

## Metadata

**Confidence breakdown:**
- 10-library list and verdicts: HIGH — read directly from REQUIREMENTS.md and cross-checked against 89-ACCEPTANCE-TEMPLATE.md
- FEATURE_PARITY.md completeness: HIGH — every wave's own evidence file read and matched line-by-line
- Collision-check design: HIGH — based on reading all three existing implementations in full, extending the identical pattern
- Blanket-gate baseline and zero-engine-fix finding: HIGH — independently reproduced via git log/diff/show, cross-verified against Phase 87's own byte-for-byte error text and the two fix commits' own content

**Research date:** 2026-10-20
**Valid until:** This is a closing-phase research file tied to a specific commit range (`b95c2945..e5d89500`);
it is valid only until the next commit lands on master. If Phase 93's own execution is delayed and more
commits land first, re-run the zero-engine-fix diff and the gate-baseline reproduction before trusting the
figures above.
