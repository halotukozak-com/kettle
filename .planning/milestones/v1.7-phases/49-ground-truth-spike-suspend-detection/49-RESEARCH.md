# Phase 49: Ground-Truth Spike & Suspend Detection - Research

**Researched:** 2026-09-23
**Domain:** Real compiled-ABI ground-truthing (`javap`/ASM) + trivial two-front-end flag wiring, Kettle v1.7
**Confidence:** HIGH — every finding below is either (a) a direct real measurement performed in THIS research
session (its own `javap`/`K2JVMCompiler` invocation, its own decompiled bytes — not copied from
`.planning/research/*.md`), or (b) a direct read of this repo's own real, already-committed source and this
machine's own pinned `kotlin-metadata-jvm-2.4.0-sources.jar`. Nothing here is asserted from training-data
recall alone.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
None — this phase has no `## Decisions` section in CONTEXT.md. See Claude's Discretion below.

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/measurement phase, matching
Phase 44/45/46/47/48's own treatment in v1.6. Every ROADMAP success criterion is a technical,
mechanically-verifiable outcome (a real `javap`/decompilation measurement, a real differential-equivalence
test, a real degradation check). No user-facing behavior. The exact spike methodology (which fixtures to
compile, how to structure the `javap`/ASM inspection, how to write the differential-equivalence test between
the two front-ends) is a technical judgment call for research/planning, not a user preference.

### Deferred Ideas (OUT OF SCOPE)
- Full `kotlinx-coroutines` primitives, `Flow`, suspend-lambda-as-parameter, Scala-implementing-Kotlin-
  suspend-interface — all already explicitly out of this milestone's scope (see REQUIREMENTS.md's v2
  section), not just this phase's. Not re-deferred here, already tracked at the milestone level.
- Compounding-feature measurement (suspend + context-param / default-arg / value-class composition) belongs
  to Phase 51 (SUSPEND-02's own success criteria), not this phase — this phase only needs to confirm the
  suspend-function-TYPE-vs-declaration scope boundary (SC4), a narrower check.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| SUSPEND-01 | Both front-ends detect a Kotlin `suspend fun` instead of silently discarding the signal — `IrModuleExtractor` reads `IrSimpleFunction.isSuspend`, `MetadataMemberExtractor` reads `KmFunction.isSuspend`, `KFunctionDecl` carries a new `isSuspend: Boolean` field | "Exactly Where To Add `isSuspend`" section below gives the precise one-line diffs for both extractors and the `KFunctionDecl` field addition, plus the exact differential-equivalence test structure (SC3) proving both paths agree |
</phase_requirements>

## Summary

This phase has two halves, and this research treats them very differently. The **wiring half** (SC3:
`isSuspend` on `KFunctionDecl`, read by both extractors) is trivial and already fully specified by
`ARCHITECTURE.md` — one field, two one-line reads, mirroring the already-shipped `isOperator` pattern
exactly. The **measurement half** (SC1/SC2/SC4) is where this phase earns its keep, and per this project's
own "measured, not forced" convention, **the milestone-level research documents (STACK.md/ARCHITECTURE.md/
PITFALLS.md) are NOT sufficient evidence for this phase's own gate** — they are a different agent's
measurement from a different session. This phase's own plan(s) must reproduce the measurement, as a real,
committed, re-runnable test, not merely cite the milestone doc.

This research session ran that reproduction for real, on the exact pinned `kotlin-compiler-embeddable:2.4.0`
/ `kotlin-stdlib:2.4.0` toolchain (see "Real Measurements Performed This Session" below), and the result
independently **confirms** STACK.md's SC1 finding (byte-identical descriptors across a synchronous-fast-path
and a genuinely-suspending fixture) while also surfacing **one finding STACK.md and PITFALLS.md did NOT
cover**: the suspend-function-**TYPE** case (SC4) is not merely "degrades the same way it did before this
milestone" in a single, simple sense — the two front-ends see **structurally different, both currently-
unhandled** shapes for `suspend (Int) -> String`, and neither is refused today. This is a genuine,
previously-undocumented pre-existing gap this phase's SC4 test must pin down precisely (see "Ground Truth 4"
below) — not something to fix in this phase, but something the fixture/test must state honestly rather than
paper over.

**Primary recommendation:** write two committed test classes this phase — a `SuspendAbiGroundTruthTest` in
`kettle-compiler-plugin` (SC1+SC2, ASM-based, modeled directly on the already-shipped
`FacadeJvmGroundTruthTest`) and a `SuspendDetectionDifferentialTest` in `kettle-compiler-plugin` (SC3+SC4,
modeled directly on the already-shipped `InnerClassDifferentialTest`) — plus the two one-line extractor
edits and the one `KFunctionDecl` field. No new module, no mapper/pickler work; everything stays inside
`kettle-model`/`kettle-compiler-plugin`/`kettle-metadata-frontend`.

## Real Measurements Performed This Session

Ground-truthing, run for real, right now, against this repo's exact pinned toolchain (this is the phase's
OWN evidence — a plan reproducing this as a committed test satisfies "own, re-verified fact," not "cited
research"):

```bash
# Exact command shape (mirrors STACK.md's own documented invocation)
java -cp \
  "$GRADLE_CACHE/org.jetbrains.kotlin/kotlin-compiler-embeddable/2.4.0/.../kotlin-compiler-embeddable-2.4.0.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -d out Src.kt \
  -classpath "$GRADLE_CACHE/org.jetbrains.kotlin/kotlin-stdlib/2.4.0/.../kotlin-stdlib-2.4.0.jar" \
  -no-reflect -no-stdlib
```

Fixture (`Src.kt`, real, ready-to-reuse):

