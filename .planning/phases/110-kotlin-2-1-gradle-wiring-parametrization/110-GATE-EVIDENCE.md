# Phase 110 Gate Evidence

`PHASE110-GATE: PASS (disclosed: none)`

Measured fresh on the final tree, commit `7a32fa12` (the plan 110-04 Task 1 gate commit) and its parent
(no source, build, or ledger file changed between Task 1 and this evidence). Tree fingerprint
(`git diff HEAD -- . ':(exclude).planning' | shasum -a 256`) stayed
`ce5432ffc2c7eccc8543828d8e076a477d4ab7fa5c43a0b16f044c44024470d5` throughout this plan's gate run --
the only uncommitted edit in the tree, `kettle-tasty-emitter/.../RuntimeBackingSpecBuilders.kt`, never moved.

## SC1 -- Single shared mechanism used by 1.9/2.0/2.4 and 2.1

**PASS.**

Structural (`kettle-compiler-plugin/build.gradle.kts`):
- `grep -c 'fun registerKotlinLineTestTask('` = 1
- `grep -c '^registerKotlinLineTestTask('` = 4 (the 19/20/24/21 call sites)
- `grep -c 'resolutionStrategy.eachDependency'` = 1
- `grep -c 'tasks.register<Test>('` = 1

The dependency-report equivalence (plan 110-01's `refactor-equivalence.txt`: filtered `:dependencies` diff
empty pre/post refactor) and the fresh pre/post/gate per-testcase diffs for 19/20/24 (below) confirm the
same mechanism serves every line, including the three pre-existing lines re-wired through it and the new
2.1.x line added by a fourth call.

Per-line TOTAL lines, this plan's own fresh `--rerun` gate (`evidence/gate-testKt*.txt`):

| Line | TOTAL | Diff vs its own baseline |
|------|-------|---------------------------|
| testKt19 | `tests=579 failures=2 errors=0 skipped=0` | `diff evidence/testKt19-pre.txt evidence/gate-testKt19.txt` -- EMPTY |
| testKt20 | `tests=593 failures=2 errors=0 skipped=0` | `diff evidence/testKt20-pre.txt evidence/gate-testKt20.txt` -- EMPTY |
| testKt24 | `tests=666 failures=0 errors=0 skipped=0` | `diff evidence/testKt24-pre.txt evidence/gate-testKt24.txt` -- EMPTY |

The two testKt19/testKt20 failures are the pre-existing `ResultValueClassRuntimeRoundTripTest` pair
(`OrdinaryResult.kt` fixture parse error), logged in `deferred-items.md`, not a regression -- identical to
the pre-refactor baseline measured in plan 110-01 before any Gradle-wiring change existed.

## SC2 -- Kotlin 2.1.21 + kctfork 0.7.1, consumer and author side measured

**PASS.**

Author side, this plan's own fresh gate (`evidence/gate-testKt21.txt`):
```
TOTAL tests=598 failures=0 errors=0 skipped=0
```
`diff evidence/testKt21-final.txt evidence/gate-testKt21.txt` -- EMPTY (reproduces plan 110-02's final
green result exactly).

`evidence/testKt21-counts.txt`, quoted verbatim:
```
kctfork=0.7.1
kotlin_compiler=2.1.21
blocked_run=TOTAL tests=644 failures=601 errors=0 skipped=0
run=598
failures=0
errors=0
skipped=0
preexisting=0
excluded=68
excluded_construct_absent=65
excluded_k1_behavioural=3
excluded_other=0
not_compiled_files=0
cross_check=666 (first-run-post-fix total) - 68 (excluded) = 598 == run (598)
vs_kt20=kt21.txt drops ExtensionReceiverIrProbeTest (API-ABSENT on kt20; the unified IrFunction.parameters/IrParameterKind shape exists on 2.1.21, so the file compiles and the test passes clean); kt21.txt adds ResultValueClassRuntimeRoundTripTest#Result receivers execute from a real Scala call and #Result receivers derive with zero skips and zero warnings (genuinely different failure from the kt19/kt20 pre-existing parse-level rejection of the same fixture line -- this line's grammar recognises context(...) far enough to produce the -Xcontext-parameters flag diagnostic instead of a parse error, so it is not the pre-existing bug and is ledgered here instead of counted as preexisting)
```

Consumer side, `evidence/consumer-kt21.txt`, the mv/OUTCOME lines quoted verbatim:
```
  real K2JVMCompiler 2.1.x    -> mv=[2, 1, 0]
  [VersionSkewConsumerProofTest] kt21 OUTCOME (a) CONSUMED CORRECTLY on Scala 3.9.0: 2|2|7|A3|By|6|5|jvm
  [VersionSkewConsumerProofTest] kt21 OUTCOME (a) CONSUMED CORRECTLY on Scala 3.9.0: 2|2|7|A3|By|6|5|jvm
```
Both parametrized `VersionSkewConsumerProofTest` kt21 cases (plain `-Werror`, and `-Werror -Ycheck:all`)
land in OUTCOME (a) CONSUMED CORRECTLY -- all seven fixture construct categories round-trip through the
real `DerivedJarAssembler` and a real `scalac`-compiled consumer on a real JVM. `kctfork-core-kt21 = 0.7.1`
is the pin in `gradle/libs.versions.toml` at HEAD (`0.7.0` was revision 1's planning-time guess; 110-02
corrected it after measuring the real classpath-ORDER root cause -- see Scope Decision below).

