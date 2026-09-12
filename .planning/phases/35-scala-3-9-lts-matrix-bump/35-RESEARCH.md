# Phase 35: Scala 3.9 LTS Matrix Bump - Research

**Researched:** 2026-09-12
**Domain:** Build/version-matrix infrastructure (Gradle property bump + Scala 3 TASTY-compatibility re-validation), NOT new engine capability
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

None explicitly under `## Decisions` — this phase was auto-classified as pure infrastructure (no interactive
discussion held: goal keywords "bump"/"matrix", all success criteria technical, no user-facing behavior).

### Claude's Discretion (infrastructure phase — no gray areas requiring user input)

This phase is pure infrastructure per ROADMAP.md's own framing: bump a version knob, re-run the existing
gate, update naming docs, route any residual. All of the following are Claude's discretion during planning:
- Whether `tasty-core` needs bumping alongside the Scala version (checked against the real 3.9 artifact and
  its TASTY version — not assumed either way).
- The exact derived-jar consumer reused for SC3's real-JVM-execution proof (Arrow fixture vs. the Phase 34
  `examples/consumer-showcase`, whichever is more direct to re-run).
- How to phrase the "next LTS" reconciliation across `docs/version-configuration.md` /
  `docs/tasty-version-target.md` / `RELEASES.md`-style docs — exact wording, not substance (substance is
  fixed by ROADMAP SC4).
- Whether the pre-existing `Handshake` `APPLIEDtpt`/162 residual (SC5) behaves identically or differently on
  3.9 — this is itself a measurement question for research/execution, not a decision to make now.

**This research resolves the first and second discretion items with concrete findings below (tasty-core: NO
bump required; consumer fixture: Arrow, not consumer-showcase — see Summary and Pitfall sections). The third
remains a planner/executor wording choice. The fourth is corrected by this research: `Handshake` is NOT a
live residual any more (see "ROADMAP SC5 is stale" below) — a different, real, still-open residual must be
substituted.**

### Deferred Ideas (OUT OF SCOPE)

None — discussion stayed within phase scope. (No interactive discussion was held: this phase was
auto-classified as pure infrastructure per the discuss-phase workflow's own infrastructure-detection rule.)
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| SCALA39-01 | Move `kettleScalaLatestVersion` `3.8.4 → 3.9.x` (LTS floor `3.3.8` unchanged); decide + document whether `tasty-core` needs bumping; update all `3.8.4`-naming docs | Exact new version confirmed (`3.9.0`, real Maven Central artifact `org.scala-lang:tasty-core_3:3.9.0` exists); TASTY minor confirmed (28.9-0, from `scala/scala3` tag `3.9.0`'s own `TastyFormat.scala`); tasty-core bump analysis below (recommendation: NO bump); full doc/code inventory of every `3.8.4` literal that needs touching (docs + a concrete catalog of hardcoded test-code version guards the CI hardcode-guard does NOT cover) |
| SCALA39-02 | Full engine suite green on both new matrix legs (`3.3.8` + `3.9.x`), zero new failures vs. Phase 30-34.1 baseline; Kettle's 28.3-0 TASTY confirmed loadable by real scalac 3.9.x via a real derive→compile→JVM-execute proof; any 3.9-only residual documented and routed | Exact current gate command reproduced verbatim from `34.1-GATE-EVIDENCE.md`; exact current baseline (224c/1614t/0f both legs, 3 pre-existing 3.3.8-leg skips, 10c/30t/0f Gradle-plugin subset) to diff against; Arrow fixture identified as the lower-friction SC3 vehicle (CI already parameterizes its Scala version via `--scala`, zero example-level edit needed); ROADMAP SC5's own named example (`Handshake`) confirmed STALE — a live substitute residual identified below |
</phase_requirements>

## Summary

This phase is a version-currency bump, not new engine work: move the "latest" leg of Kettle's Scala 3 test
matrix from `3.8.4` to `3.9.0` (the real, current, only stable 3.9.x patch — confirmed against Maven
Central's own `maven-metadata.xml`, which reports `<latest>3.10.0-RC2</latest>`/`<release>3.10.0-RC2</release>`,
i.e. the *next* line is already in RC, and `3.9.0` is the sole non-RC 3.9.x release), keep the `3.3.8` LTS
floor untouched, and re-run the exact same full-blanket both-legs gate this milestone has used since Phase 30.

Two facts change the shape of the work versus a "just edit one line" bump:

1. **A dynamic version-string branch (`when`/`else -> error(...)`) in `TastyHeaderVersionTest.kt` will
   literally crash** (not just mis-assert) once the matrix leg becomes `"3.9.0"`, because it has no branch for
   any value other than `"3.3.8"`/`"3.8.4"`. At least five more test files hardcode
   `scalaVersion == "3.3.8" || scalaVersion == "3.8.4"` "known matrix leg" guards that will simply FAIL (not
   crash) on `3.9.0`. None of these are caught by the CI hardcode-guard (`VERSCFG-03`), which only scans build
   files, not test source — see the "Don't miss these" catalog below. This is genuine, in-scope, `src/test`
   editing explicitly permitted by ROADMAP's "Unfrozen this phase" list ("any test/golden fixture that
   legitimately shifts because 3.9's TASTY reader or `tasty-core` primitives changed").
2. **ROADMAP SC5's own named example is now factually stale.** SC5 says "e.g. the pre-existing `Handshake`
   `APPLIEDtpt`/162 `MatchError` behaving differently" — but Phase 34.1 (closed the same day this phase's
   context was gathered, 2026-09-12) already FIXED `Handshake`'s `APPLIEDtpt`/162 crash (A1FIX-01,
   `34.1-GATE-EVIDENCE.md` SC2, quoted below). Phase 35's planner must substitute a genuinely still-open
   residual as the "might reproduce differently on 3.9" candidate — several real candidates remain open per
   `34.1-GATE-EVIDENCE.md`'s own "Residuals routed forward" list (Wildcard's JVM-execution
   `AssertionFailedError`, Sorter's cyclic-reference gap, the Lens `owner = null` bug,
   `FBOUNDED_METHOD_TYPE_PARAMETER`, `AppliedIntRepo`'s `NoSuchMethodError`, `okio.ByteString`'s unmeasured A1
   status) — see "ROADMAP SC5 is stale" below for the recommended substitute.

