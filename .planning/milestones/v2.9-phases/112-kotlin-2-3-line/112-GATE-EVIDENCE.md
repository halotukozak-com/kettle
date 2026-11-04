# Phase 112 Gate Evidence

`PHASE112-GATE: PASS (disclosed: one unthreaded-by-design kt22 Arrow holdsIn difference, inherited
pre-existing kt19/kt20 failure pair)`

Measured fresh on the final tree, commit `9f7ad62f` (this plan's Task 1 ledger commit). Tree fingerprint
(`git diff HEAD -- . ':(exclude).planning' | shasum -a 256`) is `ce5432ffc2c7eccc8543828d8e076a477d4ab7fa5c43a0b16f044c44024470d5`,
unchanged from Phase 111's own close -- the only uncommitted edit in the tree,
`kettle-tasty-emitter/.../RuntimeBackingSpecBuilders.kt`, never moved across this phase.

## SC1 -- testKt23 really runs against 2.3.21 forced over kctfork 0.12.1's bundled 2.3.0

**PASS.**

Jar-probe facts (`evidence/kt23-jar-probe.txt`), quoted verbatim:
```
last-2.3.x=2.3.21
kctfork-0.12.1-bundles=2.3.0
getPluginId 2.2.21=absent
getPluginId 2.3.21=abstract
getPluginId 2.4.21=abstract
```
kctfork `0.12.1`'s bundled `kotlin-compiler-embeddable` is `2.3.0`, while `kettleKotlinLine23Version=2.3.21`
(`gradle.properties`) forces a 3-patch override -- the largest attempted in this matrix, confirmed by a
real run rather than assumed by analogy with the smaller patch gaps on lines 19-22/24.

Structural (`kettle-compiler-plugin/build.gradle.kts`):
- `grep -c 'fun registerKotlinLineTestTask('` = 1
- `grep -c '^registerKotlinLineTestTask('` = 6 (the 19/20/21/22/23/24 call sites)
- `line = "23"` carries `compatSeamDirs = listOf("compatPre22", "compatKt20", "compatPluginIdOverride")`,
  `contextParametersNeedFlag = true`, and no `holdsInContractNeedFlag` parameter at all (the holdsIn
  decision was NOT NEEDED -- no mechanism exists to set).

Classpath-collision VERDICT (`evidence/kt23-classpath-check.txt`), quoted verbatim:
```
VERDICT: no collision -- knob not applied
```
Zero `AbstractMethodError` across every `TEST-*.xml`, despite the same declared dependency-order shape
(`kotlin-compiler` before `kotlin-compiler-embeddable`) that forced line 22's `embeddableCompilerOnlyAtTestRuntime`
fix -- `testKt23` needed no such knob.

This plan's own fresh `--rerun` gate (Task 1, `evidence/testKt23-final.txt`):
```
TOTAL tests=665 failures=0 errors=0 skipped=0
```
The flag-on first run (`evidence/testKt23-flag-on-first-run.txt`) measured `tests=666 failures=1` (only
`ContextParameterIrProbeTest`'s own deliberately flag-free probe); after that one ledger entry, the
re-run reproduces `665/0` -- `666 - 1(excluded) = 665`, confirmed in `evidence/testKt23-counts.txt`.

## SC2 -- kt23.txt is its own empirically populated ledger with the same context-parameter treatment as kt22.txt

**PASS.**

Per-category entry counts (`evidence/testKt23-counts.txt`, quoted verbatim):
```
## per-category entry counts (kt23.txt non-comment lines)

      1 CONSTRUCT-ABSENT

(the single CONSTRUCT-ABSENT entry ledgers exactly 1 testcase: ContextParameterIrProbeTest's own
deliberately flag-free probe)
```

Context-parameter block diff, `kt22.txt` vs `kt23.txt` (`cut -d'|' -f1,2`, target+category only):
```
diff <(grep '^ContextParameter' kt22.txt | cut -d'|' -f1,2) <(grep '^ContextParameter' kt23.txt | cut -d'|' -f1,2)
```
-- EMPTY. **CTX-BLOCK-MATCHES.** The header decision block (`# Context parameters are Preview on Kotlin
2.3.x ... Decision: this line threads the flag ...`) is kt22.txt's own block with `2.2.x`->`2.3.x` and
`testKt22`->`testKt23` substituted, confirmed by direct read of both files.

Context-parameter entry diff: identical target (`ContextParameterIrProbeTest#context parameters compile
with no extra compiler flag under the pinned kotlin-compiler`) and category (`CONSTRUCT-ABSENT`) on both
ledgers; the reason text differs only in the line-number substitution (`2.2.x`->`2.3.x`), matching the
same genuinely-measured outcome on both lines (the probe deliberately compiles without the flag on every
line, so it fails wherever context parameters are not yet Stable).

The `-Xallow-holdsin-contract` smoke DECISION line (`evidence/holdsin-contract-flag-smoke.txt`), quoted
verbatim:
```
DECISION: NOT NEEDED on 2.3.21 -- no flag, no mechanism
```

**The stated kt22-vs-kt23 Arrow difference, and why it is explained, not unexplained:** kt22.txt ledgers
8 `OTHER` entries (33 testcases) for the vendored Arrow `holdsIn`-contract gate, because kotlinc 2.2.21
rejects the construct unflagged and the phase deliberately left `-Xallow-holdsin-contract` unthreaded on
that line. kt23.txt has zero Arrow entries, because a real kotlinc 2.3.21 smoke run (plan 03) and this
plan's own full-suite flag-on run both measured `holdsIn` compiling and executing with zero diagnostics
and no flag -- `grep -v '^#' kt23.txt | grep -c Arrow` = 0, confirmed in Task 1. This is a genuinely
measured, line-specific divergence (the `-Xallow-holdsin-contract` redundancy warning on 2.3.21 stated it
is "redundant for the current language version 2.3", i.e. the gate closed somewhere between 2.2 and 2.3,
not a Kettle-side inconsistency), recorded here, in `112-VALIDATION.md`'s Scope Decision, and in
`deferred-items.md`.

Under the applicable decision (NOT NEEDED, no mechanism threaded), `kt23.txt` has zero Arrow entries --
confirmed above.

## Compat-seam split (plans 01-02)

**PASS.**

Plan 01 (override-form registrar, shared with line 24): `split-testKt24.txt` / `split-test-default.txt`,
both `TOTAL tests=666 failures=0 errors=0 skipped=0`, each diffed empty against Phase 111's own
`gate-testKt24.txt`/`gate-test-default.txt` baselines -- measured BEFORE line 23 existed.

Plan 02 (non-override registrar, shared with lines 19-22): `splitdirect-testKt19.txt` (`579/2`),
`splitdirect-testKt20.txt` (`593/2`), `splitdirect-testKt21.txt` (`598/0`), `splitdirect-testKt22.txt`
(`629/0`), each diffed empty against Phase 111's own gate files -- measured BEFORE line 23 existed.

`git diff -M` on the compat-seam directories, non-comment lines only (checked again in this plan's own
scope guard below): both splits are pure `git mv`-based 100% renames, confirmed by `R100` in
`--name-status` output.

## No-regression (mandatory) -- the line-23 wiring and both flag decisions are a strict no-op elsewhere

**PASS.**

| Line/task | TOTAL (plan 03's fresh gate, final tree before this plan) | Diff vs established baseline |
|-----------|-------------------------------------------------------------|-------------------------------|
| testKt19 | `tests=579 failures=2 errors=0 skipped=0` | `diff evidence/regress-testKt19.txt <Phase 111 gate>` -- EMPTY |
| testKt20 | `tests=593 failures=2 errors=0 skipped=0` | `diff evidence/regress-testKt20.txt <Phase 111 gate>` -- EMPTY |
| testKt21 | `tests=598 failures=0 errors=0 skipped=0` | `diff evidence/regress-testKt21.txt <Phase 111 gate>` -- EMPTY |
| testKt22 | `tests=629 failures=0 errors=0 skipped=0` | `diff evidence/regress-testKt22.txt <Phase 111 gate>` -- EMPTY |
| testKt24 | `tests=666 failures=0 errors=0 skipped=0` | `diff evidence/regress-testKt24.txt <Phase 111 gate>` -- EMPTY |
| test (default) | `tests=666 failures=0 errors=0 skipped=0` | `diff evidence/regress-test-default.txt <Phase 111 gate>` -- EMPTY |

All six measured fresh by plan 03's own Task 3, on the tree immediately before this plan's own Task 1 --
this plan touched only `kt23.txt` and `.planning/**` afterward (confirmed below), so no re-run of these
six was needed to close the phase; see Task 2's own `$REG..HEAD` scope-guard check.

## Scope guard (whole phase, base `7108ab81` .. `HEAD`)

**PASS, all checks hold.**

- `git diff --stat 7108ab81..HEAD -- docs .github buildSrc README.md build.gradle.kts kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt kettle-compiler-plugin/kotlin-line-exclusions/kt20.txt kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt kettle-compiler-plugin/kotlin-line-exclusions/kt24.txt 'kettle-*/src/main'` -- EMPTY
- `testAllKotlinLines` block in `kettle-compiler-plugin/build.gradle.kts` -- zero added/removed lines across the whole phase
- `git diff -M 7108ab81..HEAD -- kettle-compiler-plugin/src/compatPre22 kettle-compiler-plugin/src/compatKt20 kettle-compiler-plugin/src/compatPluginIdDirect | grep -E '^[+-][^+-]'` -- only two `//` range-comment pairs:
  ```
  -// 2.0.x-2.2.x: the message collector lives under CommonConfigurationKeys, ungated.
  +// 2.0.x-2.3.x: the message collector lives under CommonConfigurationKeys, ungated.
  -// 1.9.x-2.2.x: pre-parameters-unification shape -- context parameters are the leading N entries of
  +// 1.9.x-2.3.x: pre-parameters-unification shape -- context parameters are the leading N entries of
  ```
- `git diff -M --name-status 7108ab81..HEAD -- kettle-compiler-plugin/src/compatPre22 kettle-compiler-plugin/src/compatPluginIdDirect`:
  ```
  R100	.../compatPre22/kotlin/dev/kettle/plugin/RegistrarCompat.kt	.../compatPluginIdDirect/kotlin/dev/kettle/plugin/RegistrarCompat.kt
  M	.../compatPre22/kotlin/dev/kettle/plugin/ir/IrCompat.kt
  ```
  exactly one `R100` (plan 02's own `RegistrarCompat.kt` move) plus the one comment-only `M` on `ir/IrCompat.kt`.
- `grep -rn IrParameterKind kettle-compiler-plugin/src/compatPre22 kettle-compiler-plugin/src/compatKt20 kettle-compiler-plugin/src/compatPluginIdOverride kettle-compiler-plugin/src/compatPluginIdDirect kettle-compiler-plugin/src/main` -- zero matches
- `git diff --stat 0cb1da4a..HEAD -- . ':(exclude).planning'` -- exactly `kettle-compiler-plugin/kotlin-line-exclusions/kt23.txt | 3 ++` (the regression-evidence base is still valid; none of the six baseline-reproducing runs' inputs changed after plan 03's own regression commit)
- `git diff HEAD -- . ':(exclude).planning' --stat` -- exactly `kettle-tasty-emitter/.../RuntimeBackingSpecBuilders.kt` (the pre-existing, untouched user edit)

## Configuration cache

**PASS** (inherited from plan 02's Task 2 compile and plan 03's own dry-run; this plan ran no new Gradle
task shape, only `testKt23 --rerun` twice, already config-cache-clean per plan 02's measurement).

## Disclosures

- `kt21.txt`/`kt22.txt`'s own standing K1-BEHAVIOURAL ground-truth category does not reappear on
  `kt23.txt`: `AbstractMemberDefaultGroundTruthTest`'s two cases and
  `SuspendClassMemberRuntimeRoundTripTest`'s one case all measured **PASSED** on this line's own flag-on
  run (`evidence/testKt23-flag-on-first-run.txt`) -- 2.3.21's default-bridge placement and suspend
  member-descriptor shape happen to agree with the "current"-line ground truth these tests are pinned to,
  where 2.1.21/2.2.21's did not. This is a genuinely measured, by-design divergence between lines, not a
  Kettle-side inconsistency, and required no ledger entry (no FAILED case).
- The pre-existing `testKt19`/`testKt20` pair of `ResultValueClassRuntimeRoundTripTest` failures reproduces
  on every baseline since Phase 110 -- out of this phase's scope, not fixed here.
- No flaky case was observed across this plan's two `testKt23` runs.
- The kt22-vs-kt23 Arrow `holdsIn` difference (8 ledgered `OTHER` entries on kt22 vs zero on kt23) is a
  deliberate, measured, line-specific outcome -- see SC2 above, `112-VALIDATION.md`'s Scope Decision, and
  `deferred-items.md`.

## Scope Decision (also recorded in `112-VALIDATION.md` and `deferred-items.md`)

Deliberately left for later phases, not this one:
- `testAllKotlinLines` still does not depend on `testKt23`; CI's grep-assertion gates do not yet enumerate
  2.3.21; `docs/COMPATIBILITY.md` does not yet list a 2.3.21 row; the root `printResolvedVersions` task's
  `kettleKotlinMatrix` label does not yet list 2.3.x -- all handed to Phase 113 (CI/docs wrap-up),
  inherited unchanged from Phase 111's own hand-off.
- `docs/version-configuration.md` still names `src/compatKt24` as the sole current-line compat seam and
  `src/compatPre22` as the 1.9.x/2.0.x registrar seam, both now stale after plans 01/02's splits -- handed
  to Phase 113, per plans 01/02's own `deferred-items.md` entries.
- kt22.txt's Arrow `holdsIn` entries are left as is, not retrofitted to match kt23's cleaner outcome --
  retrofitting would be one argument at line 22's own call site plus removing its 8 `OTHER` entries, out
  of `KTMATRIX-04`'s literal scope (this phase tests 2.3.x; it does not re-litigate 2.2.x's own decision).
- `holdsInContractNeedFlag = true` on line 22 (threading the flag there too, even though 2.2.21's own
  smoke measurement was never re-taken) is a candidate follow-up, not done here.