## SC3 -- kt21.txt empirical

**PASS.**

Entry count per category (`grep -v '^#' kt21.txt | grep -v '^$' | awk -F'|' '{gsub(/ /,"",$2); print $2}' | sort | uniq -c`):
```
  28 CONSTRUCT-ABSENT
   3 K1-BEHAVIOURAL
```
31 entries total, covering 68 excluded testcases (several classes carry multiple `@Test` methods per
ledger entry). `vs_kt20=` line (quoted above under SC2) names the one entry kt21.txt drops relative to
kt20.txt (`ExtensionReceiverIrProbeTest`, API-ABSENT on kt20 only -- the unified
`IrFunction.parameters`/`IrParameterKind` shape already exists at 2.1.21) and the two entries it adds that
kt20.txt does not carry (`ResultValueClassRuntimeRoundTripTest`'s receiver pair, a genuinely different
diagnostic from the kt19/kt20 pre-existing parse-level bug on the same fixture line). `kt21.txt` is its own
empirically-populated ledger, not copied from `kt19.txt`/`kt20.txt`.

## SC4 -- One call per new line

**PASS.**

The Kt21 call-site commit (`80f29dca`, `build(110-02): add Kotlin 2.1.x line through the shared per-line
function`): `kettle-compiler-plugin/build.gradle.kts | 7 +++++++` -- 7 insertions, 0 deletions, pure
addition of the fourth `registerKotlinLineTestTask(line = "21", ...)` call plus the compat-seam comment
widening (handled in the compat-file commit itself, see Scope Decision below for what that comment touches).

The later classpath-fix commit (`b0e78d41`, `build(110-02): keep only the embeddable compiler on testKt21's
runtime classpath`): `kettle-compiler-plugin/build.gradle.kts | 10 ++++++++++` -- 10 insertions, 0
deletions, the additive `embeddableCompilerOnlyAtTestRuntime` defaulted parameter plus its guarded
`exclude(...)` block, opted into only by the `line = "21"` call. Neither commit removed or edited the
19/20/24 call sites.

## Configuration cache

**PASS.**

`./gradlew :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 :kettle-compiler-plugin:testKt21 :kettle-compiler-plugin:testKt24 :kettle-compiler-plugin:test :kettle-testkit:test --dry-run --console=plain`
ended `BUILD SUCCESSFUL in 4s` / `Configuration cache entry stored.`; `grep -ni 'configuration cache problem\|problems were found'`
over that log printed nothing.

## Disclosures

- The pre-existing `testKt19`/`testKt20` pair of `ResultValueClassRuntimeRoundTripTest` failures reproduces
  on the pre-refactor baseline (plan 110-01's `evidence/testKt19-pre.txt`/`testKt20-pre.txt`, measured
  before the Gradle-wiring refactor existed) -- out of this phase's scope, logged in `deferred-items.md`,
  not fixed here.
- No flaky case was observed in this plan's gate: every diff against the cited baseline file was empty on
  the first `--rerun`, with no retry needed.
- The tree fingerprint never moved across the whole gate run (one fixed value throughout); no detached
  worktree reproduction was needed.
- `kctfork-core-kt21`'s pin moved from `0.7.0` (ROADMAP's and plan 110-02 revision 1's `must_haves` wording)
  to `0.7.1` (the actual final 2.1.x-targeted kctfork release) during plan 110-02's own execution. The
  ROADMAP success-criterion wording and this evidence file both now cite `0.7.1`; `110-VALIDATION.md` is
  corrected to match in this same plan (it previously still said `0.7.0`).

## Scope Decision (also recorded in `110-VALIDATION.md` and `deferred-items.md`)

Deliberately left for the CI/docs wrap-up phase (Phase 113), not this phase:
- `testAllKotlinLines` still depends only on `test`, `testKt19`, `testKt20` -- not yet extended to depend on
  `testKt21`/`testKt24`.
- CI's grep-assertion gates ("no Kotlin or Scala 3 version literal hardcoded outside `gradle.properties`";
  "the compatibility table lists every tested version") do not yet enumerate 2.1.21/2.4.21.
- `docs/COMPATIBILITY.md` does not yet list a 2.1.21 row.
- The root `printResolvedVersions` Gradle task's `kettleKotlinMatrix` output label does not yet list the
  2.1.x/2.4.x lines.
- Research finding, not adopted: `IrFunction.parameters`/`IrParameterKind` (the unified parameter-list IR
  shape) already exist at Kotlin 2.1.21 -- confirmed by `ExtensionReceiverIrProbeTest` passing clean on
  kt21 where it is API-ABSENT-excluded on kt20 -- but this phase deliberately kept `mainKt21` on the
  pre-unification `compatPre22`/`compatKt20` compat seam (reusing `IrCompat.kt`'s
  `regularParameters()`/`RegistrarCompat.kt`/`MessageCollectorCompat.kt`, widening their range comments to
  `1.9.x-2.1.x`/`2.0.x-2.1.x` rather than adding a new `compatKt21/` copy or switching to the newer IR
  shape). Adopting the unified shape for 2.1.x+ is a future compat-seam simplification, not required by any
  KTMATRIX requirement.
