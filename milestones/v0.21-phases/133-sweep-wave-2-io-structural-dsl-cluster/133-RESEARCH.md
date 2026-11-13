# Phase 133: Sweep Wave 2 — I/O & Structural-DSL Cluster — Research

**Researched:** 2026-11-08
**Domain:** Kotlin→Scala 3 TASTY derivation, real-published-library consumer smoke testing (Kotest matcher DSL,
Okio, SQLDelight runtime, kotlinx-io)
**Confidence:** MEDIUM (measured bytecode/source for all four libraries; derivation-success predictions are
explicitly unmeasured per this phase's own scope — the planner's executor measures them for real)

## Summary

This phase sweeps 4 locked candidates — `kotest-assertions-core-jvm:6.2.6`, `okio-jvm:3.18.2`,
`app.cash.sqldelight:runtime-jvm:2.4.1`, `org.jetbrains.kotlinx:kotlinx-io-core-jvm:0.9.2` — through the
real `DerivedJarAssembler` production pipeline, mirroring Phase 131's locked acceptance template and harness
pattern verbatim. All 4 probe Configurations and system properties already exist in
`kettle-testkit/build.gradle.kts` (committed in `79b96e15`); this phase adds test files only, no build-script
edits. All 4 resolved classpaths are already measured in `131-RESOLUTION-EVIDENCE.md` and reused without
re-probing, per `kettle-measurement-first-planning`.

