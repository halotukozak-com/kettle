# Requirements: Kettle — v2.12 Community Build Round 2 & v2.11 Residual Cleanup

**Defined:** 2026-11-06
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency — whether built with Kettle
(compiler-plugin path) or simply published as a plain jar (consumer-side path) — and `scalac` resolves and
typechecks it directly from Kettle-generated TASTY, with no Java-interop fallback needed. v2.12 runs three
threads: (A) a second real-library community-build sweep, extending v2.6's "measure the broader Kotlin/JVM
ecosystem, disclose don't fix" bar to libraries v2.6 didn't cover; (B) closes out the small subset of
v2.11's disclosed tech-debt residuals that are genuinely actionable now (not blocked on a concurrent
session, not an intentional sanctioned decision); and (C) a user-initiated, mid-scoping addition — migrate
the 292 raw `ScalaOracle.compile(` test call sites (127 files) into the `ConsumerFixture`/`TastyDumpFixture`
folder pattern where they genuinely fit it, measured and batched rather than assumed.

Scope confirmed with the user 2026-11-06 across two exchanges: first "kontynuuj tę listę" (build the
milestone from the v2.11 residual list), then an unprompted follow-up asking whether to also run a second
community-build sweep — resolved via AskUserQuestion to combine both threads rather than choosing one.

## v1 Requirements

### Community Build Round 2 (COMMUNITY2)

A second sweep of real, published, popular Kotlin/JVM libraries through the same real derive → real-
`scalac`-compile → real-JVM-execution bar v2.6 established, honestly disclosing any new engine gap found
(per v2.6's own binding scope override: find and disclose this round, fix in a dedicated future milestone,
not inline). Already real-library-validated (NOT candidates): `arrow-core`, `http4k-core`,
`kotlinx-serialization-json`, `exposed-core`, `moshi-kotlin`, `kotlinx-collections-immutable`,
`kotlin-logging`, `kotlinx-html`, `koin-core`, `kotlinx-coroutines-core`, `kotlinx-datetime`.

