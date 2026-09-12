---
phase: 35-scala-3-9-lts-matrix-bump
plan: 02
subsystem: testing
tags: [scala3, tasty, tasty-query, gradle, version-matrix, kettle-tasty-emitter]

requires:
  - phase: 35-scala-3-9-lts-matrix-bump
    provides: "35-01's kettleScalaLatestVersion bump 3.8.4 -> 3.9.0 in gradle.properties, plus the
      tastyCore no-bump decision and the seven-file known-red handoff"
provides:
  - "kettle-tasty-emitter's six version-conditional test-code sites (three research-catalogued, three
    found only during planning) now name 3.9.0 explicitly, each with an else -> error(...) tripwire"
  - "a byte-layout-only rewrite of the test-support TastyDump.parse() that reads TASTY headers without
    routing through tasty-core_3's own bundled forward-compatibility ceiling, discovered as a real
    blocking issue mid-execution"
  - "gradle/libs.versions.toml's tastyQuery pin bumped 1.8.0 -> 1.9.0 (a real src/main production
    dependency of StdlibSymbols.kt), verified against real Maven Central metadata and real GitHub
    release notes, needed because tasty-query 1.8.0 cannot parse TASTY 28.9-0 at all"
  - "a real, both-legs :kettle-tasty-emitter:test sweep (54c/438t/0f on both 3.9.0 and 3.3.8, +0c/+0t
    vs. the pre-phase baseline) with a classified failure inventory (UNEXPECTED COUNT: 0)"
  - "a written record of one expected 3.9-only divergence (the TASTY minor stamp itself, 8 -> 9) and
    two confirmed IDENTICAL-to-3.8.4 behaviours (section layout, bare-.tasty resolvability), feeding
    35-05's residual routing"
affects: [35-03-kettle-testkit-guard-repairs, 35-05, 35-06-closing-gate]

tech-stack:
  added: []
  patterns:
    - "A test-support helper that needs to READ an arbitrary TASTY header for introspection should
      never route through a version-pinned library's own compatibility-CHECKING entry point --
      re-implement the raw byte walk instead, so the helper works across every leg regardless of
      which reader/writer library happens to be pinned at what version."
    - "A third-party TASTY-reading dependency (tasty-query) that resolves real oracle-compiled
      classpaths must track the CURRENT matrix's newest leg, unlike a fixed-primitives production
      dependency (tasty-core) that can stay independently pinned -- these are different pins with
      different bump policies even though both live in the same versions.toml block."

key-files:
  created:
    - .planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-02-tasty-query-decision.txt
    - .planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-02-measured-3.9.0-divergences.txt
    - .planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-02-emitter-sweep-scala-3.9.0.txt
    - .planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-02-emitter-sweep-scala-3.3.8.txt
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyHeaderVersionTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3ShapeGroundTruthTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/stdlib/StdlibSymbolsTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyGroundTruthTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt
    - gradle/libs.versions.toml
    - .github/workflows/ci.yml