**Primary recommendation:** Bump `kettleScalaLatestVersion` to `3.9.0` only (leave `tastyCore` pinned at
`3.8.4` with a written note explaining why — TASTY's tag/format compatibility contract makes this safe, and
3.9.0 introduced no new pickling tags Kettle needs); reuse `examples/arrow-showcase` (not
`examples/consumer-showcase`) for SC3, since CI already drives it with `--scala ${{ matrix.scala3-version }}`
and needs zero example-level edit; patch the ~7 hardcoded `"3.8.4"`-literal test-code guards found below
before running the gate, or the gate will fail/crash on the new leg for reasons unrelated to any real
engine regression; and route a genuinely-still-open residual (not `Handshake`) as SC5's routed finding if one
reproduces differently on 3.9.0.

## Standard Stack

Not a library-selection phase — no new dependency is being introduced. The relevant "stack" is the exact
version triple this phase edits and the two version-pinned artifacts it inspects.

### Core (the version knobs this phase touches)

| Component | Current | New | Where | Confirmed via |
|---|---|---|---|---|
| `kettleScalaLatestVersion` | `3.8.4` | `3.9.0` | `gradle.properties` (VERSCFG-01, the ONLY place this may live per the CI hardcode-guard) | Maven Central `maven-metadata.xml` for `org.scala-lang:tasty-core_3` — real fetch, `<latest>3.10.0-RC2</latest>`, and the full `<versions>` list showing `3.9.0-RC1..RC6` then `3.9.0` (stable), no `3.9.1` |
| `kettleScalaLtsVersion` | `3.3.8` | **unchanged** | `gradle.properties` | Confirmed unchanged per ROADMAP/CONTEXT — Scala 3.3 LTS stays maintained one year past 3.9.0 |
| `tastyCore` (`gradle/libs.versions.toml`) | `3.8.4` | **recommend: unchanged (`3.8.4`)** | `gradle/libs.versions.toml` (VERSCFG-01's one documented independent-pin exception) | See "tasty-core bump analysis" below |

### Supporting (real facts gathered, not a library table)

| Fact | Value | Source | Confidence |
|---|---|---|---|
| Scala 3.9.0 release date | 2026-09-03 | scala-lang.org/news/3.9/, GitHub release tag `3.9.0` | HIGH (official) |
| Scala 3.9.0 is the new LTS line, succeeding 3.3 LTS | Confirmed | scala-lang.org/news/3.9/ | HIGH (official) |
| Newest stable 3.9.x patch as of 2026-09-12 | `3.9.0` (no `3.9.1` exists yet; `3.9.0-RC1..RC6` preceded it) | Maven Central `maven-metadata.xml` for `tasty-core_3`, real fetch | HIGH (primary registry) |
| Next Scala 3 line already in RC | `3.10.0-RC1`/`3.10.0-RC2` | same `maven-metadata.xml` (`<latest>`/`<release>` fields) | HIGH |
| `org.scala-lang:tasty-core_3:3.9.0` exists on Maven Central | YES, real, non-RC, published artifact | `maven-metadata.xml`'s own `<versions>` list (not the Maven Central web-search index, which under-returns — see Pitfall below) | HIGH |
| Scala 3.9.0's own TASTY format version | Major `28`, Minor `9`, Experimental `0` → **28.9-0** | `scala/scala3` repo, tag `3.9.0`, `tasty/src/dotty/tools/tasty/TastyFormat.scala` — `final val MajorVersion: Int = 28`, `final val MinorVersion: Int = 9` | HIGH (primary source, exact tag fetched) |
| Scala 3.3.8's own TASTY format version (unchanged, for comparison) | 28.3-0 | Kettle's own `docs/tasty-version-target.md` (already-established project fact) | HIGH |
| Scala 3.8.4's own TASTY format version (unchanged, for comparison) | 28.8-0 | Kettle's own `docs/tasty-version-target.md` / `TastyVersionTarget.kt` comment (already-established project fact) | HIGH |
| TASTY breaking changes 3.8→3.9 relevant to a tool emitting an OLDER minor version | **None found.** Only two TASTY-adjacent changelog entries: "Handle `TypeDefs` in `ensureHasSym`" (an internal pickler bug fix) and "Skip unresolved annotation trees (during TASTy loading)" (a reader leniency improvement) — neither changes tag values/meanings or the backward-compatibility contract | GitHub release notes, tag `3.9.0` | MEDIUM (changelog completeness for a "nothing changed" claim can't be 100% certain, but the backward-compat CONTRACT itself — minor-version monotonic readability — is Scala's own documented guarantee, independently corroborated by Kettle's own `docs/tasty-version-target.md`) |
| Scala 3.9.0 compiler now gives clearer diagnostics for genuinely incompatible TASTy versions / broken classfiles | Confirmed | scala-lang.org/news/3.9/ ("readable and actionable diagnostics for incompatible TASTy versions and broken class files") | MEDIUM (see Pitfall 4 below — this is about a DIFFERENT failure mode than Kettle emits, but flagged in case any test asserts on old raw error text) |
| `kettle-compiler-plugin` is a **Kotlin** K2 compiler plugin (`IrGenerationExtension`/`@ExperimentalCompilerApi`), unrelated to Scala's own compiler-plugin API | Confirmed by reading `kettle-compiler-plugin/build.gradle.kts` | Direct repo read | HIGH — Scala 3.9's own compiler-plugin API is irrelevant to this module; it only consumes `scalaOracle` (a resolved `scala3-compiler_3` jar) for acceptance-test purposes, same mechanism unaffected by which Scala patch is under test |

### Alternatives Considered

| Instead of | Could use | Tradeoff |
|---|---|---|
| Bumping `tastyCore` to `3.9.0` alongside `kettleScalaLatestVersion` | Leave `tastyCore` pinned at `3.8.4` | Bumping is possible (the artifact exists) but not required — see analysis below. Bumping it purely for "currency" without a forcing reason would violate this project's own documented principle ("Bump this only as a deliberate production-dependency decision, never as a side effect of a CI/test change" — `gradle/libs.versions.toml`'s own comment) |
| `examples/consumer-showcase` for SC3 | `examples/arrow-showcase` | consumer-showcase's `build.sbt` hardcodes `ThisBuild / scalaVersion := "3.3.8"` with NO override mechanism wired into `run.sh`/`verify.sh` and is NOT part of CI at all today; arrow-showcase's `Main.scala` declares `//> using scala 3.3.8` as a manual-run DEFAULT, but CI's own `arrow-showcase` step already calls `scala-cli run ... --scala ${{ matrix.scala3-version }}`, and scala-cli's `--scala` CLI flag overrides the `//> using scala` directive — so bumping `kettleScalaLatestVersion` alone makes CI exercise Arrow on 3.9.0 automatically, zero example-file edit needed |

**Installation:** N/A — no new dependency added. Only a version-string edit in `gradle.properties`.

**Version verification performed (per this template's own instruction):**
```
curl -s https://repo1.maven.org/maven2/org/scala-lang/tasty-core_3/maven-metadata.xml
```
Real output confirmed `<latest>3.10.0-RC2</latest>`, `<release>3.10.0-RC2</release>`, and the full
`<versions>` list contains `3.9.0-RC1` through `3.9.0-RC6` then `3.9.0` — no `3.9.1` exists. `3.9.0` is
therefore the correct, current, newest-stable value for `kettleScalaLatestVersion`.

## Architecture Patterns

### Recommended change shape (mirrors every prior version-bump in this project's own docs)

```
gradle.properties                          # kettleScalaLatestVersion: 3.8.4 -> 3.9.0 (ONLY this one line)
gradle/libs.versions.toml                  # tastyCore: UNCHANGED (write the "why not" as a code comment,
                                            #   mirroring the existing "coincidence of timing" comment style)
docs/version-configuration.md              # table + printResolvedVersions example + "coincidence" prose
docs/tasty-version-target.md               # "both scalac 3.3.8 and scalac 3.8.4" -> "... and scalac 3.9.0";
                                            # the tasty-core trap paragraph's "28.8-0" example is UNCHANGED
                                            # (tasty-core itself is not moving) but its "3.8.4" naming should
                                            # be re-verified against whatever tastyCore ends up pinned to
docs/USAGE.md                              # three `scalaVersion = "3.8.4"` / `:= "3.8.4"` example snippets
docs/FEATURE_PARITY.md                     # "(3.3.8 LTS floor, 3.8.4 latest)" -> "... 3.9.0 latest"
README.md                                  # "Scala 3 — latest | 3.8.4" table row; "tasty-core | 3.8.4" row
                                            #   stays 3.8.4 if tastyCore is not bumped (two SEPARATE rows,
                                            #   don't conflate them)
<test files below>                         # hardcoded "3.8.4" matrix-leg-membership literals -- see catalog
```

No `settings.gradle.kts`/root `build.gradle.kts`/`kettle-*/build.gradle.kts`/`.github/workflows/ci.yml` edit
is needed — all of these already read the version from `gradle.properties` (VERSCFG-01/VERSCFG-03), confirmed
by direct inspection of `ci.yml`'s matrix-generation job (`grep -E '^kettleScalaLatestVersion=' gradle.properties`)
and the CI hardcode-guard step (which will PASS unchanged once `3.8.4` no longer appears as a literal anywhere
it currently checks).

### Pattern: dynamic version-derived assertions, not hardcoded per-version literals

The codebase already has the RIGHT pattern for version-gated behavior in one place —
`dev.kettle.testkit.ScalaVersions.atLeast(version, major, minor)` (used for `EXT-02`'s LTS-floor-driven skip)
— parses a version string and compares numerically (including a dedicated test proving it handles two-digit
minors correctly: `3_10_0 clears a 3_4 floor -- the two-digit-minor trap a lexicographic comparison gets
wrong`). The test-code catalog below is the OPPOSITE, weaker pattern: `scalaVersion == "3.8.4"` equality
checks against a fixed allow-list of exactly two known strings. These are the ones that will break. Where
the fix requires asserting something version-SPECIFIC (e.g. "the emitted minor number equals N"), keep the
existing `when`/`if` shape but ADD a branch — do not try to generalize these into `ScalaVersions.atLeast`
calls, since the assertions differ in KIND per leg (exact TASTY minor stamped, or a real measured
compile-time divergence), not merely in threshold.

### Anti-Patterns to Avoid

- **Assuming "the CI hardcode-guard will catch anything I miss."** It only scans
  `settings.gradle.kts build.gradle.kts gradle/libs.versions.toml .github/workflows/ci.yml
  kettle-*/build.gradle.kts` — it does NOT scan `src/test/**/*.kt`. Every hardcoded `"3.8.4"` string literal
  cataloged below is invisible to that guard and must be found by grep, not by trusting a green CI hardcode
  check.
- **Silently widening a `when(...) { "3.3.8" -> ...; "3.8.4" -> ...; else -> error(...) }` branch's `else`
  case instead of adding a real `"3.9.0"` branch.** Several of these branches encode a REAL, previously
  MEASURED divergence in scalac behavior between the two legs (e.g. `ConsumerJarProofTest`'s bare-`.tasty`
  COMPILE-time resolution mode, which genuinely differs between 3.3.8 and 3.8.4). Whether 3.9.0 matches
  3.8.4's behavior, 3.3.8's behavior, or neither is a MEASUREMENT question for the executor, not something to
  assume from this research — see Open Questions.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Confirming the current newest stable Scala 3.9.x patch | Don't trust training-data knowledge of "3.9.0 is latest" without checking | `curl https://repo1.maven.org/maven2/org/scala-lang/tasty-core_3/maven-metadata.xml` (or the equivalent for `scala3-compiler_3`) | The registry's own `<latest>`/`<release>` fields and full `<versions>` list are the ONLY authoritative source; Maven Central's web search index (`search.maven.org`) under-returns and should NOT be trusted alone — see Pitfall 1 |
| Deciding whether TASTY's minor-version bump (28.8 → 28.9) breaks backward-compatibility | Don't assume "any version bump might break things" and start defensively rewriting emitter code | Read `TastyFormat.scala`'s own MinorVersion definition + Kettle's own already-written `docs/tasty-version-target.md` compatibility-contract explanation | TASTY's own documented contract (minor-version-monotonic readability) is exactly why Kettle deliberately emits the OLDEST supported minor (28.3-0) — this is a pre-solved problem in Kettle's own architecture, not something Phase 35 needs to re-derive |
| Re-implementing a "which Scala leg is this" check from scratch in a new test | New ad-hoc string literal comparison | The existing `ScalaOracle.scalaVersion` + either `ScalaVersions.atLeast(...)` (threshold logic) or the established `when(...)`-with-explicit-branches pattern (behavior-divergence logic) | Both mechanisms already exist and are already exercised by CI on both legs; a THIRD ad-hoc pattern would just be one more place to update on the NEXT matrix bump |

**Key insight:** This phase's entire risk surface is "did we find every place a Scala-version literal is
compared against, not just where one is DECLARED." `gradle.properties` and the CI guard solve the
declaration half completely; they solve none of the test-code comparison half.

## Common Pitfalls

### Pitfall 1: Maven Central's web-search index under-returns for exact-version queries
**What goes wrong:** Querying `search.maven.org`'s Solr API (`q=g:org.scala-lang AND a:tasty-core_3 AND
v:3.9.0`) returns `numFound: 0` — appearing to say the artifact does NOT exist.
**Why it happens:** The search index used by `search.maven.org` is a secondary index that can lag or exclude
recently-published or less-frequently-downloaded artifact coordinates; it is NOT the source of truth for
"does this artifact exist on Maven Central."
**How to avoid:** Always cross-check against the repository's own `maven-metadata.xml`
(`https://repo1.maven.org/maven2/<group-path>/<artifact>/maven-metadata.xml`), which IS the authoritative,
Maven-native version list Coursier/Gradle themselves resolve against. This research found `tasty-core_3:3.9.0`
genuinely exists this way, directly contradicting the earlier `search.maven.org` result.
**Warning signs:** A "the artifact doesn't exist" conclusion drawn ONLY from a web-search UI/API, without a
direct `maven-metadata.xml` fetch or an actual `./gradlew :module:dependencies` resolution attempt.

### Pitfall 2: Hardcoded two-leg literal guards in test code, invisible to the CI hardcode-guard
**What goes wrong:** At least 7 test files assert or branch on the literal string `"3.8.4"` as if it were
guaranteed to always be one of exactly two possible `ScalaOracle.scalaVersion` values. Once
`kettleScalaLatestVersion` becomes `3.9.0`, these either FAIL an assertion or CRASH via an explicit
`error("unexpected -PscalaTestVersion: ...")` / `else -> error(...)` branch.
**Why it happens:** These were written when `3.8.4` genuinely was the only "latest" value ever seen; the
CI hardcode-guard (`VERSCFG-03`) was designed to catch version literals in BUILD config, not test assertions
that legitimately need to know which concrete leg is running.
**How to avoid — the exact catalog found by direct repo grep (real line numbers, not assumed):**

| File | Line(s) | Pattern | Failure mode on `3.9.0` | Fix needed |
|---|---|---|---|---|
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyHeaderVersionTest.kt` | 79-83 | `when (ScalaOracle.scalaVersion) { "3.3.8" -> ...; "3.8.4" -> ...; else -> error(...) }` | **CRASHES** (throws via `error(...)`) | Add a `"3.9.0" -> assertEquals(9, scalacMinor, ...)` branch — the value `9` is CONFIRMED by this research (28.9-0, from `scala/scala3` tag `3.9.0`'s `TastyFormat.scala`), not a guess |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt` | 283-297 | `when (ScalaOracle.scalaVersion) { "3.3.8" -> ...; "3.8.4" -> ...; else -> error(...) }` | **CRASHES** | Needs a real MEASUREMENT of whether 3.9.0's bare-`.tasty` COMPILE-time resolution behavior matches 3.3.8's or 3.8.4's (a previously-measured, real divergence) — see Open Questions, do not assume |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt` | ~355-373 | Second `when (ScalaOracle.scalaVersion) { "3.3.8" -> ...; "3.8.4" -> ...; else -> error(...) }` (the `p.getX()`/Java-shape probe) | **CRASHES** | Same — real measurement needed for the analogous getter-shape divergence |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt` | 381 | `if (ScalaOracle.scalaVersion == "3.8.4") { <newest-leg-only -help CLI-flag scan> }` | **SILENTLY SKIPPED on BOTH legs** (no crash, no failure — just quietly stops running once neither leg matches the literal) | Update the literal to `"3.9.0"`, or better, compare against the actually-resolved newest-leg value so a FUTURE bump doesn't reintroduce the same silent gap |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3ShapeGroundTruthTest.kt` | 240-245 | `assertTrue(scalaVersion == "3.3.8" \|\| scalaVersion == "3.8.4", "unexpected -PscalaTestVersion: ...")` | **FAILS** (assertion failure, not a crash) | Change `"3.8.4"` to `"3.9.0"` |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/stdlib/StdlibSymbolsTest.kt` | 94-100 | Same pattern | **FAILS** | Same fix |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ConsumerJarOracleSmokeTest.kt` | 71-77 | Same pattern | **FAILS** | Same fix |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ScalaOracleSmokeTest.kt` | 14-16 | Same pattern | **FAILS** | Same fix |

**Lower-priority, probably-fine-as-is (arbitrary version-string test inputs, NOT matrix-membership guards —
verified by reading their actual bodies, not just grep-matching):**
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ScalaVersionsTest.kt:37` — tests the pure
  `ScalaVersions.atLeast("3.8.4", 3, 4)` comparison utility; any version string works as input, correctness is
  unaffected by the matrix bump. The test's OWN name/docstring ("today's Next matrix leg") becomes stale
  prose once 3.8.4 is no longer next — cosmetic rename only, not a correctness fix.
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ConsumerTransformCachingTest.kt:157` — uses
  `"3.8.4"` merely as "a second, different-from-3.3.8" cache-key-differentiation probe value; any distinct
  string proves the same point.
- `kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/DerivedJarCacheTest.kt:59` — same
  arbitrary-differing-value pattern for a cache-miss test.

**Warning signs:** Running the full-blanket gate on the new `3.9.0` leg and seeing failures/crashes in
`kettle-tasty-emitter:test` or `kettle-testkit:test` that are NOT engine regressions but test-harness
version-string mismatches — read the failure message before assuming a real regression; every one of the
"CRASHES" rows above produces a message literally containing the string `"unexpected"` or
`"matrix-leg mix-up"`.

### Pitfall 3: `examples/consumer-showcase`'s build.sbt and `examples/arrow-showcase`'s scala-cli directive do NOT read `gradle.properties`
**What goes wrong:** Assuming that bumping `kettleScalaLatestVersion` automatically changes what Scala
version either example project compiles/runs against.
**Why it happens:** sbt and scala-cli have no mechanism to read a Gradle property file; both examples
hardcode a literal Scala version (`consumer-showcase/build.sbt`: `ThisBuild / scalaVersion := "3.3.8"`;
`arrow-showcase/scala-consumer/Main.scala`: `//> using scala 3.3.8`) as their OWN independent literal,
outside the scope of VERSCFG-01/VERSCFG-03's guard (which only scans Gradle files).
**How to avoid:** For SC3's real-JVM-execution proof, do NOT edit `consumer-showcase/build.sbt`'s literal
(and don't assume doing so is even wired to run in CI — it isn't; `consumer-showcase` has NO CI step at all
today, confirmed by reading `.github/workflows/ci.yml` in full). Instead, reuse
`examples/arrow-showcase`, whose CI step already does
`scala-cli run examples/arrow-showcase/scala-consumer/Main.scala --scala ${{ matrix.scala3-version }}` — the
`--scala` CLI flag OVERRIDES the file's own `//> using scala 3.3.8` directive (scala-cli's own documented CLI
override precedence). Once `kettleScalaLatestVersion` = `3.9.0`, CI's "latest" leg automatically runs Arrow
against `--scala 3.9.0` with ZERO example-file edit required. This is directly reusable evidence for SC3
without inventing a new harness or editing `consumer-showcase`.
**Warning signs:** Planning a task to "update consumer-showcase's build.sbt scalaVersion" for SC3 — this
targets a fixture that ISN'T in CI and has no override mechanism; the lower-friction, already-wired path is
Arrow.

### Pitfall 4: Scala 3.9.0's improved diagnostics are for a DIFFERENT failure mode than anything Kettle triggers today
**What goes wrong:** Assuming the release-note line "readable and actionable diagnostics for incompatible
TASTy versions and broken class files" means Kettle's OWN emitted 28.3-0 files will now produce different
(or new) compiler error text.
**Why it happens:** Surface-level pattern match between "TASTy version" wording in the changelog and this
phase's own TASTY-compatibility concern.
**How to avoid:** This diagnostic improvement fires when a TASTy file's version is genuinely INCOMPATIBLE
(too new for the reading compiler, or the classfile is corrupted) — Kettle deliberately emits 28.3-0, which
is COMPATIBLE with 3.9.0 per the minor-version-monotonic contract, so this code path should never trigger for
Kettle's own output. It's flagged here only so nobody is surprised if some UNRELATED, genuinely-broken input
(e.g. a hand-corrupted fixture in an existing negative test) now produces different error text than before —
check `TooNewMetadataVersionAssemblyTest.kt` and any other deliberately-broken-input test for exact-string
assertions against old scalac 3.8.4 error wording if any such test starts failing after the bump; this is
believed unlikely to affect any test given a search found no test asserting raw scalac diagnostic TEXT for
an incompatible-TASTy scenario, but wasn't exhaustively verified — flagged as Open Question 2.
**Warning signs:** A gate failure whose diff is purely in error-message STRING CONTENT, not in
success/failure outcome.

### Pitfall 5: ROADMAP SC5's own named example (`Handshake`) is stale as of this research
**What goes wrong:** Taking ROADMAP.md's "e.g. the pre-existing `Handshake` `APPLIEDtpt`/162 `MatchError`
behaving differently" literally and re-testing `Handshake` as if it were still an open residual.
**Why it happens:** ROADMAP.md's Phase 35 section was written in the requirements-definition pass (added
2026-09-09, alongside SCALA39-01/02), predating Phase 34.1's fix (closed 2026-09-12, three days later in this
project's own accelerated timeline). This is exactly the kind of drift research is supposed to catch.
**How to avoid — verified via direct read of `34.1-GATE-EVIDENCE.md` SC2 (quoted verbatim):**

    **`okhttp3.Handshake`** — ... VERDICT: real derive -> real scalac -> real JVM execution, all three rungs
    GREEN. `okhttp3.Handshake`'s `APPLIEDtpt`/162 crash (30-RESEARCH.md Open Question 2, pinned since Phase 30)
    is CONFIRMED FIXED by A1FIX-01.

`Handshake` is FIXED, not residual. The planner must substitute a genuinely-still-OPEN candidate for SC5's
"reproduces differently on 3.9" measurement. Per `34.1-GATE-EVIDENCE.md`'s own "Residuals routed forward"
list, real candidates still open as of Phase 35's start:
- **`org.http4k.core.Wildcard`'s JVM-execution defect** (`AssertionFailedError` on a stale-default
  `Object.toString()`) — `unsupported-construct-triage.md` § A8, v1.5 candidate.