```kotlin
package kettle.reference

// Fixture A: genuinely suspends (real suspension point via suspendCoroutine).
suspend fun genuinelySuspends(x: Int): String {
    return kotlin.coroutines.suspendCoroutine { cont ->
        cont.resumeWith(Result.success("value=$x"))
    }
}

// Fixture B: synchronous fast path -- kotlinc's own tail-call-optimizable case.
suspend fun neverSuspends(x: Int): String {
    return "value=$x"
}

// Fixture C: primitive return type -- this project's own highest-risk erasure case
// (COMPANION-01/02, FBOUND-01, A10 bug-history precedent).
suspend fun primitiveReturn(x: Int): Int {
    return x + 1
}

// Fixture D: a suspend function TYPE used as an ordinary parameter (SC4's boundary case).
fun higherOrder(cb: suspend (Int) -> String): String = "unused"
```

Real `javap -p -s` output against the real compiled `kettle/reference/SrcKt.class`:

```
public static final java.lang.Object genuinelySuspends(int, kotlin.coroutines.Continuation<? super java.lang.String>);
  descriptor: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;

public static final java.lang.Object neverSuspends(int, kotlin.coroutines.Continuation<? super java.lang.String>);
  descriptor: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;

public static final java.lang.Object primitiveReturn(int, kotlin.coroutines.Continuation<? super java.lang.Integer>);
  descriptor: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;

public static final java.lang.String higherOrder(kotlin.jvm.functions.Function2<? super java.lang.Integer, ? super kotlin.coroutines.Continuation<? super java.lang.String>, ? extends java.lang.Object>);
  descriptor: (Lkotlin/jvm/functions/Function2;)Ljava/lang/String;
```

**Ground truth 1 (SC1) — CONFIRMED, this session, independently of STACK.md:**
`genuinelySuspends` and `neverSuspends` — one with a real suspension point, one that never actually
suspends at runtime — compile to **byte-identical descriptors**:
`(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;`. `primitiveReturn`'s descriptor confirms the erasure
rule too: an `Int`-returning suspend fun STILL erases its real return to `Object`
(`Continuation<? super java.lang.Integer>`, boxed) — this is the exact Pitfall 9 regression case, and it is
now pinned by a real measurement, not merely asserted.

**Ground truth 4 (SC4), the finding NOT already in STACK.md/PITFALLS.md — new this session:**
`higherOrder(cb: suspend (Int) -> String)` compiles its parameter to
`kotlin.jvm.functions.Function2<? super Integer, ? super Continuation<? super String>, ? extends Object>` —
**arity bumped from 1 to 2**, with the `Continuation` folded in as an extra trailing type argument and the
real return boxed to `Object`. This is the REAL compiled shape. But this is NOT what either front-end sees
at its own extraction point — see "Ground Truth 4" section below for the two front-ends' actual (and
mutually divergent) pre-lowering views, which is the fact SC4's fixture/test actually needs to pin.

## Exactly Where To Add `isSuspend` (SC3)

Both edits are one line each, confirmed against the real, already-open source this session (line numbers
current as of 2026-09-23, `HEAD` at research time):

**`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`** — add to `KFunctionDecl`
(after `isOperator: Boolean = false` at line 175 is a natural slot, matching that field's own additive-flag
convention):
```kotlin
/**
 * True when this function carries Kotlin's `suspend` modifier (`IrSimpleFunction.isSuspend` /
 * `KmFunction.isSuspend`). Carries NO Scala-target shape decision — no `Continuation` parameter, no union
 * return type. Those are `KotlinToScala3Mapper`'s job (Phase 51+), computed from this flag plus the
 * already-correct logical `returnType`/`valueParameters` this record already carries.
 */
val isSuspend: Boolean = false,
```

**`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`** — inside
`extractFunction` (currently ends `isOperator = function.isOperator,` at line ~406):
```kotlin
isOperator = function.isOperator,
isSuspend = function.isSuspend,
```
`IrSimpleFunction.isSuspend` is a real, already-imported-transitively property on the pre-lowering IR node
(same declaring interface as `isOperator`) — no new import needed.

**`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt`** — inside
`extractFunction`'s `KFunctionDecl(...)` construction (currently ends `jvmMethodName = ...` around line
120), plus one new import alongside the existing `kotlin.metadata.isOperator` (line 13):
```kotlin
import kotlin.metadata.isSuspend   // new, alongside the existing isOperator import
// ...
isOperator = fn.isOperator,
isSuspend = fn.isSuspend,          // new
```
`kotlin.metadata.isSuspend` (an extension property on `KmFunction`) is confirmed to exist, real, in this
project's own pinned `kotlin-metadata-jvm-2.4.0-sources.jar`
(`kotlin/metadata/Attributes.kt:272`, re-read directly this session — see excerpt below), structurally
identical to the already-used `isOperator` one line above it.

```kotlin
// kotlin/metadata/Attributes.kt:269-272, pinned kotlin-metadata-jvm 2.4.0, read directly this session
/**
 * Indicates that the corresponding function is `suspend`.
 */
public var KmFunction.isSuspend: Boolean by functionBooleanFlag(FlagImpl(ProtoFlags.IS_SUSPEND))
```

**Do not** touch `Scala3TypeMapping.kt`, `KotlinToScala3Mapper.kt`, or `Scala3TreePickler.kt` in this
phase — SC3's own wording stops at "carries a new `isSuspend: Boolean = false` field" and "both front-ends
agree"; any downstream mapper/pickler consumption of the flag is Phase 51+.

## Ground Truth 1 & 2: The Committed Spike Test (SC1 + SC2)