key-decisions:
  - "TastyDump.kt (test-only support helper) rewritten to parse TASTY headers by hand -- the same raw
    magic/nat/uuid byte walk dotty.tools.tasty.TastyHeaderUnpickler performs internally -- instead of
    calling readFullHeader(), which enforces tasty-core_3's own bundled forward-compatibility ceiling
    (stable only up to TASTY 28.8, since 35-01 deliberately left tastyCore pinned at 3.8.4). Real
    scalac 3.9.0 stamps 28.9-0, which that check refused to parse at all -- a genuine, previously
    unknown consequence of 35-01's own tastyCore pin. Zero src/main touched; tastyCore's pin unchanged."
  - "gradle/libs.versions.toml's tastyQuery key bumped 1.8.0 -> 1.9.0. This is a DIFFERENT dependency
    from tastyCore (ch.epfl.scala:tasty-query_3, a real src/main production dependency of
    StdlibSymbols.kt used to resolve stdlib references against the real oracle classpath) with a
    DIFFERENT bump policy: unlike tastyCore's fixed emission primitives, tasty-query must track
    whatever TASTY the current matrix's newest leg produces. Verified via real Maven Central
    maven-metadata.xml (1.9.0 is the immediate next release after 1.8.0) and real GitHub release
    notes (v1.9.0, 2026-08-27: 'Upgrade to Scala 3.9.0 and support its TASTy.') that 1.9.0 is a
    purpose-built fix, not a currency-only bump. CI's VERSCFG-03 hardcode-guard exception list
    extended from two names (tastyCore, kotlinMetadataJvm) to three (adding tastyQuery), mirroring
    35-01's own established pattern; reproduced locally, OFFENDERS=[]."
  - "Site A's TASTY-minor divergence (8 on 3.8.4 -> 9 on 3.9.0) is recorded as the plan's one expected
    3.9-only divergence -- the intended consequence of the version bump itself, not a residual defect
    to route forward. Sites B (section layout) and C (bare-.tasty resolvability) both measured
    IDENTICAL to 3.8.4's previously-recorded behaviour, directly answering 35-RESEARCH.md Open
    Question 1 (whether 3.9.0 kept the standalone-.tasty resolution capability) for the emitter side:
    KEPT."

requirements-completed: []

duration: ~55min
completed: 2026-09-12
---

# Phase 35 Plan 02: kettle-tasty-emitter Version-Guard Repairs Summary

**Six hardcoded 3.8.4-vs-3.3.8 test-code guards repaired for the real 3.9.0 leg (three from
research, three found only during planning), plus two real, previously-uncatalogued blocking
issues fixed along the way -- a test-only TASTY-header-parsing rewrite and a production tasty-query
dependency bump, both required before `:kettle-tasty-emitter:test` could go green on 3.9.0 at all.**

## Performance

- **Duration:** ~55 min
- **Started:** 2026-09-12 (first file reads)
- **Completed:** 2026-09-12
- **Tasks:** 3 planned, all completed
- **Files modified:** 7 (5 source/test files, 2 build-config files)
- **Files created:** 4 (all evidence transcripts)

## Accomplishments
- All three research-catalogued matrix-leg guards (`TastyHeaderVersionTest`'s `when`-block,
  `Scala3ShapeGroundTruthTest` and `StdlibSymbolsTest`'s "one of the two matrix legs" checks) now
  name `3.9.0` explicitly, each keeping its `else -> error(...)` tripwire.
- All three planning-found sites in `TastyGroundTruthTest.kt` (the TASTY-minor expectation, the
  section-layout list, and the bare-`.tasty` resolvability branch) rewritten as explicit two-leg
  `when` blocks, each value taken from a REAL measurement against scalac 3.9.0, never inherited from
  3.8.4 by assumption.
- Discovered and fixed a real blocking issue neither `35-RESEARCH.md` nor `35-01` catalogued:
  `TastyDump.kt` (a test-support helper) crashed on ANY TASTY file stamped 28.9-0, because it routed
  through `tasty-core_3`'s own bundled version-compatibility check (pinned at 3.8.4, stable only to
  28.8). Rewritten to read the header's raw byte layout directly, without that check.
- Discovered and fixed a second, more consequential real blocking issue: `StdlibSymbols.kt` (real
  `src/main` production code) uses `ch.epfl.scala:tasty-query_3` to resolve stdlib symbols against
  the real oracle classpath; version 1.8.0's own bundled reader also rejected TASTY 28.9-0. Verified
  via real Maven Central metadata and real GitHub release notes that 1.9.0 adds exactly this support,
  and bumped the pin accordingly -- zero `src/main` code changes required.
- Full both-legs `:kettle-tasty-emitter:test` sweep: 54 classes / 438 tests / 0 failures on BOTH the
  default (3.9.0) and LTS (3.3.8) legs, run strictly sequentially, `+0c/+0t` vs. the pre-phase
  baseline, `UNATTRIBUTED DELTAS: 0`, `UNEXPECTED COUNT: 0` in the failure inventory.