- **`class Sorter<T : Comparable<T>>`'s cyclic-reference gap** (a real dotc `[E046]` Cyclic Error) —
  `unsupported-construct-triage.md` § A9, v1.5 candidate.
- **The Lens `owner = null` emission bug** — § A6 (an EMISSION-time bug, not an unpickling one — least likely
  to be compiler-version-sensitive, since it never reaches scalac's reader).
- **`FBOUNDED_METHOD_TYPE_PARAMETER`** — § A7 (a descriptor-erasure mismatch, also emission-side).
- **`AppliedIntRepo`'s `NoSuchMethodError`** — § A10 (a generic-bridge boxing mismatch, JVM-execution-time,
  not a compiler-read-time issue — plausibly compiler-version-INSENSITIVE, but not verified either way).
- **`okio.ByteString`'s A1 tag-confusion status** — explicitly left UNMEASURED by Phase 34.1 (not asserted
  fixed even though it plausibly shares the same fixed `identTpt` mechanism) — the single BEST candidate to
  actually measure fresh on 3.9.0, since it's the one A1-family manifestation nobody has confirmed either way
  yet, on ANY leg.
**Warning signs:** A plan task literally named around re-verifying `Handshake` for Phase 35 — this is
already-done work from Phase 34.1, not new Phase 35 scope.

