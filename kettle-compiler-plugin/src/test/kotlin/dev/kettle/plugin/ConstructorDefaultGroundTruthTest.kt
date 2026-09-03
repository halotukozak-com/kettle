package dev.kettle.plugin

import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.name

/**
 * MEASUREMENT ONLY — this file carries NO requirement ID; DEFARG-01/02/03 are ticked only by 14-05. It
 * changes NO production code.
 *
 * This is the CONSTRUCTOR-side sibling of `DefaultArgumentGroundTruthTest`, which measures the
 * `$default` JVM ABI for FUNCTIONS and METHODS ONLY — no fixture in this repository had ever compiled
 * `class Box(val w: Int, val h: Int = 5)` before this file. Here we record, from real pinned kotlinc
 * 2.4.0 bytecode (ASM read-back of the real `.class` files kctfork writes):
 *
 *  - the full set of `<init>` descriptors kotlinc emits for a class whose PRIMARY constructor has a
 *    default-valued parameter, whether a `DefaultConstructorMarker` + `int` mask second `<init>` exists,
 *    and its exact descriptor;
 *  - the same for a SECONDARY constructor with a defaulted parameter;
 *  - the same for a `data class`, plus whether a static `copy$default` exists;
 *  - the same for a NON-trailing defaulted primary-constructor parameter;
 *  - that a JVM `<init>` is NEVER an `INVOKESTATIC`-able `<init>$default` (structurally different from
 *    `DefaultForwarderRuntimeBacking`'s `INVOKESTATIC ...$default` shape);
 *  - the mask-bit convention for a defaulted CONSTRUCTOR parameter, proven by REAL REFLECTIVE EXECUTION
 *    (construct the marker+mask `<init>` with a garbage dummy + a set mask bit; the object must hold the
 *    REAL Kotlin default, not the dummy) — exactly as `DefaultArgumentGroundTruthTest` proves it for
 *    functions.
 *
 * It also pins TODAY's extraction reality (a primary-constructor parameter's `KValueParam.hasDefault`
 * IS already populated; a SECONDARY constructor is ENTIRELY absent from the extracted `KClassDecl` —
 * `KClassDecl` has no `secondaryConstructors` field at all). `new Sized(3)` (omitting a defaulted
 * primary-ctor parameter) still fails to compile against Kettle-emitted TASTY — the DEFARG-03 gap 14-04
 * closes; `Point(1, 2).copy(x = 10)` (partial copy) NOW compiles and executes — DEFARG-01 landed in 14-03.
 *
 * ASSERT WHAT YOU MEASURE: every test method embeds the raw measured value in its assertion message so
 * a future kotlinc bump that moves these bytes can be re-measured straight off a failure. If a measured
 * descriptor differs from a frozen constant here, the constant — never the expectation — is what gets
 * corrected, loudly, here and in `14-DEFARG-VERDICT.md`.
 *
 * The `ClassMembers`/`compiledMembers` ASM read-back idiom is copied verbatim from
 * `DefaultArgumentGroundTruthTest`; the `kotlinStdlibJar`/`compileConsumer` idiom from
 * `DefaultArgumentAcceptanceTest`. Neither of those two files is edited — both are mandatory
 * regression-guard tripwires in 14-05.
 *
 * NOTE: the `Point(1, 2).copy(x = 10)` assertion was deliberately INVERTED by 14-03 (DEFARG-01 landed);
 * the `new Sized(3)` "TODAY this fails to compile" assertion was likewise deliberately INVERTED, on
 * 2026-09-03, by 14-04 (DEFARG-03 landed) — a red test there was the intended feature landing, not a
 * regression.
 */
class ConstructorDefaultGroundTruthTest {
    /** One class's declared members, read back from real, kotlinc-emitted bytecode via ASM. */
    private data class ClassMembers(
        val methods: List<String>,
        val fields: List<String>,
        val staticMethods: List<String>,
    ) {
        /** Sorted `<init>` descriptors (the `"<init> "` prefix stripped). */
        val initDescriptors: List<String>
            get() = methods.filter { it.startsWith("<init> ") }.map { it.removePrefix("<init> ") }.sorted()
    }

