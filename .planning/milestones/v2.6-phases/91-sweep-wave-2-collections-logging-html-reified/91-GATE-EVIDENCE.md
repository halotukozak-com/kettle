# Phase 91 gate evidence

## Phase base

`cc61b4c27dd035e0e41025c1b83af87e931f006b` (`docs(91): plan phase 91 -- sweep wave 2 (collections/logging/html/koin)`) -- the parent of this phase's own first commit (the three worktrees for 91-01, 91-02, 91-03, and 91-04 all synced to this commit as their shared base before diverging in parallel).

## Library results

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| `kotlinx-collections-immutable-jvm` | PARTIAL | 8/4 | vararg, generics, companion/object factory | 0 | 0 (all 4 gaps are front-end "unresolved supertype classifier" notes, not runtime-backing skips) | 2 (both category 2 -- derivation skip/refuse at a smoke-test call site) | `kotlin-stdlib-2.4.20.jar`, `annotations-13.0.jar` |
| `kotlin-logging-jvm` | PARTIAL | 6/6 | companion/object factory | 2 | 0 | n/a (no failure at any planned call site; one unplanned, incidentally-found gap) | `kotlin-stdlib-2.4.20.jar`, `annotations-13.0.jar` |
| `kotlinx-html` | PARTIAL | 6 planned, 2/6 passed (+4 pinned gap tripwires) | generics, defaultArgs | 275 skipped, 85 mapperUnsupported | 6/6 gated declarations checked; 4 of 6 (html, body, div, p -- plus htmlObject/htmlVar, not separately smoke-tested) confirmed present in skipped/mapperUnsupported; 2 of 6 (createHTML, finalize) confirmed clean | 3 (duplicate-toplevel-definition collision: taxonomy 2; html's own Function1-overload loss: taxonomy 2; hyphenated-facade NoClassDefFoundError: taxonomy 3) | `kotlin-stdlib-2.4.20.jar` (denylisted); `annotations-13.0.jar` (plain Java, no `@Metadata`) |
| `koin-core` | PARTIAL | 4/4 real smoke assertions pass (floor); 7/7 expected reified refusals confirmed by exact name (disclosure, not counted among the 4); 1 newly-discovered gap (`KoinJavaComponent`) isolated and pinned separately | generics, companion/object factory, defaultArgs | 16 (`skipped`), 190 (`mapperUnsupported`: 184 reified, 3 default-argument, 3 type-alias) | 0 on the 4 planned assertions' own call sites; 16 on `KoinJavaComponent`/`KoinScopeComponentKt` (none of which the 4 planned assertions touch) | 2 (the `KoinJavaComponent` static-only-object gap) and a 4-adjacent pre-existing `kettle-testkit` infra gap (`ConsumerJarOracle.kotlinStdlibJar`'s stdlib-jar mis-selection), both newly discovered, neither one of the seven already-known reified refusals | `stately-concurrency-jvm-2.1.0.jar`; `stately-concurrent-collections-jvm-2.1.0.jar`; `stately-strict-jvm-2.1.0.jar` |

Verbatim verdict lines, copied from each library's own evidence file:

```
KOTLINX-COLLECTIONS-IMMUTABLE-VERDICT: PARTIAL
KOTLIN-LOGGING-VERDICT: PARTIAL
KOTLINX-HTML-VERDICT: PARTIAL
KOIN-CORE-VERDICT: PARTIAL
```

koin-core's `PARTIAL` is the correct, expected outcome per ROADMAP Phase 91 success criterion 4 -- not FULL PASS, because its registration/retrieval reified family (`single<T>{}`/`factory<T>{}`/`KoinComponent.get`/`Scope.get`/`.getOrNull`/`.inject`) is refused by design and has no non-reified public twin for registration; not BLOCKED, because the real companion/module-facade non-reified surface (`GlobalContext.startKoin`/`.get`/`.stopKoin` plus `Koin.get(KClass, ...)`) is fully usable and value-asserted working, end to end, through a real derived jar and a real fixture-built `Module` registered via the real, reified `single<T>{}` DSL.

## Scope notes