## Code Examples

### The exact current full-blanket both-legs gate command (verbatim, from `34.1-GATE-EVIDENCE.md` SC5)

```bash
# Default ("latest") leg — after this phase's edit, this leg runs against 3.9.0 automatically because
# kettleScalaLatestVersion is the default scalaTestVersion every module's build.gradle.kts falls back to:
./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test \
  :kettle-tasty-emitter:test :kettle-consumer:test :kettle-consumer-support:test \
  :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks

# LTS leg — explicit override, unchanged by this phase:
./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test \
  :kettle-tasty-emitter:test :kettle-consumer:test :kettle-consumer-support:test \
  :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks -PscalaTestVersion=3.3.8

# Gradle-plugin transform regression subset (default leg only, same as every prior phase):
./gradlew :kettle-gradle-plugin:test --rerun-tasks
```
Run **strictly sequentially, never concurrently** (both legs share the same `~/.ivy2`/build-local publish
locations) — this constraint is stated explicitly in every prior phase's gate evidence, including
`34.1-GATE-EVIDENCE.md`'s own header line.

**Baseline to diff against (Phase 34.1's closing numbers, from `34.1-GATE-EVIDENCE.md` SC5 — this, not
Phase 34's older 222c/1607t numbers, is the correct baseline per `35-CONTEXT.md`'s own explicit instruction):**
- Default leg: **224 classes / 1614 tests / 0 failures**
- LTS leg (3.3.8): **224 classes / 1614 tests / 0 failures / 3 skips** (`ExtensionAmbiguityAcceptanceTest`,
  unchanged reason across every prior phase)
