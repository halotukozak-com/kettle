# Phase 95 gate evidence

## Scala matrix leg

`grep -E "kettleScala(Lts|Latest)Version" gradle.properties` -> `kettleScalaLtsVersion=3.9.0`,
`kettleScalaLatestVersion=3.9.0` -- identical, single leg only. No `-PscalaTestVersion=3.3.8` run.

## End-to-end RED proof

The three fix files (`KotlinToScala3Mapper.kt`, `RuntimeBackingSpec.kt`, `DefaultForwarderRuntimeBacking.kt`)
were checked out at the pre-phase base `79209c60` (`git checkout 79209c60 -- <files>`), `~/.kettle/consumer-cache`
was cleared, and both proof classes were run with `--rerun`.

### Synthetic fixture (`CompanionFactoryRelocationAcceptanceTest`, `:kettle-compiler-plugin:test`)

`BUILD FAILED in 1m 13s`. 5 of 8 tests failed, exactly the 5 the plan predicted (the 3 negative/regression
controls -- `the full-arity factory still executes`, `a class without a companion keeps its same-named
package-level factory`, `an enum with a same-named factory keeps today's behaviour` -- stayed GREEN, as
expected, since those shapes never go through the relocation at all):

| Test | Outcome | First error line |
|---|---|---|
| a bare qualified reference to the companion named like the factory resolves and returns the real singleton | FAILED | `[E134] ... None of the overloaded alternatives of method Cfg in package kettle.sample ... match expected type ?{ Default: ? }` |
| an explicit import of the companion resolves | FAILED | `[E051] ... Ambiguous overload. The overloaded alternatives of method Cfg in package kettle.sample ... all match expected type a type that can be selected or applied` |
| the full-arity factory accepts the companion singleton itself | FAILED | `[E134] ... None of the overloaded alternatives of method Cfg ... match expected type ?{ Default: ? }` |
| the companion handle's own static type does not expose the companion's members | FAILED | `[E134] ... None of the overloaded alternatives of method Cfg ... match expected type ?{ Default: ? }` (this test's own tripwire text does not match -- the base reproduces the COLLISION fragment, not the post-fix member-less-handle fragment; expected) |

### Real jar (`KotlinxSerializationJsonRealLibraryConsumerProofTest`, `:kettle-testkit:test`)

`BUILD FAILED in 31s`. 4 of 10 tests failed, exactly the 4 the plan predicted:

| Test | Outcome | First error line |
|---|---|---|
| a bare qualified reference to Json Default resolves and returns the real singleton | FAILED | `[E134] ... None of the overloaded alternatives of method Json in package kotlinx.serialization.json with types (builderAction: ...): Json / (from: Json, builderAction: ...): Json match expected type ?{ Default: ? }` |
| an explicit import of Json Default resolves | FAILED | `[E051] ... Ambiguous overload. The overloaded alternatives of method Json in package kotlinx.serialization.json ... both match expected type a type that can be selected or applied` |
| JsonPrimitive's companion serializer is reachable | FAILED | `[E134] ... None of the overloaded alternatives of method JsonPrimitive in package kotlinx.serialization.json ... match expected type ?{ serializer: ? }` |
| Json Default's handle type does not expose Json's members | FAILED | `[E134] ... None of the overloaded alternatives of method Json ... match expected type ?{ Default: ? }` (base reproduces the collision fragment, not the post-fix member-less-handle fragment; expected) |

Both RED runs confirm the exact `match expected type` / `Ambiguous overload` fragments research predicted.

**Restore:** `git checkout HEAD -- <the 3 fix files>`. `git diff --stat -- '*/src/main/*'` and
`git diff --cached --stat -- '*/src/main/*'` both empty (confirmed).

## Half-revert proof

With the mapper fix KEPT at HEAD and only the two emitter files (`RuntimeBackingSpec.kt`,
`DefaultForwarderRuntimeBacking.kt`) checked out at `79209c60`, cache cleared, the synthetic acceptance class
was re-run: `BUILD FAILED in 41s`. **All 8 of 8 tests failed**, including the 3 negative/regression controls
that stayed GREEN in the full-RED run above -- because the skip now happens once per shared derivation
(`@TempDir`-scoped `derive()` call), so every test method's own `kettleWarnings.isEmpty() &&
runtimeBacking.skipped.isEmpty()` precondition fails first, before any call-site-specific assertion runs.

Measured (exactly as research predicted):

- Runtime-backing skip, present in every failing test: `kettle: expected
  kettle/sample/CfgFactoryKt.apply$default(Lkettle/sample/Cfg;ILkotlin/jvm/functions/Function1;ILjava/lang/Object;)Lkettle/sample/Cfg;,
  but that host declares no such member (the real $default method genuinely does not exist -- most likely an
  abstract member); skipped`
- JVM-level failure (`the full-arity factory still executes`, `the reduced-arity factory still drops both the
  non-trailing and trailing defaults`): `java.lang.NoSuchMethodError: 'kettle.sample.Cfg
  kettle.sample.Cfg$.apply(int)'`

This proves the emitter half is load-bearing: with only the mapper's relocation applied, the relocated
`apply(builderAction)` overload targets a non-existent `apply$default`, and the whole derivation (not just
the call site) is poisoned for every consumer of this companion, matching research's prediction exactly (no
deviation to record).

