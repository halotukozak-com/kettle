---
phase: 32-requestbody-fidelity-bytearray-abstract
plan: 01
subsystem: testing
tags: [kotlin, scala3, tasty, bytearray, abstract-flags, fixture, kettle-testkit, requestbody, okhttp]

requires:
  - phase: 31-data-object-derivation
    provides: "the synthetic-fixture + real-library consumer-proof pairing pattern (dataObjectFixture / DataObjectEvidence / DataObjectFixtureTest), reused verbatim in shape"
  - phase: 30-corrupted-classfile-root-cause-fix
    provides: "okhttpProbe configuration (reused verbatim), DerivedTastyInspector, CorruptEvidence template, OkHttpConsumerProofTest record-before-assert convention"
provides:
  - "a THIRTEENTH plain-kotlinc fixture source set requestBodyFixture (package kettle.requestbody): ByteBody (3-overload String/ByteArray/IntArray create cluster), AllArrays (one method per all 8 Kotlin primitive-array types), AbstractBody (abstract/open/final methods + constructor-val + class-body-val on a plain non-data class)"
  - "kettle-testkit/build.gradle.kts wiring: requestBodyFixture SourceSet + Jar + consumable elements, two -D properties (kettle.requestBodyFixture.jar, kettle.requestBodyEvidence.dir); okhttpProbe reused verbatim"
  - "RequestBodyEvidence recorder scoped to Phase 32's own evidence dir"
  - "RequestBodyFixtureTest — the synthetic SC1/SC2/SC3 regression bar, RED for both root causes, with committed quotable evidence (derivation report incl. skipped list, both RED signatures, the full needs-to-be-abstract block)"
affects: [32-02, 32-03, 32-04, 32-05, 32-06]

tech-stack:
  added: []
  patterns:
    - "parallel plain-kotlinc fixture source set with a package distinct from every prior fixture (kettle.requestbody), mirroring Phase 30/31"
    - "per-phase evidence recorder object twinned from the prior phase's, scoped to the phase's own evidence/ dir with ScalaOracle.scalaVersion baked into file names"
    - "record-before-assert in every @Test; explicit 'failed for a reason OTHER than the root-caused signature -> STOP and investigate' guard on the RED methods"

key-files:
  created:
    - kettle-testkit/src/requestBodyFixture/kotlin/kettle/requestbody/ByteBody.kt
    - kettle-testkit/src/requestBodyFixture/kotlin/kettle/requestbody/AllArrays.kt
    - kettle-testkit/src/requestBodyFixture/kotlin/kettle/requestbody/AbstractBody.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyEvidence.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyFixtureTest.kt
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-01-fixture-javap.txt
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-01-fixture-red-scala-3.8.4.txt
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "isAbstract on Scala3DefDef/Scala3ValDef was NOT added in this plan — the PLAN's task list and constraints put it in 32-04; this plan is fixture/test-infra only, zero src/main changes"
  - "method 5's Scala subclass overrides kindLike as `override val` (not the plan snippet's `override def`) — the derived TASTY models the Kotlin property as a Scala val"
  - "method 4's dotc RED surface is a `Required: kotlin.ByteArray` type-mismatch, not the `kotlin.type.<X>Array` MissingType wording — same missing BUILTINS entry, recorded explicitly per the plan's 'confirm, do not assume' instruction"

patterns-established:
  - "requestBodyFixture: THIRTEENTH parallel fixture source set, package kettle.requestbody"
  - "RequestBodyEvidence: Phase 32's own per-matrix-leg recorder"

requirements-completed: []

duration: 45min
completed: 2026-09-10
---

# Phase 32 Plan 01: RequestBody Fidelity — Wave-0 Synthetic Scaffolding Summary

**A thirteenth plain-kotlinc `requestBodyFixture` source set carrying both bugs' real triggering shapes, its build wiring (okhttpProbe reused verbatim), a phase-scoped evidence recorder, and `RequestBodyFixtureTest` — the synthetic SC1/SC2/SC3 bar that lands RED for exactly the two independently root-caused reasons (`kotlin.type.ByteArray` unresolvable references; six concrete members wrongly marked abstract), with both anti-vacuity guards green from day one.**