- Gradle-plugin subset: **10 classes / 30 tests / 0 failures**

Any count delta on the new `3.9.0` leg must be fully attributed by name (per this milestone's own established
"UNATTRIBUTED DELTAS: 0" discipline) — expect a `+N` from whichever of Pitfall 2's `"3.9.0"`-branch additions
get implemented as new assertions rather than modified existing ones.

### CI matrix generation (verbatim, `.github/workflows/ci.yml` lines 23-34) — confirms zero CI-file edit needed

```yaml
- id: gen
  name: Read the Scala 3 matrix from gradle.properties
  run: |
    set -euo pipefail
    LTS=$(grep -E '^kettleScalaLtsVersion=' gradle.properties | cut -d= -f2)
    LATEST=$(grep -E '^kettleScalaLatestVersion=' gradle.properties | cut -d= -f2)
    ...
    echo "scala3-versions=[\"$LTS\",\"$LATEST\"]" >> "$GITHUB_OUTPUT"
```
This is the exact "generate CI Scala matrix from gradle.properties" mechanism (commit `2ca84ef`, cited in
CONTEXT.md) — editing `gradle.properties` alone is sufficient for CI's matrix to pick up `3.9.0`.

### `TastyVersionTarget.kt` (verbatim, current, unchanged by this phase — included for context)

