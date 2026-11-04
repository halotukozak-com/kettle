# Requirements: Kettle v2.9 Kotlin Version Matrix Extension

**Defined:** 2026-11-03
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it directly
from Kettle-generated TASTY, no Java-interop fallback needed.

## v1 Requirements

Extends v2.2's Kotlin Version Matrix (1.9.25/2.0.21/current-line, Phases 74-77) with four more representative
lines, confirmed feasible by this milestone's own research (all four have a real, Maven-Central-confirmed
kctfork pairing — no "no usable pairing" case materialized).

### Kotlin Version Matrix

- [x] **KTMATRIX-01**: Kettle tests Kotlin 2.4.x as its own frozen representative line (distinct from the
  "current line" slot, now on 2.5.0-Beta2), reusing the already-measured, already-green 2.4.20/kctfork-0.14.0
  configuration — a `testKt24` Gradle task, a `kt24.txt` exclusion ledger, zero expected new exclusions.
  Validated 2026-11-04 by Phase 109 plan 109-01: `kettleKotlinLine24Version=2.4.21` and the literal
  `kctfork-core-kt24 = 0.14.0` alias added, a fourth hand-duplicated `mainKt24`/`testKt24` Gradle block wired
  (configuration-cache-clean, selected by task name alone, confirmed independent of `-PkotlinVersion`), and a
  real fresh `./gradlew :kettle-compiler-plugin:testKt24 --rerun` run measured `BUILD SUCCESSFUL in 11m 30s`
  with JUnit XML `tests=666, failures=0, errors=0, skipped=0` — `kt24.txt` stays header-only, zero new
  exclusions, exactly as expected.
- [x] **KTMATRIX-02**: Kettle tests Kotlin 2.1.x as a new representative line (final patch `2.1.21`, kctfork
  `0.7.0`), producing a real, measured consumer-side (all seven fixture construct categories) and author-side
  (`testKt21`) pass/exclude count, with a named exclusion ledger (`kt21.txt`) for any genuine incompatibility.
  Validated 2026-11-04 by Phase 110 plan 110-04 (closing a 4-plan phase): `kettleKotlinLine21Version=2.1.21`
  paired with `kctfork-core-kt21 = 0.7.1` (the real final 2.1.x-targeted kctfork release — a one-patch
  correction from the `0.7.0` planning-time guess, measured and re-pinned by plan 110-02 after it found the
  real root cause). Author side: fresh `testKt21 --rerun` on the final tree measured `BUILD SUCCESSFUL in 9m
  28s`, JUnit XML `tests=598 failures=0 errors=0 skipped=0`, with a 31-entry empirically-populated
  `kt21.txt` (28 `CONSTRUCT-ABSENT`, 3 `K1-BEHAVIOURAL`, covering 68 excluded testcases). Consumer side: a
  real `kotlinc` 2.1.21 skew-fixture jar (all seven construct categories) driven through the real
  `DerivedJarAssembler` and a real Scala 3 consumer — both parametrized `VersionSkewConsumerProofTest` kt21
  cases land in OUTCOME (a) CONSUMED CORRECTLY under `-Werror` and `-Werror -Ycheck:all`. Full evidence:
  `.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/110-GATE-EVIDENCE.md`.