## Performance

- **Duration:** ~45 min
- **Started:** 2026-09-10T04:25Z (approx)
- **Completed:** 2026-09-10T05:05Z (approx)
- **Tasks:** 3
- **Files modified:** 8 (7 created, 1 modified)

## Accomplishments

- `requestBodyFixture` plain-kotlinc source set (package `kettle.requestbody`, distinct from every prior fixture package) with three fixture files, its bytecode `javap`-measured to genuinely be the shapes it claims.
- `kettle-testkit/build.gradle.kts` wiring added (SourceSet + Jar + consumable elements + one stdlib dependency + `inputs.files` + two `-D` properties); `okhttpProbe` reused verbatim — occurrence count captured as **6** before editing and **6** after; no pre-existing fixture source set, probe configuration or `-D` property edited, renamed or reordered.
- `RequestBodyEvidence` recorder — structural twin of `DataObjectEvidence`, scoped to Phase 32's own `evidence/` dir.
- `RequestBodyFixtureTest` (589 lines, 6 `@Test` methods) drives the REAL production `DerivedJarAssembler.assemble` + real scalac 3.8.4 `-Werror` + real JVM execution. Exit 1, exactly 4 failures (methods 2/3/4/5); methods 1 and 6 (anti-vacuity guards) pass.
- Zero `src/main` changes in any module; `kettle-metadata-frontend` untouched; no requirement ticked.

## Task Commits

1. **Task 1: requestBodyFixture source set + build wiring** — `50356ac` (test)
2. **Task 2: RequestBodyEvidence recorder** — `6b5230e` (test)
3. **Task 3: RequestBodyFixtureTest (lands RED)** — `5c54f87` (test)

**Plan metadata:** _this commit_ (docs)

## Files Created/Modified

- `kettle-testkit/src/requestBodyFixture/kotlin/kettle/requestbody/ByteBody.kt` — BYTEARRAY-01/SC1+SC2 synthetic trigger; companion `create(String)`/`create(ByteArray)`/`create(IntArray)` cluster on an `open class`.
- `kettle-testkit/src/requestBodyFixture/kotlin/kettle/requestbody/AllArrays.kt` — Pitfall 3 bar at rung 3; one `object` method per all eight Kotlin primitive-array types.
- `kettle-testkit/src/requestBodyFixture/kotlin/kettle/requestbody/AbstractBody.kt` — ABSTRACT-01/SC3 synthetic trigger; abstract / open-with-body / final methods + constructor `val` + class-body `val` on a PLAIN (non-`data`) class.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyEvidence.kt` — Phase 32's per-matrix-leg evidence recorder.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyFixtureTest.kt` — the synthetic regression bar (6 `@Test`, `@Timeout` 20m each, record-before-assert, `ConsumerJarOracle.compileAgainst`/`run`, never `assertRoundTrips`).
- `kettle-testkit/build.gradle.kts` — `requestBodyFixture` wiring (additions only).
- `.planning/phases/.../evidence/32-01-fixture-javap.txt` — measured `javap -p` of all three fixture classes.
- `.planning/phases/.../evidence/32-01-fixture-red-scala-3.8.4.txt` + six per-method `RequestBodyEvidence` recordings — the committed RED evidence.

---

## VERBATIM: Fixture file sources

### `kettle-testkit/src/requestBodyFixture/kotlin/kettle/requestbody/ByteBody.kt`

```kotlin
package kettle.requestbody

/**
 * Phase 32 / 32-01 (BYTEARRAY-01) — ROADMAP Phase 32 Success Criteria 1 & 2.
 * ...(KDoc: control overload, poisoning mechanism, real okhttp3.RequestBody$Companion javap)...
 */
open class ByteBody(val label: String) {
    fun describe(): String = label

    companion object {
        fun create(text: String): ByteBody = ByteBody("s:$text")

        fun create(bytes: ByteArray): ByteBody = ByteBody("b:${bytes.size}")

        fun create(ints: IntArray): ByteBody = ByteBody("i:${ints.size}")
    }
}
```