- **koin-core's module-registration glue fixture** (`koinModuleFixture`) is itself out of scope for derivation/smoke-testing -- classpath-only Kotlin bytecode exactly like `arrowGlueFixture`/`reflectiveTargetFixture`; Kettle never derives it. The library under test remains `koin-core-jvm` itself.
- **koin-core's three Touchlab `stately-*-jvm:2.1.0` siblings** (`stately-concurrency-jvm`, `stately-concurrent-collections-jvm`, `stately-strict-jvm`) are out of scope for independent derivation/smoke-testing, per the locked headline-jar-only Scope Decision.
- **kotlin-logging's SLF4J/Logback/JUL bridge classes** are out of scope -- none are on this probe's resolved classpath (confirmed zero SLF4J/Logback/JUL transitive dependency). The library's own internal no-backend fallback (`DirectLoggerFactory`) is the correct, in-scope surface that actually activates with zero backend present.
- **kotlinx-html's non-`stream` rendering backends** (DOM-building `kotlinx.html.dom`, any JS-target-only API) are out of scope -- this wave targets only the JVM `stream`-package `createHTML`/tag-builder string-rendering surface.
- **kotlinx-collections-immutable's read-only `Immutable*` adapter family** (vs. the `Persistent*` builder-DSL family the ROADMAP names) is not the headline mechanism and does not get its own dedicated assertion, even though both live in the same headline jar and both are technically reachable.
- **Headline-jar-only derivation** across all four libraries: every sibling jar on each library's own resolved classpath (listed per library in the table above) is classpath-only, never independently derived by `DerivedJarAssembler.assemble` -- only the one headline jar named by each library's own exact Maven coordinate is passed as `plainJar`.
- **The ROADMAP's own "reified-inline-function boundary probe" framing for kotlin-logging is corrected by direct re-measurement** (91-02): `javap -p` against every public class and `*Kt` facade in the real `kotlin-logging-jvm-8.0.4.jar` found zero `inline fun <reified T>` declarations anywhere in its public API as of this version. The 6 planned smoke assertions pass on ordinary, non-reified grounds (the lambda-overload's name resolution inspects the lambda's own compiled class name, never reification); the PARTIAL verdict is instead driven entirely by one unrelated, incidentally-found gap (the `scalac` setter-assignment internal-compiler-assertion crash), not by any reified refusal.

## Cross-library collision check

Verbatim, from `CollectionsLoggingHtmlKoinCollisionTest`'s own JUnit `system-out`
(`kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.CollectionsLoggingHtmlKoinCollisionTest.xml`):

```
WAVE2-DUPLICATE-ENTRIES: []
WAVE2-SHARED-FACADE-PACKAGES: []
WAVE2-COMBINED-E2E: [1, 2, 3]|[1, 2, 3, 4]|kettle.wave2.named|true|true|true|hello from koin
```

Across all four jars that derive (kotlinx-collections-immutable, kotlin-logging, kotlinx-html, koin-core):
zero `.class`/`.tasty` entries are shared by more than one jar, and zero Scala packages receive a
`$package` facade from more than one jar. A combined Scala 3 consumer compiled under `-Werror` against all
four derived jars plus the de-duplicated union of every library's own siblings (`kotlin-stdlib-2.4.20.jar`,
`annotations-13.0.jar`, and the three Touchlab `stately-*-jvm-2.1.0.jar` siblings -- no version clash
observed across this wave's own four libraries' siblings) plus the `koinModuleFixture` jar, with zero
`Toplevel definition` package-merge errors, executing on a real JVM returned the exact expected
concatenation of each library's own already-passing call (one already-passing call per library: the
`persistentListOf`/immutable-`add` round trip, `KotlinLogging.logger(String)`'s name resolution via the
library's own documented no-backend fallback property, `createHTML()`'s Boolean-default equality, and
koin-core's non-reified `GlobalContext.startKoin`/`Koin.get(KClass, ...)` default-binding retrieval through
the fixture-built `Module` -- never one of koin-core's seven pinned reified refusals).

```
COLLISION-CHECK: ZERO COLLISION
```

## Module gate

Command: `./gradlew :kettle-testkit:test --rerun --console=plain`

```
BUILD SUCCESSFUL in 4m 41s
```

JUnit XML totals (`kettle-testkit/build/test-results/test/TEST-*.xml`): **333 tests, 0 failures, 0 errors,
1 skipped** (`ContextReuseCanaryTest > wall clock - per-compile ContextBase versus shared ContextBase`, a
pre-existing, intentionally-gated wall-clock canary spike, unrelated to this phase -- the same single skip
this project's own standing baseline names).

Per-failure attribution table: **empty -- there are zero failing test classes in this run.** No
base-reproduction step is needed because nothing failed here to attribute.

## Zero engine fix

`git log --format='%h %s' cc61b4c2..HEAD --grep='(91-0'` lists 13 commits (91-01 through this closing
plan's own Task 1 commit). For every one, `git show --stat --format= <sha> -- '*/src/main/*'` is empty:

```
commit ab06c2c8: []
commit f11c2df8: []
commit a7977724: []
commit 5fdeccc1: []
commit c61b1f8c: []
commit eb00ab13: []
commit cc328acd: []
commit 72c0a844: []
commit 5e4bf476: []
commit 1c9ab8fb: []
commit 506e40a0: []
commit debd6787: []
commit be87080e: []
```

`git log --format='%h %s' cc61b4c2..HEAD --grep='(91-0' -- '*.gradle.kts'` lists exactly one commit --
`cc328acd test(91-04): add plain-kotlinc koin-core module-registration glue fixture` -- the 91-04-owned
`koinModuleFixture` source set/jar/wiring in `kettle-testkit/build.gradle.kts`, mirroring the pre-existing
`arrowGlueFixture` pattern, exactly as this phase's own objective pre-authorized (a shared fixture, not an
engine change). Zero `*/src/main/*` changes and exactly the one pre-authorized build-script change confirm
no Kettle engine fix landed anywhere in this phase's diff.

PHASE91-GATE: PASS