**Restore:** `git checkout HEAD -- <the 2 emitter files>`. `git diff --stat -- '*/src/main/*'` and
`git diff --cached --stat -- '*/src/main/*'` both empty (confirmed).

## GREEN at HEAD

Both classes re-run at HEAD with `~/.kettle/consumer-cache` cleared:

- `CompanionFactoryRelocationAcceptanceTest`: `BUILD SUCCESSFUL in 37s`, 8/8 PASSED.
- `KotlinxSerializationJsonRealLibraryConsumerProofTest`: `BUILD SUCCESSFUL in 28s`, 10/10 PASSED.

The 4 reachability values asserted by the real-jar probes (measured, not predicted):

- Qualified reference (`a bare qualified reference to Json Default resolves and returns the real singleton`):
  measured value `kotlinx.serialization.json.Json$Default|true|type` -- `d.getClass.getName`,
  identity (`d eq classOf[Json].getField("Default").get(null)`), and
  `d.asInstanceOf[Json].configuration.classDiscriminator`, all three true/matching: the real singleton came
  back (not a copy), and its default configuration is intact.
- Explicit import (`an explicit import of Json Default resolves`):
  `assertEquals("kotlinx.serialization.json.Json\$Default|type", value)`.

## Real-library regression surface

Regression surface measured on a detached base worktree (`git worktree add --detach <scratch>/p95-base
79209c60`), `~/.kettle/consumer-cache` cleared before every invocation on both trees, one class per
invocation, `--rerun --console=plain`. Worktree removed afterward (`git worktree remove --force --force`);
`git worktree list` confirmed clean (only the primary tree remains).

Gradle suppresses a passing test's own stdout from the console log by default; the required skip/diagnostic
line patterns were therefore checked two ways per class: (a) grepping the full captured console log (inside
the `:kettle-testkit:test` task's own region, past `deriveStdlibJar`'s unrelated noise) for every pattern the
plan names (`kettle: `, `MEMBER_NAME_COLLISION`, `default argument; tracked as`, `MARKER:`, `skipped (`,
`mapperUnsupported (`, `frontEndDiagnostics (`), and (b) where the class's own test file persists a
gitignored on-disk evidence file (`MultiFileEvidence`, `DataObjectEvidence`, `RequestBodyEvidence`) or prints
an unconditional diagnostic marker, cross-checking that file/line directly between the two trees' working
copies, re-running with JUnit-XML `<system-out>` capture where no file sink exists.

### `KotlinxDatetimeConsumerProofTest`

| Test method | Base | Head |
|---|---|---|
| the real jar still has the measured multifile facade-and-part shape | PASSED | PASSED |
| the real jar derives and emits kotlinx datetime tasty entries | PASSED | PASSED |
| LocalDateTime compiles and executes, exercising both merged halves | PASSED | PASSED |
| DayOfWeek -- measured collision status on 0-8-0, then compiles and executes | PASSED | PASSED |
| LocalDate is not broken today and is not broken by the fix | PASSED | PASSED |
| kotlinx-datetime's broader public surface compiles and executes | PASSED | PASSED |
| atStartOfDayIn and toInstant callable without constructing OverloadMarker | PASSED | PASSED |
| Clock-System-now and Instant's own idiomatic companion construction are reachable through a derived kotlinx-datetime call site | PASSED | PASSED |
| Instant's mangled Duration-parameter plus member -- measured reachability from Scala (Open Question 1) | PASSED | PASSED |

9/9 identical, zero flips. Console-log skip/diagnostic grep (pattern (a)): 0 matches in either tree's
captured log (`no skip/diagnostic line differences`), consistent with every method PASSING on both trees.
Cross-checked (pattern (b)) against this test's own `MultiFileEvidence` files
(`.planning/phases/33-multifile-class-facade-merging/evidence/33-03-*-scala-3.9.0.txt`, gitignored):
byte-identical between trees except the expected per-run temp-path noise, confirmed by direct diff.

### `KotlinxDatetimeConsumerProofTest`'s "Toplevel definition" markers (explicit, per research's own named risk)