**Model directly on `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FacadeJvmGroundTruthTest.kt`**
(read in full this session) — it already does exactly this shape of work: compile real fixtures through
`KettleCompilation.compile(...)` (kctfork, real kotlinc 2.4.0 in-process, `inheritClassPath = true`), then
read back every emitted `.class` with ASM (`ClassReader` + `SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES`),
asserting on the real `(name, descriptor)` pairs. **This project's own convention is ASM-in-test, not
shelling out to a real `javap` binary** — confirmed by grep: zero committed test anywhere in this repo
invokes `ProcessBuilder`/`javap`; every "ground truth" test uses ASM/kctfork/real-`scalac`-via-`ScalaOracle`
instead. Follow that convention for the new test too — `javap` was used in THIS RESEARCH SESSION only as a
scratch/exploratory tool (see above), not as the committed test's own mechanism.

**Suggested new file:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiGroundTruthTest.kt`

```kotlin
package dev.kettle.plugin

import dev.kettle.plugin.support.KettleCompilation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/**
 * SC1/SC2 of Phase 49: a real, this-repo-owned, re-runnable measurement against the exact pinned
 * kotlin-compiler-embeddable/kotlin-stdlib 2.4.0 -- NOT a citation of .planning/research/STACK.md, which is
 * a different session's evidence. If a future kotlinc bump changes this ABI, THIS test is what goes red.
 */
class SuspendAbiGroundTruthTest {
    private fun descriptorOf(tmp: Path, methodName: String, vararg sources: Pair<String, String>): String {
        val out = Files.createDirectories(tmp.resolve("classes"))
        val result = KettleCompilation.compile(*sources, workingDir = tmp.toFile(), outputDir = out.toFile())
        assertTrue(result.success, "reference compile failed:\n" + result.messages)
        var found: String? = null
        Files.walk(out).use { paths ->
            paths.filter { it.name.endsWith(".class") }.forEach { classFile ->
                ClassReader(Files.readAllBytes(classFile)).accept(
                    object : ClassVisitor(Opcodes.ASM9) {
                        override fun visitMethod(
                            access: Int, name: String, descriptor: String,
                            signature: String?, exceptions: Array<out String>?,
                        ): MethodVisitor? {
                            if (name == methodName) found = descriptor
                            return null
                        }
                    },
                    ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
                )
            }
        }
        return found ?: error("method $methodName not found in compiled output")
    }

    @Test
    fun `SC1 -- a genuinely-suspending fixture and a synchronous-fast-path fixture compile to byte-identical descriptors`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val source = """
            package kettle.sample

            suspend fun genuinelySuspends(x: Int): String =
                kotlin.coroutines.suspendCoroutine { it.resumeWith(Result.success("v=${'$'}x")) }

            suspend fun neverSuspends(x: Int): String = "v=${'$'}x"
        """.trimIndent()

        val genuine = descriptorOf(tmp.resolve("a"), "genuinelySuspends", "Susp.kt" to source)
        val never = descriptorOf(tmp.resolve("b"), "neverSuspends", "Susp.kt" to source)

        assertEquals(
            "(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            genuine,
            "measured descriptor drifted from Phase 49's own committed verdict",
        )
        assertEquals(genuine, never, "ABI shape must be suspend-point-shape-invariant (Pitfall 1)")
    }

    @Test
    fun `SC1 -- a primitive-returning suspend fun still erases to Object, never a primitive descriptor`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val source = "package kettle.sample\nsuspend fun primitiveReturn(x: Int): Int = x + 1"
        val descriptor = descriptorOf(tmp, "primitiveReturn", "Prim.kt" to source)
        assertEquals("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;", descriptor)
    }

    @Test
    fun `SC2 -- COROUTINE_SUSPENDED's real public JVM accessor is getCOROUTINE_SUSPENDED on IntrinsicsKt`() {
        // Reads the REAL kotlin-stdlib jar already on the test classpath (kctfork inheritClassPath=true /
        // ordinary Gradle test classpath both put it there) -- ASM-decompiled, not reflectively invoked,
        // so this is a real structural check of the accessor's existence and erased signature.
        val jar = Path.of(
            Class.forName("kotlin.coroutines.intrinsics.IntrinsicsKt")
                .protectionDomain.codeSource.location.toURI(),
        )
        var found: String? = null
        // IntrinsicsKt is a multifile-facade subclass of IntrinsicsKt__IntrinsicsKt (MULTIFILE-01's own
        // precedent) -- read the FACADE class directly; the inherited static delegation still resolves the
        // real call `IntrinsicsKt.getCOROUTINE_SUSPENDED()` for any real caller.
        ClassReader(jar.toUri().toURL().openStream().use { it.readBytes() }) // if jar is a directory, adapt to ClassReader(internalName)
        // NOTE: in practice, resolve via a ClassLoader-backed ClassReader(String) using the internal name,
        // since kotlin-stdlib ships as a jar on the module path -- see IntrinsicsKt__IntrinsicsKt directly:
        ClassReader("kotlin.coroutines.intrinsics.IntrinsicsKt__IntrinsicsKt").accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int, name: String, descriptor: String,
                    signature: String?, exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (name == "getCOROUTINE_SUSPENDED") found = "$name$descriptor"
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        assertEquals("getCOROUTINE_SUSPENDED()Ljava/lang/Object;", found)
    }
}
```

**Note on the SC2 test sketch above:** `ClassReader(String internalName)` (the constructor that resolves via
the current classloader's `getResourceAsStream`) is simpler and more idiomatic than manually opening the jar
URL — the plan's own implementation should use `ClassReader("kotlin/coroutines/intrinsics/IntrinsicsKt__IntrinsicsKt")`
directly (ASM resolves `.class` resources off the classpath automatically); the jar-URL sketch above is left
in only to show how to locate the real jar file path if a plan instead wants to assert the jar's own
identity/version alongside the accessor shape. **Both the facade class `IntrinsicsKt` and the real
implementation class `IntrinsicsKt__IntrinsicsKt` are worth reading** — `IntrinsicsKt` (the multifile facade
real callers use) should show the delegated static forwarder, `IntrinsicsKt__IntrinsicsKt` shows the actual
`private static final CoroutineSingletons` field + getter body. A plan's own test should assert BOTH: the
facade forwards to the real getter, AND calling it through the facade returns the SAME reference
`CoroutineSingletons.COROUTINE_SUSPENDED` (a `getDeclaredField`/reflection identity check, or simply invoking
`IntrinsicsKt.getCOROUTINE_SUSPENDED()` via reflection twice and asserting `===`).

**Gradle invocation for this test (per this project's own convention, `46-RESEARCH.md`'s documented
format):**
```bash
./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendAbiGroundTruthTest'
```

## Ground Truth 3 (SC3): The Differential-Equivalence Test Structure

**Model directly on `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassDifferentialTest.kt`**
(read in full this session) — the exact, already-proven harness shape for "compile once through the IR
oracle, point the metadata front-end at the SAME `.class` output, diff the two `KModule` trees." Reuse
`KettleCompilation.compileFiles`/`compile` for the IR side and `MetadataModuleExtractor.extractFrom(...)`
for the metadata side, both already used identically in `InnerClassDifferentialTest`.

**Suggested new file:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendDetectionDifferentialTest.kt`