This research goes one layer deeper than 131's classpath-resolution measurement: it inspects each library's
real public API surface via `javap -p` against the actual cached jars (plus one official-GitHub-source check
for Kotest's reification claim, since bytecode alone cannot prove `reified`) to classify concrete call sites
by the 4-way failure taxonomy and name the exact real signatures a smoke test should call. Okio and Kotest's
non-reified matcher surface look like clean, low-risk FULL PASS candidates — no reified generics anywhere in
the targeted call sites, no sealed/variance surprises. kotlinx-io is similarly clean but exposes no
sealed/data/enum constructs of its own in the headline jar, so its scaling-rule category count is thin.
SQLDelight is the one genuinely new risk: its locked "hand-written `SqlDriver` stub" design decision requires
a Scala 3 consumer to implement **every** abstract member of two real Kotlin interfaces (`SqlDriver`,
`SqlCursor`) plus subclass an abstract generic class (`Query<T>`) — a consumer-implements-Kotlin-interface
direction this harness has never yet exercised (grep across every existing `consumerFixtures/*.scala` found
zero `override def` on a derived interface). This is flagged as the phase's primary open risk, with a
lower-risk fallback construct (`EnumColumnAdapter<T>`, a plain generic class, directly constructible, no
interface implementation needed) identified as a substitute or supplement.

**Primary recommendation:** Build Kotest and Okio first (cleanest candidates, near-certain FULL PASS), then
kotlinx-io (clean but construct-thin), then SQLDelight last — budget real investigation time for whether the
Scala-implements-Kotlin-interface direction works at all before committing to the full `SqlDriver`/`SqlCursor`
stub design; have `EnumColumnAdapter`/`ColumnAdapter` ready as a fallback construct if the interface-stub
direction proves blocked.

## User Constraints

<user_constraints>
No `CONTEXT.md` exists for this phase (confirmed: `.planning/phases/133-sweep-wave-2-io-structural-dsl-cluster/`
contains no `*-CONTEXT.md` file at research time). The phase's binding constraints are instead the locked
`131-ACCEPTANCE-TEMPLATE.md`, `131-RESOLUTION-EVIDENCE.md`, and the ROADMAP/REQUIREMENTS wording quoted in the
orchestrator's own prompt — restated below as the locked decisions this research does not re-open.

### Locked decisions (from 131-ACCEPTANCE-TEMPLATE.md, governs Phases 132-134, do not re-derive)

- Candidate list, exact coordinates, probe Configuration names, system property names: section 1 of
  `131-ACCEPTANCE-TEMPLATE.md` (reused verbatim in `## Candidate List` below).
- Floor (SC-L.1-5), scaling rule (+1 per construct category from the 9-item set, hard cap 10),
  derivation-success/verdict definitions (FULL PASS/PARTIAL/BLOCKED), 4-way failure taxonomy: sections 3-6,
  reused verbatim.
- Per-library design decisions (section 7): Kotest is `kotest-assertions-core-jvm` ONLY, matcher DSL, no
  `Spec` hierarchy; Okio and kotlinx-io get the standard floor, no special scope decision; SQLDelight is
  DSL-construction-only via a hand-written `SqlDriver` stub + `Query<T>` subclass, mirroring v0.15's
  `exposed-core` precedent, never a real driver/JDBC/native SQLite/Gradle-plugin-generated code.
- Harness pattern (section 8): one flat class per library,
  `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/<Lib>RealLibraryConsumerProofTest.kt`, mirroring
  `KoinCoreRealLibraryConsumerProofTest.kt`/`AtomicfuRealLibraryConsumerProofTest.kt`. No build-script edits
  (probes already exist). Select headline jar by exact filename, never a loose prefix.
- Scope override (section 9, restated verbatim below per every planner/plan-checker/executor-prompt
  requirement for this phase).

### Claude's discretion (this research's own findings, not locked by 131)

- Exactly which non-reified Kotest matcher functions anchor each assertion (this research names them).
- Whether to use the `SqlDriver`/`SqlCursor` full-interface-stub design as planned, or substitute/supplement
  with `EnumColumnAdapter`/`ColumnAdapter` if the interface-implementation direction proves blocked during
  real measurement — this research flags both options, the planner/executor decides based on real
  measurement.
- Construct-category selection for the scaling rule, per library (this research inventories candidates;
  actual selection is the plan's).

### Deferred ideas (OUT OF SCOPE — do not plan)

- `kotest-runner-junit5`, `kotest-framework-engine`, any `Spec` class hierarchy (JUnit5-`TestEngine`-discovered,
  not `ConsumerJarOracle`-callable — permanently out of scope per the locked design decision, not merely
  deferred).
- `sqldelight-sqlite-driver`, `sqldelight-jdbc-driver`, any JDBC driver, native SQLite, the SQLDelight Gradle
  code-generation plugin.
- Any engine fix for a gap found while probing these 4 libraries (see Scope override below) — disclosure
  only, carried to `docs/FEATURE_PARITY.md` by the closing plan.
- Ktor, MockK, clikt, arrow-fx-coroutines, and `kettle-testkit/build.gradle.kts` — Phase 132's exclusive
  concurrent scope, never touched by this phase.
</user_constraints>

### Scope override (Rule-1/Rule-3), restated verbatim per standing instruction

> **Scope override (Thread A) — restated 2026-11-07 from this milestone's REQUIREMENTS.md Out of Scope row
> (scoped 2026-11-06); it governs every COMMUNITY2 sweep phase below:** this project's standing executor
> conventions (Rule 1, "a bug found mid-plan is in scope, fix it"; Rule 3, "a blocking issue gets an auto-fix")
> are explicitly OVERRIDDEN for Phases 132, 133, and 134. Any real Kettle engine gap found while deriving,
> compiling, or smoke-testing a swept COMMUNITY2 library in Phases 132 or 133 is NOT in scope to fix under
> Rule 1 or Rule 3 — it gets disclosed as a Known gap in `docs/FEATURE_PARITY.md` and recorded in the owning
> phase's own closing evidence, classified by the 4-way failure taxonomy locked in
> `.planning/phases/131-foundation-candidate-lock-harness/131-ACCEPTANCE-TEMPLATE.md`, and left for a
> dedicated future fix milestone. Phase 134 discloses those findings and confirms zero engine fix in Thread
> A's diff; it fixes nothing either. Test-harness authoring (smoke-test code, Scala fixtures, probe wiring)
> is not an engine fix and stays in scope. This matches v0.15's own user-confirmed override (archived in
> `.planning/milestones/v0.15-ROADMAP.md`) and does not govern Threads B or C (Phases 135-141), where the
> standing conventions apply. A plan-checker or executor meeting a real engine gap in Phases 132-134 must not
> fall back to the standing auto-fix convention.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| COMMUNITY2-03 | Kotest (`kotest-assertions-core-jvm`, matcher DSL only, scope narrowed off `Spec`-class hierarchies) measured end-to-end, FULL PASS or honest PARTIAL/BLOCKED | `## Kotest` below: real `javap -p` signatures for `ShouldKt`/`SizeKt`/`ContainKt`/`string.MatchersKt`/`types.MatchersKt`, official-source confirmation of which `shouldBeInstanceOf`/`shouldBeTypeOf` overloads are `inline fun <reified T>` vs plain `KClass<T>`-taking, PREDICTION FULL PASS for the non-reified surface |
| COMMUNITY2-05 | Okio (`okio-jvm`) measured end-to-end, same bar | `## Okio` below: real `javap -p` signatures for `Buffer`/`ByteString`/`ByteString.Companion`/`Okio__OkioKt`, zero reified generics found, PREDICTION FULL PASS |
| COMMUNITY2-07 | SQLDelight (`sqldelight:runtime-jvm`, DSL-construction-only, hand-written `SqlDriver` stub) measured end-to-end, same bar | `## SQLDelight` below: real `javap -p` signatures for `SqlDriver`/`SqlCursor`/`Query`/`ExecutableQuery`/`QueryResult`/`EnumColumnAdapter`, re-confirms/corrects the template's interface-shape description, flags the never-before-exercised consumer-implements-interface direction, PREDICTION PARTIAL-risk (highest of the four) |
| COMMUNITY2-09 | `kotlinx-io-core-jvm` measured end-to-end, same bar | `## kotlinx-io` below: real `javap -p` signatures for `Buffer`/`Utf8Kt`/`CoreKt`/`RawSource`/`RawSink`, zero reified generics found, PREDICTION FULL PASS but construct-category-thin |
</phase_requirements>

## Candidate List (reused verbatim from 131-ACCEPTANCE-TEMPLATE.md section 1)

| # | Library | Exact coordinate | Probe Configuration | System property | Headline jar (exact filename) | Owning requirement |
|---|---|---|---|---|---|---|
| 1 | `kotest-assertions-core-jvm` | `io.kotest:kotest-assertions-core-jvm:6.2.6` | `kotestAssertionsCoreProbe` | `kettle.kotestAssertionsCoreJvm.files` | `kotest-assertions-core-jvm-6.2.6.jar` | COMMUNITY2-03 |
| 2 | `okio-jvm` | `com.squareup.okio:okio-jvm:3.18.2` | `okioProbe` | `kettle.okioJvm.files` | `okio-jvm-3.18.2.jar` | COMMUNITY2-05 |
| 3 | `sqldelight runtime-jvm` | `app.cash.sqldelight:runtime-jvm:2.4.1` | `sqldelightRuntimeProbe` | `kettle.sqldelightRuntimeJvm.files` | `runtime-jvm-2.4.1.jar` (generic filename — select by exact match, no loose prefix; this is the single most collision-prone filename of the round per 131's own note (b)) | COMMUNITY2-07 |
| 4 | `kotlinx-io-core-jvm` | `org.jetbrains.kotlinx:kotlinx-io-core-jvm:0.9.2` | `kotlinxIoCoreProbe` | `kettle.kotlinxIoCoreJvm.files` | `kotlinx-io-core-jvm-0.9.2.jar` | COMMUNITY2-09 |

**Build-script confirmation (read-only, no edit made or needed):** all 4 probe Configurations exist at
`kettle-testkit/build.gradle.kts:929-935`, their dependency declarations at lines 1062-1073, their
`inputs.files(...)` wiring at lines 1147-1152, their `Provider<FileCollection>` captures at lines 1211-1217,
and their `-Dkettle.*.files=` `CommandLineArgumentProvider` lines at 1327-1332 — all committed in `79b96e15`
(Phase 131 Plan 01). This phase's plan touches none of this file.

**Underived siblings per probe (measured in 131-RESOLUTION-EVIDENCE.md, reused verbatim, not re-probed):**

| Probe | Underived Kotlin-`@Metadata` siblings | Note |
|---|---|---|
| `kotestAssertionsCoreProbe` | `kotest-assertions-shared-jvm-6.2.6.jar`, `kotest-common-jvm-6.2.6.jar`, `kotlinx-coroutines-core-jvm-1.10.2.jar`, `kotlinx-coroutines-test-jvm-1.10.2.jar` | `kotlinx-coroutines-core-jvm` drifts to `1.10.2` here vs the dedicated `kotlinxCoroutinesCoreProbe`'s own `1.11.0` pin — classpath presence only, does not re-validate coroutines at the drifted version |
| `okioProbe` | none | cleanest candidate — only denylisted `kotlin-stdlib` + plain `annotations-13.0.jar` |
| `sqldelightRuntimeProbe` | none | also cleanest — same shape as `okioProbe` |
| `kotlinxIoCoreProbe` | `kotlinx-io-bytestring-jvm-0.9.2.jar` | matches prediction exactly, only measured sibling |

## Architecture: harness pattern (reused verbatim from 131-ACCEPTANCE-TEMPLATE.md section 8)

- One flat class per library at
  `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/<Lib>RealLibraryConsumerProofTest.kt`, shaped
  like `KoinCoreRealLibraryConsumerProofTest.kt`/`AtomicfuRealLibraryConsumerProofTest.kt`/
  `ExposedCoreRealLibraryConsumerProofTest.kt` (all three read verbatim for this research): read
  `System.getProperty("<prop>") ?: error(...)`, split on `File.pathSeparator`, select the headline jar by
  exact filename (`singleOrNull { it.fileName.toString() == "<exact-name>" }`, never `startsWith`), keep the
  rest as `siblings`, a private `derive(tmp)` helper prints the full report (`frontEndDiagnostics`, `skipped`,
  `mapperUnsupported.render()`, derived `.tasty` keys) BEFORE any assertion runs, then `@Test` methods assert.
- Glob confirmation (done): `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/` has NO existing file
  named for Kotest/Okio/SQLDelight/kotlinx-io — the planner names 4 brand-new files, no extension of an
  existing one.
- Exposed-core's own fixture pattern (`ExposedCoreRealLibraryConsumerProofTest.kt` + its
  `consumerFixtures/exposed-core-*/`-style Scala `.scala` probe files + `setup.properties`) is the closest
  structural precedent for the "DSL-construction-only, no live backend" shape SQLDelight's design decision
  calls for — worth mirroring its `object X extends <DerivedAbstractClass>` idiom where SQLDelight's own
  shape allows it (see `## SQLDelight` below for where it does NOT cleanly apply).
- No abstract base class, no parameterized class, no new Gradle mechanism, no GSD phase/requirement IDs in
  source or KDoc.

## Kotest (`kotest-assertions-core-jvm:6.2.6`)

**Evidence basis:** real `javap -p` against
`~/.gradle/caches/modules-2/files-2.1/io.kotest/kotest-assertions-core-jvm/6.2.6/2fbd58e59db85e6e7277fdc923dc1a33a36743bc/kotest-assertions-core-jvm-6.2.6.jar`
(the exact jar Gradle resolves for this coordinate, confirmed path), plus one official-GitHub-source fetch
(`raw.githubusercontent.com/kotest/kotest/v6.2.6/.../matchers/types/matchers.kt`) for the reification claim,
which bytecode alone cannot prove per the measurement-first discipline.

### Measured: non-reified matcher surface (HIGH confidence — real `javap -p` output)

`io.kotest.matchers.ShouldKt` (top-level `io.kotest.matchers` package, backs infix `shouldBe`):
```
public static final <T> T shouldBe(T, T);
public static final <T> T shouldBe(T, T, java.lang.String);
public static final <T> void shouldNotBe(T, java.lang.Object);
```
Plain generic (not reified) — `T` is only used as a parameter/return type, never `reified`.

`io.kotest.matchers.collections.SizeKt` (backs `shouldHaveSize`):
```
public static final <T, I extends java.lang.Iterable<? extends T>> I shouldHaveSize(I, int);
public static final <T> T[] shouldHaveSize(T[], int);
```
`io.kotest.matchers.string.MatchersKt` (backs `shouldContain`/`shouldBeEmpty`/`shouldBeBlank` on `String`):
```
public static final java.lang.String shouldContain(java.lang.String, java.lang.String);
public static final java.lang.String shouldBeEmpty(java.lang.String);
public static final java.lang.String shouldBeBlank(java.lang.String);
```
None of the above are generic-reified; all are either fully monomorphic (`String` receiver) or plain
bounded-generic methods already proven derivable elsewhere in this codebase's existing fixtures (plain
generic extension functions are routine, already-working ground).