## Task Commits

Each task was committed atomically:

1. **Task 1: the three mechanical matrix-leg guards + tastyQuery bump** - `7c51568` (feat)
2. **Task 2: TastyGroundTruthTest's three planning-found sites, measured not inherited** - `6b59471` (feat)
3. **Task 3: full both-legs sweep with classified failure inventory** - `8780334` (docs)

_No separate plan-metadata-only commit was needed beyond this SUMMARY/STATE/ROADMAP update._

## Files Created/Modified
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyHeaderVersionTest.kt` - `"3.8.4" ->` branch replaced with `"3.9.0" -> assertEquals(9, ...)`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3ShapeGroundTruthTest.kt` - matrix-leg allow-list now checks `"3.9.0"` instead of `"3.8.4"`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/stdlib/StdlibSymbolsTest.kt` - identical allow-list fix
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyGroundTruthTest.kt` - three `if/else` sites rewritten as explicit `when` blocks with real-measured 3.9.0 branches and `else -> error(...)` tripwires
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt` - `parse()` now reads the TASTY header by hand instead of via `TastyHeaderUnpickler.readFullHeader()`, bypassing tasty-core's bundled version-compatibility check
- `gradle/libs.versions.toml` - `tastyQuery` bumped `1.8.0` -> `1.9.0`, with a rationale comment distinguishing this bump's policy from tastyCore's own no-bump decision
- `.github/workflows/ci.yml` - VERSCFG-03 hardcode-guard's exception list extended from two names to three (added `tastyQuery`)
- `.planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-02-tasty-query-decision.txt` - full real-evidence record of the tasty-query finding and fix
- `.planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-02-measured-3.9.0-divergences.txt` - per-site old/measured/new/verdict record for Task 2's three sites, plus the failure inventory
- `.planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-02-emitter-sweep-scala-3.9.0.txt` / `-3.3.8.txt` - real JUnit-XML-derived both-legs sweep transcripts

## Decisions Made
- See frontmatter `key-decisions` for the full rationale on both the `TastyDump.kt` rewrite and the
  `tastyQuery` bump, and on why Site A's TASTY-minor change is the plan's one *expected* divergence
  rather than a residual finding.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `TastyDump.parse()` crashed on any TASTY file stamped 28.9-0**
- **Found during:** Task 1, running the three named test classes for the first time against the real 3.9.0 leg
- **Issue:** `TastyDump.parse()` called `TastyHeaderUnpickler(bytes).readFullHeader()`, which enforces `tasty-core_3`'s own bundled forward-compatibility ceiling (stable to TASTY 28.8, since `tastyCore` stays pinned at 3.8.4 per 35-01). Real scalac 3.9.0 stamps 28.9-0, which that check rejects outright with `UnpickleException: Forward incompatible TASTy file`, blocking every test that inspects real oracle-compiled 3.9.0 output (11 of 21 tests in the three named classes failed this way).
- **Fix:** Rewrote `parse()` to read the header's raw byte layout by hand (magic bytes, 3 version nats, tooling-version string, UUID) -- the identical sequence `TastyHeaderUnpickler.readFullHeader()` performs internally, confirmed against the real `dotty.tools.tasty.TastyHeaderUnpickler.scala` source -- without invoking its version-range check.
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt` (test-only, zero `src/main` touched)
- **Verification:** All three named test classes went from 11 failures to 2 (the remaining 2 traced to a separate finding, below); re-ran after the second fix, 0 failures.
- **Committed in:** `7c51568` (Task 1)