- [x] **COMMUNITY2-01**: Candidate list locked 2026-11-07 by Phase 131's research (all 8 coordinates
  verified live against repo1.maven.org): `io.ktor:ktor-server-core-jvm:3.6.1` (+ `ktor-server-test-host-jvm`
  for an in-process smoke test), `io.kotest:kotest-assertions-core-jvm:6.2.6`, `io.mockk:mockk-jvm:1.14.11`,
  `com.squareup.okio:okio-jvm:3.18.2`, `app.cash.sqldelight:runtime-jvm:2.4.1` (DSL-construction-only scope,
  no live DB), `io.arrow-kt:arrow-fx-coroutines-jvm:2.3.0`, `org.jetbrains.kotlinx:kotlinx-io-core-jvm:0.9.2`,
  and `com.github.ajalt.clikt:clikt-jvm:5.1.0` (swapped in for the originally-tentative
  `jackson-module-kotlin`, confirmed a duplicate of v2.6 Phase 90's `COMMUNITY-04`). **Disclosed, not a
  contradiction:** MockK and Kotest were both named in v2.6-REQUIREMENTS.md's own Out of Scope table as
  "Tier-2/3 stretch candidates" (test-scope libraries, weaker consumer-dependency fit) — exactly the
  "available... if ever needed" status that makes them legitimate picks for THIS round, not a reversal of
  that decision. Locked in .planning/phases/131-foundation-candidate-lock-harness/131-ACCEPTANCE-TEMPLATE.md;
  resolution evidence in 131-RESOLUTION-EVIDENCE.md.
- [x] **COMMUNITY2-02**: Ktor (`ktor-server-core-jvm`) measured end-to-end (real derive → real-scalac-compile
  → real-JVM smoke test via `ktor-server-test-host-jvm`'s in-process routing, both Scala 3 matrix legs),
  landing a FULL PASS or an honestly disclosed PARTIAL/BLOCKED per the 4-way failure taxonomy v2.6
  established. -- **Complete (measured FULL PASS)**, Phase 132; 3/3 tests green (derived `route` extension method returns `admin`, in-process `testApplication` round trip returns `hello, kettle`); single Scala leg. Measured in 132-GATE-EVIDENCE.md.
- [x] **COMMUNITY2-03**: Kotest (`kotest-assertions-core-jvm`, matcher DSL only — scope narrowed off
  `Spec`-class JUnit5-`TestEngine`-discovered hierarchies, which don't fit Kettle's `ConsumerJarOracle`
  call pattern) measured end-to-end, same bar. -- **Complete (measured FULL PASS)**, Phase 133; 6/6 value assertions plus the confirmed reified no-arg boundary.
- [x] **COMMUNITY2-04**: MockK (`mockk-jvm`, smoke-tested via `MockKDsl`'s non-reified fallback entry points
  — `internalMockk`/`internalEvery`/`internalVerify` — mirroring the `koin-core` reified-boundary
  precedent) measured end-to-end, same bar. -- **Complete (measured FULL PASS)**, Phase 132; 3/3 tests green (mock built via `internalMockkClass`, stubbed via `internalEvery`, verified via `internalVerify`; headline `mockk<T>()`/`mockkClass` unreachable from Scala and disclosed). Measured in 132-GATE-EVIDENCE.md.
- [ ] **COMMUNITY2-05**: Okio (`okio-jvm`) measured end-to-end, same bar. -- **Complete (measured PARTIAL)**, Phase 133; 6/8 assertions pass, primitive-vararg `ByteString.of` refused at derivation and disclosed.
- [x] **COMMUNITY2-06**: `clikt-jvm` (the swap-in replacing the duplicate `jackson-module-kotlin`
  candidate — a delegated-property CLI DSL, a genuinely new construct category) measured end-to-end, same
  bar. -- **Complete (measured FULL PASS)**, Phase 132; 2/2 tests green (Scala `CliktCommand` subclass parses a real argv, returns `kettle|hi|smoke`). Measured in 132-GATE-EVIDENCE.md.
- [ ] **COMMUNITY2-07**: SQLDelight (`sqldelight:runtime-jvm`, DSL-construction-only scope — a hand-written
  `SqlDriver` stub, no live DB, no generated-code Gradle plugin invocation) measured end-to-end, same bar. -- **Complete (measured PARTIAL)**, Phase 133; `EnumColumnAdapter` passes, generic `QueryResult.Value` refused, and a Scala implementation of `QueryResult`/`SqlDriver` fails at runtime (`$init$` and interface-vararg `NoSuchMethodError`); disclosed.
- [ ] **COMMUNITY2-08**: `arrow-fx-coroutines-jvm` (pulls `arrow-core-jvm:2.3.0`, newer than the `2.2.3`
  already validated at v2.5 — classpath-only, not new coverage on its own) measured end-to-end, same bar. -- **Complete (measured PARTIAL)**, Phase 132; 4/4 tests green, but every `parZip` overload is refused at derivation (suspend function with a default-valued parameter) and is reached through the plain Java `ParZipKt`; `ExitCase` and `CountDownLatch` pass on the derived surface. Measured in 132-GATE-EVIDENCE.md.
- [x] **COMMUNITY2-09**: `kotlinx-io-core-jvm` measured end-to-end, same bar. -- **Complete (measured FULL PASS)**, Phase 133; 5/5 value assertions.
- [x] **COMMUNITY2-10**: Every finding from COMMUNITY2-02..09 disclosed in `docs/FEATURE_PARITY.md`'s Known
  Gaps, a cross-library integration/collision check across all this round's derived jars confirms zero
  cross-library interference, and the milestone's own before/after blanket gate shows zero engine `src/main`
  changes (diagnostic-only round, matching v2.6's binding scope override). -- **Complete (all three pieces
  hold; 5 libraries FULL PASS, 3 PARTIAL: arrow-fx-coroutines COMMUNITY2-08, Okio COMMUNITY2-05, SQLDelight
  COMMUNITY2-07)**, Phase 134, Scala 3.9.0 single leg: disclosure matrix all COVERED; `COLLISION-CHECK: ZERO
  COLLISION` (8 libraries); `BLANKET-GATE: PASS` (zero regression vs frozen baseline `664e2eea`) plus
  `ZERO-ENGINE-FIX: PASS` (69 Thread A commits; only `eb929de9` harness wiring touches a build file). User decision
  2026-11-10: PARTIAL libraries (05/07/08) are NOT ticked `[x]`; the measurement is complete but the entries stay
  open as Partial. Measured in 134-GATE-EVIDENCE.md.

### v2.11 Residual Cleanup (genuinely actionable items only)

- [x] **INVARIANT-06**: `KTypeRef` (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/
  KotlinDecls.kt`) — which carries the same nullable-field tagged-union shape `Scala3TypeRef` had before
  INVARIANT-01 — gets the same sealed-hierarchy remodel, now that the pattern is validated on the larger
  type. Re-measure the exact field shape and call-site count fresh at kickoff; do not trust v2.11's
  description of `Scala3TypeRef`'s shape as necessarily identical. **Research correction (2026-11-07):**
  `KTypeRef`'s real shape diverges from `Scala3TypeRef` — 11 fields but only ONE `require()`, not four, and
  several "orthogonal" fields (`isNullable`, `typeArguments`) are genuinely shared across both shapes, not
  variant-owned. The recommended design is NOT a literal Phase-125 mirror: keep `KTypeRef` a single
  `data class`, move only the real invariant into a nested `sealed interface Shape` (`Named`/`TypeParam`),
  with `packageName`/`isTypeParameterRef` as computed properties over `shape`. This keeps the 19 non-invariant
  `.copy()` sites (19 sites, 3 modules; the fresh census count — 17 was the planning-time estimate) compiling
  unchanged. **Complete 2026-11-08** (Phase 135, 4/4 plans): shipped exactly as described; a PHASE_HEAD
  (`3095dee6`) before/after gate across all 10 `GATE_MODULES` (both real producers included) is
  byte-identical apart from the 3 allowed new Shape tests; derived kotlin-stdlib/kotlinx-coroutines jars
  identical in names and CRC32s; `w:` counts unchanged. See 135-GATE-EVIDENCE.md.
- [x] **DEDUP-09**: The 6 remaining `URLClassLoader(` construction sites across 3 test files
  (`ModuleFacadeRuntimeBackingTest.kt`, `RuntimeBackingPassTest.kt`, `ClassFileEditorTest.kt`) — deferred
  from v2.11 Phase 123 because they sat in a then-concurrent `classfile`/`asm` migration zone — routed
  through kettle-util's `urlClassLoaderOf` factory. **Research correction (2026-11-07):** NOT blocked by
  the migration the requirement text names (that migration landed at `f06e4903`/`9f3fe0e7` and later). All
  6 target sites are themselves currently clean in `git status`; a separate, orthogonal, currently-dirty
  idiom-cleanup pass touches sibling files in the same package but doesn't rename anything these 6 sites
  depend on. Proceed, but re-check `git status --short` immediately before editing. **PARTIAL (Phase 136,
  2026-11-07):** 0/6 shipped; all 6 deferred (ModuleFacadeRuntimeBackingTest.kt 1, RuntimeBackingPassTest.kt
  3, ClassFileEditorTest.kt 2): live foreign writers (Plan 136-01 withdrawn). See
  phases/136-v2-11-residual-mechanical-cleanup/deferred-items.md. **Reopened 2026-11-10:** plan 136-04 closes
  the 6 sites.
- [x] **DEDUP-10**: The still-duplicated local `classNodeOf`/`metadataAnnotation()`-shaped helpers
  (observed outside v2.11 Phase 123's declared scope) consolidated into one shared helper reused by all
  call sites, matching the DEDUP-01/02 pattern. **Research correction (2026-11-07):** re-measured at 6
  duplicate `classNodeOf` definitions + 5 duplicate `metadataAnnotation()` definitions, all byte-identical, in
  `kettle-testkit` (5 files) + `kettle-consumer` (1 file, `classNodeOf` only). `classNodeOf` is already
  public on `MetadataReader` (just delete dupes); `metadataAnnotation()` needs widening from `private` to
  public on `MetadataReader.kt`, mirroring DEDUP-01's `METADATA_DESC` move. A related duplicate,
  `reconstructMetadataAnnotation()` (5 identical copies, same 5 files), was found alongside but is NOT
  literally named by this requirement — fold it in as a disclosed scope extension (same files, same
  recipe), not a silent merge. **PARTIAL (Phase 136, 2026-11-07):** 2/6 classNodeOf + 1/5
  metadataAnnotation() removed; reconstructMetadataAnnotation() 1/5 + PerUnitEmissionRobustnessTest.kt
  inline copy as a disclosed scope extension; ContextReceiverTypesMeasurementTest.kt,
  MultiFileClassGroundTruthTest.kt, MultiFileFacadeFixtureTest.kt, KotlinxDatetimeConsumerProofTest.kt
  deferred: live foreign writers. See deferred-items.md. **Reopened 2026-11-10:** plan 136-05 closes the 12
  remaining declarations plus `MetadataFixtures.kt`'s `classNodeOf`.
- [x] **TESTUTIL-01** (added 2026-11-07, user-initiated): A reified `assertThrows<T : Throwable>(
  noinline executable: () -> Any): T` helper — matching JUnit5's own `assertThrows` contract (fails the
  test if nothing/the wrong type is thrown) but relaxing the lambda's return type to `Any` (discarding it
  explicitly via `val _ = executable()`) so call sites wrapping an expression-returning function don't trip
  this repo's `-Xreturn-value-checker=full` ignored-return warning, annotated `@IgnorableReturnValue`. Lives
  in a NEW `java-test-fixtures` source set on `kettle-util` (this repo's first use of that Gradle plugin,
  confirmed via grep — no prior precedent), consumed via `testImplementation(testFixtures(project(
  ":kettle-util")))`, since `kettle-util/src/main` must not gain JUnit5 as a production dependency and
  plain `src/test` output isn't visible to other modules (specifically `kettle-consumer`, which cannot
  depend on `kettle-testkit` per its own build-file comment).

- [x] **DEDUP-11** (added 2026-11-09, user-initiated): Repo-wide deduplication of copy-pasted helper
  functions, mostly in test sources (for example 5 identical `private fun ClassNode.metadataAnnotation():
  AnnotationNode?` copies). **Initial measurement (2026-11-09, body-hash scan, whitespace/comment
  normalized):** 124 groups of functions with byte-identical bodies across 2+ files, 254 redundant copies;
  near-duplicates (same shape, small variations) are not yet counted and must be measured at research time.
  Each surviving group is either consolidated into one shared helper (in the owning module's `src/main`
  when production code already has it, otherwise in a test-fixtures/testkit location reachable by every
  caller without adding a forbidden module dependency) or explicitly kept with a recorded reason. Excludes
  what other phases already own: DEDUP-10's `classNodeOf`/`metadataAnnotation()`/
  `reconstructMetadataAnnotation()` sites (Phase 136) and the `consumerResult`/`consumerResultWithoutWerror`/
  `compileConsumer` `ScalaOracle.compile` wrappers that FIXTURE-02b/03 migrate away (Phases 138-140).
- [x] **TESTUTIL-02** (added 2026-11-09, user-initiated): Test assertions move off bare JUnit
  `assertTrue`/`assertFalse` onto named Kotest matchers (`io.kotest:kotest-assertions-core`, used as a plain
  assertion library under the existing JUnit 5 runner) — for example `xs.shouldBeEmpty()`,
  `xs shouldContain x`, `s shouldContain sub`, `s.shouldStartWith(p)`, `x.shouldBeInstanceOf<T>()`,
  `x.shouldNotBeNull()`, `xs.forNone { }`/`forAll { }`, `a shouldBe b` — with the Kotlin Power Assert
  plugin (piloted in `kettle-util`, commit `ddadee8d`) covering any residual arbitrary boolean condition via
  plain `assert(...)`. The hand-rolled `assertIs`/`assertContains`/`assertSameElementsAs` fixtures added in
  `ddadee8d` are replaced by their Kotest equivalents and deleted. **Initial measurement (2026-11-09):** 3609
  calls (3093 `assertTrue` + 516 `assertFalse`) in 370 files; 1397 put the condition on the next line.
  Approximate shapes: `isEmpty()` ~630, `isNotEmpty()` ~80, `a in b`/`!in` ~750 (string-substring and
  collection-membership mixed), `.contains(` ~100, `any{}` ~200, `none{}` ~186, `all{}` ~30, `a == b` ~227,
  `!= null` ~78, `== null` ~11, `is T` ~52, `startsWith`/`endsWith` ~78, `hasMethod`/`hasField` ~83,
  `isBlank` ~36, regex ~22. Acceptance: a closing repo-wide re-grep for `assertTrue(`/`assertFalse(` returns
  zero unexplained matches, and every touched module's test pass/fail/skip counts are unchanged.

- [x] **TESTUTIL-03** (added 2026-11-09, user-initiated): One uniform way to unwrap nulls and state
  preconditions in test code, instead of the current mix of `requireNotNull`/`checkNotNull`/`require`/`check`/
  `error`/`?: error(...)`/`!!`. **Measurement (2026-11-09, 468 test/testFixtures/testkit-main files):**
  `!!` 649 calls/132 files, `requireNotNull(` 198/72, `checkNotNull(` 4/1, `check(` 228/84, `require(` 27/19,
  `error(` 310/146, `?: error`/`?: throw` 289/138, JUnit/Kotlin `assume*` 20/14. Target convention (confirm in
  research): nullable unwrap -> Kotest `shouldNotBeNull()` (smart-casts, prints the context); `check(x is T)`
  -> `x.shouldBeInstanceOf<T>()`; boolean precondition -> a named matcher or Power Assert `assert(cond)`;
  `assume*` keeps JUnit `Assumptions` because it skips instead of failing (different semantics) but is made
  uniform. Production code and `kettle-*/src/main` outside testkit are out of scope. Acceptance: a closing
  re-grep per construct shows zero unexplained matches (each kept site carries a recorded reason) and every
  touched module's test pass/fail/skip counts are unchanged. Depends on TESTUTIL-02 (same files, same
  dependency); run after it per module.
- [ ] **SCALA-NIGHTLY-01** (added 2026-11-09, user-initiated; REVISED twice, second revision user-decided
  2026-11-10): Kettle tests against three Scala legs on every push and pull request: (a) the newest Scala 3.3.x
  patch (the TASTY emit target 28.3-0 is Scala 3.3.8's stamp, so this leg is the only CI check of the "accepted
  from 3.3.8 up" promise in `TastyVersionTarget.kt`), (b) Scala 3.9 LTS (3.9.0 today), (c) Scala 3-next (the
  pre-release stream of the next minor, resolved at run time; 3.10.1 today). The legs live in `gradle.properties`
  (`kettleScalaPushLegs`, `kettleScalaNonBlockingLegs`) and CI validates the list is well-formed with the 3.3 floor
  leg required. `test-default`, showcase and report collection run on all legs; `lint`, `build` and the six
  `test-kt` jobs run once, on the LTS leg. 3-next is non-blocking by recommendation (one property overrules it).
  A manual-only trigger (`workflow_dispatch`, never scheduled, never on push) runs 3.3-nightly, 3.9-nightly and
  3-nightly (main). Measure first: the real failing lists on 3.3.x and 3-next come from a CI run before any
  guard/skip decision; Scala-line exclusions live in a ledger like the Kotlin-line ones, measured failures only,
  no silent skips. README, COMPATIBILITY and FEATURE_PARITY state the tested legs correctly and claim nothing on
  the basis of 3-next or a nightly.
- [x] **TESTFMT-01** (added 2026-11-09, user-initiated, LAST phase by user decision; verified 2026-11-12, run 43284635595):
  Scala source embedded in Kotlin test strings uses braces `{}` syntax, because IntelliJ re-formats indentation-syntax
  Scala in raw strings (collapsing e.g. `def run: String =` and its body onto one line) and tests then fail with
  `[E018]`. **Measured result:** 0 collapsed lines remain; 281 indentation-significant openers in 48 files converted to
  braces with script-assisted rewrites, `check-braces.py` reports 0 residual outside 2 NOT-SCALA ledger rows; 0 `[E018]`
  hits in every test job of CI run 43284635595; per-testcase outcomes identical before and after the rewrite. The
  original premise (9 of 10 known `:kettle-testkit:test` failures were `[E018]`) was false: the 13 failures were
  Phase 151 behaviour changes. **Caveat:** the Scala strings in `SqldelightRuntimeRealLibraryConsumerProofTest` and in the
  sbt/Mill/scala-cli spike classes are inside tests that are `@Disabled` (backlog 999.3 and 999.4), so they stay unproven
  by CI until those are re-enabled; IntelliJ reformat survival was argued by script, never run in an IDE.
- [ ] **CI-COST-01** (added 2026-11-12, user-initiated; revised 2026-11-13): The CI workflow's wall-clock time
  (run duration, critical path, runner queue time) is measured from `gh run view` data and reduced. The three push
  Scala legs stay; the runner is selectable by repository variable `CI_RUNNER` (default self-hosted);
  `paths-ignore` is widened only for audit-proven unread paths. Details in `152-DECISIONS.md`.
- [ ] **WARN-ZERO-01** (added 2026-11-12, user report): Compiling the repository prints zero compiler warnings,
  fixed at the root (no `-nowarn`, no blanket `@Suppress`), and no code references `org.junit.jupiter.api.Assumptions`
  (tests are not skipped: loud Kotest failures, or not run at all when disabled by property).
  A guard keeps the warning count at zero in CI.
- [x] **PR-TRIAGE-01** (added 2026-11-12, user decision): Every open pull request is analysed and either merged
  (green CI on current master, one at a time), closed with a recorded reason, or deferred with a recorded reason;
  bumps that collide with deliberate pins (Scala 3.9.0 leg, Kotlin lines, sbt/Mill probe versions) are excluded
  through Renovate configuration so they do not reappear. No GitHub comments are posted without the user's approval.
- [x] **CI-PAR-01** (added 2026-11-10, user-initiated): The single GitHub Actions job is split into parallel jobs:
  `lint` (version/doc assertions; no ktlint Gradle task exists, see 147-RESEARCH.md), `build` (assemble + compile
  of every test source set), `test-default` (`test` of all modules, no testKt*), `test-kt` (matrix over
  testKt19..testKt24, one job each) and `showcase` (publish to KettleTestRepo + scala-cli feature/arrow showcases).
  No check is dropped, `GRADLE_OPTS`, the concurrency group, `--continue`, the `gradle.properties`-generated Scala
  matrix and the single-LTS-leg design stay, and the artifact `test-reports-scala-<ver>` keeps its content and
  layout via a `collect-reports` job so the Phase 139/140 gate scripts need no change.
  Measured-speedup clause (added 2026-11-10): the `test-default` wall time is reduced only by a variant that wins a
  rule-based measurement (>= 3 runs against a same-window baseline: median whole-run wall down >= 20 percent,
  billable minutes up < 30 percent or user-accepted, identical rendered case list, artifact contract intact);
  otherwise the negative result is recorded and CI is left unchanged (see 147-EXPERIMENTS.md).


- [ ] **LINT-01** (added 2026-11-10, user-initiated): The CI `lint` job runs a real ktlint check (`ktlintCheck` on the
  repo's `.editorconfig`), the violation count is measured before any source change, and the check is green on
  master without mass-reformat noise in feature commits.
- [x] **DEEPREC-01** (added 2026-11-10, user decision): Every self-recursive function in Kettle runs as a
  `DeepRecursiveFunction` built on `kettle-util` `DeepRecursive.kt`, with unchanged call syntax and a depth test per
  recursion axis; behavior identical per testcase.
- [x] **TESTUTIL-03** (added 2026-11-10, user decision): Every remaining `org.junit.jupiter.api` assertion
  (`assertEquals`, `assertNotEquals`, `assertNull`, `assertNotNull`, `assertSame`, `assertArrayEquals`, `assertThrows`,
  `assertInstanceOf`, `assertDoesNotThrow`, `fail`) becomes a Kotest matcher, written infix wherever the matcher is
  `infix`; annotations and runner utilities stay; per-module pass/fail/skip counts unchanged. Widens TESTUTIL-02.
- [ ] **UNSUP-ZERO-01** (added 2026-11-12, user decision): The `UnsupportedConstruct` registry is minimized to zero.
  Every refusal Kettle declares today (the `kettle-model` enum, `docs/UNSUPPORTED_CONSTRUCTS.md`, the refusals in
  `docs/FEATURE_PARITY.md`) is censused and classified as liftable now, liftable with a named mechanism, or
  fundamentally impossible with a documented proof; every liftable entry is lifted test-first with real-library
  evidence, and only proven-impossible entries remain.

### Comment-Citation Re-sweep (COMMENT)

- [x] **COMMENT-02** [re-closed 2026-11-10, plan 141-04]: Comment-citation residuals outside v2.11 COMMENT-01's 15 cited sites — requirement
  IDs inside real KDoc/comments, and evidence-path pointers in real comments — stripped per
  `kettle-code-comment-hygiene`. Re-sweep the whole repo for this shape per `repo-wide-pattern-sweep`, not
  just the sites named in v2.11 Phase 128's `deferred-items.md`. **Research correction (2026-11-07):**
  drastically bigger than "small" — raw sweep found ~124 comment-shaped lines across ~73 files; refined,
  provisional in-scope estimate ~107 lines / ~71 files (not final — the phase's own closing re-grep,
  returning zero unexplained matches, is the real acceptance test, not a hard-coded count). Given this real
  size, promoted to its own dedicated phase rather than bundled with DEDUP-09/10. **Scope correction #1
  (141-RESEARCH.md, 2026-11-07):** "evidence-file basenames" and `[TAG-NN]` log tags are NOT in scope —
  confirmed by direct read to be string-literal function-call arguments / println prefixes (code, not
  comments), reproducing v2.11 Phase 128's own `deferred-items.md` verdict exactly (don't touch, renaming
  orphans archived evidence). REQUIREMENTS.md had copied Phase 128's census item *names* without its
  *verdict*; this line now drops both. **Scope correction #2:** of `ConsumerJarProofTest.kt`'s cited "3
  former 3.3.8 strings", the real current lines are 260 and 317 (assertion-message STRING LITERALS, left
  untouched per `kettle-code-comment-hygiene` rule 4) and 288-292 (a real `//` comment block — the one
  in-scope site; the original "line 287" was a drifted line number, not a single line). **Known traps for
  the executor** (per 141-RESEARCH.md): the GSD-ID-shaped regex false-positives on real identifiers like
  `SIP-54` (Scala Improvement Process number) and `JVM-17` (a JDK version), and on load-bearing production
  string literals such as `UnsupportedFeature.kt`'s skip-diagnostic enum text (asserted verbatim elsewhere,
  e.g. `ConstructorDefaultMappingTest.kt`) — re-read each hit's context before editing, don't trust the
  regex alone. A citation naming a still-open external gap by requirement ID (e.g. `VARARG-01`) strips the
  bare ID token but keeps the substantive prose describing the gap. **Completed (Phase 141, 2026-11-07):**
  141-01 (35 files, kettle-compiler-plugin) and 141-02 (34 files across kettle-mapper,
  kettle-tasty-emitter, kettle-metadata-frontend, kettle-testkit, kettle-gradle-plugin, kettle-sbt-plugin,
  kettle-mill-plugin) stripped 69 files total. 141-03's closing re-grep found 211 raw repo-wide hits, all
  classified: 46 backtick test names, 136 string literals, 17 external identifiers (`SIP-54`/`JVM-17`), 11
  `UnsupportedFeature.kt` diagnostic-code constructor arguments (out of scope, not comments) — zero
  unexplained in-scope residual. One real citation (`KettleConsumerSampleProject.kt`) stays deferred: it sat
  under a live foreign writer at measurement time in both 141-02 and 141-03. Phase-wide before/after parity
  gate (`PHASE_BASE` `a7d3de8a` vs `PHASE_HEAD` `690fdd26`): byte-identical per-testcase across all 6
  Gradle-buildable touched modules (kettle-compiler-plugin, kettle-tasty-emitter, kettle-mapper,
  kettle-testkit, kettle-metadata-frontend, kettle-gradle-plugin) with zero new PASS/FAIL/SKIP additions
  (this phase added no tests); `kettle-gradle-plugin`'s own `:test` task, and `kettle-sbt-plugin`/
  `kettle-mill-plugin`'s best-effort compile checks, are blocked identically on both trees by a pre-existing,
  unrelated environment/tooling gap (a missing `kettle-util` dependency declaration on
  `kettle-consumer-support`, fixed only in the live main tree; plus a global-vs-pinned `mill` version
  mismatch with no wrapper script) — named, not silently skipped. See
  `phases/141-comment-02-comment-citation-re-sweep/141-GATE-EVIDENCE.md`.

### ConsumerFixture Folder Migration (FIXTURE)

Added 2026-11-07, user-initiated mid-scoping: a repo-wide grep found **292 raw `ScalaOracle.compile(`
call sites across 127 files** — far larger than any single v2.11 dedup item (DEDUP-04's 21 sites/15 files
was the milestone's largest). Not every site fits `kettle-test-authoring`'s folder-fixture pattern (some
are ad-hoc probes or negative-compile-error assertions with no natural folder shape); the real scope is
measured first, migrated in batches, per the skill's own migration discipline.

**Research correction (2026-11-07, Phase 137's own triage research):** 292/127 re-confirmed exactly. The
real split is NOT a simple fits/doesn't-fit binary — it's ~6 structural clusters:
- **Cluster 1 (56% of sites, ~164 sites/81 files, mostly `kettle-compiler-plugin`):** inline Kotlin source
  derived live through the real compiler-plugin pipeline. **No existing folder mechanism covers this
  shape** — `ConsumerFixture`'s `library=` key only resolves a pre-built Gradle jar, not a literal `.kt`
  string derived through the plugin. User decision (2026-11-07, AskUserQuestion): build a NEW fixture
  family for this shape rather than leaving it out of scope — the single biggest investment in this thread.
  *Corrected 2026-11-07 by Phase 137 (137-TRIAGE.md): measured exactly 79 files / 156 file-primary sites /
  154 site-level sites — the research's ~164/81 estimate was close but not exact; the 2-file/8-10-site
  delta is explained entirely by one file (`ValueClassMemberBridgeAcceptanceTest.kt`) whose majority shape
  is a metadata-path derivation, not the IR-plugin-derive shape.*
- **Cluster 2:** corrected 2026-11-07 by Phase 137 (137-TRIAGE.md): not "a smaller set already resolvable with care" — it is the HAND-RESOLVED RESIDUE, every live call-site file that is not C1/C3/C4/C5/C6, with no default verdict; 12 files / 27 file-primary sites (29 site-level sites) landed here after the full hand-read, each with its own named (a)/(b)/(c) verdict and reason.
- **Cluster 3 (~27 of 36 `kettle-tasty-emitter` files):** hand-built typed `Scala3ClassDef`/
  `Scala3SourceUnit` Kotlin model objects. Explicitly OUT of scope — `kettle-test-authoring` rules this out
  ("typed model inputs stay in Kotlin, not declarative folders"), and a real prior attempt to fixture-ize
  an analogous shape (`RuntimeBackingSpecFixture`) was REVERTED (commit `62282ed0`) for exactly this
  reason — a direct cautionary precedent, not a hypothetical concern. *Corrected 2026-11-07 by Phase 137
  (137-TRIAGE.md): measured exactly 24 files / 91 sites, after moving `MinimalClassRoundTripTest.kt` IN (a
  typed-model shape the mechanical S3b regex missed) and moving `ArrowShapeGroundTruthTest.kt`/
  `AuxConstructorGroundTruthTest.kt` OUT (false-positive KDoc S3 signal; both are genuine Cluster 4 ground
  truth).*
- **Cluster 4:** plain-Scala-only ground-truth tests — genuinely fits the EXISTING `TastyDumpFixture`
  `SourceKind.SCALA`/`ScalaExecFixture` mechanism already, no new infra needed. *Measured 2026-11-07 by
  Phase 137 (137-TRIAGE.md): 8 files / 11 sites, scoped to `kettle-tasty-emitter`.*
- **Cluster 5:** the fixture-runner plumbing's OWN call sites (`TastyDumpFixture.kt`, `ScalaExecFixture.kt`,
  `ConsumerJarOracle.kt`) — excluded from any migration count, these ARE the mechanism, not targets.
- **Cluster 6:** one dead historical evidence file under `.planning/` — not live test source, excluded.

- [x] **FIXTURE-01**: Every one of the 292 `ScalaOracle.compile(` call sites is triaged into: (a)
  string-embedded Scala source genuinely suited to a `ConsumerFixture`/`TastyDumpFixture` folder migration,
  (b) an ad-hoc probe or negative-compile-error assertion with no natural folder shape, kept as-is with a
  named reason, or (c) already folder-based and miscounted by the grep. Written as a triage document with
  per-file counts; zero sites left unclassified. **Research complete 2026-11-07** — see the 6-cluster
  breakdown above; full per-file enumeration of Clusters 2/4 deferred to this phase's own execution (the
  research gave the methodology, not the exhaustive list). **Execution complete 2026-11-07** (Phase 137,
  137-TRIAGE.md): 127 files / 292 sites fully triaged — C1=79f/156s, C2=12f/27s, C3=24f/91s, C4=8f/11s,
  C5=3f/4s, C6=1f/3s (verdict totals: a=88f/168s, b=35f/117s, c=4f/7s); independently re-verified by
  `137-check.sh` (TRIAGE COMPLETE).
- [x] **FIXTURE-02a** (NEW, added 2026-11-07 per user decision): A new `ConsumerFixture`-family folder
  mechanism is built and proven for Cluster 1's shape — deriving a literal inline Kotlin source string
  through the real compiler-plugin pipeline (not a pre-built jar), with the same `setup.properties` +
  real-source + `expected.check` contract the existing families use. Proven on a pilot batch (not the full
  164 sites) before the bulk migration wave commits to the design.
- [x] **FIXTURE-02b**: Every Cluster-1 site is migrated using FIXTURE-02a's new mechanism, and every
  Cluster-2/4 site is migrated into the existing `ConsumerFixture`/`TastyDumpFixture` folders, in batches,
  each batch committed with its validation count (e.g. "49/49 passed") per `kettle-test-authoring`. The
  original `@Test` is deleted once its folder fixture is green; no original is deleted while red or
  unverified. Cluster 3 is explicitly NOT migrated (see Out of Scope).
  Corrected 2026-11-07 by Phase 137 (137-TRIAGE.md): the allowed exception list for the final re-grep is Cluster 3 + every b-verdict file named in 137-TRIAGE.md (35 files / 117 sites, listed there) + Cluster 5 + Cluster 6, not only C3/C5/C6. Cluster 2 files with an a-verdict whose target is a new mode (for example derived-jar-mode) use FIXTURE-02a's new family, not an existing folder family.
- [x] **FIXTURE-03**: A final repo-wide re-grep for `ScalaOracle.compile(` shows zero matches outside: the
  Cluster-3 typed-model exception list (named explicitly, file + reason), Cluster 5's fixture-runner-plumbing
  call sites, and Cluster 6's dead file — all disclosed rather than left as a silent residual, per
  `repo-wide-pattern-sweep`.
  Corrected 2026-11-07 by Phase 137 (137-TRIAGE.md): the allowed exception list for the final re-grep is Cluster 3 + every b-verdict file named in 137-TRIAGE.md (35 files / 117 sites, listed there) + Cluster 5 + Cluster 6, not only C3/C5/C6. Cluster 2 files with an a-verdict whose target is a new mode (for example derived-jar-mode) use FIXTURE-02a's new family, not an existing folder family.
  Closed 2026-11 by Phase 140: the final exception list is Cluster 3 (91 sites); the b-verdict files of 137-TRIAGE (25 sites in the C2 group); Cluster 5 (4 sites) including the new `fixture/PluginDeriveFixture.kt` (5 sites); Cluster 6; the six oracle-comparison Cluster 4 emitter files re-verdicted b (ClassPicklerTest, CompanionClassWriterTest, TastyFileWriterTest, TastyHeaderVersionTest, TastyGroundTruthTest, Scala3ShapeGroundTruthTest; 8 sites); and the named residue (6 files, 1 site each): DataClassRuntimeRoundTripTest#determinism (stays in Kotlin by decision; byte-compares two compiles), NothingErasureAcceptanceTest, RuntimeContractGroundTruthTest, SuspendClassMemberRuntimeRoundTripTest, SuspendOverloadRuntimeRoundTripTest (consumer-output bytecode assertions that need a compile site) and ArrowShapeGroundTruthTest (emitted-file-layout assertions). Total 139 live sites in 51 files, each with file and reason in `140-EXCEPTIONS-EXTRA.tsv` and `140-RECONCILIATION.md`; gate evidence from CI run 42853684303.
  Closed 2026-11 by Phase 140: the final exception list is Cluster 3 (91 sites); the b-verdict files of 137-TRIAGE (25 sites in the C2 group); Cluster 5 (4 sites) including the new `fixture/PluginDeriveFixture.kt` (5 sites); Cluster 6; the six oracle-comparison Cluster 4 emitter files re-verdicted b (ClassPicklerTest, CompanionClassWriterTest, TastyFileWriterTest, TastyHeaderVersionTest, TastyGroundTruthTest, Scala3ShapeGroundTruthTest; 8 sites); and the named residue (6 files, 1 site each): DataClassRuntimeRoundTripTest#determinism (stays in Kotlin by decision; byte-compares two compiles), NothingErasureAcceptanceTest, RuntimeContractGroundTruthTest, SuspendClassMemberRuntimeRoundTripTest, SuspendOverloadRuntimeRoundTripTest (consumer-output bytecode assertions that need a compile site) and ArrowShapeGroundTruthTest (emitted-file-layout assertions). Total 139 live sites in 51 files, each with file and reason in `140-EXCEPTIONS-EXTRA.tsv` and `140-RECONCILIATION.md`; gate evidence from CI run 42853684303.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| `Scala3TypeRef`'s flat-shape companion `invoke()` factory (narrowing or removing it) | Confirmed by v2.11 Phase 125 and the v2.11 milestone audit as a deliberate, sanctioned call site for `RuntimeBackingSpecBuilders.kt` and several test suites — "by design, not an oversight," not a leftover to clean up. |
| `skeleton_diff.py`'s backtick-quoting bug | A GSD workflow tooling artifact (a reference script embedded in a `PLAN.md`), not Kettle product code. Already disclosed and worked around in v2.11 Phase 128's `deferred-items.md`; no product fix applies. |
| The gate-evidence step-ordering hazard (clean-before-extract destroying test XML) | Same as above — a GSD gate-authoring process note, not a Kettle defect. Already disclosed and recovered from in v2.11 Phase 128. |
| Fixing any COMMUNITY2 engine gap found this round | Matches v2.6's own binding scope override: find and disclose this round, fix in a dedicated future milestone. Mixing discovery and fixing in one round risks the same scope-creep v2.6 explicitly avoided. Full override text: ROADMAP.md v2.12 overview (restated 2026-11-07, Phase 131). |
| `INVARIANT-06`'s structural siblings not yet named | If the `KTypeRef` remodel surfaces further similarly-shaped types beyond `KTypeRef` itself, name them as a new disclosed candidate for a future milestone rather than absorbing them here — matches this project's "narrow to the literal requirement" planning discipline. |
| Migrating FIXTURE Cluster 3 (typed-model `Scala3ClassDef`/`Scala3SourceUnit` construction, ~27 of 36 `kettle-tasty-emitter` files) | `kettle-test-authoring` explicitly rules this out ("typed model inputs stay in Kotlin, not declarative folders"), and a real prior attempt (`RuntimeBackingSpecFixture`) was REVERTED at commit `62282ed0` for exactly this reason. Not a leftover — a confirmed non-fit. |
| `reconstructMetadataAnnotation()`'s duplication beyond what DEDUP-10 literally folds in | If Phase 136's execution finds this extends further than the 5 already-identified files, name the extra sites as a disclosed deviation, not silently absorbed. |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| COMMUNITY2-01 | 131 | Complete |
| COMMUNITY2-02 | 132 | Complete (FULL PASS) |
| COMMUNITY2-03 | 133 | Complete (FULL PASS) |
| COMMUNITY2-04 | 132 | Complete (FULL PASS) |
| COMMUNITY2-05 | 133 | Partial (measured PARTIAL) |
| COMMUNITY2-06 | 132 | Complete (FULL PASS) |
| COMMUNITY2-07 | 133 | Partial (measured PARTIAL) |
| COMMUNITY2-08 | 132 | Partial (measured PARTIAL) |
| COMMUNITY2-09 | 133 | Complete (FULL PASS) |
| COMMUNITY2-10 | 134 | Complete (5 FULL PASS, 3 PARTIAL libs: 05/07/08) |
| INVARIANT-06 | 135 | Complete |
| DEDUP-09 | 136 | Complete |
| DEDUP-10 | 136 | Complete |
| TESTUTIL-01 | 136 | Complete |
| FIXTURE-01 | 137 | Complete |
| FIXTURE-02a | 138 | Complete |
| FIXTURE-02b | 140 | Complete |
| FIXTURE-03 | 140 | Complete |
| COMMENT-02 | 141 | Complete |
| DEDUP-11 | 142 | Complete |
| TESTUTIL-02 | 143 | Complete |
| TESTUTIL-03 | 144 | Complete |
| SCALA-NIGHTLY-01 | 145 | Pending (moved to v2.15, 2026-11-13) |
| TESTFMT-01 | 146 | Complete |
| CI-PAR-01 | 147 | Complete |
| LINT-01 | 148 | Pending (moved to v2.15, 2026-11-13) |
| DEEPREC-01 | 149 | Complete |
| TESTUTIL-03 | 150 | Complete |
| UNSUP-ZERO-01 | 151 | Pending (moved to v2.14, 2026-11-13) |
| CI-COST-01 | 152 | Pending (moved to v2.15, 2026-11-13) |
| WARN-ZERO-01 | 153 | Pending (moved to v2.15 with 145 and 148, 2026-11-13) |
| PR-TRIAGE-01 | 154 | Complete |

**Coverage:**
- v1 requirements: 26 total (17 original + TESTUTIL-01 + FIXTURE-02 split into 02a/02b + DEDUP-11 +
  TESTUTIL-02 + TESTUTIL-03 + SCALA-NIGHTLY-01 + TESTFMT-01, the last five added 2026-11-09, + CI-PAR-01 and LINT-01 added 2026-11-10)
- Mapped to phases: 26 (Phases 131-148)
- Unmapped: 0 ✅

---
*Requirements defined: 2026-11-06*
*Last updated: 2026-11-10 — COMMUNITY2-04 ticked after re-verification (132-GATE-EVIDENCE, 132-VERIFICATION); 7 of 10 COMMUNITY2 requirements ticked, 05/07/08 stay measured PARTIAL by user decision; LINT-01 added.*