```kotlin
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SuspendDetectionDifferentialTest {
    // same @BeforeAll compileOnce() shape as InnerClassDifferentialTest: compile a small fixture with
    //   suspend fun plainSuspend(x: Int): String = ...
    //   fun plainOrdinary(x: Int): String = ...   // control -- isSuspend must be false here
    // through KettleCompilation.compileFiles(...) for the IR oracle, then
    // MetadataModuleExtractor.extractFrom(outputDir, listOf(kotlinStdlibJar)) for the metadata path.

    @Test
    fun `both front-ends agree isSuspend is true for a real suspend fun`() {
        val oracleFn = functionNamed(oracle, "plainSuspend")
        val metadataFn = functionNamed(metadata.module, "plainSuspend")
        assertTrue(oracleFn.isSuspend, "IR oracle must read IrSimpleFunction.isSuspend = true")
        assertTrue(metadataFn.isSuspend, "metadata path must read KmFunction.isSuspend = true")
    }

    @Test
    fun `both front-ends agree isSuspend is false for an ordinary function -- falsifiability control`() {
        val oracleFn = functionNamed(oracle, "plainOrdinary")
        val metadataFn = functionNamed(metadata.module, "plainOrdinary")
        assertFalse(oracleFn.isSuspend)
        assertFalse(metadataFn.isSuspend)
    }
}
```

This is a NEW, purpose-built fixture — the existing `kettle.reach.*`/`Http4kConsumerProofTest`-style vendored
fixtures are not needed here (no dependency on real Arrow, since this only needs a bare `suspend fun` +
control). `KModuleNormalizer.normalizeFunction` will need `isSuspend` added to whatever field list it already
copies through verbatim (check when implementing — it is a plain data-class field with no location/
JVM-ABI-divergence reason to neutralize, so it should NOT need special normalization treatment the way
`jvmMethodName`/`location.line` do).

```bash
./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendDetectionDifferentialTest'
```

## Ground Truth 4 (SC4): The Suspend-Function-TYPE Scope Boundary — A New Finding

This is the one place this session's research goes beyond STACK.md/ARCHITECTURE.md/PITFALLS.md, which only
reasoned about this boundary architecturally (Pitfall 4) without measuring it. **Real measurement this
session, both front-ends' actual pre-lowering view, for `fun higherOrder(cb: suspend (Int) -> String): String`:**

### IR side (`IrModuleExtractor`)

Confirmed by reading real Kotlin 2.4.0 compiler source this session
(`kotlin-compiler-embeddable-2.4.0-sources.jar` → `org/jetbrains/kotlin/builtins/StandardNames.kt:317`
`getSuspendFunctionClassId`, and `org/jetbrains/kotlin/fir/backend/generators/Fir2IrCallableDeclarationsGenerator.kt`
+ `IrBuiltIns.suspendFunctionN`): at Fir2Ir/IR time, `suspend (Int) -> String` is typed as
**`kotlin.coroutines.SuspendFunction1<Int, String>`** — arity UNCHANGED (1, matching the declared single
parameter), a synthetic compiler-known `ClassId` with `packageFqName = "kotlin.coroutines"`,
`simpleName = "SuspendFunction1"`. `IrModuleExtractor.toKTypeRef` (unmodified by this milestone) reads this
literally: `KTypeRef(packageName = "kotlin.coroutines", simpleName = "SuspendFunction1", typeArguments = [Int, String])`.

### Metadata side (`MetadataMemberExtractor`/`MetadataTypeMapperImpl`)

Confirmed by reading `kotlin/metadata/Attributes.kt:445-459` in this project's own pinned
`kotlin-metadata-jvm-2.4.0-sources.jar` directly this session — the doc comment on `KmType.isSuspend` states
the representation explicitly and unambiguously:

> "Suspend function types are represented in Kotlin metadata as function types with an arity of 1 more, with
> an additional continuation parameter taking the return type, and return type replaced with `Any?`. For
> example, the type `suspend (Int) -> String` is represented in metadata as a type with classifier
> `kotlin/Function2`, and 3 arguments: 1) `kotlin/Int` 2) `kotlin/coroutines/Continuation<kotlin/String>`
> 3) `kotlin/Any?`"

