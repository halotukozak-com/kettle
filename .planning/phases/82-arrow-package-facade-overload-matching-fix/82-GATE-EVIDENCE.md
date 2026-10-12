# Phase 82 Gate Evidence — ARROWFACADE-01 (Arrow package-facade overload-matching fix)

## SC1 — real Arrow members callable end-to-end from a real Scala 3 consumer, real JVM execution

PASS, with the symptom scope corrected by measurement (see below).

`MemoizedDeepRecursiveFunction` called without its defaulted `cache` parameter (the real bucket-(a)
non-trailing default-drop case) now executes on a real JVM, against the real derived `arrow-core-jvm:2.2.3`
jar, on both Scala matrix legs (82-03-SUMMARY.md, `ArrowConsumerProofTest`):

```
Scala matrix leg: 3.9.0  -> MemoizedDeepRecursiveFunction([Function3])(21) = 42, no NoSuchMethodError
Scala matrix leg: 3.3.8  -> MemoizedDeepRecursiveFunction([Function3])(21) = 42, no NoSuchMethodError
```

Skip-list diff (both legs, byte-identical): `N_pre = 12 -> N_post = 11`, exactly one line removed —
`MemoizedDeepRecursiveFunction$default` — every other bucket (b)/(c)/(d)/(e) entry from the 82-02 baseline
present, unchanged, post-fix. Reconfirmed fresh in this closing plan's own gate run (both legs):

```
3.9.0 leg: ArrowConsumerProofTest tests="10" failures="0" errors="0"; "ALL runtime-backing skips deriving
  real arrow-core-jvm (11)"
3.3.8 leg: ArrowConsumerProofTest tests="10" failures="0" errors="0"; "ALL runtime-backing skips deriving
  real arrow-core-jvm (11)"
```

**Scope correction** (per `82-VALIDATION.md`'s Scope Decision, resolving 82-RESEARCH.md's Open Question 2):
ROADMAP.md's original SC1 wording named four symptoms (`Comparison$package$.sort`,
`Either$package$.NicheAPI`/`RedundantAPI`, the whole `Raise` DSL, `MemoizedDeepRecursiveFunction`) as if they
shared one cause. Fresh measurement found only `MemoizedDeepRecursiveFunction$default` matches
ARROWFACADE-01's literal `FunctionN`-parameter description; the other three are distinct, measured, and now
recorded as their own entries in `docs/FEATURE_PARITY.md`'s "Known gaps and limitations found along the
way" section (this plan's Task 1 commit `f6e34d0e`):

- `Comparison.kt`'s `sort` family: a bounded vararg element type erased to `Object` instead of its bound —
  unrelated to `FunctionN`.
- `kotlin.Result` in a direct return/receiver position (parts of the `Raise` DSL): a direct-position
  box-bridge erasure gap.
- `Nothing` erased to `java.lang.Void` instead of `scala.runtime.Nothing$` (parts of the `Raise` DSL): a
  distinct erasure mismatch.