    private fun compiledMembers(
        tmp: Path,
        vararg sources: Pair<String, String>,
    ): Pair<Path, Map<String, ClassMembers>> {
        val out = Files.createDirectories(tmp.resolve("classes"))
        val result =
            KettleCompilation.compile(
                *sources,
                workingDir = tmp.toFile(),
                outputDir = out.toFile(),
            )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)

        val members =
            Files
                .walk(out)
                .use { paths -> paths.filter { it.name.endsWith(".class") }.toList() }
                .associate { classFile ->
                    val methods = mutableListOf<String>()
                    val fields = mutableListOf<String>()
                    val staticMethods = mutableListOf<String>()
                    var internalName = ""
                    ClassReader(Files.readAllBytes(classFile)).accept(
                        object : ClassVisitor(Opcodes.ASM9) {
                            override fun visit(
                                version: Int,
                                access: Int,
                                name: String,
                                signature: String?,
                                superName: String?,
                                interfaces: Array<out String>?,
                            ) {
                                internalName = name
                            }

                            override fun visitMethod(
                                access: Int,
                                name: String,
                                descriptor: String,
                                signature: String?,
                                exceptions: Array<out String>?,
                            ): MethodVisitor? {
                                val entry = "$name $descriptor"
                                methods += entry
                                if (access and Opcodes.ACC_STATIC != 0) staticMethods += entry
                                return null
                            }

                            override fun visitField(
                                access: Int,
                                name: String,
                                descriptor: String,
                                signature: String?,
                                value: Any?,
                            ): FieldVisitor? {
                                fields += "$name $descriptor"
                                return null
                            }
                        },
                        ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
                    )
                    internalName to ClassMembers(methods, fields, staticMethods)
                }
        return out to members
    }

    private fun compileConsumer(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
        classesDir: Path,
    ): ScalaCompileResult {
        val consumerOut = Files.createDirectories(tmp.resolve(name))
        return ScalaOracle.compile(
            mapOf("$name.scala" to source),
            consumerOut,
            extraClasspath = listOf(classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
    }

    companion object {
        // A Kotlin class body carries kotlinc-inserted Intrinsics calls; the consumer-execution classpath
        // needs kotlin-stdlib too, exactly like DefaultArgumentAcceptanceTest's own idiom.
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val PRIMARY_CTOR_FIXTURE =
            """
            package kettle.sample

            class Sized(val w: Int, val h: Int = 5) {
                fun area(): Int = w * h
            }
            """

        //language=kotlin
        const val SECONDARY_CTOR_FIXTURE =
            """
            package kettle.sample

            class Labeled(val tag: String, val count: Int) {
                constructor(tag: String, count: Int = 7, extra: Boolean) : this(tag, if (extra) count + 1 else count)

                fun render(): String = tag + ":" + count
            }
            """

        //language=kotlin
        const val DATA_CTOR_FIXTURE =
            """
            package kettle.sample

            data class Point(val x: Int, val y: Int = 2)
            """

        //language=kotlin
        const val NON_TRAILING_CTOR_FIXTURE =
            """
            package kettle.sample

            class Middle(val a: Int, val b: Int = 1, val c: Int) {
                fun total(): Int = a + b + c
            }
            """

        /** `kotlin.jvm.internal.DefaultConstructorMarker` — the marker parameter's FQN, asserted literally. */
        const val MARKER_FQN: String = "kotlin.jvm.internal.DefaultConstructorMarker"
        const val MARKER_INTERNAL_NAME: String = "kotlin/jvm/internal/DefaultConstructorMarker"

        /**
         * MEASURED — `kettle/sample/Sized`'s full sorted `<init>` descriptor set: the real `(II)V`
         * full-arity constructor plus a synthetic overload carrying a trailing `int` mask and a
         * `kotlin.jvm.internal.DefaultConstructorMarker`.
         */
        val SIZED_INIT_DESCRIPTORS: List<String> =
            listOf(
                "(II)V",
                "(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V",
            )

        /**
         * MEASURED — `kettle/sample/Labeled`'s full sorted `<init>` descriptor set: the real primary
         * `(Ljava/lang/String;I)V`, the real secondary `(Ljava/lang/String;IZ)V`, and a marker+mask
         * overload for the SECONDARY constructor (the primary carries no default, so it gets none).
         */
        val LABELED_INIT_DESCRIPTORS: List<String> =
            listOf(
                "(Ljava/lang/String;I)V",
                "(Ljava/lang/String;IZ)V",
                "(Ljava/lang/String;IZILkotlin/jvm/internal/DefaultConstructorMarker;)V",
            )

        /** MEASURED — `kettle/sample/Point`'s (a `data class`) full sorted `<init>` descriptor set. */
        val POINT_INIT_DESCRIPTORS: List<String> =
            listOf(
                "(II)V",
                "(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V",
            )

        /**
         * MEASURED — kotlinc DOES emit a static `copy$default` for a `data class`. Informational only:
         * Kettle NEVER forwards `copy` to kotlinc's own `copy`, so this measurement is not a target — it
         * is the kotlinc-side counterpart of DEFARG-01's question.
         */
        const val POINT_COPY_DEFAULT_MEMBER: String =
            "copy\$default (Lkettle/sample/Point;IIILjava/lang/Object;)Lkettle/sample/Point;"

        /** MEASURED — `kettle/sample/Middle`'s full sorted `<init>` descriptor set (non-trailing default `b`). */
        val MIDDLE_INIT_DESCRIPTORS: List<String> =
            listOf(
                "(III)V",
                "(IIIILkotlin/jvm/internal/DefaultConstructorMarker;)V",
            )

        /** The mask bit for a defaulted constructor parameter at 0-based value-parameter index `i` is `1 shl i`. */
        fun maskFor(vararg droppedZeroBasedIndices: Int): Int = droppedZeroBasedIndices.sumOf { 1 shl it }
    }

    // ---------------------------------------------------------------------------------------------------
    // kotlinc constructor-default JVM ABI
    // ---------------------------------------------------------------------------------------------------

    @Test
    fun `a defaulted primary constructor compiles a SECOND marker plus mask init overload`(
        @TempDir tmp: Path,
    ) {
        val (_, members) = compileFour(tmp)
        val sized = members.getValue("kettle/sample/Sized")
        assertEquals(
            SIZED_INIT_DESCRIPTORS,
            sized.initDescriptors,
            "kettle/sample/Sized's <init> descriptor set drifted; MEASURED: ${sized.initDescriptors}",
        )
        val markerOverload = sized.initDescriptors.single { it.contains("DefaultConstructorMarker") }
        assertTrue(
            markerOverload.endsWith("L$MARKER_INTERNAL_NAME;)V") && markerOverload.contains("II"),
            "expected the synthetic <init> to end with an int mask + L$MARKER_INTERNAL_NAME; MEASURED: $markerOverload",
        )
    }

    @Test
    fun `no static init dollar-default method exists for a constructor`(
        @TempDir tmp: Path,
    ) {
        val (_, members) = compileFour(tmp)
        val sized = members.getValue("kettle/sample/Sized")
        assertFalse(
            sized.staticMethods.any { it.startsWith("<init>\$default") || it.startsWith("<init>\$default ") },
            "a JVM <init> can never be INVOKESTATIC'd, so no <init>\$default may exist — this is why a " +
                "constructor's runtime backing is structurally different from DefaultForwarderRuntimeBacking's " +
                "INVOKESTATIC ...\$default shape; MEASURED static methods on kettle/sample/Sized: ${sized.staticMethods}",
        )
        assertFalse(
            sized.methods.any { it.startsWith("<init>\$default") },
            "MEASURED: no member named <init>\$default at all on kettle/sample/Sized: ${sized.methods}",
        )
    }

    @Test
    fun `the mask plus marker constructor really computes the Kotlin default — proven by reflective execution`(
        @TempDir tmp: Path,
    ) {
        val (out, _) = compileFour(tmp)
        URLClassLoader(arrayOf(out.toUri().toURL()), javaClass.classLoader).use { loader ->
            val sized = loader.loadClass("kettle.sample.Sized")
            val marker = loader.loadClass(MARKER_FQN)
            val ctor =
                sized.getDeclaredConstructor(
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                    marker,
                )
            ctor.isAccessible = true
            // w = 3, deliberate GARBAGE dummy for h (999), mask 2 (bit 1 set — h's 0-based value-param
            // index), null marker. The object must hold the REAL Kotlin default h = 5, so area() = 3 * 5.
            val instance =
                try {
                    ctor.newInstance(3, 999, maskFor(1), null)
                } catch (t: Throwable) {
                    throw AssertionError(
                        "reflective construction of the marker+mask <init> threw — that outcome is itself a " +
                            "measured fact and flips the verdict. Exception: $t",
                        t,
                    )
                }
            val area = sized.getMethod("area").invoke(instance)
            assertEquals(
                15,
                area,
                "MEASURED: expected 3 * REAL-default 5 = 15 (the garbage dummy 999 must be ignored because " +
                    "mask bit 1 is set); got: $area",
            )
        }
    }

    @Test
    fun `a secondary constructor with a default compiles its own marker plus mask init`(
        @TempDir tmp: Path,
    ) {
        val (_, members) = compileFour(tmp)
        val labeled = members.getValue("kettle/sample/Labeled")
        assertEquals(
            LABELED_INIT_DESCRIPTORS,
            labeled.initDescriptors,
            "kettle/sample/Labeled's <init> descriptor set drifted; MEASURED: ${labeled.initDescriptors}",
        )
    }

    @Test
    fun `a data class with a defaulted primary-constructor parameter has the same ABI shape`(
        @TempDir tmp: Path,
    ) {
        val (_, members) = compileFour(tmp)
        val point = members.getValue("kettle/sample/Point")
        assertEquals(
            POINT_INIT_DESCRIPTORS,
            point.initDescriptors,
            "kettle/sample/Point's <init> descriptor set drifted; MEASURED: ${point.initDescriptors}",
        )
        // kotlinc-side counterpart of DEFARG-01's question — informational, NOT a target (Kettle never
        // forwards copy() to kotlinc's own copy).
        assertTrue(
            point.staticMethods.contains(POINT_COPY_DEFAULT_MEMBER),
            "MEASURED: kotlinc's static copy\$default for a data class drifted; expected " +
                "'$POINT_COPY_DEFAULT_MEMBER'; MEASURED static methods: ${point.staticMethods}",
        )
    }

    @Test
    fun `a NON-trailing defaulted primary-constructor parameter has the same ABI`(
        @TempDir tmp: Path,
    ) {
        val (_, members) = compileFour(tmp)
        val middle = members.getValue("kettle/sample/Middle")
        assertEquals(
            MIDDLE_INIT_DESCRIPTORS,
            middle.initDescriptors,
            "kettle/sample/Middle's <init> descriptor set drifted; MEASURED: ${middle.initDescriptors}",
        )
        // b is value-parameter index 1, so its mask bit is 1 shl 1 == 2 — same convention as a function's.
        assertEquals(2, maskFor(1), "the mask-bit convention for a non-trailing constructor default drifted")
    }

    // ---------------------------------------------------------------------------------------------------
    // Extraction reality today
    // ---------------------------------------------------------------------------------------------------

    @Test
    fun `TODAY a primary-constructor parameter's hasDefault IS already populated at extraction`(
        @TempDir tmp: Path,
    ) {
        val (_, result) = compileFourWithModules(tmp)
        val sized =
            result
                .flatMap { it.files }
                .flatMap { it.classes }
                .first { it.fullName == "kettle.sample.Sized" }
        assertEquals(
            listOf("w" to false, "h" to true),
            sized.primaryConstructorParams.map { it.name to it.hasDefault },
            "MEASURED: kettle.sample.Sized.primaryConstructorParams name/hasDefault pairs drifted; got: " +
                sized.primaryConstructorParams.map { it.name to it.hasDefault },
        )
    }

    @Test
    fun `TODAY a secondary constructor is entirely absent from the extracted model`(
        @TempDir tmp: Path,
    ) {
        // KClassDecl has NO `secondaryConstructors` field at all — this is a STRUCTURAL absence, not a
        // filtered-out member. IrConstructor is a distinct IR type from IrSimpleFunction and is excluded
        // by construction from every filterIsInstance<IrSimpleFunction>() walk in IrModuleExtractor. This
        // is the fact Open Question 3's scope decision rests on.
        val (_, result) = compileFourWithModules(tmp)
        val labeled =
            result
                .flatMap { it.files }
                .flatMap { it.classes }
                .first { it.fullName == "kettle.sample.Labeled" }
        assertEquals(
            listOf("tag", "count"),
            labeled.primaryConstructorParams.map { it.name },
            "MEASURED: only the PRIMARY constructor's params are extracted for kettle.sample.Labeled; got: " +
                labeled.primaryConstructorParams.map { it.name },
        )
        assertTrue(
            labeled.functions.none { it.name == "<init>" || it.name == "constructor" },
            "MEASURED: no function-shaped representation of the secondary constructor exists either; got: " +
                labeled.functions.map { it.name },
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Consumer-visible gaps today
    // ---------------------------------------------------------------------------------------------------

    @Test
    fun `a Scala consumer CAN omit a defaulted constructor parameter -- DEFARG-03, inverted by 14-04`(
        @TempDir tmp: Path,
    ) {
        // INVERTED 2026-09-03 by 14-04 (DEFARG-03): `new kettle.sample.Sized(3)` now compiles AND executes
        // against Kettle-emitted TASTY -- the reduced-arity <init> overload delegates via INVOKESPECIAL into
        // kotlinc's own real marker+mask constructor, so the real Kotlin default (not a dummy) comes back.
        val out = KettleEmittedClasspath.from(tmp, "Sized.kt" to PRIMARY_CTOR_FIXTURE.trimIndent())

        val omitted =
            compileConsumer(
                tmp,
                "SizedOmitted",
                //language=Scala
                """
                package kettle.consumer.ctordefaults

                object SizedOmitted:
                  def run: Int = new kettle.sample.Sized(3).area()
                """.trimIndent(),
                out.classesDir,
            )
        assertTrue(
            omitted.success,
            "`new kettle.sample.Sized(3)` (omitting the defaulted `h`) must compile against Kettle-emitted " +
                "TASTY as of DEFARG-03 (14-04); compiler said:\n" + omitted.output,
        )
        assertEquals(
            15,
            ScalaOracle.invokeObjectMethod(
                listOf(tmp.resolve("SizedOmitted"), out.classesDir, kotlinStdlibJar),
                "kettle.consumer.ctordefaults.SizedOmitted",
                "run",
            ),
            "expected new Sized(3).area() = 3 * real default 5 = 15",
        )

        val fullArity =
            compileConsumer(
                tmp,
                "SizedFullArity",
                //language=Scala
                """
                package kettle.consumer.ctordefaults

                object SizedFullArity:
                  def run: Int = new kettle.sample.Sized(3, 4).area()
                """.trimIndent(),
                out.classesDir,
            )
        assertTrue(
            fullArity.success,
            "the full-arity `new kettle.sample.Sized(3, 4)` must compile — the gap is the OMISSION, not the " +
                "construct:\n" + fullArity.output,
        )
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(tmp.resolve("SizedFullArity"), out.classesDir, kotlinStdlibJar),
                "kettle.consumer.ctordefaults.SizedFullArity",
                "run",
            )
        assertEquals(12, result, "expected new Sized(3, 4).area() = 3 * 4 = 12; got: $result")
    }

    @Test
    fun `a Scala consumer can partially apply copy -- DEFARG-01 landed in 14-03`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Point.kt" to DATA_CTOR_FIXTURE.trimIndent())

        // Deliberately INVERTED by 14-03: `Point(1, 2).copy(x = 10)` now compiles and executes, with the
        // omitted `y` keeping the receiver's CURRENT value (2), not the Kotlin ctor default. Kettle
        // synthesizes a real reduced-arity `copy(x: Int): Point` whose omitted `y` is read via
        // `ALOAD 0; GETFIELD`.
        val partial =
            compileConsumer(
                tmp,
                "PointPartialCopy",
                //language=Scala
                """
                package kettle.consumer.ctordefaults

                object PointPartialCopy:
                  def run: Int =
                    val p = kettle.sample.Point(1, 2).copy(x = 10)
                    p.x + p.y
                """.trimIndent(),
                out.classesDir,
            )
        assertTrue(
            partial.success,
            "`kettle.sample.Point(1, 2).copy(x = 10)` must compile against Kettle-emitted TASTY as of " +
                "DEFARG-01 (14-03); compiler said:\n" + partial.output,
        )
        assertEquals(
            12,
            ScalaOracle.invokeObjectMethod(
                listOf(tmp.resolve("PointPartialCopy"), out.classesDir, kotlinStdlibJar),
                "kettle.consumer.ctordefaults.PointPartialCopy",
                "run",
            ),
            "expected Point(1, 2).copy(x = 10) then x + y = 10 + current-y 2 = 12",
        )

        val fullArity =
            compileConsumer(
                tmp,
                "PointFullCopy",
                //language=Scala
                """
                package kettle.consumer.ctordefaults

                object PointFullCopy:
                  def run: Int =
                    val p = kettle.sample.Point(1, 2).copy(10, 2)
                    p.x + p.y
                """.trimIndent(),
                out.classesDir,
            )
        assertTrue(
            fullArity.success,
            "the full-arity `Point(1, 2).copy(10, 2)` must compile:\n" + fullArity.output,
        )
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(tmp.resolve("PointFullCopy"), out.classesDir, kotlinStdlibJar),
                "kettle.consumer.ctordefaults.PointFullCopy",
                "run",
            )
        assertEquals(12, result, "expected Point(1,2).copy(10, 2) then x + y = 10 + 2 = 12; got: $result")
    }

    // ---------------------------------------------------------------------------------------------------

    private fun compileFour(tmp: Path) =
        compiledMembers(
            tmp,
            "Sized.kt" to PRIMARY_CTOR_FIXTURE,
            "Labeled.kt" to SECONDARY_CTOR_FIXTURE,
            "Point.kt" to DATA_CTOR_FIXTURE,
            "Middle.kt" to NON_TRAILING_CTOR_FIXTURE,
        )

    private fun compileFourWithModules(tmp: Path): Pair<Path, List<dev.kettle.model.intermediate.KModule>> {
        val outDir = Files.createDirectories(tmp.resolve("classes"))
        val result =
            KettleCompilation.compile(
                "Sized.kt" to PRIMARY_CTOR_FIXTURE,
                "Labeled.kt" to SECONDARY_CTOR_FIXTURE,
                "Point.kt" to DATA_CTOR_FIXTURE,
                "Middle.kt" to NON_TRAILING_CTOR_FIXTURE,
                workingDir = tmp.toFile(),
                outputDir = outDir.toFile(),
            )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)
        return outDir to result.extractedModules
    }
}