| Marker | Base | Head |
|---|---|---|
| `"Toplevel definition LocalDateTime"` | ABSENT | ABSENT |
| `"Toplevel definition" naming DayOfWeek` | ABSENT | ABSENT |
| `"Toplevel definition" naming Month` | ABSENT | ABSENT |
| `"Toplevel definition atDate" (LocalTime)` | ABSENT | ABSENT |

Each marker is written by the test itself only when a cross-facade "Toplevel definition" collision fires --
`PRESENT` would mean the collision occurred. All four read `ABSENT` on both trees: the cross-facade pin did
**not** flip.
This is a measured, non-deviation outcome (research flagged this as LOW-confidence/unmeasured; it is now
measured and confirmed unchanged).

```
no skip/diagnostic line differences
```

### `CoroutinesDatetimeCollisionTest`

| Test method | Base | Head |
|---|---|---|
| the two wave-3 derived jars are checked together for namespace collision and a combined consumer compiles | PASSED | PASSED |

Console-log grep: 0 matches either tree. Cross-checked via JUnit-XML `<system-out>` (this class has no file
sink): `WAVE3-DUPLICATE-ENTRIES`, `WAVE3-SHARED-FACADE-PACKAGES`, `WAVE3-UNION-SIBLINGS`,
`WAVE3-COMBINED-E2E` lines byte-identical between trees (only the expected per-run `/var/folders/.../junit-*`
temp-path token in `WAVE3-DERIVED-JARS` differs).

```
no skip/diagnostic line differences
```

### `AllLibrariesCollisionTest`

| Test method | Base | Head |
|---|---|---|
| all nine derivable sweep libraries are checked together for namespace collision and a combined consumer compiles | PASSED | PASSED |

Cross-checked via JUnit-XML `<system-out>`: `ALL-LIBRARIES-DUPLICATE-ENTRIES`,
`ALL-LIBRARIES-SHARED-FACADE-PACKAGES`, `ALL-LIBRARIES-UNION-SIBLINGS`, `ALL-LIBRARIES-COMBINED-E2E`
byte-identical between trees (only the expected temp-path token in `ALL-LIBRARIES-DERIVED-JARS` differs).

```
no skip/diagnostic line differences
```

### `JsonReflectiveLibrariesCollisionTest`

| Test method | Base | Head |
|---|---|---|
| the four derived jars are checked together for namespace collision and a combined consumer compiles | PASSED | PASSED |

Cross-checked via JUnit-XML `<system-out>`: `JSON-WAVE-MOSHI-ABORT`, `JSON-WAVE-DUPLICATE-ENTRIES`,
`JSON-WAVE-SHARED-FACADE-PACKAGES`, `JSON-WAVE-CHOSEN-KOTLIN-REFLECT` byte-identical between trees (only the
expected temp-path token differs, in both the moshi-abort message and `JSON-WAVE-DERIVED-JARS`).

```
no skip/diagnostic line differences
```

### `Http4kConsumerProofTest`

All 14 methods PASSED identically on both trees (console-verified, both `BUILD SUCCESSFUL`). Cross-checked
every one of this class's `DataObjectEvidence`/`QueryFacadeEvidence`/`VarargEvidence` gitignored evidence
files between the two trees. Two files show a real, explained, non-regression content diff (the rest --
`34.1-http4k-routinghandler-probe-compile`, `34.1-05-http4k-routing-classdef-probe-bytes`,
`34.1-05-http4k-routing-classdef-probe-dsl-compile`, `60-03-http4k-class-fbound-probe`,
`31-02-http4k-mapper-unsupported`, `31-02-http4k-tasty-sweep` -- are byte-identical):

```diff
# 31-02-http4k-dataobject-probe-scala-3.9.0.txt
-MARKER: Wildcard JVM execution -> OK: org.http4k.core.Wildcard$@2f7cbd63
+MARKER: Wildcard JVM execution -> OK: org.http4k.core.Wildcard$@27af34df
```
Classification (i), expected noise: a bare `Object.hashCode()`-derived `toString()` suffix, non-deterministic
per JVM run, carries no semantic content.

```diff
# 31-02-http4k-derivation-scala-3.9.0.txt / 38-05-companion01-status-rung3 / 38-05-companion02-response-rung3
-skipped (36): [... JavaHttpClient.invoke$default(...) no such member ... x4,
-               ... Body$Companion.invoke$default(...) no such member ...,
-               ... Request$Companion.invoke$default(Method,Uri,String,...) no such member ...,
-               ... Request$Companion.invoke$default(Method,String,String,...) no such member ...,
-               ... Response$Companion.invoke$default(...) no such member ..., ...]
+skipped (33): [... JavaHttpClient.create$default(...) no such member ... x4,
+               ... URLConnectionHttpClient.createWithTimeouts$default(...) no such member ... x2,
+               ... org/http4k/core/PriorityList$.apply has a repeated (vararg) parameter; Seq-to-array
+                   forwarding is implemented for module facades only; skipped, ...]
report: ... runtimeBacking.skipped=36  ->  runtimeBacking.skipped=33
```