### `kettle-testkit/src/requestBodyFixture/kotlin/kettle/requestbody/AllArrays.kt`

```kotlin
package kettle.requestbody

/**
 * Phase 32 / 32-01 (BYTEARRAY-01) — 32-RESEARCH.md § "Common Pitfalls" Pitfall 3, at rung 3.
 * ...(KDoc: 8 rows not 1, mechanical whole-table guard)...
 */
object AllArrays {
    fun bytes(a: ByteArray): Int = a.size

    fun ints(a: IntArray): Int = a.size

    fun longs(a: LongArray): Int = a.size

    fun shorts(a: ShortArray): Int = a.size

    fun floats(a: FloatArray): Int = a.size

    fun doubles(a: DoubleArray): Int = a.size

    fun booleans(a: BooleanArray): Int = a.size

    fun chars(a: CharArray): Int = a.size
}
```

### `kettle-testkit/src/requestBodyFixture/kotlin/kettle/requestbody/AbstractBody.kt`

```kotlin
package kettle.requestbody

/**
 * Phase 32 / 32-01 (ABSTRACT-01) — ROADMAP Phase 32 Success Criterion 3.
 * ...(KDoc: member-by-member mapping to real okhttp3.RequestBody javap; STAY-abstract vs
 * become-NON-abstract; deliberately NOT a data class — PARAM-tag exemption)...
 */
abstract class AbstractBody(val tag: String) {
    abstract fun contentTypeLike(): String

    abstract fun writeToLike(sink: StringBuilder)

    abstract val kindLike: String

    open fun contentLengthLike(): Long = -1L

    open fun isDuplexLike(): Boolean = false

    open fun isOneShotLike(): Boolean = false

    fun sha256Like(): String = "sha256:$tag"

    val derivedLabel: String = "label:$tag"
}
```

(Full KDoc headers are in the committed files; abbreviated here for length. The `evidence/32-01-fixture-javap.txt` records the exact commands and the jar path.)

---

## VERBATIM: `kettle-testkit/build.gradle.kts` diff (additions only, no deletions)

```diff
@@ -502,6 +502,30 @@ val dataObjectFixtureElements =
     }
 artifacts.add(dataObjectFixtureElements.name, dataObjectFixtureJar)
 
+// Phase 32 / 32-01 (BYTEARRAY-01, ABSTRACT-01): a THIRTEENTH, PARALLEL plain-kotlinc fixture (package
+// kettle.requestbody, distinct from every prior fixture package) carrying BOTH of this phase's bugs'
+// real triggering shapes: an overloaded String/ByteArray/IntArray `create(...)` cluster mirroring
+// okhttp3.RequestBody.Companion's own 15-overload shape, a method-per-primitive-array-type cluster
+// (32-RESEARCH.md Pitfall 3 -- all EIGHT types, not just ByteArray), and an abstract/open/final/property
+// cluster mirroring okhttp3.RequestBody's own measured javap shape.
+// Phases 19-24's, Phase 30's and Phase 31's fixture source sets are frozen evidence and are NOT edited.
+val requestBodyFixture: SourceSet = sourceSets.create("requestBodyFixture")
+
+val requestBodyFixtureJar =
+    tasks.register<Jar>("requestBodyFixtureJar") {
+        group = "build"
+        description = "Packages the plain-kotlinc RequestBody-shaped fixture (kettle.requestbody.*) Phase 32 consumes."
+        archiveClassifier.set("request-body-fixture")
+        from(requestBodyFixture.output)
+    }
+
+val requestBodyFixtureElements =
+    configurations.create("requestBodyFixtureElements") {
+        isCanBeConsumed = true
+        isCanBeResolved = false
+    }
+artifacts.add(requestBodyFixtureElements.name, requestBodyFixtureJar)
+
 // Phase 31 / 31-01 (DATAOBJ-02): a resolvable, non-consumable configuration exposing the REAL published
@@ -571,6 +595,7 @@ dependencies {
     "reachFixtureImplementation"(kotlin("stdlib"))
     "corruptFixtureImplementation"(kotlin("stdlib"))
     "dataObjectFixtureImplementation"(kotlin("stdlib"))
+    "requestBodyFixtureImplementation"(kotlin("stdlib"))
 
@@ -611,6 +636,7 @@ tasks.test {
     inputs.files(okhttpProbe).withPropertyName("okhttpProbeFiles")
     inputs.files(dataObjectFixtureJar).withPropertyName("dataObjectFixtureJar")
     inputs.files(http4kProbe).withPropertyName("http4kProbeFiles")
+    inputs.files(requestBodyFixtureJar).withPropertyName("requestBodyFixtureJar")
     jvmArgumentProviders.add(
@@ -653,6 +679,12 @@ tasks.test {
                     rootProject.layout.projectDirectory
                         .dir(".planning/phases/31-data-object-derivation/evidence")
                         .asFile.absolutePath,
+                "-Dkettle.requestBodyFixture.jar=" +
+                    requestBodyFixtureJar.get().archiveFile.get().asFile.absolutePath,
+                "-Dkettle.requestBodyEvidence.dir=" +
+                    rootProject.layout.projectDirectory
+                        .dir(".planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence")
+                        .asFile.absolutePath,
             )
         },
     )
```

