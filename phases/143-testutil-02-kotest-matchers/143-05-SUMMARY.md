# Phase 143 Plan 05: Kotest wiring and ClassFacts matchers Summary

Kotest `kotest-assertions-core` is wired into the four testkit-dependent modules, kettle-testkit gains `haveMethod`/`haveField` matchers plus `shouldHave*`/`shouldNotHave*` wrappers, and the dependency leak is proven neutral by per-testcase before/after parity on five modules.

## Changes

- `kettle-testkit/build.gradle.kts`: `api(libs.kotest.assertions.core)`. Measured: `api` works with only the Kotlin JVM plugin and propagates to consumers (compiler-plugin, tasty-emitter, gradle-plugin and coroutines-runtime resolve Kotest 6.2.6 on the test runtime classpath). `kotestAssertionsCoreProbe` untouched.
- `testImplementation(libs.kotest.assertions.core)` added to kettle-compiler-plugin (after kctfork.core), kettle-tasty-emitter and kettle-gradle-plugin (after junit.jupiter).
- New `ClassFactsMatchers.kt` (Matcher<ClassFacts> `haveMethod`/`haveField`; infix pair and two-arg forms of `shouldHaveMethod/Field`, `shouldNotHaveMethod/Field`, returning the receiver). Messages: `<class> should declare method <name><descriptor>; declared methods were: [sorted name+descriptor]`, fields use `name:descriptor`.
- New `ClassFactsMatchersTest` (6 cases). RED observed first (unresolved `haveMethod`/`haveField` after the Kotest dependency was in place), then GREEN 6/6.
- The `kotlin("test")` block removal in the plan was already done on master (no `kotlin("test")`/kotlin-test in any build file, zero `import kotlin.test.` hits); no-op.
- Superseded drafts in the main tree (`ClassFactsAssertions.kt`, `ClassFactsAssertionsTest.kt`; not present in the status snapshot at execution time) were not touched; delete them if they still exist.

## Baselines and leak guard (base 05518920, clean detached worktree, `--no-daemon --rerun --continue`, one module per invocation)

| Module | before | after (leak) | compare |
|---|---|---|---|
| kettle-testkit | 408 tests, 0 F, 1 skip | 414 (+6 ClassFactsMatchersTest), 0 F, 1 skip | rc 0 (--allow-added-class) |
| kettle-compiler-plugin | 746, 0 F, 0 skip | 746, 0 F, 0 skip | rc 0 |
| kettle-tasty-emitter | 748, 0 F, 0 skip | 748, 0 F, 0 skip | rc 0 |
| kettle-gradle-plugin | 84, 1 F, 4 skip | 84, 1 F, 4 skip | rc 0 (identical per-case set) |
| kettle-coroutines-runtime | 15, 0 F, 0 skip | 15, 0 F, 0 skip | rc 0 |

Pre-existing gradle-plugin set (identical before and after, BUILD FAILED both times, 29m38s / 26m07s): FAIL `SbtPluginArrowValidationTest > real published Arrow ... compiles and executes on a real JVM` (kotlin-stdlib 2.4.0 jar not byte-identical to probe jar; one of the skill's standing clusters, sbt-launcher dependent); SKIP x4 all in `KettleKmpGroundTruthDualTargetTest` (Native not probed). Not compared against CI run 42916704936 (not accessed); the failure reproduces identically before and after, so it is independent of this plan.

Classpath: kettle-coroutines-runtime still resolves kotlinx-coroutines-core-jvm 1.11.0 (pin intact; Kotest's 1.10.2 request is upgraded to 1.11.0). kettle-compiler-plugin testRuntimeClasspath shifted kotlinx-coroutines-core 1.8.0 -> 1.10.2 and kotlin-reflect 1.6.10 -> 2.2.21 (as expected); the suite stayed identical.

Matrix legs: `testKt19` (oldest) and `testKt24` (newest) with `--tests '*DataClassAcceptanceTest*'` run in a worktree at PRE05 and in this plan's worktree: both BUILD SUCCESSFUL with 2 passed, 0 failed on each side, no difference. Intermediate legs (20-23) were not run.

Compile hygiene: all four consumer modules compiled during the test runs with no `e:` lines; no new unused-return-value warnings were observed in the green run log of kettle-testkit (other modules' logs not diffed for `w:` lines).

## Deviations and waivers

- Phase 142 gate waived by the orchestrator (all code plans landed, only the IDE duplicate-fragment sweep, which edits no files, is outstanding because the IDE MCP server is unreachable); Phase 140 now has its VERIFICATION.
- Master moved to be6e8f47 (143-06, kettle-consumer only) during the work; it touches none of this plan's modules, so the 05518920-based baselines remain valid.
- Test step `should` import was missing in the first test draft (compile error caught in RED/GREEN iteration); fixed.

## Kept-sites ledger

None (no assertions migrated in this plan).

## Deferred: foreign-dirty

None among this plan's paths.