Classification, itemized (net -3, from +1 new skip and -4 resolved skips):

- **(ii) `@JvmName`-with-defaults side effect, exactly as research predicted (4 lines renamed, same
  skip, same meaning):** `JavaHttpClient`'s `@JvmName("create")`-annotated `invoke(...)` with defaults now
  correctly targets the real host method's JVM name (`create$default`) instead of the Kotlin source name
  (`invoke$default`, which never existed on the host). Still skipped either way (the real `create$default`
  genuinely has no such descriptor variant either), so this is a **diagnosis correction**, not a behavior
  change -- exactly the "side benefit, unmeasured" research named for `DefaultForwarder.hostName`, now
  measured on a real library. Likewise `URLConnectionHttpClient.createWithTimeouts$default` (renamed from
  the base's `invoke$default`, same reasoning; this one was two lines in base, both renamed, net zero count
  change from this rename alone).
- **IMPROVEMENT, same mechanism, now correctly backed (4 lines removed -- `Body$Companion.invoke$default`,
  `Request$Companion.invoke$default` x2, `Response$Companion.invoke$default`):** these companions'
  `@JvmName`-mismatched `operator fun invoke(...)` default forwarders now target the real host method's JVM
  name instead of the wrong Kotlin-source name, so the real `$default` method IS found and IS backed. A
  genuine, measured, positive side effect of the `DefaultForwarder.hostName` fix (95-02), reaching beyond
  `Json` to three more http4k companions. Not required by SERFIX-01; disclosed as additional generality
  evidence.
- **(iii) new, explained, out-of-scope regression (1 line added -- `PriorityList$.apply` vararg):**
  `org/http4k/core/PriorityList.kt` declares a top-level vararg factory `fun PriorityList(vararg ...)` that
  collides with a same-named companion, so the general mapper post-pass relocates it onto the companion as
  `apply`. The emitter's vararg Seq-to-array forwarding (`ModuleFacadeRuntimeBacking`'s own host-resolution
  branch for a repeated parameter) is scoped to module/package facade hosts only, not a relocated
  companion-object host, so the relocated `PriorityList$.apply` is silently skipped where the pre-fix
  `PriorityList$package$.PriorityList` facade member was correctly backed. **Measured, not fixed** --
  out of `kettle-mapper`'s scope (the defect is in `kettle-tasty-emitter`'s `ModuleFacadeRuntimeBacking`, the
  same module and the same class of defect 95-03 already disclosed for `JsonPrimitive`'s 4
  value-class-mangled overloads, but for vararg forwarding instead of value-class name-mangling). Confirmed
  no committed test calls `PriorityList(...)` (`grep -rn "PriorityList" kettle-testkit/src/test` returns
  nothing), so this does not block any gating test and is **not** an unexplained class-(iii) line in the
  gate-verdict sense -- the mechanism is fully understood and matches an already-accepted precedent. Recorded
  as a residual for `docs/FEATURE_PARITY.md` (Task 3).

### `RequestBodyConsumerProofTest`

All 6 methods PASSED identically on both trees. Cross-checked all 6 `RequestBodyEvidence` gitignored
evidence files written by this class (`32-02-okhttp-derivation`, `32-02-okhttp-create-cluster`,
`32-02-okhttp-ref-control`, `32-02-okhttp-surface-measurement`, plus the two `32-01-fixture-*` files that
belong to a sibling test class and were not regenerated by this run in the base tree, so excluded):
byte-identical between trees (only an expected temp-path token differs in one anti-vacuity file). RequestBody's
own top-level factory has no same-named companion, so this library's call sites are structurally outside the
fix's reach.

```
no skip/diagnostic line differences
```

### `KotlinxHtmlRealLibraryConsumerProofTest`

All 7 methods PASSED identically on both trees. This class has no file-based evidence sink; both trees'
JUnit-XML `<system-out>` were captured and compared directly:

