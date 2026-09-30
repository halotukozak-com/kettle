package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.junit.jupiter.api.Assertions.assertEquals
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Real-JVM acceptance evidence for VALCLASS-07's widened scope (`RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE`,
 * shipped by 62.1-01/62.1-02): both bridge shapes (static-only, e.g. `Duration.plus`; name-mangled
 * dispatchable, e.g. `Duration.compareTo`), both front-end paths (the IR plugin path here in Task 1; the
 * metadata/derived-jar path in Task 2 over a real `kotlin.time.Duration` slice), and the SC3 regression
 * (every pre-existing boxed-argument `compareTo` test stays green unmodified).
 */
class ValueClassMemberBridgeAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val DISTANCE_FIXTURE = """
            package kettle.sample

            @JvmInline value class Label(val text: String)

            @JvmInline value class Distance(val metres: Double) : Comparable<Distance> {
                operator fun plus(other: Distance): Distance = Distance(metres + other.metres)
                fun between(low: Distance, high: Distance): Distance = Distance(maxOf(low.metres, minOf(metres, high.metres)))
                fun label(): Label = Label("m:" + metres)
                fun scaled(factor: Int): Double = metres * factor
                override fun compareTo(other: Distance): Int = metres.compareTo(other.metres)
            }
            """
    }

    /** Reads [classFile]'s own declared methods as `"name+descriptor" -> isStatic`, code/debug/frames
     *  skipped -- this test only needs shape (static vs. instance), never bytecode content. */
    private fun readMethodStaticness(classFile: Path): Map<String, Boolean> {
        val methods = mutableMapOf<String, Boolean>()
        ClassReader(Files.readAllBytes(classFile)).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    methods["$name$descriptor"] = (access and Opcodes.ACC_STATIC) != 0
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return methods
    }

    @Test
    fun `a value class member bridge composes with the companion apply on the same class and executes`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to DISTANCE_FIXTURE.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "Distance/Label must derive with zero diagnostics; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "every Distance member bridge must resolve, not skip; got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc621distance
                    import kettle.sample.Distance

                    object Consumer:
                      def run: String =
                        val d = Distance(2.0)
                        val lower: Double = 1.0
                        val higher: Double = 9.0
                        List(
                          d.plus(3.0).toString,
                          d.between(2.5, 4.0).toString,
                          d.label(),
                          d.scaled(3).toString,
                          Distance(d.plus(1.5)).label(),
                          d.compareTo(lower).toString,
                          d.compareTo(higher).toString,
                        ).mkString("|")
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "Distance's companion apply + member bridges must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.vc621distance.Consumer",
            "run",
        )
        assertEquals("5.0|2.5|m:2.0|6.0|m:3.5|1|-1", result)
    }

    @Test
    fun `the patched root class carries instance bridges and the module class carries apply`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to DISTANCE_FIXTURE.trimIndent())

        val rootMethods = readMethodStaticness(out.classesDir.resolve("kettle/sample/Distance.class"))
        listOf(
            "plus(D)D",
            "between(DD)D",
            "label()Ljava/lang/String;",
            "scaled(I)D",
            "compareTo(D)I",
        ).forEach { nameDescriptor ->
            assertTrue(
                rootMethods.containsKey(nameDescriptor),
                "expected Distance.class to declare $nameDescriptor; got: ${rootMethods.keys.sorted()}",
            )
            assertFalse(
                rootMethods.getValue(nameDescriptor),
                "$nameDescriptor must be a non-static instance bridge; got static",
            )
        }

        val moduleMethods = readMethodStaticness(out.classesDir.resolve("kettle/sample/Distance$.class"))
        assertTrue(
            moduleMethods.keys.any { it.startsWith("apply(") },
            "Distance\$.class must declare a companion apply; got: ${moduleMethods.keys.sorted()}",
        )
    }
}