`io.kotest.matchers.types.MatchersKt` (backs `shouldBeInstanceOf`/`shouldBeTypeOf`):
```
public static final <T> T shouldBeInstanceOf(java.lang.Object, kotlin.jvm.functions.Function1<? super T, kotlin.Unit>);
public static final <T> T shouldBeInstanceOf(java.lang.Object);
public static final <T> void shouldNotBeInstanceOf(java.lang.Object);
public static final <T> T shouldBeInstanceOf(java.lang.Object, kotlin.reflect.KClass<T>);
public static final <T> T shouldBeInstanceOf(java.lang.Object, kotlin.reflect.KClass<T>, kotlin.jvm.functions.Function1<? super T, kotlin.Unit>);
public static final void shouldNotBeInstanceOf(java.lang.Object, kotlin.reflect.KClass<?>);
public static final <T> T shouldBeTypeOf(java.lang.Object, kotlin.jvm.functions.Function1<? super T, kotlin.Unit>);
public static final <T> T shouldBeTypeOf(java.lang.Object);
public static final <T> void shouldNotBeTypeOf(java.lang.Object);
public static final <T> T shouldBeTypeOf(java.lang.Object, kotlin.reflect.KClass<T>);
public static final <T> T shouldBeTypeOf(java.lang.Object, kotlin.reflect.KClass<T>, kotlin.jvm.functions.Function1<? super T, kotlin.Unit>);
public static final void shouldNotBeTypeOf(java.lang.Object, kotlin.reflect.KClass<?>);
```
Erased bytecode alone cannot distinguish the no-arg `shouldBeInstanceOf(Object)` overload (which could be
either `reified` or a plain unchecked-cast generic) from the `KClass<T>`-taking overload. The official Kotest
source (v6.2.6 tag, `io/kotest/matchers/types/matchers.kt`) resolves this:

| Spelling | Real source signature | Reified? |
|---|---|---|
| `Any?.shouldBeInstanceOf(block: (T) -> Unit = {})` / no-arg | `inline fun <reified T : Any> Any?.shouldBeInstanceOf(...)` | **YES — reified** |
| `Any?.shouldBeInstanceOf(expected: KClass<T>)` | `infix fun <T : Any> Any?.shouldBeInstanceOf(expected: KClass<T>): T` (non-inline, `@Suppress("UNCHECKED_CAST")` cast) | **NO — plain generic** |
| `Any?.shouldBeInstanceOf(expected: KClass<T>, block: (T) -> Unit)` | `fun <T : Any> Any?.shouldBeInstanceOf(expected: KClass<T>, block: (T) -> Unit): T` | **NO — plain generic** |
| `Any?.shouldBeTypeOf(...)` no-arg | `inline fun <reified T : Any> Any?.shouldBeTypeOf(...)` | **YES — reified** |
| `Any?.shouldBeTypeOf(expected: KClass<T>[, block])` | `infix/plain fun <T : Any> Any?.shouldBeTypeOf(expected: KClass<T>[, block: (T) -> Unit]): T` | **NO — plain generic** |