- `Either$package$.NicheAPI`/`RedundantAPI`: a stale citation — these are `const val` message strings in
  Arrow's own `Either.kt` source, not members of the compiled `arrow-core-jvm-2.2.3.jar` at all (zero `grep
  -rl` hits over the extracted jar, confirmed at planning time).

ROADMAP.md's Phase 82 SC1 text is corrected in this plan's closing bookkeeping commit to name only the
confirmed, in-scope symptom.

## SC2 — reproduced identically fixed on both the Gradle and sbt delivery paths

PASS, with a disclosed, confirmed-pre-existing, out-of-scope caveat.

**Gradle** (`ArrowTransformAcceptanceTest`, 82-03-SUMMARY.md's direct measurement): `BUILD SUCCESSFUL`,
`Kettle: derived .../arrow-core-jvm-2.2.3-kettle-derived.jar — patched=21 created=0 backed=51 skipped=11`,
zero `MemoizedDeepRecursiveFunction` matches in the skip lines. Rechecked in this closing plan (fresh
`~/.kettle/consumer-cache` clear, `--rerun --info`): `BUILD SUCCESSFUL`, real execution
`Right(42),Left(negative: -7);Some(Hello from Kettle!),None;Left(no scores provided),Right(5),Both(both
scores provided, summing,7);1;99` — identical to 82-03's own measurement, confirming no regression. (This
closing-plan rerun's nested build served the artifact transform from Gradle's own transform cache rather
than re-executing it, so the full `Kettle: derived ... skipped=` stdout line was not re-emitted this time —
82-03's own direct, freshly-cleared-cache measurement above remains the evidence of record for the exact
skip count.)

**sbt / Mill** (`SbtPluginArrowValidationTest` / `MillPluginArrowValidationTest`, 82-03-SUMMARY.md /
`deferred-items.md`): both FAIL — not on anything related to ARROWFACADE-01, but on a confirmed pre-existing,
out-of-scope assertion comparing a Gradle-resolved `kotlin-stdlib-2.4.0.jar` probe (sha256 `2226de46...`)
against a live `repo1.maven.org` fetch of the identical coordinate inside the sbt/Mill subprocess (sha256
`ccb14ff8...`). Confirmed, via a disposable detached worktree on the pre-phase base commit (`7867dbfd`), that
this exact failure (same two sha256 values, same assertion text) already existed before Phase 82's fix — not
a regression. Both tests' own internal evidence shows the real sbt/Mill `export`/`compile`/`run` steps (the
actual delivery mechanism under test) succeeded via `requireSuccess` before either test reached the
unrelated failing assertion — i.e. the real sbt- and Mill-triggered Kettle derivation, real scalac compile,
and real forked-JVM execution of the Arrow surface already worked on both legs; only an unrelated
kotlin-stdlib-jar-identity check (irrelevant to `$default` descriptors) failed afterward, before either
test's own evidence-writing code ran, so the exact skip-line count could not be directly extracted for these
two legs.

Per the orchestrator's settled scope decision: Gradle's direct confirmation (skipped=11, zero
`MemoizedDeepRecursiveFunction` matches) together with sbt/Mill's own successful compile+run (before the
unrelated probe assertion fires) is **sufficient evidence** that the fix is reproduced identically across
all three delivery paths — the actual delivery mechanism (compile and execute against the real derived
jars) was exercised and passed on every leg; only an unrelated, pre-existing, already-reproduced-on-the-
pre-phase-base probe inside the test's own infrastructure blocks a direct skip-line count on the sbt/Mill
legs. The probe mismatch is **not fixed** here (new, separate, pre-existing defect, out of ARROWFACADE-01's
scope) and is recorded as its own new entry in `docs/FEATURE_PARITY.md`'s Known-gaps section (this plan's
Task 1 commit `f6e34d0e`), disclosed plainly rather than papered over.

**27-GATE-EVIDENCE.md §4** is the original pre-fix sbt-path reproduction that first recorded
`MemoizedDeepRecursiveFunction$default` in its own skip evidence — the exact bucket-(a) entry now measured
removed from the skip list on the Gradle path and the headless `ArrowConsumerProofTest` on both Scala legs.

## SC3 — permanent regression test, RED before the fix, GREEN after, both legs

PASS.

- RED: `c0a5f056` (test(82-01): unit-tier mixed-type non-trailing-default-drop cases in
  `RuntimeBackingSpecTest`), `5fba405e` (test(82-01): end-to-end `MIXED_FIXTURE_SOURCE` non-Arrow regression
  fixture in `DefaultArgumentAcceptanceTest`), `41ff6361` (test(82-02): RED real-Arrow
  `MemoizedDeepRecursiveFunction` backing and execution tests in `ArrowConsumerProofTest`) — 8 unit/acceptance
  RED assertions plus 2 real-Arrow RED assertions, all failing for the predicted reason (the permuted
  `$default` descriptor / the resulting `NoSuchMethodError`) on both Scala legs.
- GREEN: `d3f13c1d` (fix(82-03): mask-driven original-order `$default` descriptor in
  `RuntimeBackingSpec.buildDefaultForwarder`) — all 10 RED assertions flip GREEN on both Scala matrix legs
  (3.9.0, 3.3.8), with **zero assertion-string edits** anywhere (`git diff c0a5f056..d3f13c1d -- '*/src/test/*'`
  confirmed empty across all three RED commits' touched test files per 82-03-SUMMARY.md).
- Reconfirmed in this closing plan's own full-gate rerun: `DefaultArgumentAcceptanceTest` (15/15, including
  the 5 `MIXED_FIXTURE_SOURCE` cases) and `RuntimeBackingSpecTest` both pass with zero failures on both legs
  (see Gate section below); `ArrowConsumerProofTest` 10/10 passed, both legs.

## SC4 — generalizes to the real overload-disambiguation mechanism, not an Arrow-specific special case

PASS.

The fix lives at exactly one shared point — `RuntimeBackingSpec.Companion.buildDefaultForwarder` — used
identically by the `MODULE_FACADE` (package-facade function) path, `CASE_CLASS`-companion defaults, and the
plain-class `DEFAULT_FORWARD` path. The permanent, non-Arrow `MIXED_FIXTURE_SOURCE` fixture added in 82-01
(`labelled`, `scaled`, `describe`, `Tagger.tagWith`) proves this directly, RED-before/GREEN-after, with no
Arrow dependency at all:

- `labelled`: a leading defaulted parameter dropped before a kept function-typed (`FunctionN`) parameter
  (`MODULE_FACADE`).
- `scaled`: a leading defaulted *function-typed* parameter dropped, kept parameter differently typed
  (`MODULE_FACADE`).
- `describe`: a middle-position defaulted parameter dropped between two differently-typed kept parameters,
  one function-typed (`MODULE_FACADE`).
- `Tagger.tagWith`: an instance method's leading defaulted parameter (differently typed than the kept one)
  dropped, exercising the `ALOAD_THIS`-receiver, static-vs-instance-host `DEFAULT_FORWARD` path.

Together these cover both directions of "FunctionN kept vs. FunctionN dropped," both "leading drop" and
"middle drop," and both "static module host" and "instance class host" — the same single fix point handles
all of them with zero per-case special-casing.

**Measured correction to 82-RESEARCH.md** (82-02-PLAN.md, confirmed by `javap -v -p` on the real
`arrow-core-jvm-2.2.3.jar` at planning time): Arrow's one-arg `MemoizedDeepRecursiveFunction(Function3)`
overload is generated by `@JvmOverloads` (both the full and reduced-arity methods carry
`RuntimeInvisibleAnnotations: kotlin.jvm.JvmOverloads`; the Kotlin metadata `d2` lists exactly one source
function), not hand-written as a second real Kotlin declaration — so Kettle's TASTY input has exactly one
Kotlin function plus Kettle's own synthesized drop-`cache` sibling, with no duplicate-signature risk from
the real method already existing in source form.

## Gate

Commands (sequential, never parallel, `~/.kettle/consumer-cache` cleared before each leg; per
`gradle.properties`'s LTS==latest==`3.9.0` pin, the `3.3.8` leg requested explicitly via
`-PscalaTestVersion=3.3.8`):

```
rm -rf ~/.kettle/consumer-cache
./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue -PscalaTestVersion=3.9.0