`grep -c 'okhttpProbe' kettle-testkit/build.gradle.kts` == **6** before and after (no second okhttp probe configuration created).

---

## VERBATIM: `javap -p` of the three fixture classes (`evidence/32-01-fixture-javap.txt`)

```
================ javap -p kettle/requestbody/ByteBody$Companion.class ================
Compiled from "ByteBody.kt"
public final class kettle.requestbody.ByteBody$Companion {
  private kettle.requestbody.ByteBody$Companion();
  public final kettle.requestbody.ByteBody create(java.lang.String);
  public final kettle.requestbody.ByteBody create(byte[]);
  public final kettle.requestbody.ByteBody create(int[]);
  public kettle.requestbody.ByteBody$Companion(kotlin.jvm.internal.DefaultConstructorMarker);
}

================ javap -p kettle/requestbody/AllArrays.class ================
Compiled from "AllArrays.kt"
public final class kettle.requestbody.AllArrays {
  public static final kettle.requestbody.AllArrays INSTANCE;
  private kettle.requestbody.AllArrays();
  public final int bytes(byte[]);
  public final int ints(int[]);
  public final int longs(long[]);
  public final int shorts(short[]);
  public final int floats(float[]);
  public final int doubles(double[]);
  public final int booleans(boolean[]);
  public final int chars(char[]);
  static {};
}

================ javap -p kettle/requestbody/AbstractBody.class ================
Compiled from "AbstractBody.kt"
public abstract class kettle.requestbody.AbstractBody {
  private final java.lang.String tag;
  private final java.lang.String derivedLabel;
  public kettle.requestbody.AbstractBody(java.lang.String);
  public final java.lang.String getTag();
  public abstract java.lang.String contentTypeLike();
  public abstract void writeToLike(java.lang.StringBuilder);
  public abstract java.lang.String getKindLike();
  public long contentLengthLike();
  public boolean isDuplexLike();
  public boolean isOneShotLike();
  public final java.lang.String sha256Like();
  public final java.lang.String getDerivedLabel();
}

================ javap -p kettle/requestbody/ByteBody.class ================
Compiled from "ByteBody.kt"
public class kettle.requestbody.ByteBody {
  public static final kettle.requestbody.ByteBody$Companion Companion;
  private final java.lang.String label;
  public kettle.requestbody.ByteBody(java.lang.String);
  public final java.lang.String getLabel();
  public final java.lang.String describe();
  static {};
}
```

Confirmations: three `create` descriptors (`java.lang.String` / `byte[]` / `int[]`); all eight primitive-array parameter types on `AllArrays`; `abstract` on exactly `contentTypeLike()` / `writeToLike(java.lang.StringBuilder)` / `getKindLike()`; NO `abstract` and NO `final` on `contentLengthLike()` / `isDuplexLike()` / `isOneShotLike()`; `final` on `sha256Like()` / `getTag()` / `getDerivedLabel()`.