- [x] **KTMATRIX-03**: Kettle tests Kotlin 2.2.x as a new representative line (final patch `2.2.21`, kctfork
  `0.9.0`), with an explicit, documented decision on whether to thread the `-Xcontext-parameters` opt-in flag
  (context parameters are Preview, not Stable, on this line) versus leaving the gated construct categories
  excluded — recorded as a decision, not silently defaulted. Validated 2026-11-04 by Phase 111 (closing plan
  111-03): `kettleKotlinLine22Version=2.2.21` paired with `kctfork-core-kt22 = 0.9.0`, wired as the fifth
  `registerKotlinLineTestTask` call site. The decision — thread `-Xcontext-parameters` on this line rather
  than ledger-excluding its context-parameter tests — is recorded at the function's own definition site
  (`build.gradle.kts`'s `contextParametersNeedFlag` doc comment) and in `kt22.txt`'s header. A fresh
  `testKt22 --rerun` on the final tree measured `BUILD SUCCESSFUL in 9m 59s`, JUnit XML `tests=629
  failures=0 errors=0 skipped=0`, with a 12-entry empirically-populated `kt22.txt` (1 CONSTRUCT-ABSENT, 3
  K1-BEHAVIOURAL, 8 OTHER covering a separately-gated, unthreaded vendored-Arrow `holdsIn`-contract finding,
  disclosed not fixed). The pre-existing `kt21.txt`'s disproved "stable from Kotlin 2.2" claim was corrected
  to the verified Preview-2.2.0/Stable-2.4.0 timeline (prose only). A same-tree fresh gate of
  testKt19/20/21/24/default reproduced every established baseline byte-for-byte, proving the flag mechanism
  a strict no-op off line 22. Full evidence:
  `.planning/phases/111-kotlin-2-2-opt-in-flag-decision/111-GATE-EVIDENCE.md`.
- [x] **KTMATRIX-04**: Kettle tests Kotlin 2.3.x as a new representative line (final patch `2.3.21`, kctfork
  `0.12.1`), applying KTMATRIX-03's opt-in-flag decision consistently rather than re-litigating it.
  Validated 2026-11-04 by Phase 112 (closing plan 112-04): `kettleKotlinLine23Version=2.3.21` paired with
  `kctfork-core-kt23 = 0.12.1` (a 3-patch override over kctfork's bundled `2.3.0`, the largest attempted in
  this matrix), wired as the sixth `registerKotlinLineTestTask` call site (reusing `compatPre22` +
  `compatKt20` + `compatPluginIdOverride`, both split out of pre-existing shared seams this phase, each
  split proven a strict no-op before line 23 was wired). `contextParametersNeedFlag = true` applies
  KTMATRIX-03's decision verbatim (the same mechanism, reused rather than re-litigated); a separate real
  kotlinc smoke measurement found `-Xallow-holdsin-contract` NOT NEEDED on 2.3.21 (already accepted
  unflagged), so no second threading mechanism was built. A fresh flag-on `testKt23 --rerun` on the final
  tree measured `BUILD SUCCESSFUL`, JUnit XML `tests=665 failures=0 errors=0 skipped=0`, with a 1-entry
  empirically-populated `kt23.txt` (the single `CONSTRUCT-ABSENT` context-parameter probe, identical
  target/category to `kt22.txt`'s own entry) -- every K1-BEHAVIOURAL and vendored-Arrow testcase that
  `kt22.txt` had to exclude instead PASSED unflagged on this line, a genuinely measured, disclosed
  divergence, not a silent inconsistency. Full evidence: `.planning/phases/112-kotlin-2-3-line/112-GATE-EVIDENCE.md`.
- [x] **KTMATRIX-05**: The per-line Gradle wiring in `kettle-compiler-plugin/build.gradle.kts` (source sets,
  `resolutionStrategy.eachDependency` version override, test task, exclusion-ledger read) is refactored into
  one parametrized mechanism before or while the four new lines are added, replacing hand-duplicated
  copy-paste blocks. Validated 2026-11-04 by Phase 110 plan 110-04: `kettle-compiler-plugin/build.gradle.kts`
  defines `registerKotlinLineTestTask` exactly once and calls it exactly four times (19/20/24/21), with
  `resolutionStrategy.eachDependency` and `tasks.register<Test>(` each appearing exactly once in the file. A
  fresh, same-tree `--rerun` gate of all four lines reproduced every established per-testcase baseline
  byte-for-byte (testKt19 579/2, testKt20 593/2, testKt24 666/0, testKt21 598/0), proving the shared
  mechanism serves the three pre-existing lines and the new 2.1.x line identically. Adding a further line now
  costs one call to the shared helper, not a duplicated ~60-line block.
- [x] **KTMATRIX-06**: CI's existing grep-assertion gates — "no Kotlin or Scala 3 version literal hardcoded
  outside `gradle.properties`" and "the compatibility table lists every tested version" — pass for all six
  Kotlin lines (1.9.25/2.0.21/2.1.21/2.2.21/2.3.21/2.4.21) plus the current line, and `testAllKotlinLines`
  runs all six line suites together. Validated 2026-11-04 by Phase 113: both local gate reproductions exit
  `0` on the final tree (extracted verbatim from `.github/workflows/ci.yml`), and one real
  `testAllKotlinLines` invocation ran all seven test tasks (`test`, `testKt19`..`testKt24`) together, every
  TOTAL line reproducing its Phase 112/109 baseline byte-for-byte. See `113-GATE-EVIDENCE.md`.
- [x] **KTMATRIX-07**: `docs/COMPATIBILITY.md`'s table reflects real, measured pass/exclude counts for all
  four new/frozen lines (never estimated), in the same format as the existing 1.9.25/2.0.21/current-line rows.
  Validated 2026-11-04 by Phase 113: the four measured rows (2.1.21 `598/68`, 2.2.21 `629/37`, 2.3.21
  `665/1`, 2.4.21 `666/0`) plus the corrected current-line (`666`, not stale `601`) and corrected 1.9.25/
  2.0.21 rows (`579`/`593` run, replacing the stale `514`/`528`), every number traced to its evidence file in
  `doc-counts.txt`. See `113-GATE-EVIDENCE.md`.
- [x] **KTMATRIX-08**: Stale version references are corrected: `docs/COMPATIBILITY.md`'s "current line" row
  (still reads `2.4.20`/kctfork `0.14.0`, superseded by the `2.5.0-Beta2` bump earlier this session) and
  `docs/version-configuration.md`'s stale `2.4.20` values (default-value cell and the `printResolvedVersions`
  worked example). Corrected during Phase 108 planning: `kettleKotlinGradlePluginStdlib`/`kettleKotlinMatrix`
  are NOT `gradle.properties` keys and were never renamed — they are current, unchanged output-label strings
  of the `printResolvedVersions` Gradle task (`build.gradle.kts`) and must not be touched. Validated
  2026-11-03 by Phase 108 plan 108-01: all three value-only edits landed (COMPATIBILITY.md current-line row,
  version-configuration.md's 4 values, README.md's toolchain row), zero `2.4.20` occurrences remain outside
  README's deliberate `-PkotlinVersion=2.4.20` override example, and no key/label name was touched.
- [x] **KTMATRIX-09**: The current-line kctfork/Kotlin version skew — kctfork `0.14.0` (the newest release that
  exists) bundles `kotlin-compiler-embeddable:2.4.20`, not the just-bumped `kettleKotlinVersion=2.5.0-Beta2` —
  is measured (confirm the actual resolved test classpath) and disclosed in `docs/COMPATIBILITY.md` as a known,
  out-of-scope gap, since no kctfork release yet targets Kotlin 2.5.x. Not silently left undocumented.
  Validated 2026-11-04 by Phase 113: the measured `testRuntimeClasspath` shows `kotlin-compiler:2.5.0-Beta2`
  (the pin) coexisting with kctfork `0.14.0`'s own unforced `kotlin-compiler-embeddable:2.4.20`, quoted
  verbatim in `docs/COMPATIBILITY.md`'s "Known gap: the current line's in-process compiler" disclosure
  section. See `113-GATE-EVIDENCE.md`.

## v2 Requirements

Deferred to a future release. Tracked but not in this milestone's roadmap.

### Kotlin Version Matrix

- **KTMATRIX-10**: Growing the seven fixture construct categories themselves to cover 2.1.x-2.4.x's own new
  language/stdlib features (guard conditions, explicit backing fields, collection literals, the unused-return-
  value checker, etc.) — this is new fidelity/feature work, not version-matrix test-infra extension (the same
  input-vs-build conflation this project was explicitly burned by once already, see `feedback_kettle_version_
  matrix_input_vs_build` memory)
- **KTMATRIX-11**: Pairing a new kctfork release with Kotlin 2.5.x once one is published upstream, closing
  KTMATRIX-09's disclosed gap for real (depends entirely on an external kctfork release, not Kettle's own work)

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| Fixing the current-line kctfork/Kotlin skew (KTMATRIX-09) by forcing an exact version override | No kctfork release targets Kotlin 2.5.x yet — there is nothing to pair with; disclosure, not a fix, is the honest scope |
| Adding a Kotlin-line axis to the CI job matrix | Already a documented prior decision (see the now-archived `kettle-kctfork-version-pairing` skill note) — one `build` job per Scala 3 version already covers every Kotlin line via `--continue` across all `testKtNN` tasks |
| New fixture construct categories for 2.1-2.4's own new language features | Deferred to KTMATRIX-10 — new fidelity work, not test-matrix extension |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| KTMATRIX-08 | Phase 108 | Validated |
| KTMATRIX-01 | Phase 109 | Validated |
| KTMATRIX-02 | Phase 110 | Validated |
| KTMATRIX-05 | Phase 110 | Validated |
| KTMATRIX-03 | Phase 111 | Validated |
| KTMATRIX-04 | Phase 112 | Validated |
| KTMATRIX-06 | Phase 113 | Validated |
| KTMATRIX-07 | Phase 113 | Validated |
| KTMATRIX-09 | Phase 113 | Validated |

**Coverage:**
- v1 requirements: 9 total
- Mapped to phases: 9/9 ✓
- Unmapped: 0
- Validated: 9 (KTMATRIX-08, KTMATRIX-01, KTMATRIX-02, KTMATRIX-05, KTMATRIX-03, KTMATRIX-04, KTMATRIX-06, KTMATRIX-07, KTMATRIX-09)
- Pending: 0

---
*Requirements defined: 2026-11-03*
*Last updated: 2026-11-04 after Phase 113 plan 113-03 closed (KTMATRIX-06/07/09 Validated) — 6/9 -> 9/9 validated, v2.9 milestone fully satisfied*
