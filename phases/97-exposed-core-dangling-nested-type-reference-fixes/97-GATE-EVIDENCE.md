# Phase 97 gate evidence

## Scala matrix leg

`grep -E "kettleScala(Lts|Latest)Version" gradle.properties` -> `kettleScalaLtsVersion=3.9.0`,
`kettleScalaLatestVersion=3.9.0` -- identical, single leg only. No `-PscalaTestVersion` override was run.

## Gate command, base hash, HEAD hash

```
rm -rf ~/.kettle/consumer-cache
./gradlew :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test \
  :kettle-compiler-plugin:test :kettle-testkit:test :kettle-coroutines-runtime:test :kettle-gradle-plugin:test \
  --rerun-tasks --continue --console=plain
```

- **Pre-phase base:** `cb061a2b1af179e2272b8ee108fe85609ec210ff` (per `97-01-SUMMARY.md`'s own recorded
  "Pre-phase base hash").
- **HEAD at gate time:** `a74b5f5e` (this plan's Task 2 docs commit; `d306ae25` -- 97-04's closing commit --
  was already in the tree when the gate launched).
- `:kettle-gradle-plugin:test` is included beyond the minimum, because a mapper change reaches every jar the
  plugin derives. `:kettle-runtime:compileTestScala` is a standing, pre-existing compile failure (unrelated to
  this phase; reproduced byte-for-byte on the pre-phase base by every prior phase's own gate since Phase 93)
  and is left out of this gate's module list, per the plan.

Decided only from `grep -n '^BUILD' LOG`, never the job's own exit code: `BUILD FAILED in 50m 52s`.

**Note on evidence recovery:** a targeted `:kettle-testkit:test --tests '*Http4kConsumerProofTest...*' --rerun
--info` diagnostic rerun (run directly against this working tree while investigating the Http4k failure
below) overwrote `kettle-testkit/build/test-results/test/` with only that one test class's result, destroying
the full module's fresh-gate evidence. Recovered by re-running the FULL `:kettle-testkit:test` module fresh
(`rm -rf ~/.kettle/consumer-cache`, `--rerun-tasks --continue`) before writing this file; the restored run
reproduced the exact same counts as the original full-gate pass through this module (348 tests, 1 failure, 1
skip) and the exact same single failing test, so the restored XML is used below as this module's gate
evidence. No other module's results were touched by any targeted rerun in this working tree.

## Per-module counts table

| Module | Tests | Failures | Errors | Skipped | XML timestamp range |
|---|---|---|---|---|---|
| kettle-metadata-frontend | 134 | 0 | 0 | 0 | 2026-10-22T19:41:13Z - 19:41:14Z |
| kettle-mapper | 404 | 0 | 0 | 0 | 2026-10-22T19:41:19Z - 19:41:21Z |
| kettle-tasty-emitter | 746 | 0 | 0 | 0 | 2026-10-22T19:41:48Z - 19:44:29Z |
| kettle-consumer | 40 | 0 | 0 | 0 | 2026-10-22T19:41:23Z - 19:41:44Z |
| kettle-compiler-plugin | 661 | 1 | 0 | 0 | 2026-10-22T19:42:00Z - 19:56:44Z |
| kettle-testkit | 348 | 1 | 0 | 1 | 2026-10-22T20:47:26Z - 20:51:39Z (restored run; see note above) |
| kettle-coroutines-runtime | 15 | 0 | 0 | 0 | 2026-10-22T19:41:58Z - 19:42:07Z |
| kettle-gradle-plugin | 84 | 3 | 0 | 3 | 2026-10-22T19:41:23Z - 20:30:04Z |
| **Total** | **2432** | **5** | **0** | **4** | |

`kettle-testkit`'s 1 skip is `ContextReuseCanaryTest`, pre-existing (the same standing skip `95-/96-GATE-EVIDENCE.md` already recorded).

## SC1 -- `object Users extends Table("users")`, zero dangling `UuidVersion` reference

`ExposedCoreRealLibraryConsumerProofTest > a Scala object extending the real Table compiles and resolves
tableName, Column name and VarCharColumnType colLength` -- PASSED (restored fresh-module-gate XML timestamp
`2026-10-22T20:49:28.761Z`, part of the 5/5 PASSED class run).

Printed value, quoted from the test's own `println`:
```
EXPOSED-CORE-E2E-1: users|id|50
```
`assertEquals("users|id|50", value)` -- `Table.tableName`/`Column.name`/`VarCharColumnType.colLength` all read
real values from the real, unmodified `exposed-core:1.6.0` jar, compiling under `-Werror`.

## SC2 -- `eq`/`+` DSL calls on the `Table` subclass execute correctly on a real JVM

`ExposedCoreRealLibraryConsumerProofTest > the real plus operator overload builds a PlusOp on the Table
subclass` -- PASSED. Printed value:
```
EXPOSED-CORE-E2E-3: PlusOp|true
```
`assertEquals("PlusOp|true", value)` -- the `+` DSL call's runtime class and `CustomOperator.expr1` identity
both confirmed on a real JVM.

## SC3 -- `Op<Boolean>` upcast to `ComparisonOp`, zero dangling `OpBoolean` reference

`ExposedCoreRealLibraryConsumerProofTest > the real top-level eq builds an EqOp and upcasting to ComparisonOp
compiles` -- PASSED. Printed value:
```
EXPOSED-CORE-E2E-2: EqOp|true|5
```
`assertEquals("EqOp|true|5", value)` -- `eq`'s runtime class, the `ComparisonOp.expr1` identity, and
`QueryParameter.value` all read correctly after the real upcast, compiling clean under `-Werror` with zero
dangling reference to `Op`'s nested `OpBoolean`.

(2026-10-22 premise correction, re-stated here to match `ROADMAP.md`'s own dated correction below: `OpBoolean`
has zero type parameters in both Kotlin metadata and real bytecode. The actual mechanism closing this gap is
a visibility-based silent exclusion from mapping candidacy (`Op.OpBoolean` is a Kotlin-`internal` nested
interface, JVM-public bytecode) -- not a type-parameter TASTY encoding bug. dotc's own
`"refers to OpBoolean/T"` error fragment is its own unpickler-failure rendering, not evidence of an applied
type reference.)

## SC4 -- shared mechanism or two independent fixes? Research's own measured answer

`97-RESEARCH.md`'s "Shared mechanism or two independent fixes? -- Explicit, measured answer" section:
**two independent fixes**, not one shared mechanism:

| | UuidVersion (EXPOSED-01) | OpBoolean (EXPOSED-02) |
|---|---|---|
| Is the nested declaration itself refused? | YES -- `NESTED_CLASS`, with a diagnostic | NO -- never reaches the refusal pass at all; silently excluded by a visibility filter |
| Why is the reference to it still emitted? | A DIFFERENT declaration (`Table.autoGenerate`'s parameter type) passes the generic dotted-reference representability check | `ComparisonOp`'s OWN superinterface-reference mapping passes the SAME generic check -- but the type it references was never attempted at all, let alone refused |
| `UuidVersion`/`OpBoolean`'s own kind | `ENUM_CLASS` (JVM enum) | `INTERFACE` (plain trait, zero members) |
| Fix location | threaded into `refuseAndAbortIfUnrepresentable` via a new `refusedNestedTypeNames` registry | `KotlinToScala3Mapper.kt`'s `nestedDecls` visibility filter |

`97-RESEARCH.md` (`.planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-RESEARCH.md`,
"Shared mechanism or two independent fixes?" section, lines 247-269) is the primary source for this table;
quoted verbatim in substance, not paraphrased past recognition.

## SC5 -- both call shapes together in one compile unit, zero interaction regression; single Scala leg

`ExposedCoreRealLibraryConsumerProofTest`'s full class run (restored fresh-module-gate, XML timestamp
`2026-10-22T20:49:28.761Z`): **5/5 PASSED** -- `TableProbe`, `EqProbe`, `PlusProbe`, `ReceiverProbe`, and the
"the real jar derives and none of the DSL smoke call sites is skipped or refused" tripwire all pass together
in the SAME compile unit, confirming zero interaction regression between Fix 1 (refusal-propagation registry)
and Fix 2 (internal nested CLASS/INTERFACE admission):
```
EXPOSED-CORE-E2E-1: users|id|50
EXPOSED-CORE-E2E-2: EqOp|true|5
EXPOSED-CORE-E2E-3: PlusOp|true
EXPOSED-CORE-E2E-4: users.id
```

(2026-10-22 premise correction, re-stated here to match `ROADMAP.md`'s own dated correction below: single
Scala leg only -- `kettleScalaLtsVersion` and `kettleScalaLatestVersion` are both `3.9.0` (confirmed above).
No `-PscalaTestVersion` override was run or needed.)

## Real-library generality

Every other real-library proof suite in the gate, from this gate's own restored fresh `kettle-testkit` run:

| Suite | Tests | Failures |
|---|---|---|
| Http4kConsumerProofTest | 14 | **1 (REGRESSION, see below)** |
| ArrowConsumerProofTest | 22 | 0 |
| KotlinxCollectionsImmutableRealLibraryConsumerProofTest | 5 | 0 |
| KoinCoreRealLibraryConsumerProofTest | 5 | 0 |
| KtorClientCoreRealLibraryConsumerProofTest | 2 | 0 |
| OkHttpConsumerProofTest | 4 | 0 |
| RequestBodyConsumerProofTest | 6 | 0 |
| ExposedCoreRealLibraryConsumerProofTest | 5 | 0 |
| KotlinxHtmlRealLibraryConsumerProofTest | 7 | 0 |
| KotlinLoggingRealLibraryConsumerProofTest | 4 | 0 |
| KotlinxDatetimeConsumerProofTest | 9 | 0 |
| AtomicfuRealLibraryConsumerProofTest | 2 | 0 |
| MoshiKotlinRealLibraryConsumerProofTest | 4 | 0 |
| JacksonModuleKotlinRealLibraryConsumerProofTest | 3 | 0 |
| CoroutinesDatetimeCollisionTest | 1 | 0 |
| AllLibrariesCollisionTest | 1 | 0 |
| JsonReflectiveLibrariesCollisionTest | 1 | 0 |
| KotlinxSerializationJsonRealLibraryConsumerProofTest | 11 | 0 |

Every suite stays green EXCEPT `Http4kConsumerProofTest`, which regresses -- see "Regression findings" below.
Fix 1/Fix 2 touch a shared representability-gate function used by every derivation (not only exposed-core's
own call sites), and http4k-core's own `ParamMeta`/sealed-hierarchy shape is exactly the kind of nested-type
construct that gate touches, so this is the expected generality surface to have caught a real regression in.

## Regression findings -- NOT pre-existing, confirmed via base worktree

Per the plan's own scope guard ("Any `*/src/main/*` or `*/src/test/*` file. If the gate shows a real
regression, STOP and report; do not fix production code or edit a test here"), both findings below are
reported, NOT fixed, in this plan.

### Regression 1: `SealedHierarchyAcceptanceTest` -- a Kotlin-`private` nested data class is now wrongly
admitted as a sealed child, silencing the refuse-to-seal diagnostic

**Test:** `kettle-compiler-plugin`'s `SealedHierarchyAcceptanceTest > a hierarchy with a nested subclass is
emitted OPEN with a diagnostic, never falsely sealed`.

**HEAD result:** FAILED -- `org.opentest4j.AssertionFailedError: expected a refuse-to-seal diagnostic naming
Leaf and mentioning exhaustiveness, got: [] ==> expected: <true> but was: <false>` (fresh-gate XML,
`kettle-compiler-plugin/build/test-results/test/TEST-dev.kettle.plugin.SealedHierarchyAcceptanceTest.xml`,
timestamp range `2026-10-22T19:42:00Z`-`19:56:44Z`).

**Base result (`cb061a2b1af179e2272b8ee108fe85609ec210ff`, disposable detached worktree, `--rerun`):**
PASSED -- `SealedHierarchyAcceptanceTest > a hierarchy with a nested subclass is emitted OPEN with a
diagnostic, never falsely sealed(Path) PASSED`, `BUILD SUCCESSFUL in 53s`. **Does NOT reproduce on base --
confirmed regression**, introduced by this phase's own `KotlinToScala3Mapper.kt` change.

**Root cause, measured against the test fixture and the diff:** the fixture
(`SealedHierarchyAcceptanceTest.kt:105-116`) declares
```kotlin
sealed class Tree {
    private data class Leaf(val value: Int) : Tree()
}
```
`Leaf` is Kotlin-`private` (a real JVM-`private` nested class -- unlike `internal`, a Kotlin member-`private`
class compiles to a genuinely JVM-`private` nested classfile, inaccessible outside its host even via
reflection). Fix 2's widened `nestedDecls` filter in `KotlinToScala3Mapper.kt` (diff against the pre-phase
base, `mapTopLevelClass`'s `CLASS, INTERFACE ->` branch) reads:
```kotlin
.filter {
    it.visibility == KVisibility.PUBLIC ||
        it.kind == KDeclKind.CLASS ||
        it.kind == KDeclKind.INTERFACE
}
```
This is a boolean-precedence bug: the intended rule (per `97-RESEARCH.md`'s own proposed shape and
`97-02-SUMMARY.md`'s "Next Phase Readiness" note) was to admit a nested `CLASS`/`INTERFACE` regardless of
visibility ONLY between `PUBLIC` and `INTERNAL` (excluding `PRIVATE`/`PROTECTED`, which the research itself
named as the visibilities that must stay excluded). The shipped filter instead ORs `it.kind == KDeclKind.CLASS
|| it.kind == KDeclKind.INTERFACE` unconditionally, independent of visibility -- so a `PRIVATE` (and
presumably `PROTECTED`) nested class/interface is now ALSO admitted, not only `INTERNAL`. `Leaf` is now
admitted into `nestedClasses`, which makes `childIsEmittable(Leaf)` return `true` (its bare name is now in
`nestedSimpleNames`), so `SealedHierarchySynthesis.unrepresentableReason` finds no non-emittable child and
returns `null` -- the refuse-to-seal diagnostic this test pins never fires, and `Tree` is (incorrectly) emitted
as a genuinely sealed type whose `@Child` points at a type that IS now attempted -- but `Leaf` itself is
`private`, so whether it round-trips correctly for a real Scala consumer at all is itself unmeasured by this
gate (the test's own second assertion, that a non-exhaustive match demands a default case, also now fails
silently since the hierarchy is no longer treated as open).

**Likely correct fix (NOT applied here, out of this plan's scope):** narrow the filter to
`it.visibility == KVisibility.PUBLIC || (it.visibility == KVisibility.INTERNAL && (it.kind == KDeclKind.CLASS
|| it.kind == KDeclKind.INTERFACE))`, matching `97-02-SUMMARY.md`'s own stated intent ("exclude only
PRIVATE/PROTECTED visibility for CLASS/INTERFACE kind nested declarations, or equivalently admit INTERNAL
alongside PUBLIC").

### Regression 2: `Http4kConsumerProofTest` -- real http4k-core `ParamMeta` sealed data-object children now
wrongly refused as `NESTED_CLASS`

**Test:** `kettle-testkit`'s `Http4kConsumerProofTest > the real http4k-core jar's sealed data object
hierarchies survive mapping`.

**HEAD result:** FAILED -- `org.opentest4j.AssertionFailedError: the http4k data-object sealed hierarchies
(BodyMode/ParamMeta/ServerConfig) must survive mapping intact -- no NESTED_CLASS/SEALED_HIERARCHY_NOT_EMITTABLE
refusal may name them. Offending entries: [object org.http4k.lens.ParamMeta.StringParam: a Kotlin object
nested in a class body is not representable; ...]` naming all 7 of `ParamMeta`'s own sealed-child singletons
(`StringParam`, `ObjectParam`, `BooleanParam`, `IntegerParam`, `FileParam`, `NumberParam`, `NullParam`) (fresh
restored-gate XML, `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.Http4kConsumerProofTest.xml`,
timestamp `2026-10-22T20:47:26Z`-`20:51:39Z`).

**Base result (`cb061a2b1af179e2272b8ee108fe85609ec210ff`, disposable detached worktree, `--rerun`):** PASSED
-- `Http4kConsumerProofTest > the real http4k-core jar's sealed data object hierarchies survive mapping(Path)
PASSED`, `BUILD SUCCESSFUL in 52s`. **Does NOT reproduce on base -- confirmed regression**, introduced by this
phase's own `KotlinToScala3Mapper.kt` change.

**Root cause: NOT fully isolated in this plan.** The structural `NESTED_CLASS` refusal loop that names these 7
objects (`emittableNested.filter { it.kind == KDeclKind.OBJECT || it.kind == KDeclKind.ENUM_CLASS
}.filterNot { it in nestedSealedChildObjects }.forEach { bad -> refuse(...) }`) and the pre-existing
`nestedSealedChildObjects` sealed-child exemption it consults are both BYTE-IDENTICAL to the pre-phase base
(confirmed via `git diff cb061a2b..HEAD -- kettle-mapper/.../KotlinToScala3Mapper.kt`, which shows no edit to
either). `javap -p` against the real `http4k-core:6.58.0.0` jar's `ParamMeta$*.class` entries confirms all 7
singleton classfiles are `public final class`, and `ParamMeta`'s own two non-singleton sealed children
(`ArrayParam`, `EnumParam`, both genuine Kotlin classes rather than objects) are also JVM-public and are NOT
named in the failure's own "Offending entries" list, ruling out an exception thrown while mapping them as the
direct cause of this specific symptom. The only `KotlinToScala3Mapper.kt` edit in this phase's diff that could
plausibly reach `ParamMeta`'s own `mapTopLevelClass` call is the same widened `nestedDecls` filter implicated
in Regression 1 above (now admitting a `PRIVATE`/`PROTECTED` nested `CLASS`/`INTERFACE` unconditionally) --
but the exact causal chain from that filter change to these 7 `OBJECT`-kind refusals was not traced to a
specific line in the time this plan allotted to attribution (as opposed to fixing). Recorded here as a
confirmed, reproducible regression needing its own root-cause pass, not a guessed one.

**STOP: do not fix.** Per the plan's own scope guard, no `*/src/main/*` or `*/src/test/*` file is edited in
this plan. Both regressions are reported to the orchestrator for a dedicated fix plan.

## Failure attribution

| Test | Reproduces on `cb061a2b`? | Classification |
|---|---|---|
| `SealedHierarchyAcceptanceTest > a hierarchy with a nested subclass is emitted OPEN with a diagnostic, never falsely sealed` | **NO** -- PASSED on base, FAILED on HEAD, confirmed via disposable detached worktree | **REGRESSION** (see "Regression findings" above) |
| `Http4kConsumerProofTest > the real http4k-core jar's sealed data object hierarchies survive mapping` | **NO** -- PASSED on base, FAILED on HEAD, confirmed via disposable detached worktree | **REGRESSION** (see "Regression findings" above) |
| `KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements` (`java.lang.IllegalArgumentException: Required value was null.`) | YES -- byte-for-byte identical exception text and location, reproduced via the fresh detached base worktree | Pre-existing (standing baseline cluster, named in `93-/94-/95-/96-GATE-EVIDENCE.md`) |
| `MillPluginArrowValidationTest > ... compiles and executes on a real JVM` (sha256 `2226de46...` expected vs `ccb14ff8...` was) | YES -- byte-for-byte identical sha256 pair, same base worktree | Pre-existing (standing baseline cluster) |
| `SbtPluginArrowValidationTest > ... compiles and executes on a real JVM` (same sha256 pair) | YES -- byte-for-byte identical sha256 pair, same base worktree | Pre-existing (standing baseline cluster) |

Worktree removed after use (`git worktree remove --force <scratch>/p97-base`); `git worktree list` confirmed
clean (only the main working tree remains).

## Known residuals (from 97-RESEARCH.md's Scope Decisions)

- `ForUpdateOption`'s sealed hierarchy with unemittable nested children (`vendors/ForUpdateOption.kt`) -- a
  different "nested type inside a class body" shape, unrelated to either `Table`/`UuidVersion` or
  `Op`/`OpBoolean`. Not touched by this phase.
- The delegated-property DSL (`var name by Users.name`, requiring `exposed-dao`/a live transaction) -- an
  explicit, locked-scope exclusion recorded in Phase 90's own evidence file. Still out of scope.
- The other `NESTED_CLASS`-refused `OBJECT`/`ENUM_CLASS` declarations on `Table`/`Op`/vendors (`TableEngine`,
  `Dual`, `CharsetOption`, `TRUE`, `FALSE`, `MySQL`, `MariaDB`, `PostgreSQL`, `Oracle`, `H2MajorVersion`,
  `H2CompatibilityMode`) that have no OTHER live carrier within this phase's own smoke-tested surface. Fix 1
  is general but found no second carrier to prove itself against here.

## PHASE97-GATE

PHASE97-GATE: FAIL (two confirmed regressions, NOT pre-existing, in `kettle-mapper`'s
`KotlinToScala3Mapper.kt` -- `SealedHierarchyAcceptanceTest`'s Kotlin-`private` nested-class refuse-to-seal
diagnostic is now silently suppressed, and real http4k-core's `ParamMeta` sealed data-object children are now
wrongly refused as `NESTED_CLASS`; both reproduce only on HEAD, confirmed absent on the pre-phase base
`cb061a2b` via disposable detached worktree reruns. SC1/SC2/SC3/SC5 (the exact literal EXPOSED-01/EXPOSED-02
call shapes named by ROADMAP.md) are independently re-confirmed GREEN against the real, unmodified
`exposed-core:1.6.0` jar, with zero dangling `UuidVersion`/`OpBoolean` reference and zero interaction
regression between Fix 1 and Fix 2 on THAT library; SC4's "two independent fixes" research answer is
re-confirmed. The remaining three gate failures
(`KettleKmpGroundTruthDualTargetTest`/`MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest`)
reproduce byte-for-byte on the pre-phase base, confirmed pre-existing. Per the plan's own scope guard, neither
regression is fixed in this plan -- both are reported for a dedicated fix plan before EXPOSED-01/EXPOSED-02
can be ticked.
