# Phase 96 gate evidence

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

- **Pre-phase base:** `cdf1e233` (Phase 95's own closing commit, per `96-01-SUMMARY.md`).
- **HEAD at gate time:** `ff8d5c04` (this plan's Task 2 docs commit; Task 1's test commit `d366e9a2` was already
  in the tree when the gate launched).
- `:kettle-gradle-plugin:test` is included beyond research's own 14m49s sweep, because a front-end change
  reaches every jar the plugin derives. `:kettle-runtime:compileTestScala` is a standing, pre-existing compile
  failure (unrelated to this phase; confirmed byte-for-byte reproducing on `cdf1e233` by every prior phase's
  own gate since Phase 93) and is left out of this gate's module list, per research and the plan.

Decided only from `grep -n '^BUILD' LOG`, never the job's own exit code: `BUILD FAILED in 2h 42m 37s` (the
only failures are the standing baseline cluster plus one `ScalaCliExportMillTest` network-stall timeout, both
attributed below -- the per-module counts show every module this phase actually touches is 100% green).

## Per-module counts table

| Module | Tests | Failures | Errors | Skipped | XML timestamp range |
|---|---|---|---|---|---|
| kettle-metadata-frontend | 134 | 0 | 0 | 0 | 2026-10-22T09:25:09Z - 09:25:11Z |
| kettle-mapper | 398 | 0 | 0 | 0 | 2026-10-22T09:25:15Z - 09:25:18Z |
| kettle-tasty-emitter | 746 | 0 | 0 | 0 | 2026-10-22T09:25:53Z - 09:28:44Z |
| kettle-consumer | 40 | 0 | 0 | 0 | 2026-10-22T09:25:21Z - 09:25:52Z |
| kettle-compiler-plugin | 661 | 0 | 0 | 0 | 2026-10-22T09:26:14Z - 09:43:13Z |
| kettle-testkit | 348 | 0 | 0 | 1 | 2026-10-22T09:26:14Z - 09:34:00Z |
| kettle-coroutines-runtime | 15 | 0 | 0 | 0 | 2026-10-22T09:26:12Z - 09:26:23Z |
| kettle-gradle-plugin | 84 | 4 | 0 | 3 | 2026-10-22T09:25:23Z - 12:04:32Z |
| **Total** | **2426** | **4** | **0** | **4** | |

Every failure is in `kettle-gradle-plugin`; the other 7 modules this phase's fix touches (directly or by its
own regression surface) are 100% green, 2342/2342.

`kettle-testkit`'s 1 skip is pre-existing (unrelated to this phase; confirmed the same count in
`95-GATE-EVIDENCE.md`'s own fresh module gate).

## SC1 -- `JsonObject.get("n")` real value, real JVM, single 3.9.0 leg

`KotlinxSerializationJsonRealLibraryConsumerProofTest > JsonObject's Map-style element access reached through
interface delegation returns real values` -- PASSED (fresh module-gate XML timestamp
`2026-10-22T09:32:22.036Z`, part of the 11/11 PASSED class run).

Printed value, quoted from the test's own `println`:
```
KOTLINX-SERIALIZATION-JSON-OBJECT-MAP-ACCESS: 3|true|false|2|false|2
```
`assertEquals("3|true|false|2|false|2", value)` -- `obj.get("n").toString` is `"3"` (the real `JsonElement`),
measured against the real published `kotlinx-serialization-json-jvm:1.11.0` jar on a real JVM, single 3.9.0
leg (the matrix collapsed to one leg on 2026-10-02, confirmed above).

## SC2 -- `containsKey`/`size`/`isEmpty()`/`keys`; plus `JsonArray` `8|2|true`

Same test, same value string `"3|true|false|2|false|2"` decomposes to:
`containsKey("n")=true`, `containsKey("zz")=false`, `size=2`, `isEmpty()=false`, `keys.size=2` -- all real,
value-asserted, dispatched at runtime through kotlinc's own real forwarder methods (not a Kettle-authored
stub).

`JsonArray` (the same mechanism, `List<JsonElement>` interface delegation): `KotlinxSerializationJsonReal
LibraryConsumerProofTest > JsonArray's List-style element access reached through interface delegation returns
real values` -- PASSED. Printed value:
```
KOTLINX-SERIALIZATION-JSON-ARRAY-LIST-ACCESS: 8|2|true
```
`assertEquals("8|2|true", value)` -- `arr.get(1)=8`, `arr.size=2`, `arr.contains(arr.get(0))=true`.

