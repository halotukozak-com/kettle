# Phase 99 gate evidence

## Cache clearing

`rm -rf ~/.kettle/consumer-cache` run before any module invocation. `ls ~/.kettle/consumer-cache` returned
"No such file or directory" both before and after the `rm -rf`, confirming the directory did not exist
beforehand either — a genuinely fresh, cache-free run for every module below.

## Scala matrix leg

`grep -E "kettleScala(Lts|Latest)Version" gradle.properties` -> `kettleScalaLtsVersion=3.9.0`,
`kettleScalaLatestVersion=3.9.0` -- identical, single leg only. No `-PscalaTestVersion` override was run.

## Gate commands, base hash, HEAD hash

Per `99-VALIDATION.md`'s own "Full suite command", one module per `--rerun` invocation, run sequentially
(never concurrently in this tree):

```
rm -rf ~/.kettle/consumer-cache
./gradlew :kettle-model:test --rerun --continue --console=plain
./gradlew :kettle-metadata-frontend:test --rerun --continue --console=plain
./gradlew :kettle-mapper:test --rerun --continue --console=plain
./gradlew :kettle-tasty-emitter:test --rerun --continue --console=plain
./gradlew :kettle-consumer:test --rerun --continue --console=plain
./gradlew :kettle-compiler-plugin:test --rerun --continue --console=plain
./gradlew :kettle-testkit:test --rerun --continue --console=plain
```