---

## VERBATIM: the six per-method verdicts

```
1. the requestBody fixture jar carries the measured primitive-array descriptors and abstract flags   PASSED
2. all three ByteBody create overloads resolve and execute                                            FAILED
3. the clean String overload alone is poisoned today and clean after the fix                          FAILED
4. all eight primitive array types resolve and execute                                                FAILED
5. a Scala subclass implements only the genuinely abstract members                                    FAILED
6. a Scala subclass that omits a genuinely abstract member is still rejected                           PASSED
```

`./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.RequestBodyFixtureTest"` → exit **1**, 4 failed (methods 2, 3, 4, 5). Matches 32-01-PLAN.md § verification step 3 exactly.

---

## VERBATIM: pre-fix derivation report (`evidence/32-01-fixture-red-scala-3.8.4.txt`)

Derivation does NOT throw.

```
report: patched=3  created=0  alreadyAttributed=0  runtimeBacking.backed=4  runtimeBacking.skipped=10

frontEndDiagnostics (1):
  MetadataDiagnostic(subject=kotlin/Unit, reason=unresolved classifier on the classpath, location=AbstractBody.kt)

mapperUnsupported (0)

derived .tasty entries (3):
  kettle/requestbody/AbstractBody.tasty
  kettle/requestbody/AllArrays.tasty
  kettle/requestbody/ByteBody.tasty

skipped (10):
  kettle: kettle/requestbody/AllArrays$.bytes expected kettle/requestbody/AllArrays.bytes(Lkotlin/ByteArray;)I, but that host declares under 'bytes': [bytes([B)I]
  kettle: kettle/requestbody/AllArrays$.ints expected kettle/requestbody/AllArrays.ints(Lkotlin/IntArray;)I, but that host declares under 'ints': [ints([I)I]
  kettle: kettle/requestbody/AllArrays$.longs expected kettle/requestbody/AllArrays.longs(Lkotlin/LongArray;)I, but that host declares under 'longs': [longs([J)I]
  kettle: kettle/requestbody/AllArrays$.shorts expected kettle/requestbody/AllArrays.shorts(Lkotlin/ShortArray;)I, but that host declares under 'shorts': [shorts([S)I]
  kettle: kettle/requestbody/AllArrays$.floats expected kettle/requestbody/AllArrays.floats(Lkotlin/FloatArray;)I, but that host declares under 'floats': [floats([F)I]
  kettle: kettle/requestbody/AllArrays$.doubles expected kettle/requestbody/AllArrays.doubles(Lkotlin/DoubleArray;)I, but that host declares under 'doubles': [doubles([D)I]
  kettle: kettle/requestbody/AllArrays$.booleans expected kettle/requestbody/AllArrays.booleans(Lkotlin/BooleanArray;)I, but that host declares under 'booleans': [booleans([Z)I]
  kettle: kettle/requestbody/AllArrays$.chars expected kettle/requestbody/AllArrays.chars(Lkotlin/CharArray;)I, but that host declares under 'chars': [chars([C)I]
  kettle: kettle/requestbody/ByteBody$.create expected kettle/requestbody/ByteBody$Companion.create(Lkotlin/ByteArray;)Lkettle/requestbody/ByteBody;, but that host declares under 'create': [create(Ljava/lang/String;)Lkettle/requestbody/ByteBody;, create([B)Lkettle/requestbody/ByteBody;, create([I)Lkettle/requestbody/ByteBody;]
  kettle: kettle/requestbody/ByteBody$.create expected kettle/requestbody/ByteBody$Companion.create(Lkotlin/IntArray;)Lkettle/requestbody/ByteBody;, but that host declares under 'create': [create(Ljava/lang/String;)Lkettle/requestbody/ByteBody;, create([B)Lkettle/requestbody/ByteBody;, create([I)Lkettle/requestbody/ByteBody;]
```