This confirms the template's section 7 claim exactly: `shouldBeInstanceOf<T>()`/`shouldBeTypeOf<T>()` (the
reified no-arg forms) are expected reified refusals; the `KClass<T>`-taking overloads are the real,
non-reified, working smoke-test entry points. **Confidence: HIGH** (official source at the exact pinned tag,
cross-checked against the exact erased bytecode signatures).

### Scaling-rule construct inventory (the 9-item set)

| Category | Present? | Evidence |
|---|---|---|
| generics | Yes | every matcher above is a bounded/plain generic extension function |
| companion/object factory | Not required for the floor's "≥1 companion/object entry point" item on Kotest's OWN surface (the floor item is about the smoke test's own constructed objects, not Kotest itself) — Kotest's matcher functions are all top-level extension functions, no companion-object DSL entry point of its own | measured: no `Companion`/`object` class file found under `io/kotest/matchers/` top-level or its `types`/`collections`/`string` sub-packages during this `unzip -l`/`javap` pass |
| sealed / data / enum / vararg / suspend / defaultArgs / valueClass | Not exercised by Kotest's own public matcher surface — the library itself declares none of these in the call sites this phase's design decision names | the two representative *objects* the smoke test constructs (per the floor's own "≥2 representative objects" requirement) are the planner's OWN fixture data, not Kotest's API surface, so this row is about what Kotest's own declarations expose, not what the smoke test's test data happens to be |

**Implication:** Kotest's own matcher DSL surface naturally caps at a small assertion count under the
scaling rule (generics is the only category Kotest's own API meaningfully exercises) — do not force extra
categories that are not genuinely present in the called API; the floor's base 5 plus 1 for `generics` is the
honest ceiling here, not the hard cap of 10.

### PREDICTION: FULL PASS (MEDIUM-HIGH confidence, unmeasured)

No reified generics are called at any of the locked, non-reified entry points (`shouldBe`, `shouldContain`,
`shouldHaveSize`, `shouldBeEmpty`, `shouldBeBlank`, `shouldBeInstanceOf(obj, KClass)`,
`shouldBeTypeOf(obj, KClass)`). Plain generic extension functions on a `kotlin-stdlib` type are already
proven-working ground elsewhere in this codebase. The one named risk: if the smoke test's own constructed
"representative object" needs its own TASTY-derived type participating in a `KClass<T>` matcher call, that
derived class itself must not hit an unrelated gap — this is a property of whatever fixture type the plan
picks, not of Kotest's own jar. **If the plan calls the reified no-arg `shouldBeInstanceOf<T>()`/
`shouldBeTypeOf<T>()` forms (which it should NOT, per the locked design decision), expect a call-site skip
(taxonomy category 2, `REIFIED_TYPE_PARAMETER`).**

## Okio (`okio-jvm:3.18.2`)

**Evidence basis:** real `javap -p` against
`~/.gradle/caches/modules-2/files-2.1/com.squareup.okio/okio-jvm/3.18.2/4cd37b59c55955e8706a9fd09e22a903efb47641/okio-jvm-3.18.2.jar`.

### Measured: core buffer/byte-string surface (HIGH confidence)

`okio.Buffer` (construction + read/write idiom):
```
public okio.Buffer();                                    // plain public constructor, no companion needed
public final long size();
public okio.Buffer writeUtf8(java.lang.String);
public okio.Buffer writeUtf8(java.lang.String, int, int);
public java.lang.String readUtf8();
public java.lang.String readUtf8(long);
public okio.Buffer writeByte(int);
public byte readByte();
public boolean equals(java.lang.Object);
public int hashCode();
```
`okio.ByteString` + `okio.ByteString$Companion` (the companion/object-factory floor item):
```
public static final okio.ByteString$Companion Companion;
public static final okio.ByteString EMPTY;
// Companion:
public final okio.ByteString of(byte...);                // real vararg -- ACC_VARARGS, javap prints "..."
public final okio.ByteString encodeUtf8(java.lang.String);
public final okio.ByteString decodeHex(java.lang.String);
```
`okio.Okio__OkioKt` (top-level facade, `Okio.kt` multi-file class):
```
public static final okio.BufferedSource buffer(okio.Source);
public static final okio.BufferedSink buffer(okio.Sink);
public static final <T extends java.io.Closeable, R> R use(T, kotlin.jvm.functions.Function1<? super T, ? extends R>);
```

No `inline fun <reified T>` found anywhere in `Buffer`, `ByteString`, `ByteString.Companion`, or the
`Okio__*Kt` facades. `ByteString.Companion.of(byte...)` is a genuine Kotlin `vararg` (bytecode shows
`ACC_VARARGS`, `javap` renders it as `byte...`) — a real, concrete vararg construct category hit.

### Scaling-rule construct inventory

| Category | Present? | Evidence |
|---|---|---|
| generics | Yes | `use<T : Closeable, R>` |
| vararg | Yes | `ByteString.Companion.of(byte...)` |
| companion/object factory | Yes | `ByteString.Companion` (real Kotlin `object`/companion, satisfies the floor's "≥1 companion/object entry point" item) |
| defaultArgs | Possible | `base64$default`/`encodeString$default`/`of$default` synthetic bridges present — confirms real default-argument overloads exist, already a proven-working construct elsewhere |
| sealed / data / enum / suspend / valueClass | Not found in `Buffer`/`ByteString`/`Okio__*Kt` — `Buffer`/`ByteString` are plain classes, not `data class`; no `sealed`/`enum`/`suspend` surface measured in this pass | absence claim scoped to what was inspected: `Buffer`, `ByteString`, `Okio__OkioKt`/`Okio__JvmOkioKt`/`Okio__ZlibOkioKt`, `Options`, `Path` headers were listed but not fully `javap`'d member-by-member — a plan wanting a 5th category should `javap` `Path`/`Options` before claiming `sealed`/`enum` presence, this research did not exhaustively rule it out there |

### PREDICTION: FULL PASS (HIGH confidence, unmeasured derivation itself)

Okio is the cleanest candidate of the whole COMMUNITY2 round by 131's own classpath-resolution framing (zero
Kotlin-`@Metadata` siblings at all). No reified generics found anywhere in the inspected surface. `Buffer()`
plain-constructor + `writeUtf8`/`readUtf8` + `ByteString.Companion.of`/`encodeUtf8` + `equals`/`hashCode`
comfortably clears the floor's 2-objects/4-assertions minimum with real, concrete, non-generic signatures.

## SQLDelight (`app.cash.sqldelight:runtime-jvm:2.4.1`)

**Evidence basis:** real `javap -p` against
`~/.gradle/caches/modules-2/files-2.1/app.cash.sqldelight/runtime-jvm/2.4.1/ca2286f676b8a70bac0d71e7b7a95a89dfa4a859/runtime-jvm-2.4.1.jar`.

### Measured: re-confirmed/corrected interface shapes (HIGH confidence)

`app.cash.sqldelight.db.SqlDriver` — **7 abstract members, not fewer**:
```
public abstract <R> QueryResult<R> executeQuery(Integer, String, Function1<? super SqlCursor, ? extends QueryResult<R>>, int, Function1<? super SqlPreparedStatement, Unit>);
public abstract QueryResult<Long> execute(Integer, String, int, Function1<? super SqlPreparedStatement, Unit>);
public abstract QueryResult<Transacter.Transaction> newTransaction();
public abstract Transacter.Transaction currentTransaction();
public abstract void addListener(String[], Query.Listener);        // plain array, NOT vararg (no ACC_VARARGS)
public abstract void removeListener(String[], Query.Listener);     // plain array, NOT vararg
public abstract void notifyListeners(String...);                   // REAL vararg (ACC_VARARGS)
```
Plus `Closeable.close()` inherited (`SqlDriver extends Closeable`) — **8 members total** a Scala stub must
implement, not the template's implied smaller surface. One of the 7 own-declared members
(`executeQuery<R>`) is itself generic.

`app.cash.sqldelight.db.SqlCursor` — **5 abstract members**:
```
public abstract QueryResult<Boolean> next();
public abstract String getString(int);
public abstract Long getLong(int);
public abstract byte[] getBytes(int);
public abstract Double getDouble(int);
public abstract Boolean getBoolean(int);
```
(6 listed above — `javap` output has 6 real members, not 5; corrected count: **6**.)

`app.cash.sqldelight.db.SqlPreparedStatement` — **5 abstract members** (`bindBytes`/`bindLong`/
`bindDouble`/`bindString`/`bindBoolean`) — needed if the smoke test's binder lambda calls through it at all.

`app.cash.sqldelight.ExecutableQuery<RowType>` / `app.cash.sqldelight.Query<RowType>` (abstract classes, not
interfaces):
```
public abstract class ExecutableQuery<RowType> {
  public ExecutableQuery(Function1<? super SqlCursor, ? extends RowType>);   // constructor takes the mapper lambda
  public abstract <R> QueryResult<R> execute(Function1<? super SqlCursor, ? extends QueryResult<R>>);  // the ONE abstract member a subclass must implement
  public final List<RowType> executeAsList();      // already-implemented convenience methods
  public final RowType executeAsOne();
  public final RowType executeAsOneOrNull();
}
public abstract class Query<RowType> extends ExecutableQuery<RowType> {
  public Query(Function1<? super SqlCursor, ? extends RowType>);
  public abstract void addListener(Query.Listener);     // 2 more abstract members Query adds
  public abstract void removeListener(Query.Listener);
}
```
So a `Query<RowType>` subclass needs **3** overrides (`execute`, `addListener`, `removeListener`), each
simpler than `SqlDriver`'s own 8-member surface — `execute`'s own body is the one real place the mapper lambda
(constructor-injected `Function1<SqlCursor, RowType>`) gets invoked against a canned `SqlCursor`.

`app.cash.sqldelight.db.QueryResult<T>` — real `@JvmInline value class` nested type, confirmed by mangled
`-impl`/`box-impl`/`unbox-impl`/`constructor-impl` method names:
```
public final class QueryResult$Value<T> implements QueryResult<T> {
  public T getValue();
  public static <T> Object constructor-impl(T);
  public static final QueryResult$Value box-impl(Object);
  ...
}
```
**This is a genuine `valueClass` construct-category hit, already a proven-working Kettle construct
(`ValueClassConsumerProofTest.kt` exists in this same `consumer/` directory) — a lower-risk category than the
interface-implementation direction below.**

`app.cash.sqldelight.EnumColumnAdapter<T extends Enum<T>>` (NOT an interface — a plain, directly-constructible
generic class, implementing the 2-method `ColumnAdapter<T, S>` interface ITSELF so a consumer never has to):
```
public final class EnumColumnAdapter<T extends Enum<T>> implements ColumnAdapter<T, String> {
  public EnumColumnAdapter(T[]);          // plain array param, not vararg
  public T decode(String);
  public String encode(T);
}
```
This is directly constructible and callable from Scala with ZERO interface-implementation burden on the
consumer — `new EnumColumnAdapter(Array(MyEnum.A, MyEnum.B))`, then `.decode("A")`/`.encode(MyEnum.A)`, two
value-asserted calls, hits `generics` + (if the enum array argument is itself derived) `enum` categories.

### Open question this research flags, does not resolve

**The locked design decision's own `SqlDriver`/`SqlCursor` "hand-written stub" implies a Scala 3 consumer
implementing a full derived Kotlin interface (8 abstract members on `SqlDriver` alone, one of them generic,
one a real vararg) — a consumer-implements-interface direction this harness has NEVER yet exercised.**
Evidence: `grep -rl "override def" kettle-testkit/src/test/resources/consumerFixtures/` returns zero matches
across every existing fixture in this repo (Koin/Exposed/Atomicfu fixtures all either call derived members or
`extends` a derived open/abstract CLASS with a plain constructor — e.g. `ExposedCoreRealLibraryConsumerProofTest`'s
own fixture, `object Users extends Table("users")`, never implements an abstract/interface METHOD). Whether
Kettle's current interface/abstract-class-member backing correctly produces an overridable Scala 3 shape for
an interface with a generic method + a real vararg + inherited `Closeable.close()` is UNMEASURED — this is
exactly the kind of real-engine-gap risk the scope override exists for: if it's blocked, DISCLOSE (category 1
or 2 depending on whether the whole jar aborts or only this call site is skipped/refused), do not attempt to
fix it. The `EnumColumnAdapter`/`ColumnAdapter` construct above is the safe fallback/supplement: it exercises
real DSL-construction without requiring the consumer to implement anything.

### Scaling-rule construct inventory

| Category | Present? | Evidence |
|---|---|---|
| generics | Yes | `executeQuery<R>`, `Query<RowType>`, `EnumColumnAdapter<T : Enum<T>>` |
| vararg | Yes | `SqlDriver.notifyListeners(String...)` (real `ACC_VARARGS`) |
| valueClass | Yes | `QueryResult.Value<T>` (confirmed `@JvmInline value class` via mangled method names) |
| enum (bound) | Yes | `EnumColumnAdapter<T : Enum<T>>` |
| suspend | Yes | `QueryResult<T>.await(Continuation<? super T>)` |
| defaultArgs | Possible | not directly measured in this pass on SQLDelight's own members; `Query`/`ExecutableQuery` constructors take no defaults observed |
| sealed / data / companion-object-factory | Not found in the inspected classes — `Query.Listener` is a plain functional interface, no `object`/companion/sealed/`data class` surface measured in `SqlDriver`/`SqlCursor`/`Query`/`QueryResult`/`EnumColumnAdapter` | scoped to classes actually `javap`'d; `TransacterImpl`/`SuspendingTransacterImpl`/`BaseTransacterImpl` were listed but not fully inspected — a plan wanting `companion`/`sealed` coverage should `javap` those before claiming absence definitively |

SQLDelight has the richest construct-category inventory of the four (5 categories measured present without
even needing the full `SqlDriver` stub — `EnumColumnAdapter` alone covers `generics`+`enum`, `QueryResult.Value`
covers `valueClass`, `notifyListeners` covers `vararg`), which argues for leaning on the lower-risk
`EnumColumnAdapter`/`QueryResult.Value` constructs for the bulk of the assertion count, reserving the
`SqlDriver`/`SqlCursor`/`Query<T>` interface-stub direction as the one experiment worth measuring but not
over-investing in if it proves blocked.

### PREDICTION: PARTIAL risk (MEDIUM confidence, highest risk of the four, unmeasured)

The `EnumColumnAdapter`+`QueryResult.Value` path is PREDICTED FULL PASS on its own merits (same class of
construct — generics/enum/value-class — already proven working elsewhere in this codebase). The
`SqlDriver`/`SqlCursor`/`Query<T>` full-interface-stub path is the genuinely untested direction: PREDICT
either FULL PASS (if Kettle's interface backing already handles a generic method + vararg + inherited
`Closeable` correctly, which is plausible since each individual feature is separately proven) or a
category-2/3 PARTIAL (skip/refuse at one specific override, or a `NoSuchMethodError`/`AbstractMethodError` at
runtime if the vararg or generic-method bridge shape is subtly wrong only when OVERRIDDEN from Scala rather
than called). Recommend the plan measure the interface-stub path explicitly and keep the
`EnumColumnAdapter`/`QueryResult.Value` constructs as the assertion-count floor regardless of that outcome.

## kotlinx-io (`kotlinx-io-core-jvm:0.9.2`)

**Evidence basis:** real `javap -p` against
`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-io-core-jvm/0.9.2/7a87a38ad07c476237379ed0cfa6c70ee102f1a6/kotlinx-io-core-jvm-0.9.2.jar`.

### Measured: core I/O primitive surface (HIGH confidence)

`kotlinx.io.Buffer` (implements both `Source` and `Sink`):
```
public kotlinx.io.Buffer();
public final long getSize();
public byte readByte();
public void writeByte(byte);
public final byte get(long);          // operator fun get -- real indexed-access OPERATOR OVERLOAD
public final kotlinx.io.Buffer copy();
public boolean exhausted();
```
`kotlinx.io.Utf8Kt` (top-level string read/write extension facade, `Utf8.kt`):
```
public static final void writeString(Sink, String, int, int);
public static final String readString(Source);
public static final String readString(Buffer);
```
`kotlinx.io.CoreKt` (buffered-wrapper facade):
```
public static final Source buffered(RawSource);
public static final Sink buffered(RawSink);
public static final RawSink discardingSink();
```
`kotlinx.io.RawSource` / `kotlinx.io.RawSink` (the two base interfaces — only 2 abstract members each, far
lighter than SQLDelight's `SqlDriver`):
```
public interface RawSource extends AutoCloseable { long readAtMostTo(Buffer, long); void close(); }
public interface RawSink extends AutoCloseable, Flushable { void write(Buffer, long); void flush(); void close(); }
```

No `inline fun <reified T>` found in any of `Buffer`, `Utf8Kt`, `CoreKt`, `RawSource`, `RawSink`.
`Buffer.get(long)` is a genuine Kotlin `operator fun get` (real indexed-access operator overload construct
category).

### Scaling-rule construct inventory

| Category | Present? | Evidence |
|---|---|---|
| generics | Weak | no generic method found on `Buffer`/`Utf8Kt`/`CoreKt`/`RawSource`/`RawSink` in this pass — kotlinx-io-core's headline API is largely monomorphic (`Buffer`, `String`, primitive types) |
| defaultArgs | Possible | `readLineStrict$default` synthetic bridge present on `Utf8Kt`, confirming a real default-argument overload exists |
| operator overload (not in the locked 9-item set, but worth noting) | Yes | `Buffer.get(long)` |
| sealed / data / enum / vararg / suspend / companion / valueClass | Not found in `Buffer`/`Utf8Kt`/`CoreKt`/`RawSource`/`RawSink` in this pass | `files/` sub-package (`Path`, `FileSystem`) was listed but not `javap`'d member-by-member — not exhaustively ruled out there, but the library's headline `Buffer`/`Source`/`Sink` surface itself is construct-thin |

**Implication:** kotlinx-io is the most construct-thin of the four — like Kotest, its honest assertion count
under the scaling rule likely sits near the floor (5) plus 1, not close to the hard cap of 10. This is not a
risk signal, just an honest sizing note for the plan.

### PREDICTION: FULL PASS (HIGH confidence, unmeasured derivation itself)

Same shape as Okio: no reified generics anywhere measured, a tiny number of underived siblings (only
`kotlinx-io-bytestring-jvm-0.9.2.jar`, itself never required by the headline-only call sites above), simple
monomorphic signatures already well inside proven-working Kettle territory.

## Cross-Library Collision Check (ROADMAP success criterion 5)

Per `131-ACCEPTANCE-TEMPLATE.md`'s own measured `## Scope Decision` table and `131-RESOLUTION-EVIDENCE.md`'s
`## Per-probe resolved manifest`, the real headline/sibling package roots for this phase's 4 candidates are:
`io.kotest.*` (Kotest + its `kotest-assertions-shared`/`kotest-common` siblings), `okio.*` (Okio, zero
siblings), `app.cash.sqldelight.*` (SQLDelight, zero siblings), `kotlinx.io.*` (kotlinx-io +
`kotlinx.io.bytestring` sibling, a DIFFERENT subpackage never reached by this phase's own headline-only call
sites). Phase 132's own locked candidates live under `io.ktor.*`, `io.mockk.*`,
`com.github.ajalt.{clikt,mordant}.*`, `io.arrow-kt.*` — zero shared package roots with this phase's 4. Among
this phase's own 4 candidates, zero shared package roots with each other either. No two libraries in this
round contribute a top-level name into the SAME package, so Dotty's `$package` facade-merge limit (the real
mechanism `AllLibrariesCollisionTest.kt` exists to catch — confirmed by reading that test's own KDoc) is not
expected to fire for this phase's 4 on their own. **This is a PREDICTION from measured package-root
inventories, not a run of the actual collision check** — Phase 134 (or this phase's own plan, if it chooses
to extend `AllLibrariesCollisionTest.kt`'s own pattern early) is where the real multi-jar-on-one-classpath
load actually proves it. The collision-check plan/test should assert: (1) deriving all 4 headline jars
separately succeeds, (2) loading all 4 derived jars plus Phase 132's own 4 on ONE shared classpath produces no
Dotty "Toplevel definition ... is defined in ... and also in ..." diagnostic, and (3) no two derived jars ship
an identical `.class`/`.tasty` entry path (mirroring `AllLibrariesCollisionTest`'s own two checks exactly).

## Scala Matrix Legs

Confirmed per `kettle-gradle-build-hygiene` and this phase's own instructions: `kettleScalaLtsVersion` =
`kettleScalaLatestVersion` = `3.9.0` today (single leg). The locked floor's "both Scala 3 matrix legs" wording
resolves to running the DEFAULT leg only, with NO `-PscalaTestVersion` flag — this is the standing convention
despite the floor's literal wording, exactly as 131-ACCEPTANCE-TEMPLATE.md section 3 itself already states
("Today ... a single leg, so the default leg only and no `-PscalaTestVersion` flag"). The plan should state
this explicitly rather than attempt a flag that does not change anything today.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Driving a jar through derivation + compile + JVM execution | A new harness/runner | `DerivedJarAssembler.assemble` + the existing `kettle-testkit` Gradle `test` task + `ConsumerJarOracle`/`ScalaOracle` | Already production-proven across every existing `*RealLibraryConsumerProofTest.kt`; no new mechanism needed per the locked harness pattern |
| Resolving these 4 libraries' Maven coordinates/classpaths | A fresh Gradle probe or manual dependency resolution | The 4 already-committed probe Configurations (`kotestAssertionsCoreProbe`, `okioProbe`, `sqldelightRuntimeProbe`, `kotlinxIoCoreProbe`) | Already measured end-to-end in `131-RESOLUTION-EVIDENCE.md`; re-probing is explicitly not required |
| Faking a SQL backend for the SQLDelight smoke test | A real SQLite/JDBC driver, the SQLDelight Gradle codegen plugin | A hand-written `SqlDriver`/`SqlCursor` stub (or the lower-risk `EnumColumnAdapter`/`QueryResult.Value` constructs) | Locked design decision, DSL-construction-only scope, mirrors v0.15's `exposed-core` precedent |

## Common Pitfalls

### Pitfall 1: Trusting the template's abstract-member count without re-checking the real interface

**What goes wrong:** Planning a `SqlDriver` stub against an assumed smaller member list than the real 8
(7 own-declared + inherited `Closeable.close()`), producing a stub that doesn't compile against the real
derived interface.
**Why it happens:** The locked template describes the design decision at a high level ("a hand-written
`SqlDriver` stub") without itemizing every abstract member.
**How to avoid:** Use this research's own measured member lists above (`SqlDriver`: 7 own + 1 inherited;
`SqlCursor`: 6; `Query<T>`: 3 overrides via `ExecutableQuery`+`Query`) when writing the stub.
**Warning signs:** `-Werror` scalac compile failure citing a missing override.

### Pitfall 2: Calling Kotest's reified no-arg `shouldBeInstanceOf<T>()`/`shouldBeTypeOf<T>()` by habit

**What goes wrong:** A Scala/Kotlin-idiom-familiar author reaches for the shorter no-arg spelling (the idiom
most Kotlin code actually uses), hitting a `REIFIED_TYPE_PARAMETER` skip that looks like a derivation defect
but is the exact, expected, permanent boundary.
**Why it happens:** The no-arg and `KClass`-taking overloads share the same bytecode-visible method name;
only the source (confirmed above) distinguishes them.
**How to avoid:** Always spell the smoke test's call as `shouldBeInstanceOf(someKClassValue)` /
`shouldBeTypeOf(someKClassValue)`, never the bare `<T>` form.
**Warning signs:** A `mapperUnsupported` entry naming `io.kotest.matchers.types.MatchersKt.shouldBeInstanceOf`
with construct `REIFIED_TYPE_PARAMETER` where the call site intended the KClass-taking overload.

### Pitfall 3: Selecting SQLDelight's headline jar by prefix instead of exact filename

**What goes wrong:** `runtime-jvm-2.4.1.jar` is a maximally generic filename (131's own note (b): "a
plausible collision with any other library's module that also happens to be named `runtime`"); a loose
`startsWith("runtime")` match risks picking up an unrelated artifact on a shared classpath in a future round.
**Why it happens:** Every other probe in this round has a library-name-prefixed filename; this one doesn't.
**How to avoid:** `files.singleOrNull { it.fileName.toString() == "runtime-jvm-2.4.1.jar" }`, exact match only,
exactly as every existing `*RealLibraryConsumerProofTest.kt` already does for ITS OWN headline jar.
**Warning signs:** none today (this round's own classpath has no other `runtime-*.jar`), but the hazard is
real for any future round that adds another `runtime`-named module to the same classpath.

## Validation Architecture

### Test Framework

| Property | Value |
|---|---|
| Framework | JUnit 5 (`org.junit.jupiter`), via Gradle's `kettle-testkit` module |
| Config file | `kettle-testkit/build.gradle.kts` (probes/system-properties already wired, no edit needed) |
| Quick run command (single library) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.KotestAssertionsCoreRealLibraryConsumerProofTest'` (swap the class name per library) |
| Full suite command | `./gradlew :kettle-testkit:test` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| COMMUNITY2-03 | `kotest-assertions-core-jvm` derives, non-reified matcher call sites unskipped, reified no-arg forms confirmed refused | smoke (real derive+compile+JVM execute) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.KotestAssertionsCoreRealLibraryConsumerProofTest'` | ❌ Wave 0 — new file |
| COMMUNITY2-05 | `okio-jvm` derives, `Buffer`/`ByteString` construction + read/write call sites unskipped | smoke | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.OkioRealLibraryConsumerProofTest'` | ❌ Wave 0 — new file |
| COMMUNITY2-07 | `runtime-jvm` (SQLDelight) derives, DSL-construction-only call sites unskipped or honestly disclosed PARTIAL | smoke | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.SqldelightRuntimeRealLibraryConsumerProofTest'` | ❌ Wave 0 — new file |
| COMMUNITY2-09 | `kotlinx-io-core-jvm` derives, `Buffer`/`Utf8Kt` read/write call sites unskipped | smoke | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.KotlinxIoCoreRealLibraryConsumerProofTest'` | ❌ Wave 0 — new file |
| (cross-cutting) collision check | all 4 derived jars load together on one classpath without a Dotty package-merge collision | integration | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.*Wave2CollisionTest'` (exact class name is the plan's own choice; may defer to Phase 134's own all-libraries check if that is the locked destination for the full cross-wave collision proof — confirm against Phase 134's own scope before duplicating `AllLibrariesCollisionTest`'s pattern) | ❌ Wave 0 — new file, or deferred to Phase 134, plan's own choice |

Exact class names above follow this phase's own locked naming convention
(`<Lib>RealLibraryConsumerProofTest`, PascalCase library name matching the probe's own name without the
"Probe" suffix) — the plan may choose slightly different exact names as long as they stay within that
convention and the Glob-before-create step is followed.

### Sampling Rate

- **Per task commit:** the single-library quick-run command above for whichever library that task's work
  touches.
- **Per wave merge:** `./gradlew :kettle-testkit:test` (full suite — this module's full suite, not the whole
  monorepo build, given the standing instruction never to run `./gradlew build` broadly).
- **Phase gate:** full `:kettle-testkit:test` green (or every red case an explicitly disclosed, taxonomy-classified
  PARTIAL/BLOCKED, never an unexplained red) before `/gsd:verify-work`.

### Wave 0 Gaps

- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotestAssertionsCoreRealLibraryConsumerProofTest.kt` — covers COMMUNITY2-03
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkioRealLibraryConsumerProofTest.kt` — covers COMMUNITY2-05
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/SqldelightRuntimeRealLibraryConsumerProofTest.kt` — covers COMMUNITY2-07
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxIoCoreRealLibraryConsumerProofTest.kt` — covers COMMUNITY2-09
- [ ] Any Scala `.scala` consumer-fixture files these 4 tests need (mirroring `consumerFixtures/exposed-core-*/`
  style, if the plan follows that structural precedent rather than an inline Scala string)
- Framework install: none — JUnit 5 + the existing `kettle-testkit` Gradle wiring already covers this; no new
  framework dependency needed.

## Sources

### Primary (HIGH confidence)

- Real `javap -p` output against the actual cached jars for all 4 libraries (paths cited inline above),
  executed in this research session.
- `kettle-testkit/build.gradle.kts` lines 927-935, 1058-1074, 1140-1153, 1205-1217, 1320-1333 — read directly,
  confirming every probe/system-property claim in the orchestrator's own prompt.
- `.planning/phases/131-foundation-candidate-lock-harness/131-ACCEPTANCE-TEMPLATE.md` — read in full.
- `.planning/phases/131-foundation-candidate-lock-harness/131-RESOLUTION-EVIDENCE.md` — read in full.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt`,
  `AtomicfuRealLibraryConsumerProofTest.kt`, `ExposedCoreRealLibraryConsumerProofTest.kt`,
  `AllLibrariesCollisionTest.kt` — read in full as harness/collision-check pattern precedent.
- `kettle-testkit/src/test/resources/consumerFixtures/exposed-core-table-column-metadata/{TableProbe.scala,setup.properties}`
  — read as the DSL-construction-only fixture-shape precedent.
- `.planning/REQUIREMENTS.md` lines 45-59, 244-250 — read for exact requirement wording and phase mapping.
- `docs/FEATURE_PARITY.md` — section headers read (`## Unsupported, deferred, and out-of-scope constructs`,
  `## Known gaps and limitations found along the way`) to confirm where the closing plan's disclosures belong.

### Secondary (MEDIUM-HIGH confidence)

- `raw.githubusercontent.com/kotest/kotest/v6.2.6/kotest-assertions/kotest-assertions-core/src/commonMain/kotlin/io/kotest/matchers/types/matchers.kt`
  — official Kotest source at the exact pinned tag, fetched via WebFetch, used to resolve which
  `shouldBeInstanceOf`/`shouldBeTypeOf` overloads are `inline fun <reified T>` (bytecode alone cannot prove
  this per the measurement-first discipline).

### Tertiary (LOW confidence — none)

No unverified WebSearch-only claims appear in this document; every factual claim above traces to a real
`javap -p` run, a real file read, or the one official-source fetch cited above.

## Metadata

**Confidence breakdown:**
- Standard stack / candidate list: HIGH — reused verbatim from the locked, already-measured
  `131-ACCEPTANCE-TEMPLATE.md`/`131-RESOLUTION-EVIDENCE.md`.
- API-surface measurement (signatures, reification, construct categories): HIGH — real `javap -p` against the
  real cached jars, plus one official-source cross-check for the one claim bytecode cannot resolve alone.
- Derivation-success predictions (FULL PASS/PARTIAL/BLOCKED per library): MEDIUM — explicitly unmeasured
  predictions per this phase's own scope; the executor measures them for real.
- SQLDelight's interface-implementation-direction risk: MEDIUM — grounded in a real, verified absence
  (`grep` across every existing fixture found zero precedent), but the actual pass/fail outcome of attempting
  it is unmeasured.

**Research date:** 2026-11-08
**Valid until:** 30 days (stable, pinned-version libraries; re-check Maven Central `<release>` metadata per
131-ACCEPTANCE-TEMPLATE.md note (c) if this phase's plans are written materially later than this date).