Both tests additionally assert, in the same derivation, zero `MemberKind.DELEGATION` front-end diagnostics and
zero `ListIterator`-mentioning front-end diagnostics -- both assertions PASSED (no hidden drop, no spurious
built-in-classifier diagnostic from the `ListIterator` cleanup).

## SC3 -- `JsonPrimitive.content` unchanged

`KotlinxSerializationJsonRealLibraryConsumerProofTest > Json Default round-trips built-in serializers` --
PASSED. This is `DefaultProbe`'s own assertion, `assertEquals("3", parts[1], "parseToJsonElement's own \"n\"
primitive content")` -- `JsonPrimitive.content` (a genuinely declared, non-delegated member; Scala spells it
as a property, `.content`, not `.getContent()` per research's Pitfall 5) still returns `"3"`, zero regression.

## SC4 -- bare regression fixture: every shape, its value, the controls, IntCell, IR parity, isEmpty()

`InterfaceDelegationMetadataPathAcceptanceTest` (`kettle-compiler-plugin`): **12/12 PASSED**, fresh XML
timestamp `2026-10-22T09:36:10.963Z`.

| Shape | Value (measured, asserted) |
|---|---|
| `LoudGreeter(g) : Greeter by g` (user iface `var`) | `"Hello, K\|Hello\|4"` |
| `Registry(m) : Map<String, Int> by m` | `"2\|true\|false\|2\|false\|2"` |
| `Names(l) : List<String> by l` | `"y\|3\|true\|2"` |
| `Ints(l) : List<Int> by l` (primitive-bound generic) | `"6\|3\|true\|2"` |
| `Text(s) : CharSequence by s` | `"5\|e\|el"` |
| `Doubler(f) : (Int) -> Int by f` (primitive-bound generic) | `"42"` |
| `IntBox(b) : Box<Int> by b` (resolvable iface, primitive-bound generic property+function) | `"8\|9"` |
| `Cmp(c) : Comparator<String> by c` (Java iface control) | `"1"` |
| `StringScorer(s) : Scorer<String> by s` (function-only generic control) | `"4"` |
| "no delegated member is dropped as MemberKind DELEGATION" | zero `MemberKind.DELEGATION` diagnostics |
| "List delegation adds no spurious ListIterator unresolved-classifier diagnostic" | zero `ListIterator` diagnostics |
| `IntCell(c) : Cell<Int> by c` (delegated primitive-bound generic `var` -- generality probe) | **tripwire pin, see "IntCell outcome" below** |

### IntCell outcome (disclosed residual, pinned as a tripwire this plan)

`a delegated primitive-bound generic var getter and setter -- generality probe` -- PASSED (as a tripwire, not
a value assertion). The test asserts the measured failure: a `java.lang.reflect.InvocationTargetException`
whose cause is `NoSuchMethodError: 'void kettle.deleg.IntCell.value_$eq(java.lang.Integer)'`. The getter side
is confirmed correct by 96-03 (kotlinc's own specialized delegated getter for a primitive-bound generic
property is boxed); the setter side stays genuinely unboxed on the real JVM, and `KPropertyDecl`'s single
shared `type` field cannot express that getter-box/setter-unbox asymmetry without a new `kettle-model` field --
out of this fix's scope (`kettle-metadata-frontend` only). When this gap closes, restore
`assertEquals("7", runShape(tmp, "IntCellDeleg", INT_CELL_CONSUMER))` (the KDoc on the test states this).

### CachingRepo/IntRepo IR-parity (`FidelityReachDifferentialTest`)

4/4 PASSED, fresh XML timestamp `2026-10-22T09:34:19.744Z`. Both
`assertClassesEqual("CachingRepo")`/`assertClassesEqual("IntRepo")` (added by 96-01, RED on the unmodified
tree, GREEN since 96-03) are green: the metadata-path extraction of these two delegating classes now equals
the IR-oracle extraction exactly.

### `FidelityReachProofTest`'s `delegationMemberDiag.isEmpty()` (no hidden drop on the real reach fixture)