32-03 must drive `skipped` to empty for the `kettle/requestbody/` entries ("one root cause, two symptoms" — 32-RESEARCH.md § Bug 1 step 7).

---

## VERBATIM: RED signature 1 — BYTEARRAY-01 (methods 2, 3, 4)

Method 2 (all three overloads, real scalac 3.8.4):

```
-- Error: ByteBodyConsumer.scala:5:32
5 |    kettle.requestbody.ByteBody.create("hello").describe() + "|" +
  |                                ^
  |      Cannot resolve reference to type kotlin.type.IntArray.
  |      The classfile defining the type might be missing from the classpath.
```

Method 3 (ONLY the clean `create("hello")` call — the SC2 poisoning control):

```
-- Error: ByteBodyCleanConsumer.scala:4:50
4 |  def run(): String = kettle.requestbody.ByteBody.create("hello").describe()
  |                                                  ^
  |      Cannot resolve reference to type kotlin.type.IntArray.
  |      The classfile defining the type might be missing from the classpath.
```

Method 4 (non-overloaded `AllArrays` calls — same missing `Scala3TypeMapping.BUILTINS` entry, surfaced as a parameter type-mismatch because resolution gets further):

```
-- [E007] Type Mismatch Error: AllArraysConsumer.scala:6:12
6 |    o.bytes(Array[Byte](1)).toString + "|" +
  |            ^^^^^^^^^^^^^^
  |       Found:    Array[Byte]
  |       Required: kotlin.ByteArray
  |       Note that I could not resolve reference kotlin.ByteArray.
  |       The classfile defining the type might be missing from the classpath
```

---

## VERBATIM: RED signature 2 — ABSTRACT-01 (method 5), the full `needs to be abstract` block

```
-- Error: AbstractBodyConsumer.scala:3:6
3 |class MyBody extends kettle.requestbody.AbstractBody("t1") {
  |      ^^^^^^
  |     class MyBody needs to be abstract, since:
  |     it has 6 unimplemented members.
  |     /** As seen from class MyBody, the missing signatures are as follows.
  |      *  For convenience, these are usable as stub implementations.
  |      */
  |       def contentLengthLike(): Long = ???
  |       val derivedLabel: String = ???
  |       def isDuplexLike(): Boolean = ???
  |       def isOneShotLike(): Boolean = ???
  |       def sha256Like(): String = ???
  |       val tag: String = ???
```

Wrongly listed as unimplemented: `[contentLengthLike, isDuplexLike, isOneShotLike, sha256Like, tag, derivedLabel]`.
Correctly NOT listed (the override satisfied them): `contentTypeLike`, `writeToLike`, `kindLike`.
Method 6 (anti-vacuity) PASSES: a subclass omitting the genuinely-abstract `kindLike` is still rejected with `kindLike` named.

---

## Decisions Made

- **`isAbstract` field NOT added this plan.** 32-01-PLAN.md's `<tasks>` contains only fixture, evidence recorder and test; its `<constraints>` state "No `src/main` in ANY module changes in this plan" and "the `isAbstract` threading ... [is] 32-04's". `.planning/32-VALIDATION.md` § "Wave 0 Requirements" lists the `Scala3Tree.kt` change as a Wave-0 item, but the plan defers it to 32-04. Followed the PLAN. `git diff --name-only -- '*/src/main/*'` prints nothing.
- **`okhttpProbe` reused verbatim** — occurrence count captured (`grep -c` == 6) before the first edit and re-asserted == 6 after. No second okhttp-resolving configuration.
- **Sequential builds only** — every Gradle invocation ran to completion before the next; no `ExternalLauncher.launch()` hang observed.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] method 5's Scala subclass overrides `kindLike` as `override val`, not `override def`**
- **Found during:** Task 3 (RequestBodyFixtureTest)
- **Issue:** The plan's `<action>` Scala snippet writes `override def kindLike: String = "k"`. Real scalac 3.8.4 rejects that with `[E164] error overriding value kindLike in class AbstractBody ... method kindLike ... needs to be a stable, immutable value` — the derived TASTY models the Kotlin `abstract val kindLike` as a Scala `val`, so it must be overridden with a `val`. Left as `def`, method 5 failed for TWO reasons (the E164 mismatch AND the needs-to-be-abstract block), muddying "fail for the root-caused reason and no other".
- **Fix:** `override val kindLike: String = "k"` in both method 5 and method 6's Scala sources.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyFixtureTest.kt`
- **Verification:** method 5 now fails only on the unconditional `needs to be abstract` assertion listing exactly the six concrete members; method 6 still correctly rejects the `kindLike`-omitting subclass.
- **Committed in:** `5c54f87` (Task 3 commit)