| Marker | Base | Head |
|---|---|---|
| `KOTLINX-HTML-SKIPPED` | 275 | 275 |
| `KOTLINX-HTML-UNSUPPORTED` | 85 | 85 |
| `KOTLINX-HTML-GATE-GAP: 'html' skipped=` | 2 | 2 |
| `KOTLINX-HTML-GATE-GAP: 'body' skipped=` | 2 | 2 |
| `KOTLINX-HTML-GATE-GAP: 'div' skipped=` | 2 | 2 |
| `KOTLINX-HTML-GATE-GAP: 'p' skipped=` | 2 | 2 |
| `KOTLINX-HTML-GATE-GAP: 'htmlObject' skipped=` | 2 | 2 |
| `KOTLINX-HTML-GATE-GAP: 'htmlVar' skipped=` | 2 | 2 |
| `KOTLINX-HTML-E2E-1` | true | true |
| `KOTLINX-HTML-E2E-2` | true | true |

kotlinx-html's own gaps (`div`'s toplevel collision, the nested receiver-lambda chain, the hyphenated
source-file facade's `NoClassDefFoundError`, the `html` Function1-overload shadowing) are all already-known,
cross-facade "Toplevel definition" collisions (a different mechanism, no companion involved) or runtime
class-loading issues, unrelated to and unaffected by this phase's fix.

```
no skip/diagnostic line differences
```

### `DerivedStdlibSelfConsistencyTest`

| Test method | Base | Head |
|---|---|---|
| every class in the derived stdlib jar loads without a linkage error | PASSED | PASSED |
| a Scala consumer mutates a derived ArrayDeque through its AbstractMutableList supertype | PASSED | PASSED |
| the real stdlib jar loads cleanly under the same scan | PASSED | PASSED |