**2. [Rule 3 - Blocking] `tasty-query_3:1.8.0` cannot parse TASTY 28.9-0, blocking real `StdlibSymbols` resolution**
- **Found during:** Task 1, after fixing deviation #1 above
- **Issue:** `StdlibSymbols.kt` (real `src/main` production code, EMIT-02) uses `ch.epfl.scala:tasty-query_3` to resolve stdlib references (`scala.Product`, `scala.Function0`, etc.) against the real oracle classpath. Version 1.8.0's own bundled reader also rejects TASTY 28.9-0 (`tastyquery.Exceptions$TastyFormatException: ... found {majorVersion: 28, minorVersion: 9}`), crashing `StdlibSymbolsTest`'s two symbol-arity-dependent methods the moment the oracle leg became 3.9.0.
- **Fix:** Verified via real Maven Central `maven-metadata.xml` that `1.9.0` is the immediate next tasty-query release, and via real GitHub release notes (tag `v1.9.0`, 2026-08-27) that it states verbatim "Upgrade to Scala 3.9.0 and support its TASTy." Bumped `gradle/libs.versions.toml`'s `tastyQuery` pin `1.8.0` -> `1.9.0` (a version-catalog change, explicitly permitted by ROADMAP's "Unfrozen this phase" list) and extended CI's VERSCFG-03 hardcode-guard exception list to name it, mirroring 35-01's own established pattern for `tastyCore`/`kotlinMetadataJvm`.
- **Files modified:** `gradle/libs.versions.toml`, `.github/workflows/ci.yml` (comment-and-exception-list only, zero behavioural CI change), plus the new evidence file `35-02-tasty-query-decision.txt`
- **Verification:** Re-ran the three named test classes: 21/21 PASSED, BUILD SUCCESSFUL. Reproduced the CI hardcode-guard locally: `OFFENDERS=[]`. Zero `src/main` diff introduced (`StdlibSymbols.kt`'s use of tasty-query's public API is unaffected by the version bump).
- **Committed in:** `7c51568` (Task 1)

---

**Total deviations:** 2 auto-fixed (both Rule 3, blocking issues)
**Impact on plan:** Both fixes were strict prerequisites for the plan's own Task 1 acceptance criteria ("BUILD SUCCESSFUL with 0 failures on the default leg") to be achievable at all -- without them, no test in this module that inspects real 3.9.0-compiled TASTY or resolves real stdlib symbols could ever pass. Neither fix touched `src/main` behaviour beyond a dependency-version-pin bump with a verified-compatible public API; no scope creep beyond what was strictly necessary to unblock the plan's own named tests.

## Issues Encountered
None beyond the two auto-fixed deviations above, both fully documented and verified.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `kettle-tasty-emitter` is fully green on both matrix legs (54c/438t/0f each), with every
  version-conditional site this module owns now explicit about 3.9.0 and every branch's value
  real-measured rather than assumed.
- Two real, previously-unknown findings (the `TastyDump.kt` header-parsing dependency on tasty-core's
  ceiling, and tasty-query's own TASTY-version gate) are now fixed and fully documented in
  `35-02-tasty-query-decision.txt` for 35-05/35-06 to cite if needed -- neither requires further
  routing, both are complete, verified fixes.
- `35-02-measured-3.9.0-divergences.txt` gives 35-05 a ready-made residual-routing input: one expected
  divergence (the TASTY minor stamp itself), zero unexpected ones.
- SCALA39-01/SCALA39-02 remain unticked in `.planning/REQUIREMENTS.md`, as required -- only 35-06 may
  tick them.
- Ready for 35-03 (kettle-testkit's own hardcoded version-guard repairs, the remaining files from
  35-01's seven-file handoff).

---
*Phase: 35-scala-3-9-lts-matrix-bump*
*Completed: 2026-09-12*

## Self-Check: PASSED

All 12 claimed files confirmed present on disk (4 evidence files, this SUMMARY.md, 5 modified
source/test files, gradle/libs.versions.toml, .github/workflows/ci.yml). All 3 claimed commits
(`7c51568`, `6b59471`, `8780334`) confirmed present in `git log --oneline --all`.