**2. [Rule 1 - Bug] method 4's RED signature detection broadened; the dotc surface differs from 32-RESEARCH.md's wording**
- **Found during:** Task 3 (RequestBodyFixtureTest)
- **Issue:** 32-RESEARCH.md § Bug 1 step 4 measured `Cannot resolve reference to type kotlin.type.<X>Array` against the *overloaded* `create` cluster. For method 4's *non-overloaded* `AllArrays.bytes(...)` call, real scalac 3.8.4 instead reports `[E007] Found: Array[Byte] Required: kotlin.ByteArray` + `Note that I could not resolve reference kotlin.ByteArray`. The initial `missingTypeSignature` regex only matched the `kotlin.type.` form, so method 4's "STOP and investigate" guard fired spuriously (treating the same root cause as an unrelated failure).
- **Fix:** `missingTypeSignature` now also matches `(?:could not resolve reference|Required:)\s+kotlin\.(\w*Array)`. Both forms are the same missing `Scala3TypeMapping.BUILTINS` entry. Recorded explicitly in `evidence/32-01-fixture-red-scala-3.8.4.txt` per the plan's own "confirm, do not assume — if what you measure differs, record what you actually measured" instruction.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyFixtureTest.kt`
- **Verification:** method 4 now lands RED on `assertTrue(result.success)` (the correct Wave-0 RED) with signature `unresolvable reference kotlin.ByteArray` recorded, not on the STOP guard.
- **Committed in:** `5c54f87` (Task 3 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 — test-source correctness so the RED lands for exactly the root-caused reason).
**Impact on plan:** No scope change. Both keep `RequestBodyFixtureTest` RED for precisely the two documented root causes and no other. Zero `src/main` impact.

## Issues Encountered

- The plan's own `<verify>` `<automated>` one-liners use `test "$(... | wc -l)" = "0"`, which fails on macOS because BSD `wc -l` emits leading whitespace (`"       0" != "0"`). Confirmed by normalising with `tr -d ' '`: `git diff --name-only -- '*/src/main/*'` and `-- kettle-metadata-frontend` both genuinely print nothing. Not a real failure — a portability quirk in the verify string. All acceptance criteria genuinely met.
- `frontEndDiagnostics` carries one benign entry: `kotlin/Unit` unresolved classifier on `AbstractBody.kt` (`writeToLike(...)` returns `Unit`, a known unbacked Kotlin builtin). Derivation completes; not in scope for this phase.

## User Setup Required

None.

## Next Phase Readiness

- Wave-0 synthetic half complete and RED for both root causes, with quotable committed evidence.
- 32-02 adds the real-`okhttp-jvm` half (`RequestBodyConsumerProofTest`, reusing `okhttpProbe` verbatim) plus the measured dependency-scoped-gate split.
- 32-03 (BYTEARRAY fix) must turn methods 2/3/4 green and drive the 10-entry `skipped` list to empty for `kettle/requestbody/`.
- 32-04 (ABSTRACT fix) must turn method 5 green (its unconditional concrete-members assertion) while keeping method 6 red-on-omission.
- No blockers.

## Self-Check: PASSED

All 8 claimed files exist on disk; all 3 task commits (`50356ac`, `6b5230e`, `5c54f87`) present in `git log`.

---
*Phase: 32-requestbody-fidelity-bytearray-abstract*
*Completed: 2026-09-10*
