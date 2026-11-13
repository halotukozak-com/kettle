# Phase 90 gate evidence

## Phase base

`0a8a5aff569334741801c7d81a7d1fc780b44303` (`fix(mapper,emitter): bridge a fresh abstract class property instead of aliasing it`) -- the parent of `30320845` (`test(90-01): add plain-kotlinc reflective-target fixture for JSON/reflection consumer proofs`), this phase's own first commit.

## Library results

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| exposed-core | PARTIAL | 9/1 | companion/object factory (attempted, blocked), generics (attempted, blocked), defaultArgs (attempted, blocked) | 25 skipped, 76 mapperUnsupported | 0 (none of Task 1's 16 gated call-site declarations appears in `skipped`/`mapperUnsupported`; both pinned gaps are compile-time self-type/TASTY-resolution failures discovered only when the Scala *consumer* subclasses/upcasts, not entries in the derivation report itself) | 2 (both taxonomy 2 -- see Gaps found) | kotlin-reflect-2.3.20.jar (denylisted); kotlinx-datetime-jvm-0.7.1-0.6.x-compat.jar (Kotlin-metadata, already-covered-ground, classpath-only); kotlinx-coroutines-core-jvm-1.11.0.jar (Kotlin-metadata, already-covered-ground, classpath-only); slf4j-api-2.0.9.jar (plain Java); kotlin-stdlib-2.4.20.jar (denylisted); annotations-23.0.0.jar (plain Java) |
| kotlinx-serialization-json | PARTIAL | 8/8 (+2 pinned gap tripwires, additional) | sealed, data, companion/object factory, generics | 0 skipped, 10 mapperUnsupported | 0 (none of the gated call-site declarations appears in `skipped`/`mapperUnsupported`; both pinned gaps are Scala-consumer-side compile failures, not entries in the derivation report itself) | 2 (collision gap: taxonomy-2-adjacent name collision; delegation gap: taxonomy 2) | kotlinx-serialization-core-jvm-1.11.0.jar (Kotlin-metadata, already-covered-ground at v0.10, classpath-only); kotlin-stdlib-2.4.20.jar (denylisted); annotations-13.0.jar (plain Java) |
| jackson-module-kotlin | PARTIAL | 8/8 real smoke assertions pass; reified family disclosed separately, not part of the 8 | data, defaultArgs, enum, companion/object factory | 0 (`skipped`), 22 (`mapperUnsupported`, all either the disclosed reified family or an unrelated default-arg/overload-collision finding on `jacksonMapperBuilder`/`registerKotlinModule`, neither of which this plan's smoke test calls) | 0 | 2 (reified family, disclosed, not one of the 8 planned assertions) | none with Kotlin metadata (`jackson-databind-2.22.4.jar`, `jackson-core-2.22.4.jar`, `jackson-annotations-2.22.jar` are plain Java); `kotlin-reflect-2.1.21.jar`, `kotlin-stdlib-2.4.20.jar`, `annotations-13.0.jar` denylisted pass-through |
| moshi-kotlin | BLOCKED | 7 / 0 | data, defaultArgs, companion/object factory | n/a -- `DerivedJarAssembler.assemble` never returns a skip list for this jar | n/a -- whole-jar abort precedes every call site | 1 (derivation crash, whole jar aborts) | `moshi-1.15.2.jar`, `okio-jvm-3.7.0.jar` (both carry real `@Metadata`); denylisted pass-through: `kotlin-reflect-1.8.21.jar`, `kotlin-stdlib-jdk7-1.8.21.jar`, `kotlin-stdlib-jdk8-1.8.21.jar`, `kotlin-stdlib-2.4.20.jar` |

Verbatim verdict lines, copied from each library's own evidence file:

```
EXPOSED-CORE-VERDICT: PARTIAL
KOTLINX-SERIALIZATION-JSON-VERDICT: PARTIAL
JACKSON-MODULE-KOTLIN-VERDICT: PARTIAL
MOSHI-KOTLIN-VERDICT: BLOCKED
```

## Fixture

```
FIXTURE-REFLECT-COMPAT: COMPATIBLE (default metadata)
```

The fixture's default, unmodified `kotlinc` metadata stamp (`mv=[2,4,0]`) is readable, unmodified, by both
pinned `kotlin-reflect` versions this wave needed (`2.1.21` for jackson-module-kotlin, `1.8.21` for
moshi-kotlin) -- measured directly via `jshell` against the real cached jars, not assumed. No Gradle
metadata-version override was needed.

## Scope notes

- **exposed-core's delegated-property DSL** is out of this phase's reach under the locked no-transaction
  scope: the only public `getValue(Object, KProperty)`/`setValue(Object, KProperty, T)` pair in
  `exposed-core-1.6.0.jar` is on the transaction-scoped `transactions.TransactionStore`, which needs a live
  `Database.connect(...)`/`transaction { }` to exercise -- explicitly forbidden by this phase's own locked
  scope decision. Exposed's user-facing delegated-property idiom (`var name by Users.name`) lives in
  `exposed-dao`, a different artifact never resolved by this phase. Recorded as a measured scope note, not a
  defect and not a pass.
- **jackson-module-kotlin's reified generics family** (`readValue`/`readValues`/`treeToValue`/
  `convertValue`/`addMixIn`/`configOverride`/`jacksonTypeRef`, 19 located `mapperUnsupported` entries) hits
  Kettle's permanent `REIFIED_TYPE_PARAMETER` boundary -- never reachable from a Scala caller by
  construction, since Kotlin's `reified` requires the calling compiler itself to inline the type argument.
  The library's headline mechanism is instead reached through the plain Java
  `ObjectMapper.readValue(String, Class<T>)` overload, inherited unmodified from `jackson-databind`.
- **No Kotlin serialization compiler plugin** is applied anywhere in this repository for
  kotlinx-serialization-json's proof: the two `KSerializer`s (`CircleSerializer`/`SquareSerializer`) are
  hand-written directly in Scala against the library's own public, non-reified `KSerializer`/
  `SerializersModuleBuilder`/`PolymorphicSerializer` API. A deliberate scope decision, not an engine gap.
- **Headline-jar-only derivation** across all four libraries: every sibling jar on each library's own
  resolved classpath (listed per library in the table above) is classpath-only, never independently derived
  by `DerivedJarAssembler.assemble` -- only the one headline jar named by each library's own exact Maven
  coordinate is passed as `plainJar`.

## Cross-library collision check

Verbatim, from `JsonReflectiveLibrariesCollisionTest`'s own JUnit `system-out`
(`kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.JsonReflectiveLibrariesCollisionTest.xml`):

```
JSON-WAVE-MOSHI-ABORT: emitter wrote no runtime-backing sidecar into <tmp>/moshi-work/derived-work -- RuntimeBackingPass would silently no-op
JSON-WAVE-DERIVED-JARS: [<tmp>/exposed-core-derived.jar, <tmp>/kotlinx-serialization-json-derived.jar, <tmp>/jackson-module-kotlin-derived.jar]
JSON-WAVE-DUPLICATE-ENTRIES: []
JSON-WAVE-SHARED-FACADE-PACKAGES: []
JSON-WAVE-CHOSEN-KOTLIN-REFLECT: .../org.jetbrains.kotlin/kotlin-reflect/2.3.20/.../kotlin-reflect-2.3.20.jar
JSON-WAVE-COMBINED-E2E: users.id|[1,2,3]|5
```

`moshi-kotlin` could not participate in the entry/facade-directory comparison at all -- its own
`DerivedJarAssembler.assemble` call reproduces the IDENTICAL pre-existing whole-jar abort pinned in
`90-EVIDENCE-moshi-kotlin.md` (same exact message fragment, `RuntimeBackingPass would silently no-op`),
so there is no moshi-kotlin derived jar to even put on a shared classpath. This is the same already-disclosed
taxonomy-1 finding from 90-05, not a new collision-flavored failure mode, and is not counted as a collision
result below.

Across the three jars that DO derive (exposed-core, kotlinx-serialization-json, jackson-module-kotlin):
zero `.class`/`.tasty` entries are shared by more than one jar, and zero Scala packages receive a
`$package` facade from more than one jar. A combined Scala 3 consumer compiled under `-Werror` against all
three derived jars plus the de-duplicated union of every library's own siblings (one `kotlin-reflect`
chosen -- the highest version, `2.3.20`, pinned by exposed-core -- successfully used at runtime by
jackson-module-kotlin's own reflective construction too, so no taxonomy-4 sibling-version-choice failure
was observed) plus the shared fixture jar, with zero `Toplevel definition` package-merge errors, and
executing on a real JVM returned the exact expected concatenation of each library's own already-passing
call (`"users.id|[1,2,3]|5"`).