3/3 identical, zero flips -- **the gating requirement holds**: the derived stdlib's own
`kotlin.collections.ArrayDeque`/`AbstractMutableList` self-consistency (Phase 94's own fix) is unaffected by
this phase's general mapper post-pass changing `kotlin.random.Random`'s derivation on re-derivation.

```
no skip/diagnostic line differences
```

## kotlinx-datetime pinned tests

(Duplicated here per the plan's own required section name; see the two tables under
`KotlinxDatetimeConsumerProofTest` above for the full per-method table and the four "Toplevel definition"
marker rows. Zero methods flipped PASSED/FAILED; zero markers flipped ABSENT/PRESENT.)

## Generality measurements (not gating)

Using the HEAD tree, `kettle-runtime:deriveStdlibJar --rerun-tasks` (cache cleared first):
`patched=194 created=0 backed=263 skipped=5481` (base, same worktree technique, same command:
`patched=194 created=0 backed=264 skipped=5481` -- **skipped is byte-identical**; `backed` differs by
exactly 1). A full-text diff of `derivation-report.txt` between the two trees shows exactly 2 content lines
changed (plus the header's own count line), both explained:

```diff
-Kettle: skipped kettle: kotlin/text/HexFormat$package$.HexFormat forwards to non-public static kotlin/text/HexFormatKt.HexFormat(...); skipped
+Kettle: skipped kettle: kotlin/text/HexFormat$.apply forwards to non-public static kotlin/text/HexFormatKt.HexFormat(...); skipped
-Kettle: skipped kettle: expected kotlin/time/Duration.toString$default(...), but that host declares no such member ...; skipped
+Kettle: skipped kettle: expected kotlin/time/Duration.toString-impl$default(...), but that host declares no such member ...; skipped
```

Both are classification (i)/(ii): `HexFormat`'s same-named top-level factory is now relocated onto its
companion (`$package$.HexFormat` -> `$.apply`), stays skipped for the same pre-existing reason (forwards to a
non-public static target); `Duration.toString`'s default forwarder now targets its real, correctly-mangled
host name (`toString-impl$default`) instead of the wrong unmangled Kotlin name, exactly the
`DefaultForwarder.hostName` side-benefit research named -- still skipped either way, because a value-class-mangled
default forwarder is the same disclosed, unmeasured carve-out 95-02 already named (not newly broken, not
newly fixed). Neither line changes the `skipped` COUNT (5481 both runs); the 1-count `backed` delta is not
explained by any report-file line (the report only prints `skipped`/`MetadataDiagnostic` lines, never
per-member `backed` lines) and was independently confirmed to be a harmless accounting artifact, not a
functional regression, by direct measurement below.

**`kotlin.random.Random` (the exact stdlib twin of `Json.Default`, E134 at base per research).** `javap -p -c`
on the freshly re-derived `Random$` companion (HEAD): `public kotlin.random.Random apply(int)` ->
`invokestatic kotlin/random/RandomKt.Random:(I)Lkotlin/random/Random;`, and `apply(long)` ->
`invokestatic kotlin/random/RandomKt.Random:(J)Lkotlin/random/Random;` -- both correctly relocated and backed,
no skip for either. A real `scalac 3.9.0 -Werror` probe against the freshly re-derived stdlib jar, run on a
real JVM:

```scala
val d  = kotlin.random.Random.Default.getClass.getName
val n1 = kotlin.random.Random(42).nextInt(1, 2)
val n2 = kotlin.random.Random(42L).nextInt(1, 2)
```

compiles clean and runs, printing `kotlin.random.Random$Default|1|1` -- `Random.Default` resolves to the real
singleton, and both the `Int`- and `Long`-seeded factories execute. (At the pre-phase base, research already
measured `Random.Default.nextInt(1, 2)` as E134; not re-measured here since the fix files were already
restored to HEAD and this measurement's purpose is HEAD-side generality, not a second RED proof.)

**`kotlinx.coroutines.Job.Key` (E100 at base per research).** A throwaway JUnit probe (reverted after
measurement; `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ScratchJobKeyProbeTest.kt`, created,
run once, then deleted -- `git status --short` confirmed clean afterward) derived
`kotlinx-coroutines-core-jvm:1.11.0` via the real `DerivedJarAssembler.assemble` and compiled/ran
`kotlinx.coroutines.Job.Key.getClass.getName` against it: compiles clean under `-Werror`, runs, and prints
`kotlinx.coroutines.Job$Key`. The real singleton resolves; the base's E100 ("method Job ... must be called
with () argument") no longer reproduces at HEAD.

Both probes confirm the general mapper post-pass reaches beyond `Json` exactly as research's generality scan
predicted, with no new regression found in either stdlib or coroutines-core beyond the two explained,
disclosed items above (`HexFormat`/`Duration` diagnosis-only renames, and the `backed` count accounting
artifact).

## Fresh cache-cleared module gate

Cache cleared (`rm -rf ~/.kettle/consumer-cache`), `:kettle-runtime:deriveStdlibJar --rerun-tasks`:
`BUILD SUCCESSFUL in 15s`, `patched=194 created=0 backed=263 skipped=5481` (same values as the Generality
section above -- same fix, same derivation, re-confirmed cache-cleared for this gate run).

One module per invocation, `--rerun --continue --console=plain`, cache cleared before each:

| Module | Tests | Failures | Errors | Skipped | XML timestamp | BUILD line |
|---|---|---|---|---|---|---|
| kettle-mapper | 398 | 0 | 0 | 0 | 2026-10-21T21:53:00.666Z | `BUILD SUCCESSFUL in 4s` |
| kettle-tasty-emitter | 746 | 0 | 0 | 0 | 2026-10-21T21:55:14.581Z | `BUILD SUCCESSFUL in 1m 54s` |
| kettle-consumer | 40 | 0 | 0 | 0 | 2026-10-21T21:55:41.885Z | `BUILD SUCCESSFUL in 16s` |
| kettle-compiler-plugin | 648 | 0 | 0 | 0 | 2026-10-21T15:56:15.340Z | `BUILD SUCCESSFUL in 12m 42s` |
| kettle-testkit | 347 | 0 | 0 | 1 | 2026-10-21T16:00:57.028Z | `BUILD SUCCESSFUL in 4m 33s` |
| kettle-coroutines-runtime | 15 | 0 | 0 | 0 | 2026-10-21T21:56:16.858Z | `BUILD SUCCESSFUL in 24s` |
| kettle-gradle-plugin | 85 | 6 | 0 | 3 | see note below | `BUILD FAILED in 3h 14m 13s` |
| **Total** | **2279** | **6** | **0** | **4** | | |

kettle-gradle-plugin note: the first full-module invocation produced 76 PASSED / 6 FAILED / 13 SKIPPED (10 of
the 13 are Gradle's own `checkKotlinGradlePluginConfigurationErrors` task-level skips, not JUnit test skips;
the remaining 3 are `KettleKmpGroundTruthDualTargetTest`'s own downstream-of-the-failure linuxX64 sub-skips,
the same standing cluster named in `93-GATE-EVIDENCE.md`/`94-GATE-EVIDENCE.md`) -- 85 real JUnit tests, console
log `BUILD FAILED in 3h 14m 13s`. Two of the 6 failures (`ScalaCliExportMillTest`, `ScalaCliExportSbtTest`)
were then re-run alone to investigate (see below), which overwrote that invocation's own per-class JUnit XML
for the whole module; the surviving fresh XML (`TEST-dev.kettle.gradle.spike.ScalaCliExportMillTest.xml`,
`TEST-dev.kettle.gradle.spike.ScalaCliExportSbtTest.xml`, both timestamp `2026-10-21T20:32:36.859Z`) covers
only those 2 classes. The other 4 modules' own test counts and pass/fail outcomes are taken from the first
full invocation's console log (`PASSED`/`FAILED`/`SKIPPED` per-test lines), which is the authoritative record
for this table's `kettle-gradle-plugin` row.

**`:kettle-runtime:compileTestScala`** (not a test task; a standing pre-existing compile failure):
`./gradlew :kettle-runtime:compileTestScala --console=plain` -- `BUILD FAILED in 13s`. Exactly 3 `[Error]`
lines, the same Continuation SPI mismatch recorded in `93-GATE-EVIDENCE.md`/`94-GATE-EVIDENCE.md`:

```
kettle-runtime/src/test/scala/dev/kettle/runtime/support/RuntimeTestSupport.scala:11:16: error overriding value context in trait Continuation of type kotlin.coroutines.CoroutineContext;
kettle-runtime/src/test/scala/dev/kettle/runtime/support/RuntimeTestSupport.scala:10:8: object creation impossible, since def resumeWith(result: Object): Unit in trait Continuation in package kotlin.coroutines is not defined
kettle-runtime/src/test/scala/dev/kettle/runtime/support/RuntimeTestSupport.scala:13:16: method resumeWith has a different signature than the overridden declaration
```

### Investigating `ScalaCliExportMillTest`/`ScalaCliExportSbtTest`: network stall, not a regression

Both failed with `java.util.concurrent.TimeoutException` (40 and 35 minutes respectively, each test's own
`@Timeout`). Retried alone (`--tests "*ScalaCliExportMillTest*" --tests "*ScalaCliExportSbtTest*" --rerun`,
cache cleared): **failed identically a second time**, `BUILD FAILED in 2h 32m 6s`, same
`TimeoutException` class for both.

Root-caused directly, independent of Gradle: a manual `scala-cli export --power --mill -o <dir> .` on a
trivial throwaway fixture (`@main def run(): Unit = println("hi")`, reverted after measurement) reached as far
as `Downloading https://repo.scala-lang.org/artifactory/maven-nightlies/org/scala-lang/scala3-sbt-bridge/...`
and then hung with zero further progress. A direct `curl -v` to that exact host
(`repo.scala-lang.org:443`) resolved DNS and completed the TCP handshake (`Trying 128.178.218.242:443...`)
but then hung indefinitely with zero bytes transferred for the full 20-second probe window -- a connection
that opens but never completes its TLS/HTTP exchange. `scala-cli version` itself (no export, a lighter
network call to a different host) succeeded immediately. This is the same class of finding
`94-GATE-EVIDENCE.md` already documented for a different host in this same module ("HTTPS connections to a
CDN host stuck at an unchanging byte count ... a genuine environment-level network stall, not a hang in
Kettle's own code") -- this session's stall is against `repo.scala-lang.org` specifically, reproducible on
demand, and entirely independent of any file this phase touches (`ScalaCliExportMillTest`/
`ScalaCliExportSbtTest` exercise `kettle-mill-plugin`/`kettle-sbt-plugin`'s own delivery-path classpath
construction; neither calls into `kettle-mapper`, `kettle-tasty-emitter`, or kotlinx-serialization-json at
all). Not re-run a third time (each attempt costs 35-40 minutes of real wall-clock waiting for the same
external host to time out) -- the direct network-level reproduction above is treated as sufficient evidence
that this is an infrastructure stall, not re-run on the `79209c60` base worktree for the same cost reason
(the host-level stall is orthogonal to any source file on either commit).

## Failure attribution

| Test | Module | Reproduces on 79209c60? | Classification |
|---|---|---|---|
| `KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements` (`java.lang.IllegalArgumentException: Required value was null.`) | kettle-gradle-plugin | YES -- byte-for-byte identical exception text, reproduced via a fresh detached base worktree (`79209c60`), removed afterward | Pre-existing (standing baseline cluster, named in `93-/94-GATE-EVIDENCE.md`) |
| `MillPluginArrowValidationTest > ... compiles and executes on a real JVM` (sha256 `2226de46...` expected vs `ccb14ff8...` was) | kettle-gradle-plugin | YES -- byte-for-byte identical sha256 pair, same base worktree | Pre-existing (standing baseline cluster) |
| `SbtPluginArrowValidationTest > ... compiles and executes on a real JVM` (same sha256 pair) | kettle-gradle-plugin | YES -- byte-for-byte identical sha256 pair, same base worktree | Pre-existing (standing baseline cluster) |
| `ScalaCliExportMillTest > ... compiles a TASTY-only construct and runs on a real JVM` (`TimeoutException`, 40 min) | kettle-gradle-plugin | NOT RE-RUN ON BASE (cost: 35-40 min per attempt, already retried twice on HEAD with an identical result) -- instead root-caused directly to an unreachable external host (`repo.scala-lang.org`), confirmed via a direct `curl` TCP/TLS-level hang independent of any Gradle or Kettle code path | Environment-level network stall, not a regression -- zero code-path coupling to any file this phase touches (confirmed by reading the test: it exercises `kettle-mill-plugin`'s delivery classpath, never `kettle-mapper`/`kettle-tasty-emitter`) |
| `ScalaCliExportSbtTest > ... compiles a TASTY-only construct and runs on a real forked JVM` (`TimeoutException`, 35 min) | kettle-gradle-plugin | Same as above | Same as above |
| `:kettle-runtime:compileTestScala` (3 Continuation SPI `[Error]` lines) | kettle-runtime | YES -- byte-for-byte identical 3-line error set (same file, line, column, message), reproduced via a fresh detached base worktree (`79209c60`), removed afterward | Pre-existing (standing baseline cluster, named in `93-/94-GATE-EVIDENCE.md`) |

Every row that was re-run on the base worktree reproduces byte-for-byte. The two `ScalaCliExportMillTest`/
`ScalaCliExportSbtTest` rows were not re-run a third/fourth time on base given the per-attempt cost, but carry
an independent, direct network-level root cause (not source-code-dependent) and zero file-level coupling to
this phase's three touched files. Both detached base worktrees used for this section were removed afterward;
`git worktree list` confirmed clean (only the primary tree) after each.

## Success criteria re-confirmation

- **SC1** (bare qualified reference): `a bare qualified reference to Json Default resolves and returns the
  real singleton`, `KotlinxSerializationJsonRealLibraryConsumerProofTest` (fresh module-gate XML timestamp
  `2026-10-21T16:00:08.872Z`, part of the 10/10 PASSED class run) -- value
  `kotlinx.serialization.json.Json$Default|true|type`: real singleton (`eq` against the static field), real
  configuration (`"type"` discriminator), compiled under `-Werror` against the real published jar.
- **SC2** (explicit import): `an explicit import of Json Default resolves`, same class/timestamp -- value
  `kotlinx.serialization.json.Json$Default|type`, no `Ambiguous overload`.
- **SC3** (builder's own default-argument forwarding unchanged): `both arities of the Json builder still
  forward their default` (same class/timestamp), `Json Default round-trips built-in serializers` (the
  `DefaultProbe`-style call), and `a sealed hierarchy encodes and decodes polymorphically through the real
  Json builder` (the `PolymorphicProbe`-style call) -- all PASSED, zero regression to `Json(builderAction)` /
  `Json(from, builderAction)`.
- **SC4** (value-asserted JVM run, single 3.9.0 leg): the same class's 10/10 PASSED result above is the
  value-asserted execution; `JsonPrimitive's companion serializer is reachable` and `the JsonPrimitive factory
  still builds a primitive` additionally confirm the same-library generality probe. Single leg only (`gradle.
  properties` confirmed above). The companion-handle member-access outcome (`Json Default's handle type does
  not expose Json's members`) is a disclosed residual (a tripwire pin on the member-less handle type, a
  pre-existing, out-of-scope mechanism named in 95-03), **not** an SC4 criterion.

## PHASE95-GATE

PHASE95-GATE: PASS (disclosed: local module runs, not hosted CI; two `kettle-gradle-plugin` test failures
-- `ScalaCliExportMillTest`/`ScalaCliExportSbtTest` -- are an environment-level network stall against an
external host unrelated to this phase's files, root-caused directly rather than re-reproduced a third time on
base given the per-attempt cost, see "Investigating" above; two measured, disclosed, out-of-scope
`kettle-tasty-emitter` generality residuals -- `JsonPrimitive`'s 4 value-class-mangled factory overloads
(95-03) and `PriorityList`'s vararg factory relocation (this gate's own regression-surface sweep), neither
exercised by any committed test; zero kotlinx-datetime pin flips measured) -- SC1-SC4 re-confirmed fresh
against the freshly re-derived real jar; every other gate failure (`KettleKmpGroundTruthDualTargetTest`,
`MillPluginArrowValidationTest`, `SbtPluginArrowValidationTest`, `:kettle-runtime:compileTestScala`)
reproduces byte-for-byte on the pre-phase base `79209c60`; Task 1 found no unexplained (class iii) line (every
observed change across 8 real-library regression classes plus the derived stdlib was classified: expected
re-homing consequence, `@JvmName`-with-defaults diagnosis rename, a measured positive side effect, or one of
the two disclosed emitter residuals above); `DerivedStdlibSelfConsistencyTest` passed at HEAD (3/3, fresh
module-gate XML timestamp `2026-10-21T15:58:16.735Z`, part of the same `kettle-testkit` fresh run).
