package dev.kettle.plugin

import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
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
import java.nio.file.Paths

/**
 * Real-JVM round trips for a value class used as a class property or constructor parameter type.
 */
class ValueClassMemberPositionAcceptanceTest {
    companion {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val PROPERTY_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val value: Double)

            class Box(val m: Meters) {
                var mutM: Meters = m
                val plainCount: Int = 7
            }

            data class Pointy(val m: Meters)

            fun makeBox(v: Double): Box = Box(Meters(v))
            fun makePointy(v: Double): Pointy = Pointy(Meters(v))
            """

        //language=kotlin
        const val SWEEP_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val value: Double)

            interface HasM { val m: Meters }
            class ImplM(override val m: Meters) : HasM
            class NullableHolder(val om: Meters?)
            enum class Lane(val w: Meters) { A(Meters(1.0)) }
            val topM: Meters = Meters(2.0)
            object Holder { val om: Meters = Meters(3.0) }

            fun makeImpl(v: Double): HasM = ImplM(Meters(v))
            fun makeNullable(v: Double): NullableHolder = NullableHolder(Meters(v))
            """

        //language=kotlin
        const val CTOR_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val value: Double)

            class Box(val m: Meters)
            data class Pointy(val m: Meters)
            class Plain(val n: Int)
            class Lazy { val lm: Meters by lazy { Meters(4.0) } }
            """

        /** [name]+[descriptor]'s real, declared access flags on the kotlinc-compiled class at [classFile],
         *  or null when no such method is declared. */
        private fun accessFlagsOf(
            classFile: Path,
            name: String,
            descriptor: String,
        ): Int? {
            var found: Int? = null
            ClassReader(Files.readAllBytes(classFile)).accept(
                object : ClassVisitor(Opcodes.ASM9) {
                    override fun visitMethod(
                        access: Int,
                        methodName: String,
                        methodDescriptor: String,
                        signature: String?,
                        exceptions: Array<out String>?,
                    ): MethodVisitor? {
                        if (methodName == name && methodDescriptor == descriptor) found = access
                        return null
                    }
                },
                ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
            )
            return found
        }
    }

    // ---- measurement first -- re-measure kotlinc's hidden erased-ctor constructor ----

    @Test
    fun `measured -- kotlinc hides a value-class-erased ctor private, paired with a public synthetic DefaultConstructorMarker twin`(
        @TempDir tmp: Path,
    ) {
        val result = KettleCompilation.compile(
            "Ctor.kt" to CTOR_FIXTURE.trimIndent(),
            workingDir = tmp.toFile(),
        )
        assertTrue(result.success, "the CTOR_FIXTURE must compile under plain kotlinc:\n" + result.messages)
        val out = result.outputDirectory.toPath()

        val boxClass = out.resolve("kettle/sample/Box.class")
        val privateCtor = accessFlagsOf(boxClass, "<init>", "(D)V")
        val markerCtor = accessFlagsOf(boxClass, "<init>", "(DLkotlin/jvm/internal/DefaultConstructorMarker;)V")
        checkNotNull(privateCtor) { "Box must declare <init>(D)V on kotlinc 2.4.20" }
        checkNotNull(markerCtor) { "Box must declare the public marker-twin constructor on kotlinc 2.4.20" }
        assertTrue(
            privateCtor and Opcodes.ACC_PRIVATE != 0,
            "measured: Box.<init>(D)V access=$privateCtor must be ACC_PRIVATE",
        )
        assertTrue(
            markerCtor and Opcodes.ACC_PUBLIC != 0 && markerCtor and Opcodes.ACC_SYNTHETIC != 0,
            "measured: Box.<init>(D,DefaultConstructorMarker)V access=$markerCtor must be ACC_PUBLIC|ACC_SYNTHETIC",
        )

        val pointyClass = out.resolve("kettle/sample/Pointy.class")
        val pointyPrivateCtor = accessFlagsOf(pointyClass, "<init>", "(D)V")
        checkNotNull(pointyPrivateCtor) { "Pointy must declare <init>(D)V on kotlinc 2.4.20" }
        assertTrue(
            pointyPrivateCtor and Opcodes.ACC_PRIVATE != 0,
            "measured: Pointy.<init>(D)V access=$pointyPrivateCtor must be ACC_PRIVATE -- the same hidden-ctor shape as Box",
        )
    }

    // ---- construction / delegated-property round trips ----

    @Test
    fun `a value-class-erased primary constructor is callable from a real Scala 3 caller -- new, apply, copy`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Ctor.kt" to CTOR_FIXTURE.trimIndent())
        val evidence = "kettleWarnings=${out.kettleWarnings}, " +
            "runtimeBacking.skipped=${out.attribution.runtimeBacking.skipped}"

        val consumerOut = Files.createDirectories(tmp.resolve("vcctor"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vcctor

                    object Consumer:
                      def newBox: Double = new kettle.sample.Box(5.0).m
                      def applyPointy: Double = kettle.sample.Pointy(4.0).m
                      def copyPointy: Double = kettle.sample.Pointy(4.0).copy(m = 6.0).m
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(
            compiled.success,
            "the value-class-erased ctor round trip must compile under -Werror ($evidence):\n" + compiled.output,
        )

        assertEquals(
            5.0,
            ScalaOracle.invokeObjectMethod(
                [consumerOut, out.classesDir, kotlinStdlibJar],
                "kettle.consumer.vcctor.Consumer",
                "newBox",
            ),
        )
        assertEquals(
            4.0,
            ScalaOracle.invokeObjectMethod(
                [consumerOut, out.classesDir, kotlinStdlibJar],
                "kettle.consumer.vcctor.Consumer",
                "applyPointy",
            ),
        )
        assertEquals(
            6.0,
            ScalaOracle.invokeObjectMethod(
                [consumerOut, out.classesDir, kotlinStdlibJar],
                "kettle.consumer.vcctor.Consumer",
                "copyPointy",
            ),
        )
    }

    @Test
    fun `a delegated value-class-typed property is readable through a plain no-arg constructor on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Ctor.kt" to CTOR_FIXTURE.trimIndent())

        val consumerOut = Files.createDirectories(tmp.resolve("vclazy"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vclazy

                    object Consumer:
                      def run: Double = new kettle.sample.Lazy().lm
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(
            compiled.success,
            "the delegated value-class property round trip must compile under -Werror:\n" + compiled.output,
        )

        assertEquals(
            4.0,
            ScalaOracle.invokeObjectMethod(
                [consumerOut, out.classesDir, kotlinStdlibJar],
                "kettle.consumer.vclazy.Consumer",
                "run",
            ),
        )
    }

    @Test
    fun `a plain constructor with no value-class ctor param keeps its real access flags unchanged -- control`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Ctor.kt" to CTOR_FIXTURE.trimIndent())
        val plainCtorAccess = accessFlagsOf(out.classesDir.resolve("kettle/sample/Plain.class"), "<init>", "(I)V")
        checkNotNull(plainCtorAccess) { "Plain must declare <init>(I)V" }
        assertTrue(
            plainCtorAccess and Opcodes.ACC_PUBLIC != 0,
            "Plain's own real public constructor must stay untouched by the erased-ctor widening logic",
        )
        assertTrue(
            plainCtorAccess and Opcodes.ACC_PRIVATE == 0,
            "Plain's constructor was never private to begin with and must not become private",
        )
    }

    @Test
    fun `a value-class-typed val property reads back its underlying value on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Box.kt" to PROPERTY_FIXTURE.trimIndent())
        val evidence = "kettleWarnings=${out.kettleWarnings}, " +
            "runtimeBacking.skipped=${out.attribution.runtimeBacking.skipped}"

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vcprop
                    import kettle.sample.{makeBox, makePointy}

                    object Consumer:
                      def readM: Double = makeBox(5.0).m
                      def writeM: Double =
                        val b = makeBox(5.0)
                        b.mutM = 9.0
                        b.mutM
                      def readPointy: Double = makePointy(4.0).m
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(
            compiled.success,
            "the erased property round trip must compile under -Werror ($evidence):\n" + compiled.output,
        )

        assertEquals(
            5.0,
            ScalaOracle.invokeObjectMethod(
                [consumerOut, out.classesDir, kotlinStdlibJar],
                "kettle.consumer.vcprop.Consumer",
                "readM",
            ),
        )
        assertEquals(
            9.0,
            ScalaOracle.invokeObjectMethod(
                [consumerOut, out.classesDir, kotlinStdlibJar],
                "kettle.consumer.vcprop.Consumer",
                "writeM",
            ),
        )
        assertEquals(
            4.0,
            ScalaOracle.invokeObjectMethod(
                [consumerOut, out.classesDir, kotlinStdlibJar],
                "kettle.consumer.vcprop.Consumer",
                "readPointy",
            ),
        )
    }

    @Test
    fun `the non-value-class property on the same class is backed -- control`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Box.kt" to PROPERTY_FIXTURE.trimIndent())

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vcpropctl
                    import kettle.sample.makeBox

                    object Consumer:
                      def control: Int = makeBox(5.0).plainCount
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(
            compiled.success,
            "the control (non-value-class) property must compile under -Werror:\n" + compiled.output,
        )

        assertEquals(
            7,
            ScalaOracle.invokeObjectMethod(
                [consumerOut, out.classesDir, kotlinStdlibJar],
                "kettle.consumer.vcpropctl.Consumer",
                "control",
            ),
        )
    }

    // Generality sweep (measured verdicts recorded in SUMMARY.md): a nullable class property (b) and a
    // parameterised enum ctor-param/property (c) are in-scope AND measured working/typecheck-only.
    // An interface's own abstract property (a), a top-level property (d), and an object property (e) are
    // either in-scope-but-broken for an emitter-side reason, or out of this plan's own opt-in owner set --
    // none of them is pinned here; see SUMMARY.md's verdict table.

    @Test
    fun `a nullable value-class-typed class property stays boxed and toStrings correctly on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Sweep.kt" to SWEEP_FIXTURE.trimIndent())

        val consumerOut = Files.createDirectories(tmp.resolve("sweepb"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "C.scala" to
                    """
                    package kettle.consumer.sweepb
                    import kettle.sample.makeNullable

                    object C:
                      def run: String = makeNullable(8.0).om.toString
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "a nullable value-class property must compile under -Werror:\n" + compiled.output)
        assertEquals(
            "Meters(value=8.0)",
            ScalaOracle.invokeObjectMethod(
                [consumerOut, out.classesDir, kotlinStdlibJar],
                "kettle.consumer.sweepb.C",
                "run",
            ),
        )
    }

    @Test
    fun `a parameterised enum's value-class-typed constructor parameter typechecks -- runtime execution is a pre-existing, unrelated enum gap`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Sweep.kt" to SWEEP_FIXTURE.trimIndent())

        val consumerOut = Files.createDirectories(tmp.resolve("sweepc"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "C.scala" to
                    """
                    package kettle.consumer.sweepc

                    object C:
                      def run: Double = kettle.sample.Lane.A.w
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(
            compiled.success,
            "a parameterised enum's erased property must typecheck under -Werror:\n" + compiled.output,
        )
    }
}