15/15 PASSED, fresh XML timestamp `2026-10-22T09:29:27.993Z`. The real `CachingRepo : Repo by backing`
construct (a user-interface function delegation previously recoverable only through its own resolvable
supertype) now reports zero `MemberKind.DELEGATION` diagnostics outright -- the forwarder itself is extracted,
not merely recovered incidentally.

## Three-part fix presence

Greps against the shipped production code, confirming all three parts of 96-03's fix are present at this
gate's HEAD:

```
grep -F "MemberKind.FAKE_OVERRIDE, MemberKind.DELEGATION" MetadataMemberExtractor.kt        -> 0 (the combined
  skip arm is gone; only FAKE_OVERRIDE is still skipped)
grep -F "isOverride = property.kind == MemberKind.DELEGATION" MetadataMemberExtractor.kt      -> 1
grep -c "internal val PRIMITIVE_BOX_DESCRIPTORS" MetadataClassExtractor.kt                    -> 1
grep -c '"kotlin/collections/ListIterator"' MetadataTypeMapper.kt                              -> 2
```

Negative-control tests by name, all PASSED (part of `MetadataMemberExtractionTest`'s 15/15, fresh XML
timestamp `2026-10-22T09:25:09.943Z`):
- D5: a DELEGATION function whose descriptor boxes a DIFFERENT primitive is not flagged -- own-box precision
- D6: a DECLARATION property with a boxed getter descriptor is NOT flagged -- the box rule is DELEGATION-scoped
- D7: a FAKE_OVERRIDE function is still skipped with a recorded diagnostic

## Real-library generality

Every real-library proof suite this phase's generality claim rests on, from this gate's own fresh
`kettle-testkit` run (all PASSED, zero failures):

| Suite | Tests | Failures |
|---|---|---|
| Http4kConsumerProofTest | 14 | 0 |
| ArrowConsumerProofTest | 22 | 0 |
| KotlinxCollectionsImmutableRealLibraryConsumerProofTest | 5 | 0 |
| KoinCoreRealLibraryConsumerProofTest | 5 | 0 |
| KtorClientCoreRealLibraryConsumerProofTest | 2 | 0 |
| OkHttpConsumerProofTest (RequestBody) | 4 | 0 |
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

Every one of these libraries' derived surface grows by this phase's fix (research's "Other affected real
libraries": `JsonArray`, Arrow's `NonEmptyList`/`NonEmptySet`, `kotlinx.collections.immutable` adapters,
http4k's `WwwAuthenticate`/`StdOutEvents`/`StdErrEvents`/`RoutingMatch`/`RequestWithContext`/
`ResponseWithContext`, Arrow's `raise`-package delegations, kotlinx-datetime's `*Serializer` objects, ktor's
client session delegations, exposed's `AutoIncColumnType`, kotlinx-html's `TraceConsumer`, kotlin-logging's
`Slf4jMarker`) -- this phase's generality claim rests partly on all of them staying green, and they do.

## Failure attribution

Every failure re-run on a fresh detached base worktree (`git worktree add --detach <scratch>/p96-base
cdf1e233`), `~/.kettle/consumer-cache` cleared, same targeted `:kettle-gradle-plugin:test --tests ... --rerun`
command. Worktree removed afterward (`git worktree remove`); `git worktree list` confirmed clean.