- **Pre-phase base:** `c95124ac` (the commit immediately before `ff7d4cd2`, 99-01's first commit).
- **HEAD at gate time:** `774a90a7` (99-03's own plan-summary commit; this plan's own Task 1 has not yet
  committed anything at the time this run was taken).

Decided only from each log's own `grep -n '^BUILD'` line, never a job's exit code:

| Module | BUILD line |
|---|---|
| `kettle-model` | `BUILD SUCCESSFUL in 5s` |
| `kettle-metadata-frontend` | `BUILD SUCCESSFUL in 4s` |
| `kettle-mapper` | `BUILD SUCCESSFUL in 7s` |
| `kettle-tasty-emitter` | `BUILD SUCCESSFUL in 1m 44s` |
| `kettle-consumer` | `BUILD SUCCESSFUL in 19s` |
| `kettle-compiler-plugin` | `BUILD SUCCESSFUL in 12m 49s` |
| `kettle-testkit` | `BUILD SUCCESSFUL in 4m 46s` |

All 7 `BUILD SUCCESSFUL` -- zero `BUILD FAILED` anywhere in this gate.

## Success criteria re-confirmation

### SC1 -- all four named call sites visible and correctly callable

`KotlinxCollectionsImmutableRealLibraryConsumerProofTest`'s 2 flipped tests, confirmed in THIS fresh run's
own XML (`TEST-dev.kettle.testkit.consumer.KotlinxCollectionsImmutableRealLibraryConsumerProofTest.xml`, not
merely cited from 99-03's earlier run):

- `BuilderProbe -- builder add grows the builder and the built PersistentList size reads 4` -- PASSED.
  Restored `base.builder().apply { add(4) }.build()` + a direct `grown.size()` value assertion, measured
  value `"4"` -- closes `PersistentList.Builder.add`/`PersistentList.size` (both inherited solely from
  `kotlin.collections.MutableList`/`Collection`).
- `MapProbe -- put succeeds and containsKey and get are both reachable on the grown map` -- PASSED. Restored
  `m.containsKey("y").toString() + "|" + m2.get("x").toString() + "|" + m2.get("y").toString()` as a direct
  value assertion, measured value `"false|1|2"` -- closes `PersistentMap.containsKey`/`PersistentMap.get`
  (both inherited solely from `kotlin.collections.Map`).

Both compiled under `-Werror` via `ConsumerJarOracle.compileAgainst` and executed on a real JVM via
`ConsumerJarOracle.run`, against the real, unmodified `kotlinx-collections-immutable-jvm:0.5.2` jar. Zero
`assertFalse` call sites remain in the file (`grep -c "assertFalse" KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt` -> `0`).

### SC2 -- generalizes beyond the two classifiers the real library itself exercises

`CollectionSupertypeClassifierExtractionTest`'s 2 generalization tests, this fresh run's own XML
(`TEST-dev.kettle.metadata.CollectionSupertypeClassifierExtractionTest.xml`, `tests="3" failures="0"
errors="0"`):

- `BareListSupertype's List supertype is admitted as a superInterface with zero unresolved-classifier diagnostic` -- PASSED.
- `BareSetSupertype's Set supertype is admitted as a superInterface with zero unresolved-classifier diagnostic` -- PASSED.

Both are a bare, synthetic `interface BareListSupertype<E> : List<E>` / `interface BareSetSupertype<E> :
Set<E>` with zero local members -- `List` and `Set` are two of the six-or-seven named classifiers
`kotlinx-collections-immutable` itself does NOT exercise (the real library exercises
`MutableList`/`Collection`/`Map` only). `decl.superInterfaces` now contains the admitted entry with zero
"unresolved supertype classifier" diagnostic for either, closing SC2.

### SC3 -- explicit/explicitly-declared members unaffected, zero regression

- `ExplicitOverrideOnBareListSupertype's explicitly declared size stays a single, correctly-overriding
  property -- stability control` -- PASSED, this fresh run's own XML (same suite as SC2 above). The
  explicitly-declared `size` property stays a single, correctly-overriding member, unregressed by the fix
  (this control was already green pre-fix too, per 99-01-SUMMARY.md's own measurement -- it stays green
  across the fix, proving zero regression/double-counting via `InheritedPropertyNames`'s independent,
  unaffected path).
- `BuilderProbe -- persistentListOf vararg and PersistentList's own immutable add grow a copy without
  mutating the original` -- PASSED, this fresh run's own XML. Exercises `PersistentList.add(E)`, an
  explicitly, directly declared member (not inherited only through the dropped supertype) -- unaffected.
- `MutateProbe -- mutate batch-mutates a persistent list in one call without touching the original` --
  PASSED, this fresh run's own XML. The `MapProbe`'s own `put` call (an explicitly declared member) inside
  the flipped test above also stays correct (`put` succeeds, confirmed by the `"false|1|2"` value assertion
  itself depending on a correct prior `put`).

Single Scala leg only, confirmed above (`kettleScalaLtsVersion` == `kettleScalaLatestVersion`, both
`3.9.0`).

### SC4 -- both Scala 3 matrix legs pass

Confirmed above: `kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0` -- a single leg today
satisfies both names: the one real, value-asserted JVM execution proof run above (SC1) is the only leg that
exists, and it passes.

### Full class confirmation

`KotlinxCollectionsImmutableRealLibraryConsumerProofTest`'s full class run, this fresh gate's own XML:

```
<testsuite name="dev.kettle.testkit.consumer.KotlinxCollectionsImmutableRealLibraryConsumerProofTest" tests="5" skipped="0" failures="0" errors="0" timestamp="2026-10-23T03:43:42.555Z" ...>
```

5/5 green: the 2 flipped SC1 probes, `BuilderProbe`'s immutable-add probe, `MutateProbe`, and "the real jar
derives and none of the DSL smoke call sites is skipped or refused."

## Cross-library behavior-change check

This fix is general, not `kotlinx-collections-immutable`-specific -- it recognizes the whole
`kotlin.collections.*` built-in-interface family (`COLLECTION_SUPERTYPE_CLASSIFIERS` =
`KOTLIN_BUILTIN_INTERFACES` minus `CharSequence`/`Comparable`/`Annotation`) by name at the supertype-
candidate-admission gate, for every library's own derivation, not only this one's.

**Suite-level pass/fail diff against `98-GATE-EVIDENCE.md`'s own most-recent recorded baseline** (the
nearest prior fresh gate, run at a HEAD predating 99-01 entirely):

| | 98-GATE-EVIDENCE.md (baseline, pre-99) | This gate (99-04, post-fix) |
|---|---|---|
| Total tests (7 modules) | 2482 | 2485 |
| Total failures | 0 | 0 |
| Total errors | 0 | 0 |
| Total skipped | 1 (`ContextReuseCanaryTest`) | 1 (`ContextReuseCanaryTest`, same) |

The `+3` test-count delta is exactly accounted for by 99-01's own 3 new
`CollectionSupertypeClassifierExtractionTest` methods (`kettle-metadata-frontend`: 134 -> 137; every other
module's own count is byte-identical to the baseline: `kettle-model` 144, `kettle-mapper` 404,
`kettle-tasty-emitter` 746, `kettle-consumer` 44, `kettle-compiler-plugin` 661, `kettle-testkit` 349 --
`kettle-testkit`'s own count is unchanged because 99-03 only edited 2 EXISTING test methods' bodies
in-place, adding zero new test methods). Zero failures and zero errors in either baseline. **No test
anywhere in the 7-module suite newly passed or newly failed as a result of this phase's fix.**

**Diagnostic-text sweep for a silent value change**: grepped every `TEST-*.xml` system-out in
`kettle-testkit`/`kettle-metadata-frontend`/`kettle-mapper`/`kettle-compiler-plugin` for
`MetadataDiagnostic(subject=kotlin/collections/...` (the exact diagnostic text this fix's own gate would
stop emitting for an admitted name). The only remaining `kotlin/collections/*` occurrences in the WHOLE
fresh run are `kotlin/collections/MutableMap.MutableEntry` -- a DIFFERENT, more specific nested classifier
name that is genuinely NOT a member of `KOTLIN_BUILTIN_INTERFACES`/`COLLECTION_SUPERTYPE_CLASSIFIERS`
(confirmed by direct read of `MetadataTypeMapper.kt`: only the non-mutable `kotlin/collections/Map.Entry` is
listed, never the mutable sibling) -- so its behavior is unchanged by this fix, by construction, both before
and after. It appears twice as a genuinely unaffected "unresolved supertype classifier" in
`kotlinx-collections-immutable`'s own OTHER classes (`PersistentHashMapBuilderContentIterators.kt`,
`PersistentOrderedMapBuilderContentIterators.kt` -- not the four call sites this phase's own SC1 names), and
several more times as the ORDINARY-type-reference "unresolved classifier on the classpath" diagnostic (a
different code path this fix never touches at all) in Moshi's `KotlinJsonAdapter.kt` and one other location.
Zero occurrence of `Collection`/`List`/`Map`/`Set`/`MutableList`/`MutableMap`/`MutableSet` (the actually-
admitted names) as an "unresolved supertype classifier" anywhere in this fresh run, for ANY library.

**A real, disclosed side effect found (not a silently-absorbed one)**: per `99-RESEARCH.md`'s own "Important
scope clarification" (measured, not newly discovered by this task), admitting a `kotlin.collections.*`
supertype candidate into `superInterfaces` is simultaneously both a member-visibility fact AND a real Scala
3 `extends` clause -- so for the SEVEN named classifiers specifically, this general fix ALSO closes the
*assignability* axis (is the derived type itself assignable to `java.util.*` from Scala) for any OTHER
real-library type that reaches one of these classifiers via interface delegation
(`class X(d: Delegate) : Delegate by d`), not only via direct implementation. `docs/FEATURE_PARITY.md`'s own
pre-existing kotlinx-collections-immutable bullet (lines 409-413, written by Phase 96) already named two
other real libraries exercising exactly this delegation shape against one of the seven names:
`kotlinx-serialization-json`'s `JsonObject`/`JsonArray` (delegates to `kotlin.collections.Map`/`List`) and
Arrow's `NonEmptyList`/`NonEmptySet` (delegates to `kotlin.collections.List`/`Set`). Confirmed in this fresh
run: `KotlinxSerializationJsonRealLibraryConsumerProofTest` and `ArrowConsumerProofTest` are both still
fully green with their own test counts and pass/fail outcomes byte-identical to the 98-GATE-EVIDENCE.md
baseline -- no EXISTING committed assertion in either file exercises the new assignability capability
(so no pass/fail/value flip occurred), meaning this is a capability GAIN, not a regression, and it is
disclosed explicitly here rather than silently absorbed. Task 2 of this plan rewrites
`docs/FEATURE_PARITY.md`'s own delegation/assignability residual sentence (lines 409-413) to state this
measured consequence directly, while keeping `kotlin.CharSequence`/`kotlin.Function1` open on both axes,
unchanged, standalone (neither is in this phase's own seven-name classifier list).

**Verdict**: beyond this phase's own two already-known, already-disclosed touched areas (the 3 new unit
tests in `kettle-metadata-frontend`, and the now-additionally-fixed delegation/assignability axis for the
seven named classifiers, already named in `docs/FEATURE_PARITY.md`'s own pre-existing residual sentence and
rewritten by Task 2), **checked, zero undisclosed behavior change found for any OTHER real-library proof
test anywhere in the 7-module suite.**

## Module runs

(Counts summed directly from each module's `build/test-results/test/*.xml`, immediately after the gate run,
before any other Gradle invocation touched those directories.)

| Module | Tests | Failures | Errors | Skipped | Newest XML timestamp | BUILD line |
|---|---|---|---|---|---|---|
| kettle-model | 144 | 0 | 0 | 0 | 2026-10-23 05:25 | `BUILD SUCCESSFUL in 5s` |
| kettle-metadata-frontend | 137 | 0 | 0 | 0 | 2026-10-23 05:25 | `BUILD SUCCESSFUL in 4s` |
| kettle-mapper | 404 | 0 | 0 | 0 | 2026-10-23 05:25 | `BUILD SUCCESSFUL in 7s` |
| kettle-tasty-emitter | 746 | 0 | 0 | 0 | 2026-10-23 05:27 | `BUILD SUCCESSFUL in 1m 44s` |
| kettle-consumer | 44 | 0 | 0 | 0 | 2026-10-23 05:27 | `BUILD SUCCESSFUL in 19s` |
| kettle-compiler-plugin | 661 | 0 | 0 | 0 | 2026-10-23 05:40 | `BUILD SUCCESSFUL in 12m 49s` |
| kettle-testkit | 349 | 0 | 0 | 1 | 2026-10-23 05:45 | `BUILD SUCCESSFUL in 4m 46s` |
| **Total** | **2485** | **0** | **0** | **1** | | |

`kettle-metadata-frontend`'s 137 (vs. 98-GATE-EVIDENCE.md's 134) reflects this phase's own 3 new tests:
99-01's `CollectionSupertypeClassifierExtractionTest` (2 generalization tests + 1 stability control).
`kettle-testkit`'s 1 skip is `ContextReuseCanaryTest` (confirmed via `grep -A2 '<skipped'
TEST-dev.kettle.testkit.spike.ContextReuseCanaryTest.xml`), the same standing, pre-existing skip
`95-/96-/97-/98-GATE-EVIDENCE.md` already recorded -- unrelated to this phase's own fixtures.

Zero failures and zero errors anywhere: `grep -l 'failures="[1-9]'` and `grep -l 'errors="[1-9]'` across every
`TEST-*.xml` in all 7 modules both returned empty.

## Failure attribution

None -- every one of the 2485 tests across all 7 modules either passed or was the single standing
`ContextReuseCanaryTest` skip (confirmed pre-existing by name against the prior phases' own gate evidence; no
base-worktree reproduction was needed because zero failures or errors occurred in this run, so no
`git worktree add`/`git worktree remove` cycle was required). `git worktree list` was already confirmed
clean (only the main working tree) before this gate began, and nothing in this task added a worktree.

## Known residuals (carried forward, non-gating)

- The 3 standing baseline failures named in Phase 97/98's own gate evidence
  (`KettleKmpGroundTruthDualTargetTest`/`MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest`) live
  in `kettle-coroutines-runtime`/`kettle-gradle-plugin`, neither of which is in this phase's own 7-module full
  suite (`99-VALIDATION.md`'s "Full suite command" names exactly `kettle-model`, `kettle-metadata-frontend`,
  `kettle-mapper`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-compiler-plugin`, `kettle-testkit`) --
  expected and non-gating per the plan's own standing-constraint note; not reproduced or re-confirmed by this
  gate because they are out of this gate's own module scope.