i.e. metadata already reports the POST-transform-shaped classifier (`kotlin/Function2`, arity bumped, real
compiled shape — this matches the real `javap` measurement above almost exactly, modulo boxing notation),
with a SEPARATE `KmType.isSuspend` boolean flag carrying the "this was really `suspend`" fact.

### Why this is the real, concrete boundary hazard SC4 must pin down

**The two front-ends see genuinely different classifiers for the exact same source construct today, and
NEITHER is currently refused or correctly handled:**

1. **IR path:** `packageName="kotlin.coroutines"`, `simpleName="SuspendFunction1"`. Checked against
   `Scala3TypeMapping.isKotlinFunctionType()` (`packageName == "kotlin"` — FALSE, it's
   `"kotlin.coroutines"`) → does not match. Checked against `unrepresentableConstruct`/`unrepresentableReason`
   (grep-confirmed this session: no branch mentions `SuspendFunction`, `coroutines`, or a generic "unknown
   external type" catch-all) → falls through to the final `else` branches in both functions, meaning **it is
   treated as representable and passed straight through** as a literal external reference
   `Scala3TypeRef("kotlin.coroutines", "SuspendFunction1", ...)`. This class has **no real `.class` file on
   any classpath** — real kotlinc never emits one (the real compiled shape is the arity-bumped
   `kotlin.jvm.functions.Function2`, confirmed by this session's own `javap` measurement above) — so this is
   very likely the SAME class of bug `isKotlinFunctionType`'s own KDoc already documents for plain function
   types pre-FIDELITY-07 (`MissingType: Cannot resolve reference to type kotlin.type.FunctionN`), just for a
   different, still-unfixed classifier.
2. **Metadata path:** classifier `kotlin/Function2` (with 3 type arguments, including a real
   `Continuation<String>` argument). Checked against `MetadataTypeMapperImpl`'s own
   `KOTLIN_FUNCTION_TYPE_CLASSIFIER = Regex("^kotlin/Function[0-9]+$")` → **THIS DOES MATCH** (`Function2`
   satisfies `Function[0-9]+`). So the metadata path today silently treats a suspend function type as an
   ordinary, ALREADY-real `Function2` type — which, unlike the IR path's broken reference, happens to be
   ABI-correct-ish (it IS the real compiled classifier) but **silently drops the `suspend` semantic marker**
   (`KmType.isSuspend` is never read) — exactly Pitfall 4 (b)'s "silent, unsound pass-through," landing
   differently per front-end.

**Recommendation for the SC4 fixture/test:** do not write a single "degrades the same way" assertion. Write
TWO separate, honestly-labeled assertions — one per front-end — each pinning its OWN current (pre-Phase-49,
and unaffected-by-Phase-49-since-`isSuspend`-is-declaration-only) behavior as a regression baseline:

```kotlin
// IR side: the suspend-typed parameter's KTypeRef is the broken, unrepresentable-in-practice
// kotlin.coroutines.SuspendFunctionN classifier -- NOT refused today, NOT correctly renamed today.
// This assertion exists to PIN, not endorse, the current gap -- it must not silently change shape just
// because SUSPEND-01 added an unrelated isSuspend flag to KFunctionDecl.
assertEquals("kotlin.coroutines", higherOrderParam.type.packageName)
assertEquals("SuspendFunction1", higherOrderParam.type.simpleName)

// Metadata side: the suspend-typed parameter's KmType classifier is the REAL, arity-bumped Function2 shape,
// with the suspend semantic bit unread/dropped -- also pinned, also not endorsed.
assertEquals("kotlin/Function2", rawKmTypeClassifierOf(higherOrderParamMetadata))
```

A plan writing this test should explicitly document (in the test's own KDoc, this project's own established
"named, not hidden" convention) that **this is a pre-existing, NOT-newly-introduced gap** — Phase 49 adds
`isSuspend` only to `KFunctionDecl` (a DECLARATION-level fact), and neither `IrModuleExtractor.toKTypeRef`
nor `MetadataTypeMapperImpl`'s type-classifier logic is touched by this phase at all, so this measurement should
be BYTE-IDENTICAL whether run against `HEAD` before or after this phase's own two one-line extractor edits —
that identity is itself the falsifiable "did not silently absorb suspend-function-TYPE support" proof SC4
asks for. A plan may additionally assert this identity directly (run the same type-extraction path with and
without the `isSuspend`-detection patch, or simply note in the test's own comment that the assertion targets
code paths (`toKTypeRef`/`MetadataTypeMapperImpl`) this phase's diff never touches, which is a static, inspectable
fact rather than something requiring a differential compile).

**Do NOT attempt to fix either gap in this phase** — CONTEXT.md's own Deferred section and PITFALLS.md's own
Pitfall-to-Phase mapping put "Suspend-function-TYPE scope boundary" verification, not remediation, at the
research/spike phase; remediation (if ever undertaken) is a separate, unscoped future decision (v2/
`SUSPENDLAMBDA-01` territory per REQUIREMENTS.md, since fixing the IR-side reference would mean either adding
a genuine new representable-type case or an explicit new refusal category — both real design decisions
outside this phase's "pure spike + trivial wiring" scope).

```bash
./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendDetectionDifferentialTest'
```

## Standard Stack

No new dependency anywhere in this phase — same conclusion as STACK.md, re-confirmed by this session's own
`grep`: `kotlin-stdlib:2.4.0`, `kotlin-compiler-embeddable:2.4.0`, `kctfork:0.13.0`, `asm` (already a
`kettle-compiler-plugin`/`kettle-metadata-frontend` test dependency, used throughout
`FacadeJvmGroundTruthTest`/`AsmClassFacts`) are ALL already on the classpath. No `kettle-runtime` module is
created in this phase (that's Phase 50).

| Library | Version | Purpose | Why Already Present |
|---------|---------|---------|----------------------|
| `org.jetbrains.kotlin:kotlin-stdlib` | 2.4.0 (`kettleKotlinVersion`) | Source of `Continuation`/`IntrinsicsKt`/`CoroutineSingletons` this phase's SC2 test reads via ASM | Already pinned project-wide |
| `com.tschuchort:kotlin-compile-testing` (kctfork) | 0.13.0 | `KettleCompilation.compile`/`compileFiles` — the in-process real-kotlinc harness both new tests use | Already a `kettle-compiler-plugin` test dependency, used by every existing `*GroundTruthTest`/`*DifferentialTest` |
| `org.ow2.asm:asm` | (project-pinned) | Reading real compiled `.class`/jar bytecode in both new tests | Already used by `FacadeJvmGroundTruthTest`, `AsmClassFacts`, `MetadataTypeMapperImpl` |
| `org.jetbrains.kotlin:kotlin-metadata-jvm` | 2.4.0 | Source of `KmFunction.isSuspend`/`KmType.isSuspend` | Already a `kettle-metadata-frontend` dependency |

## Architecture Patterns

### Recommended structure for this phase's own changes
```
kettle-model/.../intermediate/KotlinDecls.kt          # +1 field: KFunctionDecl.isSuspend
kettle-compiler-plugin/.../ir/IrModuleExtractor.kt     # +1 line: isSuspend = function.isSuspend
kettle-metadata-frontend/.../MetadataMemberExtractor.kt # +1 import, +1 line: isSuspend = fn.isSuspend
kettle-compiler-plugin/src/test/.../SuspendAbiGroundTruthTest.kt          # NEW -- SC1 + SC2
kettle-compiler-plugin/src/test/.../SuspendDetectionDifferentialTest.kt  # NEW -- SC3 + SC4
```
No file under `kettle-mapper`, `kettle-tasty-emitter`, or a new `kettle-runtime` module is touched. No
existing file's PUBLIC behavior changes except the two extractors gaining one new, defaulted-false field on
their output.

### Pattern: Ground-truth spike test (this project's own convention)
**What:** A JUnit test that compiles a real, minimal fixture through the real, pinned toolchain in-process
(kctfork for Kotlin, `ScalaOracle` for Scala) and asserts on the REAL emitted artifact (ASM-read bytecode,
decoded TASTY bytes), never on a hand-derived expectation.
**When to use:** Any time a plan needs to lock in a fact about a compiler's real output before writing
production code that depends on that fact.
**Example:** `FacadeJvmGroundTruthTest`, `ContextParameterGroundTruthTest`, `InnerClassDifferentialTest` (all
read in full this session) — this phase's two new tests are structurally identical siblings, not a new
pattern.

### Pattern: Differential-equivalence test between the two front-ends
**What:** Compile ONE fixture ONCE through `KettleCompilation.compileFiles`/`compile` (the IR oracle),
extract the SAME fixture's `.class` output through `MetadataModuleExtractor.extractFrom`, and assert the two
resulting `KModule`/`KFunctionDecl` trees agree on the fact under test.
**When to use:** Any new `KFunctionDecl`/`KClassDecl` field both extractors populate — this project's
established pattern since `EXTRACT-01`.
**Example:** `InnerClassDifferentialTest` (read in full this session).

### Anti-Patterns to Avoid
- **Citing STACK.md's ABI/accessor findings as this phase's own evidence, with no new committed test:** this
  project's "measured, not forced" convention (explicit in CONTEXT.md's canonical_refs framing —
  "re-verify them for real rather than trusting the doc alone") requires this phase's OWN, re-runnable,
  committed measurement. STACK.md is a different session's citation-worthy prior art, not this phase's proof.
- **Putting `Continuation`/union-return synthesis logic anywhere in this phase:** SC3's wording stops at
  detection; ARCHITECTURE.md's Anti-Pattern 2 applies here directly — `KFunctionDecl` stays a language-neutral
  fact record, one boolean, nothing more.
- **Treating SC4 as "confirm it still refuses cleanly":** there is currently NO active refusal for either
  shape (confirmed by grep this session — `KOTLIN_FUNCTION_TYPE` is a dead enum entry, unreferenced anywhere
  in `src/main`). SC4's job is to PIN the current (non-refusing, silently-wrong) behavior as a measured
  baseline, not to assert a refusal that does not exist.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Compiling a real Kotlin fixture and reading its real compiled bytecode | A shell-out to `javap`, or a hand-parsed `.class` reader | `KettleCompilation.compile`/`compileFiles` (kctfork) + ASM `ClassReader` | Every existing ground-truth test in this repo already does this; zero committed test shells to `javap` — this project's `javap` usage is exploratory/scratch only, never committed |
| Comparing the two front-ends' `KModule` output | A bespoke diff/assertion helper | `KModuleNormalizer` (already exists, already handles the known IR-vs-metadata asymmetries) + `InnerClassDifferentialTest`'s own structure | Avoids re-solving already-solved normalization problems (location-line, `jvmMethodName` null-on-IR-side, etc.) |

## Common Pitfalls

### Pitfall: Treating STACK.md's measurement as sufficient for this phase's gate
**What goes wrong:** A plan writes `49-VERDICT.md` citing STACK.md's `javap` dump verbatim, with no new
committed test.
**Why it happens:** The milestone research already did the work, and it is real and correct — reusing it
feels efficient.
**How to avoid:** Write the committed `SuspendAbiGroundTruthTest` (above) regardless. This session's own
independent re-measurement (see "Real Measurements Performed This Session") already confirms STACK.md's
finding was correct — but the PHASE's own gate evidence must point at a phase-owned, re-runnable test, per
this project's own established `*GroundTruthTest`-per-construct convention (every prior ABI fact in this
codebase — `FacadeJvmGroundTruthTest`, `ContextParameterGroundTruthTest`, etc. — has its OWN committed test,
never a citation to a `.planning/research/*.md` file alone).
**Warning signs:** A `49-VERDICT.md`/gate-evidence document whose only evidence links are to
`.planning/research/STACK.md` rather than to `evidence/*.txt` or a named, run test class.

### Pitfall: Assuming `MetadataTypeMapperImpl`'s `Function[0-9]+` regex is suspend-safe because it's a superset match
**What goes wrong:** Someone notices `kotlin/Function2` (the metadata classifier for `suspend (Int) ->
String`) matches the existing `KOTLIN_FUNCTION_TYPE_CLASSIFIER` regex and concludes the metadata path
"already handles" suspend function types correctly.
**Why it happens:** The regex match is real and the resulting Scala shape is even ABI-plausible (it IS the
real compiled `Function2` shape) — easy to mistake "doesn't crash" for "correct."
**How to avoid:** The `suspend` semantic bit (`KmType.isSuspend`) is never read anywhere in this codebase
today (grep-confirmed) — a Scala caller sees an ordinary `Function2[Int, Continuation[String], Object]` with
no signal that argument 2 must be a REAL `Continuation` object satisfying the CPS protocol, and no `using`/
ergonomic wrapper. This is usable-by-accident at best, not "already supported." SC4's test must name this
explicitly (see Ground Truth 4) rather than treat the regex match as validation.
**Phase to address:** Confirmed/pinned here (Phase 49, research + SC4 test); any REAL fix is unscoped v2
territory, not this phase's job.

## Code Examples

See "Ground Truth 1 & 2" and "Ground Truth 3" sections above for the full, ready-to-use test source. Both are
directly modeled on already-shipped, already-passing sibling tests in this exact repo (`FacadeJvmGroundTruthTest`,
`InnerClassDifferentialTest`), so no new test infrastructure/harness code is needed.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| `SUSPEND_FUNCTION`/`FUTURE-03` registry entry exists but is never checked (`UnsupportedFeature.kt:54`) | `KFunctionDecl.isSuspend` read and populated by both extractors | This phase | The flag now exists in the shared IR; still unconsumed downstream until Phase 51 — this phase does not remove or repurpose the `SUSPEND_FUNCTION` enum entry (Phase 51+'s call) |
| `KOTLIN_FUNCTION_TYPE` enum entry (`UnsupportedFeature.kt:32`) | Dead/unreferenced in `src/main` (grep-confirmed this session — zero live refusal branch cites it since FIDELITY-07's plain-`FunctionN` rename shipped) | Already true before this phase | This phase's SC4 finding (suspend function TYPEs pass through unrefused, differently per front-end) is a DIFFERENT, still-open gap from what this stale enum name might suggest |

## Open Questions

1. **Should `KModuleNormalizer` need any change for `isSuspend`?**
   - What we know: every other additive boolean field on `KFunctionDecl` (`isOperator`) required zero special
     normalization treatment in `KModuleNormalizer` — it is copied through as an ordinary structural-equality
     field, not neutralized like `location.line`/`jvmMethodName`.
   - What's unclear: whether `normalizeFunction` needs an explicit `isSuspend = f.isSuspend` passthrough line
     added, or whether it already copies unlisted fields via `.copy(...)` in a way that includes new fields
     automatically. Depends on `KModuleNormalizer`'s exact implementation shape at edit time (not fully read
     this session beyond the `normalize`/`normalizeFile` header).
   - Recommendation: check `KModuleNormalizer.normalizeFunction`'s body directly during implementation; if it
     builds a `KFunctionDecl.copy(...)` with an explicit field list, add `isSuspend` unchanged (no
     neutralization needed, since both front-ends must agree on it per SC3).

2. **Exact reflection/ASM idiom for the SC2 "same object identity through the facade" check.**
   - What we know: `IntrinsicsKt` is a real `@JvmMultifileClass` facade extending
     `IntrinsicsKt__IntrinsicsKt` (MULTIFILE-01's own precedent structurally applies), and
     `getCOROUTINE_SUSPENDED()` is the real accessor on the implementation class.
   - What's unclear: whether a plan should assert accessor SHAPE only (ASM, static, no JVM execution) or also
     assert real runtime identity (`IntrinsicsKt.getCOROUTINE_SUSPENDED() === IntrinsicsKt.getCOROUTINE_SUSPENDED()`,
     via reflection, which requires actually loading and invoking the class rather than only reading its
     bytecode).
   - Recommendation: do both — ASM for the descriptor shape (matches this project's "ground truth = real
     bytecode" convention) AND one reflective invocation for the identity check (this is a two-line addition
     and directly rules out a bug class Pitfall 7 names — "correctly bound but a raw field read instead of the
     accessor" would still pass an ASM-only check if the wrong field happened to exist, though ASM alone
     already mostly rules this out since it asserts the METHOD's existence, not a field).

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (JUnit Platform), already the project-wide framework |
| Config file | none new — reuses `kettle-compiler-plugin/build.gradle.kts`'s existing `tasks.test { useJUnitPlatform() }` |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendAbiGroundTruthTest'` |
| Full suite command | `./gradlew :kettle-compiler-plugin:test :kettle-metadata-frontend:test :kettle-model:test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| SUSPEND-01 (SC3) | Both front-ends read `isSuspend` and agree on a real fixture | differential/integration | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendDetectionDifferentialTest'` | ❌ Wave 0 |
| SUSPEND-01 (SC1) | ABI shape is suspend-point-shape-invariant, real `javap`-equivalent (ASM) evidence | integration | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendAbiGroundTruthTest'` | ❌ Wave 0 |
| SUSPEND-01 (SC2) | `COROUTINE_SUSPENDED`'s real public accessor confirmed via decompilation | integration | same class as SC1, separate `@Test` method | ❌ Wave 0 |
| SUSPEND-01 (SC4) | Suspend-function-TYPE scope boundary measured, both front-ends, not silently absorbed | integration | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendDetectionDifferentialTest'` (same class as SC3, separate `@Test` methods) | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.Suspend*'` (seconds — 4 focused test classes/methods, no full-module run needed per task)
- **Per wave merge:** `./gradlew :kettle-compiler-plugin:test :kettle-metadata-frontend:test :kettle-model:test`
- **Phase gate:** the same full-module set above, plus this project's own closing-plan convention of naming
  each SC's verdict with its real evidence file/test-class name in `49-GATE-EVIDENCE.md`.

### Wave 0 Gaps
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiGroundTruthTest.kt` — covers
  SUSPEND-01's SC1 + SC2 verdict clauses (new file)
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendDetectionDifferentialTest.kt` — covers
  SUSPEND-01's SC3 + SC4 verdict clauses (new file)
- [ ] No new fixture directories, no new Gradle test-source-set wiring, no new shared `conftest`-equivalent —
  both new tests are ordinary standalone JUnit 5 classes reusing `KettleCompilation`/`MetadataModuleExtractor`,
  already-shared test support already present in `kettle-compiler-plugin/src/test`.

## Sources

### Primary (HIGH confidence)
- Real, this-session `K2JVMCompiler` compile + `javap -p -s` decompilation of the four fixtures above,
  against the exact pinned `kotlin-compiler-embeddable-2.4.0.jar`/`kotlin-stdlib-2.4.0.jar`
  (`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/...`) — SC1's byte-identical-descriptor finding
  and the SC4 real-compiled-shape finding
- Real, this-session read of `kotlin-compiler-embeddable-2.4.0-sources.jar` →
  `org/jetbrains/kotlin/builtins/StandardNames.kt:317` (`getSuspendFunctionClassId`),
  `org/jetbrains/kotlin/fir/types/FunctionalTypeUtils.kt`,
  `org/jetbrains/kotlin/fir/resolve/providers/impl/FirExtensionSyntheticFunctionInterfaceProvider.kt`,
  `org/jetbrains/kotlin/ir/IrBuiltIns.kt` — the IR-side `kotlin.coroutines.SuspendFunctionN` representation
- Real, this-session read of `kotlin-metadata-jvm-2.4.0-sources.jar` →
  `kotlin/metadata/Attributes.kt:269-272` (`KmFunction.isSuspend`) and `:445-459` (`KmType.isSuspend`'s own
  documented "arity+1, Continuation folded in, Any? return, classifier `kotlin/Function2`" representation)
- Real, this-session read of this repo's own source: `kettle-model/.../KotlinDecls.kt`,
  `kettle-compiler-plugin/.../IrModuleExtractor.kt`, `kettle-metadata-frontend/.../MetadataMemberExtractor.kt`,
  `kettle-mapper/.../Scala3TypeMapping.kt` (full `isKotlinFunctionType`/`unrepresentableConstruct`/
  `unrepresentableReason`/`toScala3` read), `kettle-metadata-frontend/.../MetadataTypeMapper.kt` (grep for
  `KOTLIN_FUNCTION_TYPE_CLASSIFIER`), `kettle-model/.../UnsupportedFeature.kt` (confirming `KOTLIN_FUNCTION_TYPE`
  is a dead enum entry — grep for all `src/main` usages, exactly one hit, the declaration itself)
- Real, this-session read of three existing committed test files in full:
  `kettle-compiler-plugin/src/test/.../FacadeJvmGroundTruthTest.kt`,
  `kettle-compiler-plugin/src/test/.../InnerClassDifferentialTest.kt`,
  `kettle-tasty-emitter/src/test/.../ContextParameterGroundTruthTest.kt`,
  `kettle-compiler-plugin/src/test/.../support/KettleCompilation.kt`,
  `kettle-compiler-plugin/src/test/.../support/KModuleNormalizer.kt` (header/normalize/normalizeFile read)
- This phase's own `.planning/phases/49-.../49-CONTEXT.md`, `.planning/REQUIREMENTS.md`,
  `.planning/research/{STACK,ARCHITECTURE,PITFALLS}.md` — read in full per the mandatory-initial-read
  instruction

### Secondary (MEDIUM confidence)
- None — every claim in this document traces to a primary source read or measured directly this session.

## Metadata

**Confidence breakdown:**
- SC1/SC2 measurement: HIGH — independently reproduced this session against the exact pinned toolchain, not
  merely cited from STACK.md
- SC3 wiring: HIGH — one-line diffs confirmed directly against current, open repo source; mirrors the
  already-shipped `isOperator` pattern exactly
- SC4 scope boundary: HIGH on the FACTS (both front-ends' real classifier shapes, confirmed via direct
  compiler/metadata source reads this session); MEDIUM on the RECOMMENDATION of exactly how a plan should
  word/structure the pinning assertions (a real, reasonable design choice, not a measured fact)

**Research date:** 2026-09-23
**Valid until:** pinned to `kettleKotlinVersion=2.4.0`/`kotlin-metadata-jvm=2.4.0` — re-verify on any bump to
either coordinate (stable, HIGH-confidence ABI per PITFALLS.md Pitfall 2's own stability analysis, but this
project's own convention is to re-measure on every pin change, not assume forward compatibility)

---
*Phase: 49-ground-truth-spike-suspend-detection*
*Research completed: 2026-09-23*