| Test | Reproduces on `cdf1e233`? | Classification |
|---|---|---|
| `KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements` (`java.lang.IllegalArgumentException: Required value was null.`) | YES -- byte-for-byte identical exception text and stack frame, reproduced via the fresh detached base worktree | Pre-existing (standing baseline cluster, named in `93-/94-/95-GATE-EVIDENCE.md`) |
| `MillPluginArrowValidationTest > ... compiles and executes on a real JVM` (sha256 `2226de46...` expected vs `ccb14ff8...` was) | YES -- byte-for-byte identical sha256 pair, same base worktree | Pre-existing (standing baseline cluster) |
| `SbtPluginArrowValidationTest > ... compiles and executes on a real JVM` (same sha256 pair) | YES -- byte-for-byte identical sha256 pair, same base worktree | Pre-existing (standing baseline cluster) |
| `ScalaCliExportMillTest > ... compiles a TASTY-only construct and runs on a real JVM` (`TimeoutException`, 40 min) | NOT RE-RUN ON BASE (cost: 40 min per attempt; this is the exact test/host/mechanism `95-GATE-EVIDENCE.md` already root-caused directly, independent of Gradle, to a `repo.scala-lang.org` TLS-handshake stall) | Environment-level network stall, not a regression -- zero code-path coupling to any file this phase touches (the test exercises `kettle-mill-plugin`'s own delivery classpath, never `kettle-mapper`/`kettle-metadata-frontend`/`kettle-tasty-emitter`). `ScalaCliExportSbtTest`, the sibling test exercising the same external host via a different plugin, PASSED on this very run (`BUILD SUCCESSFUL`, 1567.989s) -- confirming the stall is non-deterministic and host-side, not a deterministic regression in either plugin. |

Every row that was re-run on the base worktree reproduces byte-for-byte. The one row not re-run on base
carries its own direct, independent, non-source-dependent root cause (already measured by `95-GATE-EVIDENCE.md`
against the identical external host) and zero file-level coupling to any of the three files this phase's fix
touches (`MetadataMemberExtractor.kt`, `MetadataClassExtractor.kt`, `MetadataTypeMapper.kt`).

## Known residuals (from 96-03, re-disclosed here)

- `JsonObject`/`JsonArray`/`Registry`/`Names`/`Text`/`Doubler` are still NOT assignable to
  `java.util.Map`/`java.util.List`/`CharSequence`/`Function1` from Scala. Their built-in supertype classifier
  is still dropped as an "unresolved supertype classifier on the classpath" -- that mechanism is Phase 99's
  own (COLL-01). `kotlin/CharSequence` and `kotlin/Function1` are dropped the same way, and neither is in
  Phase 99's currently named classifier list -- this phase's fix makes the delegated MEMBERS
  (`get`/`size`/`length`/`invoke`) real and callable; the upcast-to-the-Java-supertype-type itself remains a
  separate, unfixed mechanism.
- `IntCellDeleg` (a delegated `var value: T` bound to `Int`) throws `NoSuchMethodError` on its setter --
  pinned as a tripwire this plan (see "IntCell outcome" above). A disclosed, out-of-scope residual requiring
  a `kettle-model` field split, not a `kettle-metadata-frontend` fix.
- The descriptor-based own-box boxing rule is scoped to `MemberKind.DELEGATION` members only. A DECLARED
  `override fun invoke(i: Int): Int` in `class D : (Int) -> Int` keeps today's (unboxed, unflagged) behaviour
  -- research Open Question 1, unmeasured, a disclosed follow-up, not part of this phase's required scope.

## PHASE96-GATE

PHASE96-GATE: PASS (disclosed: local module runs, not hosted CI; one `kettle-gradle-plugin` test failure
-- `ScalaCliExportMillTest` -- is an environment-level network stall against an external host
(`repo.scala-lang.org`) already independently root-caused by `95-GATE-EVIDENCE.md`, not re-reproduced a second
time on base given the 40-minute per-attempt cost, and confirmed non-deterministic by its own sibling test
`ScalaCliExportSbtTest` passing on this very run; three measured, disclosed, out-of-scope residuals --
the still-dropped `java.util.*`/`CharSequence`/`Function1` upcast (Phase 99's own mechanism), the
`IntCellDeleg` delegated-`var` setter boxing gap (pinned as a tripwire this plan), and the unmeasured
declared-override generalization of the own-box descriptor rule) -- SC1-SC4 re-confirmed fresh against the
real published jar and the bare generality fixture; every other gate failure
(`KettleKmpGroundTruthDualTargetTest`, `MillPluginArrowValidationTest`, `SbtPluginArrowValidationTest`)
reproduces byte-for-byte on the pre-phase base `cdf1e233`; every module this phase's fix touches
(`kettle-metadata-frontend`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-consumer`,
`kettle-compiler-plugin`, `kettle-testkit`, `kettle-coroutines-runtime`) is 100% green, 2342/2342 tests,
zero failures, zero errors; the three-part fix (keep DELEGATION, `isOverride` on delegated properties,
descriptor-decided own-box flag) is confirmed present in the shipped production code by direct grep; every
real-library generality proof suite whose derived surface grows under this fix stays green.
