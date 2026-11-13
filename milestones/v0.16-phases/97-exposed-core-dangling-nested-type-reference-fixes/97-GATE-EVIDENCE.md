# Phase 97 gate evidence

**This file supersedes the prior `PHASE97-GATE: FAIL` record (written by 97-05 at `a74b5f5e`).** That record's
two confirmed regressions are both now resolved: `SealedHierarchyAcceptanceTest` by 97-06's `nestedDecls`
visibility-filter precedence fix (`57ce2c64`); `Http4kConsumerProofTest` by this plan's correction of the
test's own false `ParamMeta`-sealed-hierarchy premise (`80ad19da`) -- NOT a mapper regression at all (see
97-06-SUMMARY.md's forensic trace and this plan's own test-file comment for the full root-cause chain).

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

- **Pre-phase base:** `cb061a2b1af179e2272b8ee108fe85609ec210ff` (same base hash 97-01/97-05 recorded).
- **HEAD at gate time:** `80ad19da` (this plan's Task 1 commit, correcting `Http4kConsumerProofTest`'s false
  `ParamMeta` premise; `57ce2c64` -- 97-06's filter-precedence fix -- was already in the tree).
- `:kettle-gradle-plugin:test` is included beyond the minimum, because a mapper change reaches every jar the
  plugin derives. `:kettle-runtime:compileTestScala` is a standing, pre-existing compile failure (unrelated to
  this phase; reproduced byte-for-byte on the pre-phase base by every prior phase's own gate since Phase 93)
  and is left out of this gate's module list, per the plan.

Decided only from `grep -n '^BUILD' LOG`, never the job's own exit code: `BUILD FAILED in 49m 23s` (the 3
standing pre-existing baseline failures below are the only cause; see "PHASE97-GATE" verdict).

No evidence-destroying targeted reruns occurred in this run -- the full module list ran once, start to finish,
with no intermediate `--tests`-scoped rerun against this working tree.

## Per-module counts table

(Counts summed directly from each module's `build/test-results/test/*.xml`, immediately after the gate run,
before any other Gradle invocation touched those directories.)

| Module | Tests | Failures | Errors | Skipped |
|---|---|---|---|---|
| kettle-metadata-frontend | 134 | 0 | 0 | 0 |
| kettle-mapper | 404 | 0 | 0 | 0 |
| kettle-tasty-emitter | 746 | 0 | 0 | 0 |
| kettle-consumer | 40 | 0 | 0 | 0 |
| kettle-compiler-plugin | 661 | 0 | 0 | 0 |
| kettle-testkit | 348 | 0 | 0 | 1 |
| kettle-coroutines-runtime | 15 | 0 | 0 | 0 |
| kettle-gradle-plugin | 84 | 3 | 0 | 3 |
| **Total** | **2432** | **3** | **0** | **4** |

Total test count (2432) matches 97-05's own fresh-gate total exactly. `kettle-testkit`'s 1 skip is
`ContextReuseCanaryTest`, pre-existing (the same standing skip `95-/96-/97-05-GATE-EVIDENCE.md` already
recorded). The 3 failures and 3 skips are entirely within `kettle-gradle-plugin`, all 3 the standing
pre-existing baseline cluster (see "Failure attribution" below) -- `SealedHierarchyAcceptanceTest`
(`kettle-compiler-plugin`) and `Http4kConsumerProofTest` (`kettle-testkit`) are both now **0 failures**, a
genuine improvement over 97-05's 1-failure-each record for both.

## SC1 -- `object Users extends Table("users")`, zero dangling `UuidVersion` reference

`ExposedCoreRealLibraryConsumerProofTest > a Scala object extending the real Table compiles and resolves
tableName, Column name and VarCharColumnType colLength` -- PASSED. Printed value:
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

(2026-10-22 premise correction, carried forward unchanged from 97-05's own record, matching `ROADMAP.md`'s
dated correction: `OpBoolean` has zero type parameters in both Kotlin metadata and real bytecode. The actual
mechanism closing this gap is a visibility-based silent exclusion from mapping candidacy (`Op.OpBoolean` is a
Kotlin-`internal` nested interface, JVM-public bytecode) -- not a type-parameter TASTY encoding bug. dotc's
own `"refers to OpBoolean/T"` error fragment is its own unpickler-failure rendering, not evidence of an
applied type reference.)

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

`ExposedCoreRealLibraryConsumerProofTest`'s full class run: **5/5 PASSED** -- `TableProbe`, `EqProbe`,
`PlusProbe`, `ReceiverProbe`, and the "the real jar derives and none of the DSL smoke call sites is skipped or
refused" tripwire all pass together in the SAME compile unit, confirming zero interaction regression between
Fix 1 (refusal-propagation registry) and Fix 2 (internal nested CLASS/INTERFACE admission):
```
EXPOSED-CORE-E2E-1: users|id|50
EXPOSED-CORE-E2E-2: EqOp|true|5
EXPOSED-CORE-E2E-3: PlusOp|true
EXPOSED-CORE-E2E-4: users.id
```

(2026-10-22 premise correction, carried forward unchanged from 97-05's own record, matching `ROADMAP.md`'s
dated correction: single Scala leg only -- `kettleScalaLtsVersion` and `kettleScalaLatestVersion` are both
`3.9.0` (confirmed above). No `-PscalaTestVersion` override was run or needed.)

## Real-library generality

Every other real-library proof suite in the gate, from this fresh `kettle-testkit` run -- **every single one
is 100% green, including `Http4kConsumerProofTest`, which is now fixed:**

| Suite | Tests | Failures |
|---|---|---|
| Http4kConsumerProofTest | 14 | 0 (regression from 97-05's gate is now RESOLVED -- see "Forensic correction" below) |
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

Fix 1/Fix 2 touch a shared representability-gate function used by every derivation (not only exposed-core's
own call sites); this real-library generality sweep catching, then clearing, a regression in an unrelated
library's own proof test is the expected surface for that shared function's blast radius.

## Forensic correction -- the two regressions 97-05's gate found

### Regression 1 (`SealedHierarchyAcceptanceTest`) -- FIXED by 97-06

97-05's gate found a genuine mapper regression: 97-03's widened `nestedDecls` visibility filter in
`KotlinToScala3Mapper.kt` admitted a Kotlin-`private` nested `CLASS`/`INTERFACE` unconditionally (a
boolean-precedence bug), silencing the refuse-to-seal diagnostic `SealedHierarchyAcceptanceTest` pins. 97-06
(`57ce2c64`) corrected the filter to `it.visibility == KVisibility.PUBLIC || (it.visibility ==
KVisibility.INTERNAL && (it.kind == KDeclKind.CLASS || it.kind == KDeclKind.INTERFACE))`. This gate confirms
`SealedHierarchyAcceptanceTest` is now **8/8 green** (part of `kettle-compiler-plugin`'s 661/661, 0 failures).

### Regression 2 (`Http4kConsumerProofTest`) -- NOT a mapper regression; the test's own premise was wrong

97-05's gate misattributed this failure to the same root cause as Regression 1. 97-06's own investigation
(documented in full in `97-06-SUMMARY.md`) traced the real cause precisely, and this plan corrected it:

1. **The `nestedDecls` filter cannot be the cause, mechanically.** For `OBJECT`-kind nested declarations
   (what `ParamMeta.StringParam` etc. are), the admission condition is `it.visibility == KVisibility.PUBLIC`
   in ALL THREE historical versions of the filter (pre-phase base, 97-03's buggy version, 97-06's corrected
   version) -- `javap -p` against the real `http4k-core:6.58.0.0` jar confirms all 7 `ParamMeta$*` singleton
   classfiles are `public final class`, so every version of the filter admits them identically. The filter
   change cannot explain a pass-at-base/fail-at-HEAD difference for these declarations.
2. **`org.http4k.lens.ParamMeta` is an ordinary Kotlin `open class`, NOT `sealed class`.** Confirmed via
   `javap` against the real jar (`public class`, public constructor) and by reading the real
   `http4k-core:6.58.0.0-sources.jar`'s `ParamMeta.kt` directly: `open class ParamMeta(val description:
   String) { data object StringParam : ParamMeta("string"); ... }`. Its nested `data object` children are
   therefore correctly subject to the mapper's long-standing, intentional "an object nested in a class body
   is not representable" `NESTED_CLASS` refusal -- exactly as they always have been, pre-phase and
   post-phase alike. (For contrast: `BodyMode`, also named in the test's "must survive" list, genuinely IS
   `sealed class BodyMode` -- its `data object Memory`/`Stream` children are correctly NOT refused, and were
   never in the failure's "Offending entries" list at any point in this phase.)
3. **`org.http4k.server.ServerConfig` DOES exist in `http4k-core:6.58.0.0`** -- correcting 97-06-SUMMARY's
   own claim that it doesn't. Confirmed via `javap`: it is a Kotlin interface with a nested `StopMode`
   interface and children `Graceful`/`Immediate`/`UnsupportedStopMode`. This generates zero offending entries
   either way, so leaving it in the test's name list (as this plan did) is harmless and correct; it was never
   the source of the regression.
4. **Why did the test ever pass at the pre-phase base, if `StringParam` was always refused there too?**
   Because of an unrelated, already-landed, in-scope-excluded change: commit `83e2d647` ("fix(97-03): refuse
   declarations referencing an already-refused nested type") changed the `NESTED_CLASS` refusal's own
   `declarationName` from a bare name (`"StringParam"`) to an outer-qualified one
   (`"org.http4k.lens.ParamMeta.StringParam"`). The test's own assertion filters by
   `feature.declarationName.startsWith("org.http4k.lens.ParamMeta")`. At the pre-phase base, the SAME refusal
   fired for the SAME reason, but its bare `declarationName` never matched that prefix check, so the test
   passed **vacuously** -- it never actually proved what its own name claims. After `83e2d647`'s correct,
   desirable qualification, the same pre-existing refusal now matches the prefix check and the test
   (correctly) failed, exposing a problem that was always there, previously hidden by a test-oracle bug.

**Conclusion:** this was a pre-existing, previously-masked test-oracle defect (the test's premise that
`ParamMeta` is one of http4k's "sealed data object hierarchies" was factually wrong), unmasked -- not
introduced -- by `83e2d647`. Per `kettle-test-authoring`, the test, not the mapper, needed correcting. This
plan (`80ad19da`) dropped `ParamMeta` from the assertion's named set, keeping `BodyMode` (genuinely sealed)
and `ServerConfig` (harmless either way) untouched, and added a dated correction comment directly above the
filter. `Http4kConsumerProofTest` is now **14/14 green**.

## Failure attribution

| Test | Reproduces on `cb061a2b`? | Classification |
|---|---|---|
| `KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements` (`java.lang.IllegalArgumentException: Required value was null.`) | YES -- byte-for-byte identical exception text and location (`KettleKmpGroundTruthDualTargetTest.kt:287`), reproduced via a fresh disposable detached base worktree, this plan | Pre-existing (standing baseline cluster, named in `93-/94-/95-/96-/97-05-GATE-EVIDENCE.md`) |
| `MillPluginArrowValidationTest > ... compiles and executes on a real JVM` (sha256 `2226de46...` expected vs `ccb14ff8...` was) | YES -- byte-for-byte identical sha256 pair, same base worktree, this plan | Pre-existing (standing baseline cluster) |
| `SbtPluginArrowValidationTest > ... compiles and executes on a real JVM` (same sha256 pair) | YES -- byte-for-byte identical sha256 pair, same base worktree, this plan | Pre-existing (standing baseline cluster) |

Worktree removed after use (`git worktree remove --force <scratch>/p97-07-base`); `git worktree list` confirmed
clean (only the main working tree remains).

## Known residuals (from 97-RESEARCH.md's Scope Decisions, carried forward unchanged from 97-05)

- `ForUpdateOption`'s sealed hierarchy with unemittable nested children (`vendors/ForUpdateOption.kt`) -- a
  different "nested type inside a class body" shape, unrelated to either `Table`/`UuidVersion` or
  `Op`/`OpBoolean`. Not touched by this phase.
- The delegated-property DSL (`var name by Users.name`, requiring `exposed-dao`/a live transaction) -- an
  explicit, locked-scope exclusion recorded in Phase 90's own evidence file. Still out of scope.
- The other `NESTED_CLASS`-refused `OBJECT`/`ENUM_CLASS` declarations on `Table`/`Op`/vendors (`TableEngine`,
  `Dual`, `CharsetOption`, `TRUE`, `FALSE`, `MySQL`, `MariaDB`, `PostgreSQL`, `Oracle`, `H2MajorVersion`,
  `H2CompatibilityMode`) that have no OTHER live carrier within this phase's own smoke-tested surface. Fix 1
  is general but found no second carrier to prove itself against here.

## PHASE97-GATE: PASS

Every row of the phase's own measured scope (SC1/SC2/SC3/SC4/SC5, the exact literal EXPOSED-01/EXPOSED-02
call shapes named by `ROADMAP.md`) is GREEN against the real, unmodified `exposed-core:1.6.0` jar, with zero
dangling `UuidVersion`/`OpBoolean` reference and zero interaction regression between Fix 1 and Fix 2. Every
other real-library proof suite in the gate, including `Http4kConsumerProofTest` (now corrected), is 100%
green. The only 3 gate failures (`KettleKmpGroundTruthDualTargetTest`, `MillPluginArrowValidationTest`,
`SbtPluginArrowValidationTest`) reproduce byte-for-byte on the pre-phase base `cb061a2b`, confirmed via a
fresh disposable detached worktree in this plan -- the standing, pre-existing baseline cluster already
disclosed by every gate since Phase 93. Per `kettle-gsd-phase-workflow`'s "a red blanket gate does not block a
tick when every success criterion passes and each gate failure reproduces on the pre-phase commit" rule, this
phase closes.

PHASE97-GATE: PASS