- `kotlin/collections/MutableMap.MutableEntry` (distinct from `kotlin/collections/Map.Entry`, which IS
  admitted) stays an "unresolved supertype classifier" for `kotlinx-collections-immutable`'s own internal
  `PersistentHashMapBuilderContentIterators`/`PersistentOrderedMapBuilderContentIterators` classes --
  genuinely out of this phase's own named classifier scope (not a member of `KOTLIN_BUILTIN_INTERFACES`),
  unaffected by this fix by construction, same before and after. Not one of SC1's four named call sites;
  not a regression.
- `kotlin.CharSequence`/`kotlin.Function1` remain open on both the member-visibility and assignability axes,
  exactly as before -- explicitly out of this phase's own seven-name classifier list, per
  `docs/FEATURE_PARITY.md`'s own preserved residual sentence (Task 2 of this plan).

## PHASE99-GATE: PASS

Every row of this phase's own measured scope (SC1 all four named call sites visible and correctly callable
/ SC2 generalizes to `List`/`Set`, two classifiers the real library does not itself exercise / SC3 explicit
members and the stability control unaffected / SC4 both matrix legs, currently one) is GREEN on a fresh,
cache-cleared run against the real, unmodified `kotlinx-collections-immutable-jvm:0.5.2` jar, single Scala
leg (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`). All 7 touched modules report
`BUILD SUCCESSFUL` with zero failures and zero errors (2485 tests total); the only skip is the standing,
pre-existing `ContextReuseCanaryTest`. The cross-library behavior-change risk this phase's own research
flagged was explicitly checked: zero undisclosed pass/fail/value change found for any OTHER real-library
proof test; the one real, general side effect found (delegation-based assignability to `java.util.*` for the
seven named classifiers) was already anticipated and disclosed in `docs/FEATURE_PARITY.md`'s own pre-existing
residual sentence, rewritten (not silently absorbed) by Task 2 of this plan. The 3 standing baseline failures
named in Phase 97/98's own gate evidence live outside this phase's own 7-module full-suite scope and are
expected and non-gating.

PHASE99-GATE: PASS (disclosed: local module runs, not hosted CI)
