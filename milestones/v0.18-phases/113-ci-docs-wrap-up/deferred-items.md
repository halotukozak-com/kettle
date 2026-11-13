# Phase 113 Deferred Items

Phase 113 closes v0.18's roadmap (9/9 requirements now Validated). These items are measured facts disclosed
during this phase and its predecessors, deliberately left open rather than fixed here -- each one already
named in `113-GATE-EVIDENCE.md`'s own Scope Decision and `113-VALIDATION.md`'s own Scope Decision.

## 1. The current-line kctfork/Kotlin version skew (KTMATRIX-09's disclosed gap, not fixed)

**Measured fact:** the pinned `kettleKotlinVersion=2.5.0-Beta2` puts `kotlin-compiler:2.5.0-Beta2` on the
default test classpath, but kctfork `0.14.0` (the newest kctfork release) pulls in its own, unforced
`kotlin-compiler-embeddable:2.4.20` as a transitive dependency and drives that embeddable compiler
in-process -- so the default suite's actual in-process compiler is one minor behind the nominal pin.
Measured via `./gradlew -q :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath`
(`evidence/current-line-classpath.txt`).

**Where it is documented for users:** `docs/COMPATIBILITY.md`'s "Known gap: the current line's in-process
compiler" section, quoting the measured classpath lines verbatim.

**Not fixed because:** no kctfork release targets Kotlin 2.5.x yet -- there is nothing to pair with; forcing
an override onto a compiler kctfork itself has never built against would trade a disclosed, known skew for
an undiagnosed one. Closing this for real is `KTMATRIX-11` (a v2 requirement, waits on an upstream kctfork
release).

## 2. Consumer-side skew fixtures do not exist for the 2.2.21/2.3.21/2.4.21 lines

**Measured fact:** `kettle-testkit/build.gradle.kts` has `registerRealKotlincSkewBuild(...)` call sites for
`Kt19`, `Kt20`, `Kt21`, and the current line (misleadingly named `Kt24`, actually bound to the moving
`kettleKotlinVersion`) -- but none for 2.2.21, 2.3.21, or 2.4.21. Confirmed via
`grep -n 'registerRealKotlincSkewBuild(' -A2 kettle-testkit/build.gradle.kts` (`evidence/doc-counts.txt`).

**Where it is documented for users:** `docs/COMPATIBILITY.md`'s table, consumer-side column, for each of
those three rows: "not tested (no real-kotlinc fixture for this line)"; also named in the "Not covered"
section.

**Not fixed because:** building three more real-kotlinc skew-fixture jars (one `registerRealKotlincSkewBuild`
call site each, mirroring the existing `Kt21` wiring) is new test-infrastructure work, not CI/docs wrap-up --
out of this phase's `KTMATRIX-06`/`07`/`09` scope.

## 3. The inherited testKt19/testKt20 `ResultValueClassRuntimeRoundTripTest` failure pair

**Measured fact:** `testKt19` and `testKt20` each report exactly 2 failures
(`ResultValueClassRuntimeRoundTripTest`'s "Result receivers derive with zero skips and zero warnings" and
"Result receivers execute from a real Scala call"), because the 1.9.x/2.0.x front end rejects the fixture's
`context(...)` declaration at parse level -- standing since Phase 110, reproduced byte-for-byte on every
gate run since, including this phase's own final no-regression table (`gate-testKt19.txt`/
`gate-testKt20.txt`, both `TOTAL tests=5{79,93} failures=2 errors=0 skipped=0`).

**Where it is documented for users:** `docs/COMPATIBILITY.md`'s "Not covered" section, naming both testcases
and the parse-level cause explicitly, plus the table's own "2 known failures (see Not covered)" cell text on
both rows.

**Not fixed because:** reworking the fixture for the two oldest lines (or special-casing/skipping the two
cases) is a fixture-construct change, out of this phase's CI/docs scope and out of `KTMATRIX-06/07/09`'s
literal requirement text.

## 4. Renaming `compatPre22`

**Measured fact:** after Phase 112's two compat-seam splits (112-01, 112-02), `compatPre22` holds only the
old `ir/IrCompat.kt` accessors, shared with lines 19-23 -- its own `pluginId` registrars both moved out
(into `compatPluginIdOverride` and `compatPluginIdDirect` respectively). The directory name still implies a
"pre-2.2" ceiling that no longer describes its actual (19-23) consumer set. Confirmed via
`evidence/doc-counts.txt`'s compat-seam directory table (`compatPre22` consumed by lines 19, 20, 21, 22, 23).

**Where it is documented for users:** `docs/version-configuration.md`'s "The Kotlin test matrix: what runs
where" section names the real, current seam-directory-to-line mapping (not the stale name), so no user-facing
doc is wrong -- only the directory's own name is now a misnomer internally.

**Not fixed because:** `compatPre22` was never in this plan's `files_modified` list, and this plan's own
SCOPE GUARD is `.planning/`-only; a rename also touches `kettle-compiler-plugin/build.gradle.kts`'s
`compatSeamDirs` arguments at six call sites plus `src/compatPre22`'s own path, which is `src/` work this
plan is explicitly forbidden from making. A naming-hygiene candidate for a future phase, first named by
Phase 112's own hand-off.

## 5. Re-measuring `-Xallow-holdsin-contract` on line 22 (Kotlin 2.2.21) specifically

**Measured fact:** Phase 111 left line 22's vendored-Arrow `holdsIn`-contract failures (8 `OTHER` ledger
entries, 33 testcases) unthreaded, deferring the flag decision. Phase 112 later measured
`-Xallow-holdsin-contract` as `DECISION: NOT NEEDED -- no flag, no mechanism` on real `kotlinc`
2.3.21/2.4.21/2.5.0-Beta2 (`evidence/holdsin-contract-flag-smoke.txt`, Phase 112) -- but 2.2.21 itself was
never directly re-measured with that same smoke probe.

**Where it is documented for users:** `docs/COMPATIBILITY.md`'s `2.2.21` row cell names the 33 `OTHER`
exclusions and their cause ("vendored Arrow's `holdsIn` contract, gated on this line") plainly, so the
current (unflagged, excluded) state is disclosed, not silently inconsistent with 2.3.x's own clean result.

**Not fixed because:** re-measuring a real `kotlinc 2.2.21` smoke run and, if warranted, retrofitting
`kt22.txt`'s 8 `OTHER` entries down to zero is `src/`-adjacent exclusion-ledger work, out of this phase's
CI/docs wrap-up scope -- a candidate follow-up Phase 112 itself named, not Phase 113's to act on.

## 6. Hosted-CI confirmation of the widened "Build and test" step

**Measured fact:** this phase's own gates and task-graph checks are local, CI-equivalent reproductions
(the `gate_script` helper extracts each step's `run:` body verbatim from `.github/workflows/ci.yml` and runs
it locally) -- not a real hosted GitHub Actions run. `113-VALIDATION.md`'s own Manual-Only Verifications
table already names this.

**Where it is documented for users:** `113-VALIDATION.md`'s Manual-Only Verifications table: "After a push,
check one Scala-leg job's log lists `testKt19`..`testKt24` as executed."

**Not fixed because:** pushing to trigger hosted CI is out of scope without the user's explicit go-ahead,
per this plan's own SCOPE GUARD and the standing project convention.