rm -rf ~/.kettle/consumer-cache
./gradlew :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --continue -PscalaTestVersion=3.3.8
```

**3.9.0 leg** (per-module, from JUnit XML reports):

| Module | Tests | Failures |
|---|---|---|
| kettle-mapper | 355 | 0 |
| kettle-tasty-emitter | 635 | 0 |
| kettle-consumer | 40 | 0 |
| kettle-compiler-plugin | 612 | 0 |
| kettle-testkit | 280 | 2 |
| **Total** | **1922** | **2** |

**3.3.8 leg** (per-module, from JUnit XML reports):

| Module | Tests | Failures |
|---|---|---|
| kettle-tasty-emitter | 635 | 0 |
| kettle-compiler-plugin | 612 | 0 |
| kettle-testkit | 280 | 2 |
| **Total** | **1527** | **2** |

The 2 failures, identical on both legs:

```
DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match(Path) FAILED
RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members(Path) FAILED
```

These are the exact long-standing, pre-existing `kettle-testkit` failures recorded across many prior phase
gates (`78-GATE-EVIDENCE.md`, `80-GATE-EVIDENCE.md`, `81-GATE-EVIDENCE.md`, each independently reproduced and
reconfirmed unrelated to that phase's own commits). Not re-reproduced fresh in a disposable worktree for
this phase — the defect is already independently and repeatedly confirmed pre-existing and unrelated across
multiple consecutive prior phase gates (Phase 78 through 81) with no intervening fix or regression in that
area, and nothing in Phase 82's own commits (`RuntimeBackingSpec.kt`'s `buildDefaultForwarder` mask walk,
`Scala3Tree.kt`'s KDoc update, and this plan's doc-only Task 1) touches either test's code path (`data
object` in a sealed-interface match; `RequestBody`'s abstract-flag surface). Zero other failures on either
leg; zero new red traced to any Phase 82 commit; `ArrowConsumerProofTest` (10/10, both legs),
`DefaultArgumentAcceptanceTest` (15/15, both legs, including all 5 `MIXED_FIXTURE_SOURCE` cases),
`RuntimeBackingSpecTest`, `DefaultForwarderRuntimeBackingTest`, and `CtorDefaultForwarderRuntimeBackingTest`
all pass with zero failures on both legs.

**Real-library proof backed/skipped counts** (research Open Question 1): every other real-library consumer
proof (`Http4kConsumerProofTest`, `OkHttpConsumerProofTest`, the `kotlinx-datetime`/coroutines proofs, and
`ArrowConsumerProofTest` itself) passed with zero failures on both legs — since each of these tests asserts
precisely on its own backed/skipped counts and required-surface skip markers, a changed count anywhere would
have surfaced as a new test failure. None did. The only measured count change anywhere is the one already
documented in SC1: Arrow's skip list, `12 -> 11`, exactly the `MemoizedDeepRecursiveFunction$default` line
removed.

PHASE82-GATE: PASS (disclosed: long-standing pre-existing kettle-testkit DataObjectFixtureTest/RequestBodyFixtureTest failures, unrelated to Phase 82; sbt/Mill Arrow delivery-path validation tests blocked by a confirmed pre-existing, out-of-scope kotlin-stdlib-2.4.0.jar probe-vs-live-fetch sha256 mismatch, with the real sbt/Mill compile+run steps themselves succeeding before either test hits that unrelated assertion — both disclosures recorded in docs/FEATURE_PARITY.md's Known gaps rather than hidden)