```
COLLISION-CHECK: ZERO COLLISION
```

## Module gate

Command: `./gradlew :kettle-testkit:test --rerun --console=plain`

```
BUILD SUCCESSFUL in 3m 52s
71 actionable tasks: 1 executed, 70 up-to-date
```

JUnit XML totals (`kettle-testkit/build/test-results/test/TEST-*.xml`): **311 tests, 0 failures, 0 errors,
1 skipped** (`ContextReuseCanaryTest > wall clock - per-compile ContextBase versus shared ContextBase`, a
pre-existing, intentionally-gated wall-clock canary spike, unrelated to this phase).

Per-failure attribution table: **empty -- there are zero failing test classes in this run.** The two
failure clusters this project's own standing baseline (`kettle-gradle-build-hygiene` skill, dated
2026-10-17) names as historically pre-existing on a single-leg gate, `DataObjectFixtureTest` and
`RequestBodyFixtureTest`, both ran in this gate and PASSED (`DataObjectFixtureTest > a data object case of a
sealed interface participates in an exhaustive match` and `RequestBodyFixtureTest > a Scala subclass
implements only the genuinely abstract members`, among others) -- whatever made them historically flaky is
not reproducing on this run, and no reproduction-on-base step is needed because nothing failed here to
attribute.

## Zero engine fix

`git log --format='%h %s' 0a8a5aff..HEAD --grep='(90-0'` lists 15 commits (90-01 through this closing
plan's own Task 1 commit). For every one, `git show --stat --format= <sha> -- '*/src/main/*'` is empty:

```
commit 078f7581: []
commit f9ec9a55: []
commit d13aa809: []
commit 2015ea29: []
commit 983e9a9d: []
commit fdb04b78: []
commit eb1a1e9a: []
commit 939c4236: []
commit f008e788: []
commit c57464bc: []
commit 7347d3f7: []
commit 655720a9: []
commit 4dd42ed3: []
commit 550b6628: []
commit 30320845: []
```

`git log --format='%h %s' 0a8a5aff..HEAD --grep='(90-0' -- '*.gradle.kts'` lists exactly one commit --
`30320845 test(90-01): add plain-kotlinc reflective-target fixture for JSON/reflection consumer proofs` --
the 90-01-owned `reflectiveTargetFixture` source set/jar/wiring in `kettle-testkit/build.gradle.kts`,
exactly as this phase's own objective pre-authorized (a shared fixture, not an engine change). Zero
`*/src/main/*` changes and exactly the one pre-authorized build-script change confirm no Kettle engine fix
landed anywhere in this phase's diff.

PHASE90-GATE: PASS