```kotlin
object TastyVersionTarget {
    const val MAJOR: Int = 28
    const val MINOR: Int = 3
    const val EXPERIMENTAL: Int = 0
    const val TOOLING: String = "Kettle 0.1.0 (TASTY 28.3-0)"
}
```
This does NOT change — Kettle keeps emitting the 3.3.8-LTS-floor TASTY version (28.3-0) regardless of which
Scala compiler is doing the READING. Its own top-of-file comment ("These MUST NOT be replaced by
`TastyFormat.MajorVersion()`/`MinorVersion()`. Those constants describe the version of the `tasty-core_3:3.8.4`
artifact itself (28.8-0), not Kettle's target.") should have its `3.8.4`/`28.8-0` example numbers left as-is
UNLESS `tastyCore` is bumped (recommended: it is not).

## State of the Art

| Old (3.8.4-era) | New (3.9.0-era) | When changed | Impact on Kettle |
|---|---|---|---|
| `kettleScalaLatestVersion=3.8.4` | `kettleScalaLatestVersion=3.9.0` | This phase | The only required `gradle.properties` edit |
| Scala 3.8.4 was the current non-LTS "latest" line | Scala 3.9.0 is the new LTS line (succeeds 3.3 LTS) | 2026-09-03 (real release date) | Kettle's "latest" leg is now itself an LTS release — a durability improvement, not a risk increase |
| TASTY 28.8-0 (3.8.4's own stamp) | TASTY 28.9-0 (3.9.0's own stamp) | 2026-09-03 | Backward-compatible minor bump per TASTY's own contract; Kettle's emitted 28.3-0 remains readable — no emitter change required |
| `tasty-core_3:3.8.4` was the only production pin | `tasty-core_3:3.9.0` now exists on Maven Central too | 2026-09-03 | Available but NOT required to adopt — see tasty-core analysis |

**Deprecated/outdated (as of this research, unrelated to Kettle's own scope but worth the planner knowing):**
- Scala 2.13's `-Ytasty-reader` interop tops out at Scala 3.7 artifacts per the 3.9 release notes — irrelevant
  to Kettle (Kettle never targets Scala 2.13 consumption), noted only because it appeared during release-notes
  research and could otherwise be mistaken for a Kettle-relevant TASTY-compatibility regression.
- JDK 17+ is now mandatory for Scala 3.9 — Kettle's toolchain is already JDK 21 (see `README.md`'s pinned-
  versions table), so this is a non-issue.

## Open Questions

1. **Does `ConsumerJarProofTest`'s bare-`.tasty` COMPILE-time divergence (currently `"3.3.8"` fails /
   `"3.8.4"` succeeds) match 3.8.4's behavior, 3.3.8's behavior, or something new on 3.9.0?**
   - What we know: this is a REAL, previously-MEASURED divergence between the two legs (documented inline in
     the test itself, citing `02-01 ground truth` and `19-RESEARCH.md`) — not a hypothetical.
   - What's unclear: whether 3.9.0 preserves 3.8.4's "standalone-.tasty COMPILE-time mode exists" behavior, or
     reverts, or does something else entirely. This is exactly the kind of "real 3.9-only residual" ROADMAP
     SC5 asks to be documented and routed if found — genuinely unknown until measured.
   - Recommendation: the executor must run the actual probe against a real 3.9.0 `scalac` and record the
     REAL result before writing the new `when` branch — do not guess "probably matches 3.8.4 since it's
     newer."

2. **Does any existing test assert on raw scalac error-message TEXT for a genuinely-incompatible-TASTy or
   broken-classfile scenario** (the exact class of diagnostic Scala 3.9.0's release notes say got clearer)?
   - What we know: `TooNewMetadataVersionAssemblyTest.kt` exists and its name suggests it deliberately
     constructs a too-new scenario; a targeted read of that one file (not done in this research pass — flagged
     for the planner/executor) would resolve this definitively.
   - What's unclear: whether it asserts exact error STRING content (fragile against a diagnostics-wording
     change) or merely success/failure + a substring like "incompatible" (robust).
   - Recommendation: read `TooNewMetadataVersionAssemblyTest.kt` during planning/Wave-0 and, if it does
     exact-string-match old scalac wording, treat any resulting failure as a wording-drift finding to fix
     the assertion, not an engine regression.

3. **Should `tastyCore` in `gradle/libs.versions.toml` be bumped to `3.9.0` even though not "genuinely
   required"?**
   - What we know: the artifact exists; the tag/hash primitives Kettle uses are documented as stable across
     TASTY minor versions; the project's own stated policy is "bump only as a deliberate production-dependency
     decision, never as a side effect of a CI/test change."
   - What's unclear: nothing technical — this is a judgment call the requirement itself explicitly defers
     ("checked against the real 3.9 tasty-core artifact and its TASTY version, with the decision written down
     either way, not assumed").
   - Recommendation: do NOT bump it. Write the "why not" down (mirroring the existing `libs.versions.toml`
     comment style) rather than silently leaving the coincidence-turned-non-coincidence unexplained. This
     satisfies SCALA39-01's own "written note" requirement either way.

## Validation Architecture

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit Jupiter 5.14.4 (`gradle/libs.versions.toml`), driven via Gradle's `test` task per module |
| Config file | No standalone JUnit config; per-module `build.gradle.kts` (`useJUnitPlatform()`), version knobs in `gradle.properties`/`gradle/libs.versions.toml` |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "TastyHeaderVersionTest" -PscalaTestVersion=3.9.0` (single-class, single-leg sanity check before the full gate) |
| Full suite command | The full-blanket both-legs gate reproduced verbatim in "Code Examples" above |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| SCALA39-01 | `kettleScalaLatestVersion` resolves to `3.9.0` everywhere it should | smoke | `./gradlew -q printResolvedVersions -PscalaTestVersion=3.9.0` + `./gradlew :kettle-testkit:dependencies --configuration scalaOracle -PscalaTestVersion=3.9.0 \| grep -q 'scala3-compiler_3:3.9.0'` (mirrors CI's own two existing assertion steps) | ✅ mechanism exists (`printResolvedVersions`, CI's own dependency-grep step); no new file needed |
| SCALA39-01 | The ~7 hardcoded `"3.8.4"` test-code guards (Pitfall 2 catalog) are updated for the new leg | unit | `./gradlew :kettle-tasty-emitter:test :kettle-testkit:test --tests "*ScalaOracleSmokeTest*" --tests "*ConsumerJarOracleSmokeTest*" --tests "*Scala3ShapeGroundTruthTest*" --tests "*StdlibSymbolsTest*" --tests "*TastyHeaderVersionTest*" --tests "*ConsumerJarProofTest*" -PscalaTestVersion=3.9.0` | ✅ all files exist, edits only |
| SCALA39-02 | Full engine suite green on both new matrix legs, zero unattributed new failures | integration (full gate) | The full-blanket both-legs gate command, reproduced verbatim above | ✅ existing gate, no Wave-0 gap |
| SCALA39-02 | Kettle's 28.3-0 TASTY loads without error under real scalac 3.9.0, real derive→compile→JVM-execute | acceptance (real-library, rung-3) | `examples/arrow-showcase/run.sh` then `scala-cli run examples/arrow-showcase/scala-consumer/Main.scala --scala 3.9.0` (mirrors CI's own arrow-showcase step exactly) | ✅ existing fixture, zero new file; CI wiring already parameterized |
| SCALA39-02 | Any 3.9-only residual is documented and routed, not silently absorbed | manual-only (by design — this is a documentation/triage requirement, not a test) | N/A — update `.planning/research/post-v1.4-candidates.md` / `unsupported-construct-triage.md` by name if a residual is found | N/A |

### Sampling Rate
- **Per task commit:** targeted single-class test runs on whichever leg the edit concerns (e.g. the
  `TastyHeaderVersionTest` edit gets `:kettle-tasty-emitter:test --tests TastyHeaderVersionTest
  -PscalaTestVersion=3.9.0` before moving on).
- **Per wave merge / before the closing plan:** the full-blanket both-legs gate (both legs, strictly
  sequentially), matching every prior phase's own closing-plan discipline.
- **Phase gate:** Full both-legs gate green, plus the Arrow rung-3 real-JVM-execution proof, before
  `/gsd:verify-work`.

### Wave 0 Gaps
None — every test file this phase needs to touch already exists (the catalog in Pitfall 2), and the
real-library acceptance fixture (`examples/arrow-showcase`) already exists with CI wiring already
parameterized on `kettleScalaLatestVersion`. No new test infrastructure, framework install, or fixture
scaffolding is needed before implementation can begin.

## Sources

### Primary (HIGH confidence)
- `https://repo1.maven.org/maven2/org/scala-lang/tasty-core_3/maven-metadata.xml` — real fetch, confirmed
  `3.9.0` is the newest stable 3.9.x patch, `3.10.0-RC2` is the next line (still RC), and
  `org.scala-lang:tasty-core_3:3.9.0` genuinely exists as a published artifact.
- `https://raw.githubusercontent.com/scala/scala3/3.9.0/tasty/src/dotty/tools/tasty/TastyFormat.scala` — real
  fetch of the exact release tag, confirmed `MajorVersion = 28`, `MinorVersion = 9`, `ExperimentalVersion = 0`
  (i.e., Scala 3.9.0 stamps TASTY 28.9-0).
- `https://scala-lang.org/news/3.9/` — official Scala 3.9 LTS release announcement (release date, LTS
  succession, breaking-changes list, TASTy-reader/diagnostics notes).
- `https://github.com/scala/scala3/releases/tag/3.9.0` — official GitHub release notes (pickling/TASTy-loading
  changelog entries checked for anything TASTY-format-breaking; none found).
- Direct repository reads (this project): `gradle.properties`, `gradle/libs.versions.toml`,
  `.github/workflows/ci.yml`, `docs/version-configuration.md`, `docs/tasty-version-target.md`, `README.md`,
  `docs/USAGE.md`, `docs/FEATURE_PARITY.md`, `TastyVersionTarget.kt`, `TastyHeaderVersionTest.kt`,
  `.planning/phases/34.1-a1-tag-confusion-family-fix/34.1-GATE-EVIDENCE.md`,
  `examples/consumer-showcase/{run.sh,verify.sh,build.sbt}`, `examples/arrow-showcase/{run.sh,scala-consumer/Main.scala}`,
  and the full repo-wide grep catalog of `"3.8.4"` literals in `.kt` files (Pitfall 2's table).

### Secondary (MEDIUM confidence)
- WebSearch summary of `https://contributors.scala-lang.org/t/scala-3-9-0-release-thread/7477` and
  `https://users.scala-lang.org/t/scala-3-9-0-lts-has-been-released/12372` — corroborate the release date and
  LTS status found in the primary sources above; not independently re-fetched in full.

### Tertiary (LOW confidence)
- None retained — every WebSearch-sourced claim above was cross-verified against an official primary source
  (Maven Central's own metadata, or the `scala/scala3` GitHub repo directly) before being stated as fact.

## Metadata

**Confidence breakdown:**
- Standard stack (exact version numbers, TASTY format facts): HIGH — every number was verified against a
  primary registry or the exact tagged source file, not training-data recall.
- Architecture (which files need editing, gate command, CI wiring): HIGH — derived from direct repository
  reads, not inference.
- Pitfalls (hardcoded test-code literals, stale ROADMAP example): HIGH — the Pitfall 2 catalog and the
  Pitfall 5 staleness finding are both from direct `grep`/file reads of the CURRENT repository state, not
  assumption.
- Open Questions (real behavioral divergence on 3.9.0): appropriately LOW/unknown — these genuinely require
  running real scalac 3.9.0 during execution, which this research phase does not do (no local 3.9.0 toolchain
  invoked; only Maven Central and GitHub sources were fetched).

**Research date:** 2026-09-12
**Valid until:** Short shelf life for the "3.9.0 is newest" claim specifically — Scala's release cadence means
a `3.9.1` patch or `3.10.0` stable could land within weeks; re-verify against `maven-metadata.xml` immediately
before executing if any time has passed since this research. The TASTY-compatibility and architecture findings
(gate command, file catalog, CI wiring) are stable regardless of exact patch version and valid for the
duration of this phase.
